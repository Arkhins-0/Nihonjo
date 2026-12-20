"""
Base download, the working copy the website uses, and the final build into the app.

Build = base database + every edit, written to
core/src/commonMain/composeResources/files/nihonjo-data-base-v<N>.sql.
Whenever the edits differ from the last build, N goes up by one and
buildSrc/.../AppAssets.kt is updated, so installed apps replace their old copy.
"""

import hashlib
import json
import re
import shutil
import sqlite3
import urllib.request

from . import paths, records, search_index, store


class BuildError(Exception):
    pass


# ---------------------------------------------------------------- base database

def _sha256(file) -> str:
    h = hashlib.sha256()
    with open(file, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def ensure_base(log=print) -> None:
    if paths.BASE_FILE.exists():
        return
    paths.BASE_FILE.parent.mkdir(parents=True, exist_ok=True)
    tmp = paths.BASE_FILE.with_suffix(".download")

    log(f"Downloading base database from {paths.BASE_URL} ...")
    with urllib.request.urlopen(paths.BASE_URL) as response, open(tmp, "wb") as out:
        shutil.copyfileobj(response, out)

    if _sha256(tmp) != paths.BASE_SHA256:
        tmp.unlink()
        raise BuildError("Base database checksum does not match, refusing to use it")
    tmp.replace(paths.BASE_FILE)


# ---------------------------------------------------------------- applying edits

# The base database only indexes primary keys; looking words up by entry_id without
# these is a full table scan. They exist in the tool's copies only and are dropped
# before the app's file is written, so the shipped schema stays the original one.
_TOOL_INDEXES = {
    "tool_kanji_element_entry": "vocab_kanji_element(entry_id)",
    "tool_kana_element_entry": "vocab_kana_element(entry_id)",
    "tool_sense_entry": "vocab_sense(entry_id)",
    "tool_kanji_element_reading": "vocab_kanji_element(reading)",
    "tool_kana_element_reading": "vocab_kana_element(reading)",
}


def add_tool_indexes(conn: sqlite3.Connection) -> None:
    for name, target in _TOOL_INDEXES.items():
        conn.execute(f"CREATE INDEX IF NOT EXISTS {name} ON {target}")


def drop_tool_indexes(conn: sqlite3.Connection) -> None:
    for name in _TOOL_INDEXES:
        conn.execute(f"DROP INDEX IF EXISTS {name}")


def apply_all_edits(conn: sqlite3.Connection, all_edits: dict) -> None:
    # Letters first, then words, then sentences; each in key order.
    for kind in store.KINDS:
        for key, record in store.ordered_items(kind, all_edits[kind]):
            records.apply_edit(conn, kind, key, record)


def clean_base(conn: sqlite3.Connection) -> None:
    """The base data came from files with Windows line ends: most kanji in kanji_classification end in "\r",
    so a lookup of "日" misses its levels. Cleaned before the edits, which then see every deck."""
    conn.execute("UPDATE OR IGNORE kanji_classification SET kanji = replace(replace(kanji, char(13), ''), char(10), '') "
                 "WHERE instr(kanji, char(13)) > 0 OR instr(kanji, char(10)) > 0")
    conn.execute("DELETE FROM kanji_classification WHERE instr(kanji, char(13)) > 0 OR instr(kanji, char(10)) > 0")


def _copy_and_apply(target, all_edits: dict) -> None:
    ensure_base()
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(paths.BASE_FILE, target)
    conn = sqlite3.connect(target)
    try:
        with conn:
            clean_base(conn)
            add_tool_indexes(conn)
            apply_all_edits(conn, all_edits)
    finally:
        conn.close()


def make_working_copy(target=None) -> None:
    """Fresh base + edits copy (the website's by default)."""
    _copy_and_apply(target or paths.WORKING_DB, store.load_all())


def open_base() -> sqlite3.Connection:
    ensure_base()
    return sqlite3.connect(f"file:{paths.BASE_FILE.as_posix()}?mode=ro", uri=True, check_same_thread=False)


# ---------------------------------------------------------------- versions

def read_build_info() -> dict:
    if paths.BUILD_INFO_FILE.exists():
        info = json.loads(paths.BUILD_INFO_FILE.read_text(encoding="utf-8"))
    else:
        info = {"version": paths.BASE_VERSION, "edits_hash": store.edits_hash({k: {} for k in store.KINDS})}
    # Builds before the search tables had no schema number: that layout is schema 1.
    info.setdefault("schema", 1)
    return info


def _write_build_info(info: dict) -> None:
    paths.BUILD_INFO_FILE.write_text(json.dumps(info, indent=2) + "\n", encoding="utf-8", newline="\n")


_VERSION_RE = re.compile(r"(const val AppDataDatabaseVersion\s*=\s*)(\d+)")


def read_app_version() -> int:
    match = _VERSION_RE.search(paths.APP_ASSETS_KT.read_text(encoding="utf-8"))
    if not match:
        raise BuildError(f"AppDataDatabaseVersion not found in {paths.APP_ASSETS_KT}")
    return int(match.group(2))


_SCHEMA_RE = re.compile(r"const val AppDataSchemaVersion\s*=\s*(\d+)")


def read_app_schema() -> int:
    """The table layout the app's queries expect (AppAssets.kt). Raise it by hand when the layout changes."""
    match = _SCHEMA_RE.search(paths.APP_ASSETS_KT.read_text(encoding="utf-8"))
    if not match:
        raise BuildError(f"AppDataSchemaVersion not found in {paths.APP_ASSETS_KT}")
    return int(match.group(1))


def _write_app_version(version: int) -> None:
    text = paths.APP_ASSETS_KT.read_text(encoding="utf-8")
    paths.APP_ASSETS_KT.write_text(_VERSION_RE.sub(rf"\g<1>{version}", text, count=1), encoding="utf-8", newline="")


def status() -> dict:
    info = read_build_info()
    current_hash = store.edits_hash()
    return {
        "version": info["version"],
        "app_version": read_app_version(),
        "edits_changed_since_build": current_hash != info["edits_hash"] or info["schema"] != read_app_schema(),
        "built_file_present": paths.app_db_file(info["version"]).exists(),
    }


# ---------------------------------------------------------------- build

def build(ci: bool = False, log=print) -> dict:
    """
    ci=False: bump the version if the edits changed, then build (used by the website and you).
    ci=True:  never bump; fail if someone forgot to build after editing (used by GitHub Actions).
    """
    all_edits = store.load_all()
    current_hash = store.edits_hash(all_edits)
    info = read_build_info()
    app_version = read_app_version()
    schema = read_app_schema()

    if ci:
        if current_hash != info["edits_hash"]:
            raise BuildError("Dictionary edits changed since the last build. "
                             "Run `python dictionary/dictionary.py build` locally and commit the result.")
        if info.get("base", 1) != paths.BASE_VERSION:
            raise BuildError(f"dictionary/build-info.json was built on base v{info.get('base', 1)}, not v{paths.BASE_VERSION}. "
                             "Run `python dictionary/dictionary.py build` locally and commit the result.")
        if info["schema"] != schema:
            raise BuildError(f"AppAssets.kt says schema {schema} but dictionary/build-info.json says "
                             f"{info['schema']}. Run `python dictionary/dictionary.py build` locally and commit the result.")
        if app_version != info["version"]:
            raise BuildError(f"AppAssets.kt says v{app_version} but dictionary/build-info.json says v{info['version']}")
        version = info["version"]
    else:
        version = info["version"]
        # New edits, a new table layout or a new base: installed apps must replace their copy.
        if current_hash != info["edits_hash"] or info["schema"] != schema or info.get("base", 1) != paths.BASE_VERSION:
            version = max(info["version"], app_version) + 1

    output = paths.app_db_file(version)
    tmp = output.with_suffix(".building")
    log(f"Building dictionary v{version} ...")
    _copy_and_apply(tmp, all_edits)
    conn = sqlite3.connect(tmp)
    try:
        drop_tool_indexes(conn)
        counts = search_index.add_search_tables(conn)
        conn.commit()
        log("Search tables: " + ", ".join(f"{name} {count}" for name, count in counts.items()))
        conn.execute(f"PRAGMA user_version = {version}")
        conn.execute("VACUUM")
    finally:
        conn.close()
    tmp.replace(output)

    # Only one version may sit next to the app; the asset task would delete strays anyway.
    for old in paths.APP_FILES_DIR.glob("nihonjo-data-base-v*.sql"):
        if old != output:
            old.unlink()

    if not ci:
        if app_version != version:
            _write_app_version(version)
        _write_build_info({"version": version, "schema": schema, "base": paths.BASE_VERSION, "edits_hash": current_hash})

    size_mb = output.stat().st_size / 1_000_000
    shown = _display(output)
    log(f"Built {shown} ({size_mb:.1f} MB)")
    return {"version": version, "schema": schema, "file": shown, "size_mb": round(size_mb, 1)}


def _display(path) -> str:
    try:
        return path.relative_to(paths.REPO_DIR).as_posix()
    except ValueError:
        return str(path)
