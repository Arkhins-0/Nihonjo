"""
Local editing website: python dictionary/dictionary.py serve  ->  http://127.0.0.1:8765

Reads and writes a working copy (base + edits). Every save also goes to the
edit files, so nothing is lost if the server stops. Listens on 127.0.0.1 only.
"""

import copy
import json
import sqlite3
import threading
import traceback
import webbrowser
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, unquote, urlparse

from . import builder, checks, paths, records, store, validate

_lock = threading.RLock()


class State:
    work: sqlite3.Connection
    base: sqlite3.Connection
    letter_decks: set
    word_decks: set

    def open(self):
        builder.make_working_copy()
        self.work = sqlite3.connect(paths.WORKING_DB, check_same_thread=False)
        self.base = builder.open_base()
        self.letter_decks = {r[0] for r in self.base.execute("SELECT DISTINCT class FROM kanji_classification")}
        self.word_decks = {r[0] for r in self.base.execute("SELECT DISTINCT deck FROM vocab_deck_card")}

    def reload(self):
        """Rebuild the working copy, e.g. after you edited the edit files by hand."""
        self.work.close()
        builder.make_working_copy()
        self.work = sqlite3.connect(paths.WORKING_DB, check_same_thread=False)


S = State()


class ApiError(Exception):
    def __init__(self, status: int, message: str, details=None):
        super().__init__(message)
        self.status, self.message, self.details = status, message, details


# ---------------------------------------------------------------- summaries for lists

def _word_summary(conn, word_id: int) -> dict:
    kanji = conn.execute("SELECT reading FROM vocab_kanji_element WHERE entry_id=? ORDER BY element_id LIMIT 1", (word_id,)).fetchone()
    kana = conn.execute("SELECT reading FROM vocab_kana_element WHERE entry_id=? ORDER BY element_id LIMIT 1", (word_id,)).fetchone()
    gloss = conn.execute("SELECT g.gloss_text FROM vocab_sense s JOIN vocab_sense_gloss g ON g.sense_id=s.id "
                         "WHERE s.entry_id=? ORDER BY s.id, g.rowid LIMIT 3", (word_id,)).fetchall()
    return {"key": str(word_id), "kanji": kanji[0] if kanji else None, "kana": kana[0] if kana else "",
            "gloss": "; ".join(g[0] for g in gloss)}


def _letter_summary(conn, char: str) -> dict:
    is_kanji = conn.execute("SELECT 1 FROM kanji_data WHERE kanji=?", (char,)).fetchone() is not None
    meanings = [r[0] for r in conn.execute("SELECT meaning FROM kanji_meaning WHERE kanji=? ORDER BY priority LIMIT 4", (char,))]
    return {"key": char, "kind": "kanji" if is_kanji else "kana", "gloss": ", ".join(meanings)}


def _sentence_summary(conn, sid: int) -> dict:
    row = conn.execute("SELECT sentence, translation FROM sentence WHERE tatoeba_id=?", (sid,)).fetchone()
    return {"key": str(sid), "sentence": row[0] if row else "", "gloss": row[1] if row else ""}


def _label(kind: str, key: str, record: dict | None, conn) -> str:
    if kind == "letters":
        return key
    if kind == "words":
        if record and not record.get("deleted"):
            k = record.get("kanji") or []
            a = record.get("kana") or []
            return " / ".join(x for x in [k[0]["reading"] if k else None, a[0]["reading"] if a else None] if x) or key
        s = _word_summary(conn, int(key))
        return " / ".join(x for x in [s["kanji"], s["kana"]] if x) or key
    if record and not record.get("deleted"):
        return record.get("sentence", key)
    return _sentence_summary(conn, int(key))["sentence"] or key


# ---------------------------------------------------------------- search

def search(kind: str, q: str) -> list:
    q = q.strip()
    edits = store.load(kind)
    conn = S.work
    if kind == "letters":
        if not q:
            rows = conn.execute("SELECT kanji FROM kanji_data ORDER BY frequency IS NULL, frequency LIMIT 60").fetchall()
        else:
            rows = conn.execute(
                "SELECT c FROM ("
                " SELECT DISTINCT character c, 0 r FROM character_stroke WHERE character = :q"
                " UNION ALL SELECT kanji, 1 FROM kanji_reading WHERE reading = :q OR replace(reading, '-', '') = :q"
                " UNION ALL SELECT kanji, 2 FROM kanji_meaning WHERE meaning LIKE :q || '%'"
                " UNION ALL SELECT kanji, 3 FROM kanji_meaning WHERE meaning LIKE '%' || :q || '%'"
                ") GROUP BY c ORDER BY min(r), c LIMIT 80", {"q": q}).fetchall()
        result = [_letter_summary(conn, r[0]) for r in rows]
    elif kind == "words":
        if q.isdigit():
            rows = conn.execute("SELECT id FROM vocab_entry WHERE id=?", (int(q),)).fetchall()
        elif not q:
            rows = conn.execute("SELECT DISTINCT jmdict_seq FROM vocab_deck_card WHERE deck='n5' LIMIT 60").fetchall()
        else:
            rows = conn.execute(
                "SELECT e FROM ("
                " SELECT entry_id e, 0 r FROM vocab_kanji_element WHERE reading = :q"
                " UNION ALL SELECT entry_id, 0 FROM vocab_kana_element WHERE reading = :q"
                " UNION ALL SELECT entry_id, 1 FROM vocab_kanji_element WHERE reading LIKE :q || '%'"
                " UNION ALL SELECT entry_id, 1 FROM vocab_kana_element WHERE reading LIKE :q || '%'"
                " UNION ALL SELECT s.entry_id, 2 FROM vocab_sense_gloss g JOIN vocab_sense s ON s.id=g.sense_id"
                "   WHERE g.gloss_text = :q"
                " UNION ALL SELECT s.entry_id, 3 FROM vocab_sense_gloss g JOIN vocab_sense s ON s.id=g.sense_id"
                "   WHERE g.gloss_text LIKE '%' || :q || '%'"
                ") GROUP BY e ORDER BY min(r),"
                # among equally good matches, common words first (lower frequency rank)
                " (SELECT min(priority) FROM vocab_kana_element WHERE entry_id=e) IS NULL,"
                " (SELECT min(priority) FROM vocab_kana_element WHERE entry_id=e), e LIMIT 80", {"q": q}).fetchall()
        result = [_word_summary(conn, r[0]) for r in rows]
    else:
        if q.isdigit():
            rows = conn.execute("SELECT tatoeba_id FROM sentence WHERE tatoeba_id=?", (int(q),)).fetchall()
        else:
            rows = conn.execute("SELECT tatoeba_id FROM sentence WHERE sentence LIKE '%' || :q || '%' "
                                "OR translation LIKE '%' || :q || '%' ORDER BY score LIMIT 80", {"q": q}).fetchall()
        result = [_sentence_summary(conn, r[0]) for r in rows]

    for item in result:
        edit = edits.get(item["key"])
        item["edited"] = None if edit is None else ("deleted" if edit.get("deleted") else "edited")
    return result


# ---------------------------------------------------------------- items

def get_item(kind: str, key: str) -> dict:
    db_key = records.key_of(kind, key)
    base = records.READERS[kind](S.base, db_key)
    edit = store.load(kind).get(key)
    current = records.READERS[kind](S.work, db_key)
    state = None
    if edit is not None:
        state = "deleted" if edit.get("deleted") else ("modified" if base is not None else "new")
    return {"kind": kind, "key": key, "record": current, "base": base, "state": state, "links": _links(kind, db_key)}


def _links(kind: str, db_key) -> dict:
    """Other items that point at this one, so you can see what an edit affects."""
    conn = S.work
    if kind == "words":
        return {"letters": [r[0] for r in conn.execute(
            "SELECT DISTINCT letter FROM letter_vocab_example WHERE vocab_id=?", (db_key,))]}
    if kind == "sentences":
        return {"words": [_word_summary(conn, r[0]) for r in conn.execute(
            "SELECT DISTINCT s.entry_id FROM vocab_sense_example e JOIN vocab_sense s ON s.id=e.sense_id "
            "WHERE e.tatoeba_id=?", (db_key,))]}
    return {}


def entities() -> list:
    return [{"name": n, "explanation": e} for n, e in S.work.execute(
        "SELECT name, explanation FROM vocab_entity ORDER BY name")]


def _validate(kind: str, key: str, record: dict) -> list:
    if kind == "letters":
        return validate.letter(key, record, S.letter_decks)
    if kind == "words":
        return validate.word(record, S.word_decks)
    return validate.sentence(record)


def save_item(kind: str, key: str, record: dict, check: bool = True) -> dict:
    if not isinstance(record, dict):
        raise ApiError(400, "Body must contain a record object")
    record.pop("deleted", None)
    if kind == "sentences" and not record.get("furigana") and record.get("sentence"):
        record["furigana"] = [{"t": record["sentence"]}]
    problems = _validate(kind, key, record) if check else []
    if problems:
        raise ApiError(422, "The item has problems, nothing was saved", problems)
    store.put(kind, key, record)
    with S.work:
        records.apply_edit(S.work, kind, key, record)
    return get_item(kind, key)


def delete_item(kind: str, key: str) -> dict:
    db_key = records.key_of(kind, key)
    if records.READERS[kind](S.base, db_key) is None:
        store.remove(kind, key)              # it only ever existed as your addition
    else:
        store.put(kind, key, {"deleted": True})
    with S.work:
        records.DELETERS[kind](S.work, db_key)
    return get_item(kind, key)


def revert_item(kind: str, key: str) -> dict:
    db_key = records.key_of(kind, key)
    store.remove(kind, key)
    base = records.READERS[kind](S.base, db_key)
    with S.work:
        if base is None:
            records.DELETERS[kind](S.work, db_key)
        else:
            records.WRITERS[kind](S.work, db_key, base)
    return get_item(kind, key)


def new_key(kind: str) -> str:
    table, column = {"words": ("vocab_entry", "id"), "sentences": ("sentence", "tatoeba_id")}[kind]
    highest = S.work.execute(f"SELECT max({column}) FROM {table}").fetchone()[0] or 0
    edited = [int(k) for k in store.load(kind)]
    return str(max([store.NEW_ID_START[kind] - 1, highest, *edited]) + 1)


# ---------------------------------------------------------------- decks, changes, checks

def decks() -> dict:
    return {
        "letters": [{"name": n, "count": c} for n, c in S.work.execute(
            "SELECT class, count(*) FROM kanji_classification GROUP BY class")],
        "words": [{"name": n, "count": c} for n, c in S.work.execute(
            "SELECT deck, count(*) FROM vocab_deck_card GROUP BY deck")],
        "known_letter_decks": sorted(S.letter_decks),
        "known_word_decks": sorted(S.word_decks),
    }


def deck_members(kind: str, name: str) -> list:
    if kind == "letters":
        return [_letter_summary(S.work, r[0]) for r in S.work.execute(
            "SELECT kanji FROM kanji_classification WHERE class=? ORDER BY rowid", (name,))]
    out = []
    for seq, kanji, kana, definition in S.work.execute(
            "SELECT jmdict_seq, kanji, kana, definition FROM vocab_deck_card WHERE deck=? ORDER BY rowid", (name,)):
        out.append({"key": str(seq), "kanji": kanji, "kana": kana, "gloss": definition or ""})
    return out


def changes() -> list:
    out = []
    for kind in store.KINDS:
        for key, record in store.ordered_items(kind, store.load(kind)):
            base_exists = records.READERS[kind](S.base, records.key_of(kind, key)) is not None
            state = "deleted" if record.get("deleted") else ("modified" if base_exists else "new")
            out.append({"kind": kind, "key": key, "state": state, "label": _label(kind, key, record, S.base)})
    return out


def apply_fix(check_id: str, kind: str | None, key: str | None) -> dict:
    check = checks.find(S.work, check_id)
    if check.fix is None:
        raise ApiError(400, "This check has no automatic fix")
    targets = [(kind, key)] if key else [(k, ky) for k, ky, _ in check.find(S.work)]
    fixed = 0
    for k, ky in dict.fromkeys(targets):                     # de-duplicated, order kept
        current = records.READERS[k](S.work, records.key_of(k, ky))
        if current is None:
            continue
        updated = check.fix(copy.deepcopy(current))
        if updated != current:
            save_item(k, ky, updated, check=False)
            fixed += 1
    return {"fixed": fixed}


# ---------------------------------------------------------------- HTTP

_STATIC = {"/": ("index.html", "text/html"), "/app.js": ("app.js", "text/javascript"),
           "/style.css": ("style.css", "text/css")}


class Handler(BaseHTTPRequestHandler):
    server_version = "NihonjoDictionary/1.0"

    def log_message(self, fmt, *args):
        pass

    def _send(self, status: int, body: bytes, content_type: str):
        self.send_response(status)
        self.send_header("Content-Type", content_type + "; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _json(self, status: int, data):
        self._send(status, json.dumps(data, ensure_ascii=False).encode("utf-8"), "application/json")

    def _body(self) -> dict:
        length = int(self.headers.get("Content-Length") or 0)
        return json.loads(self.rfile.read(length) or b"{}")

    def _route(self, method: str):
        url = urlparse(self.path)
        parts = [unquote(p) for p in url.path.strip("/").split("/") if p]
        query = {k: v[0] for k, v in parse_qs(url.query).items()}

        if method == "GET" and url.path in _STATIC:
            name, ctype = _STATIC[url.path]
            return self._send(200, (paths.WEB_DIR / name).read_bytes(), ctype)
        if not parts or parts[0] != "api":
            raise ApiError(404, "Not found")
        api = parts[1:]

        with _lock:
            if method == "GET" and api == ["status"]:
                st = builder.status()
                st["edits"] = {k: len(store.load(k)) for k in store.KINDS}
                return self._json(200, st)
            if method == "GET" and api == ["search"]:
                kind = query.get("kind", "words")
                if kind not in store.KINDS:
                    raise ApiError(400, "Unknown kind")
                return self._json(200, search(kind, query.get("q", "")))
            if method == "GET" and api == ["decks"]:
                return self._json(200, decks())
            if method == "GET" and api == ["entities"]:
                return self._json(200, entities())
            if method == "GET" and len(api) == 3 and api[0] == "deck":
                return self._json(200, deck_members(api[1], api[2]))
            if method == "GET" and api == ["changes"]:
                return self._json(200, changes())
            if method == "GET" and api == ["checks"]:
                return self._json(200, checks.run(S.work))
            if method == "POST" and api == ["fix"]:
                b = self._body()
                return self._json(200, apply_fix(b["check"], b.get("kind"), b.get("key")))
            if method == "POST" and api == ["build"]:
                try:
                    return self._json(200, builder.build(log=lambda m: None))
                except builder.BuildError as e:
                    raise ApiError(409, str(e))
            if method == "POST" and api == ["reload"]:
                S.reload()
                return self._json(200, {"ok": True})

            if len(api) >= 2 and api[0] in store.KINDS:
                kind, key = api[0], api[1]
                if method == "POST" and key == "new" and len(api) == 2:
                    if kind == "letters":
                        raise ApiError(400, "For letters, open the character itself")
                    return self._json(200, {"key": new_key(kind)})
                if kind != "letters" and not key.isdigit():
                    raise ApiError(400, "Word and sentence ids are numbers")
                if method == "GET" and len(api) == 2:
                    return self._json(200, get_item(kind, key))
                if method == "PUT" and len(api) == 2:
                    return self._json(200, save_item(kind, key, self._body().get("record")))
                if method == "DELETE" and len(api) == 2:
                    return self._json(200, delete_item(kind, key))
                if method == "POST" and len(api) == 3 and api[2] == "revert":
                    return self._json(200, revert_item(kind, key))
        raise ApiError(404, "Not found")

    def _handle(self, method: str):
        try:
            self._route(method)
        except ApiError as e:
            self._json(e.status, {"error": e.message, "details": e.details})
        except Exception as e:  # keep the server alive, show the error in the page
            traceback.print_exc()
            self._json(HTTPStatus.INTERNAL_SERVER_ERROR, {"error": f"{type(e).__name__}: {e}"})

    def do_GET(self):
        self._handle("GET")

    def do_PUT(self):
        self._handle("PUT")

    def do_POST(self):
        self._handle("POST")

    def do_DELETE(self):
        self._handle("DELETE")


class _ExclusiveServer(ThreadingHTTPServer):
    # The default (reuse on) lets Windows put two servers on one port, and the
    # browser may then reach the other one. Refuse a busy port instead.
    allow_reuse_address = False
    daemon_threads = True


def _bind(port: int) -> ThreadingHTTPServer:
    for candidate in range(port, port + 20):
        try:
            return _ExclusiveServer(("127.0.0.1", candidate), Handler)
        except OSError:
            print(f"Port {candidate} is busy, trying {candidate + 1} ...")
    raise SystemExit(f"No free port between {port} and {port + 19}")


def serve(port: int = 8765, open_browser: bool = True) -> None:
    print("Preparing working copy (base + your edits) ...")
    S.open()
    httpd = _bind(port)
    port = httpd.server_address[1]
    url = f"http://127.0.0.1:{port}/"
    print(f"Dictionary editor running at {url}  (Ctrl+C to stop)")
    if open_browser:
        threading.Timer(0.5, lambda: webbrowser.open(url)).start()
    try:
        httpd.serve_forever()
    except KeyboardInterrupt:
        print("\nStopped.")
    finally:
        httpd.server_close()
