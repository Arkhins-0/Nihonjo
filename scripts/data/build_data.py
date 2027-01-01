"""Build a data release: one zip per category, each holding one SQLite file and a manifest.

    python -X utf8 scripts/data/build_data.py                 # build data-v(N+1) into dictionary/.work/data
    python -X utf8 scripts/data/build_data.py --notes "..."   # with a line about what changed
    python -X utf8 scripts/data/build_data.py --dry-run       # only say what changed

Categories (each is <category>.zip = <category>.sql + manifest.json):

    dictionary   kanji, kana, words, sentences (the database dictionary/dictionary.py builds),
                 with stray line breaks cleaned out of the kanji lists
    course       every file of files/course and files/kanji, as rows of one table
    audio        the kana voice
    pictures     kanji pictures and hints (Kanji Pict-O-Graphix, with its owner's
                 permission), from app/src/debug/assets/kanji_book

Beside the zips, data.json lists every category with its version, file, size and SHA-256. Phones read
data.json first and download only the categories whose version went up.

A category's version goes up when its content changed since the last release (read from the last
release's data.json, kept in dictionary/.work/data/last.json, or --previous DIR). Items removed since
then are listed in its manifest ("removed"), and renames come from scripts/data/renames.json, so the app
can carry a learner's progress over. Nothing is published: the script prints the commands to run.
"""

import argparse
import hashlib
import json
import re
import shutil
import sqlite3
import subprocess
import sys
import zipfile
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FILES = ROOT / "core" / "src" / "commonMain" / "composeResources" / "files"
COURSE_DIRS = [FILES / "course", FILES / "kanji"]
KANA_VOICE = [
    ROOT / "core" / "src" / "androidMain" / "composeResources" / "files" / "ja-JP-Neural2-B.opus",
]
PICTURE_DIR = ROOT / "app" / "src" / "debug" / "assets" / "kanji_book"
APP_ASSETS_KT = ROOT / "buildSrc" / "src" / "main" / "kotlin" / "AppAssets.kt"
OUT = ROOT / "dictionary" / ".work" / "data"
# Where the finished release (data.json and the zips) is put: next to the repository, outside git.
RELEASE_DIR = ROOT.parent
RENAMES = Path(__file__).resolve().parent / "renames.json"

# The repository phones download data releases from (and GitHub Actions builds beta and main with).
DATA_REPO = "Arkhins-0/Nihonjo"
# Raise a schema when a category's tables change in a way older apps can't read.
SCHEMAS = {"dictionary": 2, "course": 1, "audio": 1, "pictures": 1}
# The first app version code that reads data releases; raise it with the schemas.
MIN_APP_VERSION_CODE = 14
# Picture sources the app ships, one picture per kanji: Kanji Look and Learn first, else Kanji
# Pict-O-Graphix (scripts/data/build_book_pack.py makes the pack). Pict-O-Graphix's owner gave
# permission by email on 20 Dec 2026; Look and Learn was added on 1 Jan 2027 at the app owner's
# request. The credits are on the website only, never in the app. SonnaKanji's pictures were taken
# out on 31 Dec 2026.
PUBLIC_PICTURE_SOURCES = {"Kanji Look and Learn", "Kanji Pict-O-Graphix"}

CATEGORIES = ["dictionary", "course", "audio", "pictures"]


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def new_db(path: Path) -> sqlite3.Connection:
    path.unlink(missing_ok=True)
    db = sqlite3.connect(path)
    db.execute("PRAGMA page_size = 4096")
    return db


def finish_db(db: sqlite3.Connection, version: int) -> None:
    db.execute(f"PRAGMA user_version = {version}")
    db.commit()
    db.execute("VACUUM")
    db.close()


# ---------------------------------------------------------------- dictionary

def app_dictionary_file() -> Path:
    version = re.search(r"AppDataDatabaseVersion = (\d+)", APP_ASSETS_KT.read_text(encoding="utf-8")).group(1)
    return FILES / f"nihonjo-data-base-v{version}.sql"


def build_dictionary(target: Path, version: int, rebuild: bool) -> None:
    if rebuild:
        subprocess.run([sys.executable, "-X", "utf8", str(ROOT / "dictionary" / "dictionary.py"), "build"],
                       cwd=ROOT, check=True)
    source = app_dictionary_file()
    if not source.exists():
        sys.exit(f"{source.name} is missing: run python dictionary/dictionary.py build first")
    target.unlink(missing_ok=True)
    shutil.copyfile(source, target)
    db = sqlite3.connect(target)
    # The base data came from files with Windows line ends: most kanji in the lists end in "\r".
    db.execute("UPDATE OR IGNORE kanji_classification SET kanji = replace(replace(kanji, char(13), ''), char(10), '') "
               "WHERE instr(kanji, char(13)) > 0 OR instr(kanji, char(10)) > 0")
    db.execute("DELETE FROM kanji_classification WHERE instr(kanji, char(13)) > 0 OR instr(kanji, char(10)) > 0")
    finish_db(db, version)


def dictionary_ids(path: Path) -> dict[str, set[str]]:
    db = sqlite3.connect(path)
    ids = {
        "kanji": {r[0] for r in db.execute("SELECT kanji FROM kanji_data")},
        "word": {str(r[0]) for r in db.execute("SELECT id FROM vocab_entry")},
    }
    db.close()
    return ids


# ---------------------------------------------------------------- course

def course_files() -> list[tuple[str, Path]]:
    files = []
    for folder in COURSE_DIRS:
        for path in sorted(folder.glob("*.json")):
            if path.name == "manifest.json":
                continue
            files.append((f"{folder.name}/{path.name}", path))
    return files


def build_course(target: Path, version: int) -> None:
    db = new_db(target)
    db.execute("CREATE TABLE course_file (name TEXT NOT NULL PRIMARY KEY, text TEXT NOT NULL)")
    for name, path in course_files():
        text = path.read_text(encoding="utf-8")
        json.loads(text)  # refuse a broken file
        db.execute("INSERT INTO course_file VALUES (?, ?)", (name, text))
    finish_db(db, version)


def course_ids(path: Path) -> dict[str, set[str]]:
    """Ids of grammar points, lessons, passages… (any "id" in a course file)."""
    db = sqlite3.connect(path)
    ids: dict[str, set[str]] = {}

    def walk(node, into: set[str]):
        if isinstance(node, dict):
            if isinstance(node.get("id"), str):
                into.add(node["id"])
            for value in node.values():
                walk(value, into)
        elif isinstance(node, list):
            for value in node:
                walk(value, into)

    for name, text in db.execute("SELECT name, text FROM course_file"):
        kind = re.sub(r"(_n\d)?\.json$", "", name.split("/")[-1])
        walk(json.loads(text), ids.setdefault(kind, set()))
    db.close()
    return ids


# ---------------------------------------------------------------- audio

def build_audio(target: Path, version: int) -> None:
    db = new_db(target)
    db.execute("CREATE TABLE audio_file (name TEXT NOT NULL PRIMARY KEY, data BLOB NOT NULL)")
    for path in KANA_VOICE:
        db.execute("INSERT INTO audio_file VALUES (?, ?)", (path.name, path.read_bytes()))
    finish_db(db, version)


# ---------------------------------------------------------------- pictures

def build_pictures(target: Path, version: int, sources: set[str] | None) -> int:
    """Pictures of the given sources (None: all). Returns how many."""
    index = json.loads((PICTURE_DIR / "index.json").read_text(encoding="utf-8"))["kanji"]
    db = new_db(target)
    db.execute("""CREATE TABLE kanji_picture (
        kanji TEXT NOT NULL,
        source TEXT NOT NULL,
        position INTEGER NOT NULL,
        story TEXT NOT NULL,
        image BLOB NOT NULL,
        PRIMARY KEY (kanji, source)
    )""")
    count = 0
    for kanji, pictures in index.items():
        for position, picture in enumerate(pictures):
            if sources is not None and picture["source"] not in sources:
                continue
            image = (PICTURE_DIR / picture["file"]).read_bytes()
            db.execute("INSERT INTO kanji_picture VALUES (?, ?, ?, ?, ?)",
                       (kanji, picture["source"], position, picture.get("hint", ""), image))
            count += 1
    finish_db(db, version)
    return count


def picture_ids(path: Path) -> dict[str, set[str]]:
    db = sqlite3.connect(path)
    ids = {"picture": {f"{k}/{s}" for k, s in db.execute("SELECT kanji, source FROM kanji_picture")}}
    db.close()
    return ids


# ---------------------------------------------------------------- release

def content_hash(path: Path) -> str:
    """Hash of a category's rows, not of the file, so rebuilding unchanged data keeps its version."""
    db = sqlite3.connect(path)
    h = hashlib.sha256()
    for (table,) in db.execute("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name"):
        h.update(table.encode())
        columns = len(db.execute(f'SELECT * FROM "{table}" LIMIT 0').description)
        order = ", ".join(str(i + 1) for i in range(columns))
        for row in db.execute(f'SELECT * FROM "{table}" ORDER BY {order}'):
            h.update(repr(row).encode())
    db.close()
    return h.hexdigest()


def first_version(category: str) -> int:
    """The dictionary keeps the version of the one dictionary.py built into the app (AppAssets.kt)."""
    if category == "dictionary":
        return int(re.search(r"AppDataDatabaseVersion = (\d+)", APP_ASSETS_KT.read_text(encoding="utf-8")).group(1))
    return 1


IDS = {"dictionary": dictionary_ids, "course": course_ids, "pictures": picture_ids}


def zip_category(folder: Path, category: str, sql: Path, manifest: dict, zip_name: str) -> Path:
    archive = folder / zip_name
    archive.unlink(missing_ok=True)
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        z.write(sql, f"{category}.sql")
        z.writestr("manifest.json", json.dumps(manifest, ensure_ascii=False, indent=2))
    return archive


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--notes", default="")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--rebuild-dictionary", action="store_true", help="run dictionary.py build first")
    parser.add_argument("--previous", type=Path, help="folder of the last release (its data.json and sql files)")
    args = parser.parse_args()

    OUT.mkdir(parents=True, exist_ok=True)
    previous_dir = args.previous or (OUT / "last")
    previous = {}
    if (previous_dir / "data.json").exists():
        previous = json.loads((previous_dir / "data.json").read_text(encoding="utf-8"))
    release = previous.get("version", 2) + 1  # data-v1 and data-v2 are the old base releases
    renames = json.loads(RENAMES.read_text(encoding="utf-8")) if RENAMES.exists() else {}

    work = OUT / "build"
    shutil.rmtree(work, ignore_errors=True)
    work.mkdir(parents=True)

    builders = {
        "dictionary": lambda p, v: build_dictionary(p, v, args.rebuild_dictionary),
        "course": build_course,
        "audio": build_audio,
        "pictures": lambda p, v: build_pictures(p, v, PUBLIC_PICTURE_SOURCES),
    }

    folder = OUT / f"data-v{release}"
    entries = {}
    changed = []
    for category in CATEGORIES:
        old = previous.get("categories", {}).get(category)
        sql = work / f"{category}.sql"
        builders[category](sql, 0)
        digest = content_hash(sql)
        same = old is not None and old.get("contentHash") == digest and old.get("schema") == SCHEMAS[category]
        version = old["version"] if same else (old["version"] + 1 if old else first_version(category))
        if not same:
            changed.append(category)
            builders[category](sql, version)

        removed: dict[str, list[str]] = {}
        old_sql = previous_dir / f"{category}.sql"
        if not same and category in IDS and old_sql.exists():
            before, after = IDS[category](old_sql), IDS[category](sql)
            for kind, ids in before.items():
                gone = sorted(ids - after.get(kind, set()) - set(renames.get(category, {}).get(kind, {})))
                if gone:
                    removed[kind] = gone

        entries[category] = {
            "version": version,
            "schema": SCHEMAS[category],
            "file": f"{category}.zip",
            "tag": f"data-v{release}" if not same else old["tag"],
            "contentHash": digest,
            "minAppVersionCode": MIN_APP_VERSION_CODE,
            "sql": sql,
            "removed": removed,
            "renames": renames.get(category, {}),
        }

    for category in CATEGORIES:
        e = entries[category]
        mark = "changed" if category in changed else "same"
        extra = "".join(f", {len(v)} {k} removed" for k, v in e["removed"].items())
        print(f"{category:11} v{e['version']}  {mark}{extra}")
    if args.dry_run:
        return
    if not changed:
        print("Nothing changed since the last release.")
        return

    folder.mkdir(parents=True, exist_ok=True)
    created = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    data = {"version": release, "created": created, "notes": args.notes, "categories": {}}
    for category in CATEGORIES:
        e = entries[category]
        sql: Path = e.pop("sql")
        if category in changed:
            manifest = {"category": category, "version": e["version"], "schema": e["schema"],
                        "minAppVersionCode": e["minAppVersionCode"], "sqlSha256": sha256(sql),
                        "sqlSize": sql.stat().st_size, "notes": args.notes,
                        "removed": e["removed"], "renames": e["renames"]}
            archive = zip_category(folder, category, sql, manifest, e["file"])
            shutil.copyfile(sql, folder / sql.name)  # kept for the next release's comparison, not uploaded
            e["size"], e["sha256"] = archive.stat().st_size, sha256(archive)
        else:
            old = previous["categories"][category]
            e["size"], e["sha256"] = old["size"], old["sha256"]
            shutil.copyfile(previous_dir / f"{category}.sql", folder / f"{category}.sql")
        data["categories"][category] = e
    (folder / "data.json").write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")

    shutil.rmtree(work, ignore_errors=True)

    release_folder = RELEASE_DIR / folder.name
    shutil.rmtree(release_folder, ignore_errors=True)
    release_folder.mkdir(parents=True)
    for name in ["data.json"] + [entries[c]["file"] for c in changed]:
        shutil.copyfile(folder / name, release_folder / name)

    uploads = " ".join(f"{release_folder / entries[c]['file']}" for c in changed)
    print(f"\nBuilt {release_folder}")
    for category in CATEGORIES:
        e = data["categories"][category]
        print(f"  {e['file']:16} {e['size'] / 1e6:7.1f} MB  v{e['version']}")
    print("\nTo publish (needs your OK):")
    print(f'  gh release create data-v{release} --repo {DATA_REPO} --title "Data v{release}" --prerelease --latest=false '
          f'--notes "{args.notes}" {release_folder / "data.json"} {uploads}')
    print(f"Then copy {folder} to {OUT / 'last'} so the next release compares with it.")


if __name__ == "__main__":
    main()
