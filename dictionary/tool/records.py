"""
Read and write whole dictionary items (a letter, a word, a sentence) as plain dicts.

An item read from the database and written back produces the same rows, so the
edit files only ever hold complete items: saving an item replaces it entirely.
Word entry ids are kept as they are (the app's user data refers to them); the
internal element and sense ids are renumbered, nothing outside this database uses them.
"""

import json
import sqlite3

GLOSS_TYPES = ("expl", "fig", "lit", "tm")


def _col(conn: sqlite3.Connection, sql: str, *args) -> list:
    return [r[0] for r in conn.execute(sql, args)]


# ---------------------------------------------------------------- letters (kana and kanji)

def read_letter(conn: sqlite3.Connection, char: str) -> dict | None:
    strokes = _col(conn, "SELECT stroke_path FROM character_stroke WHERE character=? ORDER BY stroke_number", char)
    data = conn.execute("SELECT frequency, variantFamily FROM kanji_data WHERE kanji=?", (char,)).fetchone()
    if not strokes and data is None:
        return None

    record = {"kind": "kanji" if data else "kana", "strokes": strokes}
    if data:
        record["meanings"] = _col(conn, "SELECT meaning FROM kanji_meaning WHERE kanji=? ORDER BY priority, rowid", char)
        record["on"] = _col(conn, "SELECT reading FROM kanji_reading WHERE kanji=? AND reading_type='on' ORDER BY rowid", char)
        record["kun"] = _col(conn, "SELECT reading FROM kanji_reading WHERE kanji=? AND reading_type='kun' ORDER BY rowid", char)
        record["frequency"] = data[0]
        record["variant_family"] = data[1]
        record["decks"] = _col(conn, "SELECT class FROM kanji_classification WHERE kanji=? ORDER BY rowid", char)
        record["radicals"] = [
            {"radical": r, "start": s, "count": c}
            for r, s, c in conn.execute(
                "SELECT radical, start_stroke, strokes_count FROM kanji_radical WHERE kanji=? ORDER BY start_stroke, rowid",
                (char,))
        ]
    record["examples"] = [
        {"word_id": w, "kanji": k, "kana": a}
        for w, k, a in conn.execute(
            "SELECT vocab_id, kanji, kana FROM letter_vocab_example WHERE letter=? ORDER BY rowid", (char,))
    ]
    return record


def delete_letter(conn: sqlite3.Connection, char: str) -> None:
    conn.execute("DELETE FROM character_stroke WHERE character=?", (char,))
    for table in ("kanji_data", "kanji_reading", "kanji_meaning", "kanji_classification", "kanji_radical"):
        conn.execute(f"DELETE FROM {table} WHERE kanji=?", (char,))
    conn.execute("DELETE FROM letter_vocab_example WHERE letter=?", (char,))


def write_letter(conn: sqlite3.Connection, char: str, record: dict) -> None:
    delete_letter(conn, char)
    conn.executemany(
        "INSERT INTO character_stroke(character, stroke_number, stroke_path) VALUES (?,?,?)",
        [(char, i, path) for i, path in enumerate(record.get("strokes", []))])

    if record.get("kind") == "kanji":
        conn.execute("INSERT INTO kanji_data(kanji, frequency, variantFamily) VALUES (?,?,?)",
                     (char, record.get("frequency"), record.get("variant_family")))
        conn.executemany("INSERT OR IGNORE INTO kanji_meaning(kanji, meaning, priority) VALUES (?,?,?)",
                         [(char, m, i) for i, m in enumerate(record.get("meanings", []))])
        for reading_type in ("on", "kun"):
            conn.executemany("INSERT OR IGNORE INTO kanji_reading(kanji, reading_type, reading) VALUES (?,?,?)",
                             [(char, reading_type, r) for r in record.get(reading_type, [])])
        conn.executemany("INSERT OR IGNORE INTO kanji_classification(kanji, class) VALUES (?,?)",
                         [(char, d) for d in record.get("decks", [])])
        conn.executemany(
            "INSERT OR IGNORE INTO kanji_radical(kanji, radical, start_stroke, strokes_count) VALUES (?,?,?,?)",
            [(char, r["radical"], r["start"], r["count"]) for r in record.get("radicals", [])])

    conn.executemany("INSERT OR IGNORE INTO letter_vocab_example(letter, vocab_id, kanji, kana) VALUES (?,?,?,?)",
                     [(char, e["word_id"], e.get("kanji"), e["kana"]) for e in record.get("examples", [])])


# ---------------------------------------------------------------- words

_SENSE_LISTS = {
    # record key: (table, column)
    "pos": ("vocab_sense_part_of_speech", "part_of_speech"),
    "kanji_only": ("vocab_sense_kanji_restriction", "reading"),
    "kana_only": ("vocab_sense_kana_restriction", "reading"),
    "xref": ("vocab_sense_cross_reference", "reading"),
    "antonym": ("vocab_sense_antonym", "antonym"),
    "field": ("vocab_sense_field", "field_name"),
    "misc": ("vocab_sense_miscellaneous", "miscellaneous_info"),
    "dialect": ("vocab_sense_dialect", "dialect"),
    "info": ("vocab_sense_information", "information"),
}


def gloss_text(gloss) -> str:
    return gloss["text"] if isinstance(gloss, dict) else gloss


def read_word(conn: sqlite3.Connection, word_id: int) -> dict | None:
    if conn.execute("SELECT 1 FROM vocab_entry WHERE id=?", (word_id,)).fetchone() is None:
        return None

    kanji = []
    for element_id, reading, priority in conn.execute(
            "SELECT element_id, reading, priority FROM vocab_kanji_element WHERE entry_id=? ORDER BY element_id",
            (word_id,)).fetchall():
        kanji.append({
            "reading": reading,
            "priority": priority,
            "tags": _col(conn, "SELECT priority FROM vocab_kanji_priority WHERE element_id=? ORDER BY rowid", element_id),
            "info": _col(conn, "SELECT information FROM vocab_kanji_information WHERE element_id=? ORDER BY rowid", element_id),
        })

    kana = []
    for element_id, reading, no_kanji, priority in conn.execute(
            "SELECT element_id, reading, no_kanji, priority FROM vocab_kana_element WHERE entry_id=? ORDER BY element_id",
            (word_id,)).fetchall():
        kana.append({
            "reading": reading,
            "priority": priority,
            "no_kanji": bool(no_kanji),
            "restrict_to": _col(conn, "SELECT restricted_kanji FROM vocab_kana_restriction WHERE element_id=? ORDER BY rowid", element_id),
            "tags": _col(conn, "SELECT priority FROM vocab_kana_priority WHERE element_id=? ORDER BY rowid", element_id),
            "info": _col(conn, "SELECT information FROM vocab_kana_information WHERE element_id=? ORDER BY rowid", element_id),
        })

    senses = []
    for (sense_id,) in conn.execute("SELECT id FROM vocab_sense WHERE entry_id=? ORDER BY id", (word_id,)).fetchall():
        sense = {
            "glosses": [
                {"text": t, "type": ty} if ty else t
                for t, ty in conn.execute(
                    "SELECT gloss_text, type FROM vocab_sense_gloss WHERE sense_id=? ORDER BY rowid", (sense_id,))
            ]
        }
        for key, (table, column) in _SENSE_LISTS.items():
            sense[key] = _col(conn, f"SELECT {column} FROM {table} WHERE sense_id=? ORDER BY rowid", sense_id)
        sense["examples"] = [
            {"reading": r, "sentence_id": s}
            for r, s in conn.execute(
                "SELECT reading, tatoeba_id FROM vocab_sense_example WHERE sense_id=? ORDER BY rowid", (sense_id,))
        ]
        senses.append(sense)

    kanji_texts = [k["reading"] for k in kanji]
    kana_texts = [k["reading"] for k in kana]
    furigana = []
    if kanji_texts and kana_texts:
        marks = lambda n: ",".join("?" * n)
        for text, reading, parts in conn.execute(
                f"SELECT text, reading, furigana FROM vocab_furigana "
                f"WHERE text IN ({marks(len(kanji_texts))}) AND reading IN ({marks(len(kana_texts))})",
                (*kanji_texts, *kana_texts)):
            furigana.append({"text": text, "reading": reading, "parts": json.loads(parts)})
        furigana.sort(key=lambda f: (kanji_texts.index(f["text"]), kana_texts.index(f["reading"])))

    decks = [
        {"deck": d, "kanji": k, "kana": a, "definition": df, "priority": p}
        for d, k, a, df, p in conn.execute(
            "SELECT deck, kanji, kana, definition, priority FROM vocab_deck_card WHERE jmdict_seq=? ORDER BY rowid",
            (word_id,))
    ]

    return {"kanji": kanji, "kana": kana, "senses": senses, "furigana": furigana, "decks": decks}


def delete_word(conn: sqlite3.Connection, word_id: int) -> None:
    """Removes the word and everything hanging off it. Shared furigana rows are left alone."""
    kanji_ids = _col(conn, "SELECT element_id FROM vocab_kanji_element WHERE entry_id=?", word_id)
    kana_ids = _col(conn, "SELECT element_id FROM vocab_kana_element WHERE entry_id=?", word_id)
    sense_ids = _col(conn, "SELECT id FROM vocab_sense WHERE entry_id=?", word_id)

    for table in ("vocab_kanji_priority", "vocab_kanji_information"):
        conn.executemany(f"DELETE FROM {table} WHERE element_id=?", [(i,) for i in kanji_ids])
    for table in ("vocab_kana_priority", "vocab_kana_information", "vocab_kana_restriction"):
        conn.executemany(f"DELETE FROM {table} WHERE element_id=?", [(i,) for i in kana_ids])
    for table, _ in list(_SENSE_LISTS.values()) + [("vocab_sense_gloss", None), ("vocab_sense_example", None)]:
        conn.executemany(f"DELETE FROM {table} WHERE sense_id=?", [(i,) for i in sense_ids])

    conn.execute("DELETE FROM vocab_kanji_element WHERE entry_id=?", (word_id,))
    conn.execute("DELETE FROM vocab_kana_element WHERE entry_id=?", (word_id,))
    conn.execute("DELETE FROM vocab_sense WHERE entry_id=?", (word_id,))
    conn.execute("DELETE FROM vocab_deck_card WHERE jmdict_seq=?", (word_id,))
    conn.execute("DELETE FROM vocab_entry WHERE id=?", (word_id,))


def write_word(conn: sqlite3.Connection, word_id: int, record: dict) -> None:
    delete_word(conn, word_id)
    conn.execute("INSERT INTO vocab_entry(id) VALUES (?)", (word_id,))

    for k in record.get("kanji", []):
        element_id = conn.execute(
            "INSERT INTO vocab_kanji_element(entry_id, reading, priority) VALUES (?,?,?)",
            (word_id, k["reading"], k.get("priority"))).lastrowid
        conn.executemany("INSERT OR IGNORE INTO vocab_kanji_priority(element_id, priority) VALUES (?,?)",
                         [(element_id, t) for t in k.get("tags", [])])
        conn.executemany("INSERT OR IGNORE INTO vocab_kanji_information(element_id, information) VALUES (?,?)",
                         [(element_id, t) for t in k.get("info", [])])

    for k in record.get("kana", []):
        element_id = conn.execute(
            "INSERT INTO vocab_kana_element(entry_id, reading, no_kanji, priority) VALUES (?,?,?,?)",
            (word_id, k["reading"], 1 if k.get("no_kanji") else 0, k.get("priority"))).lastrowid
        conn.executemany("INSERT OR IGNORE INTO vocab_kana_restriction(element_id, restricted_kanji) VALUES (?,?)",
                         [(element_id, t) for t in k.get("restrict_to", [])])
        conn.executemany("INSERT OR IGNORE INTO vocab_kana_priority(element_id, priority) VALUES (?,?)",
                         [(element_id, t) for t in k.get("tags", [])])
        conn.executemany("INSERT OR IGNORE INTO vocab_kana_information(element_id, information) VALUES (?,?)",
                         [(element_id, t) for t in k.get("info", [])])

    for sense in record.get("senses", []):
        sense_id = conn.execute("INSERT INTO vocab_sense(entry_id) VALUES (?)", (word_id,)).lastrowid
        conn.executemany(
            "INSERT OR IGNORE INTO vocab_sense_gloss(sense_id, gloss_text, language, type) VALUES (?,?,NULL,?)",
            [(sense_id, gloss_text(g), g.get("type", "") if isinstance(g, dict) else "") for g in sense.get("glosses", [])])
        for key, (table, column) in _SENSE_LISTS.items():
            conn.executemany(f"INSERT OR IGNORE INTO {table}(sense_id, {column}) VALUES (?,?)",
                             [(sense_id, v) for v in sense.get(key, [])])
        conn.executemany("INSERT OR IGNORE INTO vocab_sense_example(sense_id, reading, tatoeba_id) VALUES (?,?,?)",
                         [(sense_id, e["reading"], e["sentence_id"]) for e in sense.get("examples", [])])

    conn.executemany("INSERT OR REPLACE INTO vocab_furigana(text, reading, furigana) VALUES (?,?,?)",
                     [(f["text"], f["reading"], json.dumps(f["parts"], ensure_ascii=False, separators=(",", ":")))
                      for f in record.get("furigana", [])])

    conn.executemany(
        "INSERT OR IGNORE INTO vocab_deck_card(jmdict_seq, kanji, kana, definition, priority, deck) VALUES (?,?,?,?,?,?)",
        [(word_id, d.get("kanji"), d["kana"], d.get("definition"), d.get("priority"), d["deck"])
         for d in record.get("decks", [])])


# ---------------------------------------------------------------- sentences

def read_sentence(conn: sqlite3.Connection, sentence_id: int) -> dict | None:
    row = conn.execute("SELECT sentence, translation, score, furigana FROM sentence WHERE tatoeba_id=?",
                       (sentence_id,)).fetchone()
    if row is None:
        return None
    return {"sentence": row[0], "translation": row[1], "score": row[2], "furigana": json.loads(row[3])}


def delete_sentence(conn: sqlite3.Connection, sentence_id: int) -> None:
    conn.execute("DELETE FROM sentence WHERE tatoeba_id=?", (sentence_id,))


def write_sentence(conn: sqlite3.Connection, sentence_id: int, record: dict) -> None:
    conn.execute(
        "INSERT OR REPLACE INTO sentence(tatoeba_id, sentence, translation, score, furigana) VALUES (?,?,?,?,?)",
        (sentence_id, record["sentence"], record["translation"], record.get("score", 0.0),
         json.dumps(record["furigana"], ensure_ascii=False, separators=(",", ":"))))


# ---------------------------------------------------------------- dispatch by kind

READERS = {"letters": read_letter, "words": read_word, "sentences": read_sentence}
WRITERS = {"letters": write_letter, "words": write_word, "sentences": write_sentence}
DELETERS = {"letters": delete_letter, "words": delete_word, "sentences": delete_sentence}


def key_of(kind: str, raw: str):
    """Edit-file keys are strings; words and sentences are numeric in the database."""
    return raw if kind == "letters" else int(raw)


def apply_edit(conn: sqlite3.Connection, kind: str, key: str, record: dict) -> None:
    db_key = key_of(kind, key)
    if record.get("deleted"):
        DELETERS[kind](conn, db_key)
    else:
        WRITERS[kind](conn, db_key, record)
