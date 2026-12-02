"""
The edit files: dictionary/edits/{letters,words,sentences}.json.

Each file maps an item key (a character, a word id, a sentence id) to the item's
complete new content, or to {"deleted": true}. Files are written sorted and
indented so git diffs stay readable.
"""

import hashlib
import json
import threading

from . import paths

KINDS = ("letters", "words", "sentences")

# Ids for items you add yourself, far above anything in the base data.
NEW_ID_START = {"words": 9_000_000, "sentences": 900_000_000}

_lock = threading.Lock()


def _file(kind: str):
    return paths.EDITS_DIR / f"{kind}.json"


def _sort_key(kind: str):
    return (lambda k: k) if kind == "letters" else (lambda k: int(k))


def load(kind: str) -> dict:
    f = _file(kind)
    if not f.exists():
        return {}
    text = f.read_text(encoding="utf-8").strip()
    return json.loads(text) if text else {}


def load_all() -> dict:
    return {kind: load(kind) for kind in KINDS}


def save(kind: str, edits: dict) -> None:
    paths.EDITS_DIR.mkdir(parents=True, exist_ok=True)
    ordered = {k: edits[k] for k in sorted(edits, key=_sort_key(kind))}
    tmp = _file(kind).with_suffix(".json.tmp")
    tmp.write_text(json.dumps(ordered, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    tmp.replace(_file(kind))


def put(kind: str, key: str, record: dict) -> None:
    with _lock:
        edits = load(kind)
        edits[key] = record
        save(kind, edits)


def remove(kind: str, key: str) -> None:
    with _lock:
        edits = load(kind)
        if key in edits:
            del edits[key]
            save(kind, edits)


def edits_hash(all_edits: dict | None = None) -> str:
    """Fingerprint of all edits; the database version goes up whenever it changes."""
    all_edits = all_edits if all_edits is not None else load_all()
    canonical = json.dumps(all_edits, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def ordered_items(kind: str, edits: dict):
    """Edits in a fixed order, so every build applies them identically."""
    for key in sorted(edits, key=_sort_key(kind)):
        yield key, edits[key]
