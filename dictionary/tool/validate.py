"""Shape checks for items before they are saved. Returns a list of readable problems (empty = fine)."""

import re

from .records import GLOSS_TYPES

KANA_RE = re.compile(r"^[぀-ヿーｦ-ﾟ・ー〜～]+$")


def _is_str_list(value) -> bool:
    return isinstance(value, list) and all(isinstance(v, str) for v in value)


def _furigana_problems(parts, where: str) -> list[str]:
    if not isinstance(parts, list) or not parts:
        return [f"{where}: furigana must be a non-empty list"]
    problems = []
    for p in parts:
        if not isinstance(p, dict) or not isinstance(p.get("t"), str) or not p["t"]:
            problems.append(f"{where}: every furigana part needs a text \"t\"")
        elif "a" in p and not isinstance(p["a"], str):
            problems.append(f"{where}: furigana annotation \"a\" must be text")
    return problems


def letter(char: str, rec: dict, known_decks: set[str]) -> list[str]:
    p = []
    if len(char) != 1:
        p.append("A letter must be exactly one character")
    if rec.get("kind") not in ("kanji", "kana"):
        p.append("kind must be \"kanji\" or \"kana\"")
    strokes = rec.get("strokes")
    if not _is_str_list(strokes) or not strokes:
        p.append("At least one stroke is needed (SVG path data, one per stroke)")
    elif any(not s.strip().upper().startswith("M") for s in strokes):
        p.append("Every stroke must be SVG path data starting with M (KanjiVG format, 109×109 box)")
    if rec.get("kind") == "kanji":
        if not _is_str_list(rec.get("meanings")) or not [m for m in rec["meanings"] if m.strip()]:
            p.append("A kanji needs at least one meaning")
        for key in ("on", "kun", "decks"):
            if not _is_str_list(rec.get(key, [])):
                p.append(f"{key} must be a list of text")
        unknown = set(rec.get("decks", [])) - known_decks
        if unknown:
            p.append(f"Unknown letter decks {sorted(unknown)}; the app only shows: {', '.join(sorted(known_decks))}")
        if rec.get("frequency") is not None and not isinstance(rec["frequency"], int):
            p.append("frequency must be a whole number or empty")
        for r in rec.get("radicals", []):
            if not (isinstance(r, dict) and isinstance(r.get("radical"), str)
                    and isinstance(r.get("start"), int) and isinstance(r.get("count"), int)):
                p.append("Each radical needs radical (text), start (number) and count (number)")
                break
    for e in rec.get("examples", []):
        if not (isinstance(e, dict) and isinstance(e.get("word_id"), int) and isinstance(e.get("kana"), str)):
            p.append("Each example needs word_id (number) and kana (text)")
            break
    return p


def word(rec: dict, known_decks: set[str]) -> list[str]:
    p = []
    kana = rec.get("kana")
    if not isinstance(kana, list) or not kana:
        p.append("A word needs at least one kana reading")
        kana = []
    kanji_readings = {k.get("reading") for k in rec.get("kanji", []) if isinstance(k, dict)}
    kana_readings = set()
    for k in rec.get("kanji", []):
        if not isinstance(k, dict) or not isinstance(k.get("reading"), str) or not k["reading"].strip():
            p.append("Every kanji spelling needs a reading")
    for k in kana:
        if not isinstance(k, dict) or not isinstance(k.get("reading"), str) or not k["reading"].strip():
            p.append("Every kana reading needs text")
            continue
        kana_readings.add(k["reading"])
        if not KANA_RE.match(k["reading"].replace(" ", "")):
            p.append(f"Kana reading \"{k['reading']}\" contains characters that are not kana")
    senses = rec.get("senses")
    if not isinstance(senses, list) or not senses:
        p.append("A word needs at least one meaning (sense)")
        senses = []
    for i, s in enumerate(senses, 1):
        glosses = s.get("glosses") if isinstance(s, dict) else None
        if not isinstance(glosses, list) or not glosses:
            p.append(f"Meaning {i} has no glosses")
            continue
        for g in glosses:
            if isinstance(g, dict):
                if not isinstance(g.get("text"), str) or g.get("type") not in GLOSS_TYPES:
                    p.append(f"Meaning {i}: a typed gloss needs text and a type from {GLOSS_TYPES}")
            elif not isinstance(g, str) or not g.strip():
                p.append(f"Meaning {i} has an empty gloss")
        for e in s.get("examples", []):
            if not isinstance(e.get("sentence_id"), int) or not isinstance(e.get("reading"), str):
                p.append(f"Meaning {i}: each example needs sentence_id (number) and reading")
                break
    for f in rec.get("furigana", []):
        if f.get("text") not in kanji_readings or f.get("reading") not in kana_readings:
            p.append(f"Furigana for {f.get('text')}/{f.get('reading')} must match one of the word's spellings")
        else:
            p += _furigana_problems(f.get("parts"), f"Furigana {f['text']}")
            joined = "".join(x.get("t", "") for x in f.get("parts", []) if isinstance(x, dict))
            if joined != f["text"]:
                p.append(f"Furigana parts spell \"{joined}\", not \"{f['text']}\"")
    for d in rec.get("decks", []):
        if d.get("deck") not in known_decks:
            p.append(f"Unknown word deck \"{d.get('deck')}\"; the app only shows: {', '.join(sorted(known_decks))}")
        if d.get("kana") not in kana_readings:
            p.append(f"Deck card kana \"{d.get('kana')}\" is not one of the word's kana readings")
        if d.get("kanji") and d["kanji"] not in kanji_readings:
            p.append(f"Deck card kanji \"{d['kanji']}\" is not one of the word's kanji spellings")
    return p


def sentence(rec: dict) -> list[str]:
    p = []
    if not isinstance(rec.get("sentence"), str) or not rec["sentence"].strip():
        p.append("The Japanese sentence is empty")
    if not isinstance(rec.get("translation"), str) or not rec["translation"].strip():
        p.append("The translation is empty")
    if not isinstance(rec.get("score", 0), (int, float)):
        p.append("score must be a number")
    p += _furigana_problems(rec.get("furigana"), "Sentence")
    return p
