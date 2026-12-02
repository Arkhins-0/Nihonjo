"""
Remake the JLPT decks from the published, redistributable JLPT lists.

No official JLPT list exists since 2010. Every open list descends from the pre-2010 official
test specification (8,075 words) through Jonathan Waller's (Tanos) lists:

  sources/jlpt/tanos/      yomitan-jlpt-vocab: Waller's word lists with JMdict ids   CC BY-SA 4.0
  sources/jlpt/open-anki/  open-anki-jlpt-decks: Waller-based, community-corrected  MIT
  sources/jlpt/openjlpt/   OpenJLPT: Waller-based, JMdict-verified, words + kanji   CC BY-SA 4.0

Words: every word any list contains goes into exactly one JLPT deck, at the easiest level Waller's
syllabus gives it (Tanos or OpenJLPT, like OpenJLPT's own rule); open-anki-only words use open-anki's
level. Words the dictionary lacks are added as new words, except single kanji (kanji readings that
slipped into the word lists; the kanji decks cover them). Grammar patterns written with ～ are skipped. Kanji: the union of the Tanos decks in the base data and OpenJLPT's kanji lists.

The result is written as normal edits; running it again rebuilds the same decks.
"""

import collections
import csv
import re
import sqlite3

from . import builder, paths, records, store, validate

SOURCES = paths.DICT_DIR / "sources" / "jlpt"
REPORT = SOURCES / "REPORT.md"
LEVELS = [5, 4, 3, 2, 1]                       # 5 = N5 (easiest)
LIST_NAMES = ("tanos", "open-anki", "openjlpt")

_KANJI = re.compile(r"[㐀-䶿一-鿿\U00020000-\U0002ffff々〆ヶ]")
_PATTERN = re.compile(r"[～〜~]")
_PAREN = re.compile(r"\s*[（(][^)）]*[)）]\s*")
_SUFFIXES = ("する", "な", "に", "と")


def _variants(text: str) -> list[str]:
    parts = (_PAREN.sub("", x).strip() for x in re.split(r"[;；、,]|\s+", text or ""))
    return [p for p in parts if p]


def _csv(path) -> list[dict]:
    with open(path, encoding="utf-8") as f:
        return list(csv.DictReader(f))


# ---------------------------------------------------------------- reading the lists

def _rows():
    """(list, level, spelling, kana, meaning, jmdict id or None, extra) for every list row."""
    for n in LEVELS:
        for r in _csv(SOURCES / "tanos" / f"n{n}.csv"):
            seq = r["jmdict_seq"].strip()
            yield "tanos", n, r["kanji"].strip() or r["kana"].strip(), r["kana"].strip(), r["waller_definition"], \
                int(seq) if seq else None, {}
        for r in _csv(SOURCES / "open-anki" / f"n{n}.csv"):
            yield "open-anki", n, r["expression"].strip(), r["reading"].strip(), r["meaning"], None, {}
        for r in _csv(SOURCES / "openjlpt" / f"vocab-n{n}.csv"):
            seq = r["jmdict_id"].strip()
            yield "openjlpt", n, r["word"].strip(), r["reading"].strip(), r["meanings"], \
                int(seq) if seq.isdigit() else None, {"pos": r["pos"]}


class _Index:
    """Finds dictionary words by spelling/reading, tolerant of the lists' formatting."""

    def __init__(self, conn: sqlite3.Connection):
        self.kanji, self.kana, self.rank = collections.defaultdict(set), collections.defaultdict(set), {}
        for table, target in (("vocab_kanji_element", self.kanji), ("vocab_kana_element", self.kana)):
            for e, r, p in conn.execute(f"SELECT entry_id, reading, priority FROM {table}"):
                target[r].add(e)
                self.rank[e] = min(self.rank.get(e, 10 ** 9), p if p is not None else 10 ** 9)
        self.with_kanji = {e for (e,) in conn.execute("SELECT DISTINCT entry_id FROM vocab_kanji_element")}
        self.entries = {e for (e,) in conn.execute("SELECT id FROM vocab_entry")}

    def _best(self, ids):
        return min(ids, key=lambda e: (self.rank.get(e, 10 ** 9), e)) if ids else None

    def _pair(self, expr: str, reading: str):
        if expr != reading and _KANJI.search(expr):
            return self._best(self.kanji.get(expr, set()) & self.kana.get(reading, set()))
        ids = self.kana.get(reading, set())
        return self._best({i for i in ids if i not in self.with_kanji} or ids)

    def find(self, seq, expression: str, reading: str):
        if seq in self.entries:
            return seq
        exprs, readings = _variants(expression), _variants(reading) or _variants(expression)
        attempts = [(x, r) for r in readings for x in exprs] + [(r, x) for r in readings for x in exprs]
        for strip in (False, True):            # 運動 / うんどうする, 生意気な, ゆっくりと
            for x, r in attempts:
                if strip:
                    for s in _SUFFIXES:
                        if r.endswith(s) and len(r) > len(s):
                            r = r[: -len(s)]
                            x = x[: -len(s)] if x.endswith(s) and len(x) > len(s) else x
                            break
                found = self._pair(x, r)
                if found:
                    return found
        for r in readings:                     # rare spelling of an unambiguous reading (傾らか → なだらか)
            ids = self.kana.get(r, set())
            if len(ids) == 1:
                return next(iter(ids))
        return None


PRIMARY = ("tanos", "openjlpt")              # Waller's syllabus, as published and as cleaned by OpenJLPT


def _vote(levels_by_list: dict) -> int:
    """
    The easiest level Waller's syllabus (Tanos or OpenJLPT) gives the word. open-anki only decides
    for words neither has: its restructured N3 is not allowed to override the other two.
    """
    primary = [lv for name, lv in levels_by_list.items() if name in PRIMARY]
    return max(primary) if primary else max(levels_by_list.values())


# ---------------------------------------------------------------- the remake

def _card_for(record: dict, level: int, rows: list, old_cards: list) -> dict:
    deck = f"n{level}"
    kanji_ok = {k["reading"] for k in record["kanji"]}
    kana_ok = {k["reading"] for k in record["kana"]}
    for c in old_cards:                        # keep the existing card (spelling, definition) when it fits
        if c["deck"] == deck:
            return c
    order = {"tanos": 0, "openjlpt": 1, "open-anki": 2}
    rows = sorted(rows, key=lambda r: (r[1] != level, order[r[0]]))
    kanji = kana = None
    for _, _, spelling, reading, _, _, _ in rows:
        k = next((x for x in _variants(spelling) if x in kanji_ok), None)
        a = next((x for x in _variants(reading) if x in kana_ok), None)
        if a:
            kanji, kana = k, a
            break
    if kana is None:
        common = min(record["kana"], key=lambda x: (x["priority"] is None, x["priority"] or 0))
        kana = common["reading"]
        if record["kanji"] and old_cards:
            kanji = old_cards[0].get("kanji")
    definition = next((re.sub(r"\s+", " ", r[4]).strip(" -")[:200] for r in rows if r[4].strip()), None)
    if definition is None and record["senses"]:
        definition = "; ".join(records.gloss_text(g) for g in record["senses"][0]["glosses"][:3])
    return {"deck": deck, "kanji": kanji, "kana": kana, "definition": definition, "priority": None}


def _auto_furigana(text: str, reading: str) -> list[dict]:
    s = 0
    while s < min(len(text), len(reading)) and text[s] == reading[s] and not _KANJI.match(text[s]):
        s += 1
    e = 0
    while e < min(len(text), len(reading)) - s and text[-1 - e] == reading[-1 - e] and not _KANJI.match(text[-1 - e]):
        e += 1
    mid, rmid = text[s:len(text) - e], reading[s:len(reading) - e]
    parts = ([{"t": text[:s]}] if s else []) + [{"t": mid, "a": rmid} if rmid else {"t": mid}]
    return parts + ([{"t": text[len(text) - e:]}] if e else [])


def _new_word(group_rows: list, level: int) -> dict | None:
    """A word none of the dictionary's entries match, built from the list rows (OpenJLPT first)."""
    order = {"openjlpt": 0, "tanos": 1, "open-anki": 2}
    rows = sorted(group_rows, key=lambda r: order[r[0]])
    _, _, spelling, reading, meaning, _, extra = rows[0]
    kana = next((r for r in _variants(reading) or _variants(spelling) if not _KANJI.search(r)), None)
    kanji = next((x for x in _variants(spelling) if _KANJI.search(x)), None)
    if not kana or not validate.KANA_RE.match(kana):
        return None
    meaning = re.sub(r"\s+", " ", meaning).strip(" -")
    glosses = [g.strip() for g in re.split(r"[;；]", meaning) if g.strip()][:6] or [kana]
    pos = [p.strip() for p in (extra.get("pos") or "").split(";") if p.strip()]
    return {
        "kanji": [{"reading": kanji, "priority": None, "tags": [], "info": []}] if kanji else [],
        "kana": [{"reading": kana, "priority": None, "no_kanji": False, "restrict_to": [], "tags": [], "info": []}],
        "senses": [{"glosses": glosses, "pos": pos, "kanji_only": [], "kana_only": [], "xref": [], "antonym": [],
                    "field": [], "misc": [], "dialect": [], "info": [], "examples": []}],
        "furigana": [{"text": kanji, "reading": kana, "parts": _auto_furigana(kanji, kana)}] if kanji else [],
        "decks": [{"deck": f"n{level}", "kanji": kanji, "kana": kana, "definition": glosses[0][:200], "priority": None}],
    }


def remake(apply: bool = True, log=print) -> dict:
    # Start from the base plus your non-JLPT edits: earlier runs' JLPT changes are recomputed.
    work = paths.WORK_DIR / "jlpt.sqlite"
    builder.make_working_copy(work)
    conn = sqlite3.connect(work)
    index = _Index(conn)
    known_decks = {r[0] for r in conn.execute("SELECT DISTINCT deck FROM vocab_deck_card")}
    pos_known = {r[0] for r in conn.execute("SELECT name FROM vocab_entity")}

    stats = {"rows": collections.Counter(), "patterns": collections.Counter()}
    levels_of = collections.defaultdict(dict)      # entry -> {list: easiest level}
    rows_of = collections.defaultdict(list)
    absent = collections.defaultdict(lambda: {"levels": {}, "rows": []})   # (spelling, kana) -> ...
    for row in _rows():
        name, level, spelling, reading, meaning, seq, extra = row
        stats["rows"][(name, level)] += 1
        if _PATTERN.search(spelling + reading):
            stats["patterns"][(name, level)] += 1
            continue
        entry = index.find(seq, spelling, reading)
        if entry is None:
            key = (spelling, reading)
            a = absent[key]
            a["levels"][name] = max(a["levels"].get(name, 0), level)
            a["rows"].append(row)
            continue
        levels_of[entry][name] = max(levels_of[entry].get(name, 0), level)
        rows_of[entry].append(row)

    # current JLPT cards (from the base and any earlier run's edits)
    current = collections.defaultdict(list)
    for seq, deck in conn.execute("SELECT jmdict_seq, deck FROM vocab_deck_card WHERE deck GLOB 'n[0-9]'"):
        current[seq].append(deck)

    word_edits = {}
    final_level = {}
    moved = added = deduped = 0
    for entry in sorted(set(levels_of) | set(current)):
        record = records.read_word(conn, entry)
        if record is None:
            continue
        jlpt_cards = [c for c in record["decks"] if re.fullmatch(r"n[1-5]", c["deck"])]
        others = [c for c in record["decks"] if c not in jlpt_cards]
        if entry in levels_of:
            level = _vote(levels_of[entry])
            final_level[entry] = level
            card = _card_for(record, level, rows_of[entry], jlpt_cards)
            new_cards = [card]
        else:
            new_cards = []                     # a JLPT card no list supports (none expected)
        if sorted(json_key(c) for c in jlpt_cards) == sorted(json_key(c) for c in new_cards):
            continue
        old_decks = {c["deck"] for c in jlpt_cards}
        if not old_decks:
            added += 1
        elif {c["deck"] for c in new_cards} - old_decks:
            moved += 1
        else:
            deduped += 1
        record["decks"] = others + new_cards
        word_edits[str(entry)] = record

    # words no dictionary entry matches
    next_id = max([store.NEW_ID_START["words"] - 1,
                   conn.execute("SELECT max(id) FROM vocab_entry").fetchone()[0] or 0]) + 1
    new_words = []
    seen_kana = set()
    built = []
    for (spelling, reading), a in absent.items():
        record = _new_word(a["rows"], _vote(a["levels"]))
        if record is None:
            continue
        if record["kanji"] and len(record["kanji"][0]["reading"]) == 1:
            continue                           # a kanji reading, not a word (乾 かん, 南 なん)
        built.append((record, _vote(a["levels"])))
    # one word per reading: the kanji spelling wins over a kana-only duplicate (お待ちください / おまちください)
    built.sort(key=lambda rl: (-rl[1], not rl[0]["kanji"], rl[0]["kana"][0]["reading"]))
    for record, level in built:
        ident = (record["kanji"][0]["reading"] if record["kanji"] else None, record["kana"][0]["reading"])
        if ident[1] in seen_kana:
            continue
        seen_kana.add(ident[1])
        for s in record["senses"]:
            s["pos"] = [p for p in s["pos"] if p in pos_known]
        word_edits[str(next_id)] = record
        final_level[next_id] = level
        new_words.append((level, next_id, ident[0] or ident[1], ident[1], record["senses"][0]["glosses"][0]))
        next_id += 1

    # kanji: Tanos (base) ∪ OpenJLPT, easier level on disagreement (there are none today)
    kanji_level = {}
    for k, cls in conn.execute("SELECT kanji, class FROM kanji_classification WHERE class GLOB 'n[0-9]'"):
        kanji_level[k] = max(kanji_level.get(k, 0), int(cls[1]))
    tanos_kanji = dict(kanji_level)
    for n in LEVELS:
        for r in _csv(SOURCES / "openjlpt" / f"kanji-n{n}.csv"):
            kanji_level[r["character"]] = max(kanji_level.get(r["character"], 0), n)
    letter_edits, kanji_added, kanji_missing = {}, [], []
    for k, level in sorted(kanji_level.items()):
        rec = records.read_letter(conn, k)
        if rec is None or rec["kind"] != "kanji":
            kanji_missing.append(k)
            continue
        jlpt = [d for d in rec["decks"] if re.fullmatch(r"n[1-5]", d)]
        if jlpt == [f"n{level}"]:
            continue
        rec["decks"] = [d for d in rec["decks"] if d not in jlpt] + [f"n{level}"]
        letter_edits[k] = rec
        if k not in tanos_kanji:
            kanji_added.append((level, k))
    conn.close()

    for key, record in word_edits.items():
        problems = validate.word(record, known_decks)
        if problems:
            raise ValueError(f"Word {key} would be invalid: {problems}")

    if apply:
        # An item that ends up identical to the base data needs no edit (keeps the edit files minimal,
        # and undoes what an earlier run changed that this run no longer wants).
        base = builder.open_base()
        for kind, changes, reader in (("words", word_edits, records.read_word), ("letters", letter_edits, records.read_letter)):
            edits = store.load(kind)
            for key, record in changes.items():
                if reader(base, records.key_of(kind, key)) == record:
                    edits.pop(key, None)
                else:
                    edits[key] = record
            store.save(kind, edits)
        base.close()
        log(f"Saved {len(word_edits)} word and {len(letter_edits)} kanji changes")

    return {"stats": stats, "final_level": final_level, "levels_of": levels_of, "absent": absent,
            "new_words": new_words, "moved": moved, "added": added, "deduped": deduped,
            "kanji_level": kanji_level, "tanos_kanji": tanos_kanji, "kanji_added": kanji_added,
            "kanji_missing": kanji_missing}


def json_key(card: dict) -> tuple:
    return card["deck"], card.get("kanji") or "", card["kana"]


# ---------------------------------------------------------------- report

def report(r: dict) -> str:
    rows = r["stats"]["rows"]
    lines = [
        "# JLPT decks", "",
        "No official JLPT list exists since 2010. The pre-2010 official test specification listed **8,075**",
        "words (4級 752, 3級 693, 2級 3,638, 1級 2,962), the source of the often-quoted \"~10,000\" (a rounded",
        "target, not the list's size). Every open list below descends from it through Jonathan Waller (Tanos).", "",
        "## Lists used", "",
        "| List | License | N5 | N4 | N3 | N2 | N1 | Total |", "|---|---|---:|---:|---:|---:|---:|---:|",
    ]
    lic = {"tanos": "CC BY-SA 4.0", "open-anki": "MIT", "openjlpt": "CC BY-SA 4.0"}
    for name in LIST_NAMES:
        counts = [rows[(name, n)] for n in LEVELS]
        lines.append(f"| {name} | {lic[name]} | " + " | ".join(map(str, counts)) + f" | {sum(counts)} |")
    final = collections.Counter(r["final_level"].values())
    kfinal = collections.Counter(r["kanji_level"][k] for k in r["kanji_level"] if k not in r["kanji_missing"])
    cum = lambda c, n: sum(c[m] for m in LEVELS if m >= n)
    lines += ["", "## Result", "",
              "| Level | Words | Words (cumulative) | Kanji | Kanji (cumulative) |", "|---|---:|---:|---:|---:|"]
    for n in LEVELS:
        lines.append(f"| N{n} | {final[n]} | {cum(final, n)} | {kfinal[n]} | {cum(kfinal, n)} |")
    agree = sum(1 for lv in r["levels_of"].values() if len(set(lv.values())) == 1)
    lines += ["", f"- Words in all {len(LIST_NAMES)} lists or agreeing on the level: {agree} of {len(r['levels_of'])}",
              f"- Added to a JLPT deck: {r['added']} · moved to the agreed level: {r['moved']} · "
              f"duplicate cards removed (one deck per word): {r['deduped']}",
              f"- New words (in a list, not in the dictionary): {len(r['new_words'])}",
              f"- Kanji added: {len(r['kanji_added'])} · not added (no stroke data): {''.join(r['kanji_missing']) or 'none'}",
              f"- Grammar patterns (～) skipped: {sum(r['stats']['patterns'].values())} list rows"]
    if r["new_words"]:
        lines += ["", "## New words", ""] + [f"- N{lv} {w} ({k}) — {g}  [id {i}]" for lv, i, w, k, g in r["new_words"]]
    if r["kanji_added"]:
        lines += ["", "## Kanji added", ""] + [f"- N{lv}: " + "".join(k for l2, k in r["kanji_added"] if l2 == lv)
                                                for lv in LEVELS if any(l2 == lv for l2, _ in r["kanji_added"])]
    return "\n".join(lines) + "\n"
