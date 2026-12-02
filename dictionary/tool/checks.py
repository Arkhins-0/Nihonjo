"""
Data checks: duplicates, broken links and malformed entries, run on base + edits.

Each check yields (kind, key, label) rows pointing at the item to open. A check
may have a fix: a function that takes the item's record and returns a corrected
one, which is then saved as a normal edit.
"""

import json
import re
import sqlite3
import unicodedata
from dataclasses import dataclass
from typing import Callable

from .records import gloss_text
from .validate import KANA_RE

MAX_ITEMS = 500
_PUNCT_RE = re.compile(r"[\s　-〿・！-／：-＠［-｀｛-･"
                       r".,!?\"'():;\-…«»‹›“”‘’\[\]]")


@dataclass
class Check:
    id: str
    severity: str          # error | warning | info
    title: str
    explain: str
    find: Callable         # (conn) -> list of (kind, key, label)
    fix: Callable | None = None
    fix_label: str = ""


def _sql(query: str, kind: str):
    def run(conn: sqlite3.Connection):
        return [(kind, str(r[0]), r[1]) for r in conn.execute(query)]
    return run


# ---------------------------------------------------------------- fixes

def _dedupe(values, key=lambda v: v.strip().lower()):
    seen, out = set(), []
    for v in values:
        k = key(v)
        if k not in seen:
            seen.add(k)
            out.append(v)
    return out


def _fix_dup_meanings(rec):
    rec["meanings"] = _dedupe(rec.get("meanings", []))
    return rec


def _fix_dup_glosses(rec):
    for s in rec["senses"]:
        s["glosses"] = _dedupe(s["glosses"], key=lambda g: gloss_text(g).strip().lower())
    return rec


def _fix_unknown_pos(known: set):
    def fix(rec):
        for s in rec["senses"]:
            s["pos"] = [p for p in s.get("pos", []) if p in known]
        return rec
    return fix


def _fix_missing_sentences(existing: Callable):
    def fix(rec):
        for s in rec["senses"]:
            s["examples"] = [e for e in s.get("examples", []) if existing(e["sentence_id"])]
        return rec
    return fix


def _fix_letter_examples(existing: Callable):
    def fix(rec):
        rec["examples"] = [e for e in rec.get("examples", []) if existing(e["word_id"])]
        return rec
    return fix


def _fix_deck_cards(rec):
    kanji = {k["reading"] for k in rec.get("kanji", [])}
    kana = {k["reading"] for k in rec.get("kana", [])}
    rec["decks"] = [d for d in rec.get("decks", [])
                    if d["kana"] in kana and (not d.get("kanji") or d["kanji"] in kanji)]
    return rec


# ---------------------------------------------------------------- python-side finders

def _kana_not_kana(conn):
    return [("words", str(e), f"{r}") for e, r in conn.execute("SELECT entry_id, reading FROM vocab_kana_element")
            if not KANA_RE.match(r.replace(" ", ""))]


def _word_furigana_mismatch(conn):
    out = []
    for text, reading, parts in conn.execute("SELECT text, reading, furigana FROM vocab_furigana"):
        if "".join(p.get("t", "") for p in json.loads(parts)) != text:
            row = conn.execute(
                "SELECT k.entry_id FROM vocab_kanji_element k JOIN vocab_kana_element a ON a.entry_id=k.entry_id "
                "WHERE k.reading=? AND a.reading=? LIMIT 1", (text, reading)).fetchone()
            if row:
                out.append(("words", str(row[0]), f"{text} / {reading}"))
    return out


def _loose(text: str) -> str:
    # The original data writes 「１」 as "1" and 「。」 as ". " in furigana; ignore width and punctuation.
    return _PUNCT_RE.sub("", unicodedata.normalize("NFKC", text))


def _sentence_furigana_mismatch(conn):
    out = []
    for sid, sentence, parts in conn.execute("SELECT tatoeba_id, sentence, furigana FROM sentence"):
        joined = "".join(p.get("t", "") for p in json.loads(parts))
        if _loose(joined) != _loose(sentence):
            out.append(("sentences", str(sid), sentence))
    return out


# ---------------------------------------------------------------- the list

def all_checks(conn: sqlite3.Connection) -> list[Check]:
    known_pos = {r[0] for r in conn.execute("SELECT name FROM vocab_entity")}
    sentence_exists = lambda i: conn.execute("SELECT 1 FROM sentence WHERE tatoeba_id=?", (i,)).fetchone() is not None
    word_exists = lambda i: conn.execute("SELECT 1 FROM vocab_entry WHERE id=?", (i,)).fetchone() is not None

    return [
        # ---- errors: the app shows something broken
        Check("kanji_no_strokes", "error", "Kanji without strokes",
              "Writing practice cannot show these kanji.",
              _sql("SELECT kanji, kanji FROM kanji_data WHERE kanji NOT IN (SELECT character FROM character_stroke)", "letters")),
        Check("kanji_no_meanings", "error", "Kanji without meanings",
              "The kanji screen and flashcards show an empty meaning.",
              _sql("SELECT kanji, kanji FROM kanji_data WHERE kanji NOT IN (SELECT kanji FROM kanji_meaning)", "letters")),
        Check("bad_stroke_path", "error", "Malformed stroke data",
              "A stroke must be SVG path data starting with M.",
              _sql("SELECT DISTINCT character, character FROM character_stroke "
                   "WHERE stroke_path NOT LIKE 'M%' AND stroke_path NOT LIKE 'm%'", "letters")),
        Check("word_no_kana", "error", "Words without a kana reading",
              "Every word needs at least one kana reading.",
              _sql("SELECT id, id FROM vocab_entry WHERE id NOT IN (SELECT entry_id FROM vocab_kana_element)", "words")),
        Check("word_no_sense", "error", "Words without meanings",
              "The word has no senses, so nothing is shown as its meaning.",
              _sql("SELECT id, id FROM vocab_entry WHERE id NOT IN (SELECT entry_id FROM vocab_sense)", "words")),
        Check("sense_no_gloss", "error", "Meanings without any gloss",
              "A sense with no gloss shows as an empty line.",
              _sql("SELECT DISTINCT entry_id, entry_id FROM vocab_sense "
                   "WHERE id NOT IN (SELECT sense_id FROM vocab_sense_gloss)", "words")),
        Check("deck_card_mismatch", "error", "Deck cards that don't match their word",
              "The card's kana/kanji is not a spelling of the word (e.g. after editing its spellings).",
              _sql("SELECT DISTINCT d.jmdict_seq, d.deck || ': ' || coalesce(d.kanji || ' / ', '') || d.kana "
                   "FROM vocab_deck_card d WHERE d.jmdict_seq IN (SELECT id FROM vocab_entry) AND ("
                   " NOT EXISTS (SELECT 1 FROM vocab_kana_element k WHERE k.entry_id=d.jmdict_seq AND k.reading=d.kana)"
                   " OR (d.kanji IS NOT NULL AND NOT EXISTS (SELECT 1 FROM vocab_kanji_element k "
                   "     WHERE k.entry_id=d.jmdict_seq AND k.reading=d.kanji)))", "words"),
              _fix_deck_cards, "Remove the mismatched cards"),
        Check("deck_card_no_word", "error", "Deck cards for words that don't exist",
              "Usually left behind by a deleted word. Re-add the word or remove it from the deck.",
              _sql("SELECT jmdict_seq, deck || ': ' || kana FROM vocab_deck_card "
                   "WHERE jmdict_seq NOT IN (SELECT id FROM vocab_entry)", "words")),
        Check("example_missing_sentence", "error", "Word examples pointing at missing sentences",
              "The word links to an example sentence that is not in the dictionary.",
              _sql("SELECT DISTINCT s.entry_id, s.entry_id FROM vocab_sense_example e JOIN vocab_sense s ON s.id=e.sense_id "
                   "WHERE e.tatoeba_id NOT IN (SELECT tatoeba_id FROM sentence)", "words"),
              _fix_missing_sentences(sentence_exists), "Remove the broken examples"),
        Check("letter_example_missing_word", "error", "Letter examples pointing at missing words",
              "The kanji/kana screen lists an example word that is not in the dictionary.",
              _sql("SELECT DISTINCT letter, letter FROM letter_vocab_example "
                   "WHERE vocab_id NOT IN (SELECT id FROM vocab_entry)", "letters"),
              _fix_letter_examples(word_exists), "Remove the broken examples"),
        Check("word_furigana_mismatch", "error", "Word furigana that doesn't spell the word",
              "The furigana parts joined together must equal the kanji spelling.",
              _word_furigana_mismatch),

        # ---- warnings: probably a mistake or a duplicate
        Check("kanji_no_readings", "warning", "Kanji without on/kun readings",
              "Fine for rare characters, but check it is intended.",
              _sql("SELECT kanji, kanji FROM kanji_data WHERE kanji NOT IN (SELECT kanji FROM kanji_reading)", "letters")),
        Check("dup_meaning", "warning", "Duplicate kanji meanings",
              "The same meaning is listed twice (ignoring case and spaces).",
              _sql("SELECT kanji, kanji || ': ' || meaning FROM kanji_meaning "
                   "GROUP BY kanji, lower(trim(meaning)) HAVING count(*) > 1", "letters"),
              _fix_dup_meanings, "Remove the duplicates"),
        Check("dup_gloss", "warning", "Duplicate glosses in a word meaning",
              "The same gloss appears twice in one sense (ignoring case and spaces).",
              _sql("SELECT DISTINCT s.entry_id, g.gloss_text FROM vocab_sense_gloss g JOIN vocab_sense s ON s.id=g.sense_id "
                   "GROUP BY g.sense_id, lower(trim(g.gloss_text)) HAVING count(*) > 1", "words"),
              _fix_dup_glosses, "Remove the duplicates"),
        Check("unknown_pos", "warning", "Unknown part-of-speech codes",
              "The app only shows parts of speech listed in vocab_entity; these codes are silently dropped.",
              _sql("SELECT DISTINCT s.entry_id, p.part_of_speech FROM vocab_sense_part_of_speech p "
                   "JOIN vocab_sense s ON s.id=p.sense_id "
                   "WHERE p.part_of_speech NOT IN (SELECT name FROM vocab_entity)", "words"),
              _fix_unknown_pos(known_pos), "Remove the unknown codes"),
        Check("kana_not_kana", "warning", "Kana readings with non-kana characters",
              "Writing practice expects only kana in readings.",
              _kana_not_kana),
        Check("duplicate_words", "warning", "Possible duplicate words",
              "Different word entries with the same kanji and kana. Often real homonyms, sometimes a duplicate you added.",
              _sql("SELECT min(k.entry_id), k.reading || ' / ' || a.reading || '  (' || group_concat(DISTINCT k.entry_id) || ')' "
                   "FROM vocab_kanji_element k JOIN vocab_kana_element a ON a.entry_id=k.entry_id "
                   "GROUP BY k.reading, a.reading HAVING count(DISTINCT k.entry_id) > 1", "words")),
        Check("duplicate_sentences", "warning", "Duplicate sentences",
              "The same Japanese sentence exists under more than one id.",
              _sql("SELECT min(tatoeba_id), sentence || '  (' || group_concat(tatoeba_id) || ')' FROM sentence "
                   "GROUP BY sentence HAVING count(*) > 1", "sentences")),
        Check("empty_translation", "warning", "Sentences without a translation", "",
              _sql("SELECT tatoeba_id, sentence FROM sentence WHERE trim(translation) = ''", "sentences")),
        Check("sentence_furigana_mismatch", "warning", "Sentence furigana that doesn't spell the sentence",
              "Compared ignoring punctuation and spaces. Fix the furigana so the reading aid matches.",
              _sentence_furigana_mismatch),

        # ---- info: worth knowing, often intended
        Check("word_multiple_jlpt", "info", "Words in more than one JLPT deck",
              "Common in the original data (lists disagree on levels).",
              _sql("SELECT jmdict_seq, group_concat(DISTINCT deck) FROM vocab_deck_card WHERE deck GLOB 'n[0-9]' "
                   "GROUP BY jmdict_seq HAVING count(DISTINCT deck) > 1", "words")),
        Check("kanji_multiple_jlpt", "info", "Kanji in more than one JLPT deck", "",
              _sql("SELECT kanji, group_concat(class) FROM kanji_classification WHERE class GLOB 'n[0-9]' "
                   "GROUP BY kanji HAVING count(*) > 1", "letters")),
        Check("unused_sentences", "info", "Sentences no word uses as an example",
              "They still show up in sentence search.",
              _sql("SELECT tatoeba_id, sentence FROM sentence "
                   "WHERE tatoeba_id NOT IN (SELECT tatoeba_id FROM vocab_sense_example)", "sentences")),
    ]


def run(conn: sqlite3.Connection) -> list[dict]:
    results = []
    for check in all_checks(conn):
        rows = check.find(conn)
        results.append({
            "id": check.id, "severity": check.severity, "title": check.title, "explain": check.explain,
            "count": len(rows), "fixable": check.fix is not None, "fix_label": check.fix_label,
            "items": [{"kind": k, "key": key, "label": label} for k, key, label in rows[:MAX_ITEMS]],
        })
    return results


def find(conn: sqlite3.Connection, check_id: str) -> Check:
    for check in all_checks(conn):
        if check.id == check_id:
            return check
    raise KeyError(check_id)
