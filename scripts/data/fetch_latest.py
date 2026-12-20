"""Put the latest study data release (data-vN) into the app before it is built.

    python scripts/data/fetch_latest.py            # used by GitHub Actions for beta and main
    python scripts/data/fetch_latest.py --release 3

Beta and main are built with the newest data-vN release of this repository, never with a fixed base:

    dictionary.zip  -> core/src/commonMain/composeResources/files/nihonjo-data-base-vN.sql
                       (AppAssets.AppDataDatabaseVersion set to N, older copies removed)
    course.zip      -> files/course/*.json and files/kanji/*.json (BundledCourseDataVersion)
    audio.zip       -> the kana voice in androidMain's files (BundledAudioDataVersion)

Kanji pictures are not built in: the app downloads pictures.zip at its first start. Every zip is checked
against data.json's SHA-256, and every database against its manifest's. GITHUB_TOKEN is used when set
(only to avoid GitHub's rate limit; the releases are public).
"""

import argparse
import hashlib
import io
import json
import os
import re
import sqlite3
import sys
import tempfile
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REPO = "Arkhins-0/Nihonjo"
FILES = ROOT / "core" / "src" / "commonMain" / "composeResources" / "files"
ANDROID_FILES = ROOT / "core" / "src" / "androidMain" / "composeResources" / "files"
APP_ASSETS_KT = ROOT / "buildSrc" / "src" / "main" / "kotlin" / "AppAssets.kt"
SCHEMAS = {"dictionary": 2, "course": 1, "audio": 1}
TAG = re.compile(r"^data-v(\d+)$")
COURSE_PATH = re.compile(r"^(course|kanji)/[a-z0-9_]+\.json$")
AUDIO_NAME = re.compile(r"^[A-Za-z0-9._-]+\.(opus|wav|mp3)$")


def request(url: str) -> bytes:
    headers = {"User-Agent": "Nihonjo-build", "Accept": "application/vnd.github+json, application/octet-stream"}
    token = os.environ.get("GITHUB_TOKEN")
    if token and url.startswith("https://api.github.com/"):
        headers["Authorization"] = f"Bearer {token}"
    with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=120) as response:
        return response.read()


def latest_release(wanted: int | None) -> tuple[int, dict]:
    releases = []
    page = 1
    while True:
        batch = json.loads(request(f"https://api.github.com/repos/{REPO}/releases?per_page=100&page={page}"))
        releases += batch
        if len(batch) < 100:
            break
        page += 1
    found = []
    for release in releases:
        match = TAG.match(release["tag_name"])
        assets = {a["name"]: a["browser_download_url"] for a in release.get("assets", [])}
        if match and "data.json" in assets:
            found.append((int(match.group(1)), assets))
    if wanted is not None:
        found = [f for f in found if f[0] == wanted]
    if not found:
        sys.exit("No data-vN release with a data.json found.")
    return max(found, key=lambda f: f[0])


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def fetch_category(name: str, entry: dict, assets: dict, release: int) -> tuple[bytes, dict]:
    if entry["schema"] != SCHEMAS[name]:
        sys.exit(f"{name}: release schema {entry['schema']} but this app reads {SCHEMAS[name]}")
    tag = entry.get("tag") or f"data-v{release}"
    url = assets.get(entry["file"]) if tag == f"data-v{release}" else None
    url = url or f"https://github.com/{REPO}/releases/download/{tag}/{entry['file']}"
    data = request(url)
    if len(data) != entry["size"] or sha256(data) != entry["sha256"]:
        sys.exit(f"{name}: {entry['file']} doesn't match data.json")
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        manifest = json.loads(z.read("manifest.json"))
        sql = z.read(f"{name}.sql")
    if sha256(sql) != manifest["sqlSha256"] or manifest["version"] != entry["version"]:
        sys.exit(f"{name}: database doesn't match its manifest")
    return sql, manifest


def set_constant(text: str, name: str, value: int) -> str:
    new, count = re.subn(rf"(const val {name} = )\d+", rf"\g<1>{value}", text)
    if count != 1:
        sys.exit(f"{name} not found in AppAssets.kt")
    return new


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--release", type=int, help="a given data-vN instead of the newest")
    args = parser.parse_args()

    release, assets = latest_release(args.release)
    data = json.loads(request(assets["data.json"]))
    categories = data["categories"]
    print(f"Study data: data-v{release}")
    constants = APP_ASSETS_KT.read_text(encoding="utf-8")

    with tempfile.TemporaryDirectory() as tmp:
        # Dictionary: the app's database file and its version.
        sql, manifest = fetch_category("dictionary", categories["dictionary"], assets, release)
        version = manifest["version"]
        for old in FILES.glob("nihonjo-data-base-v*.sql"):
            old.unlink()
        (FILES / f"nihonjo-data-base-v{version}.sql").write_bytes(sql)
        constants = set_constant(constants, "AppDataDatabaseVersion", version)
        print(f"  dictionary v{version}")

        # Course: every row is one file of files/course or files/kanji.
        sql, manifest = fetch_category("course", categories["course"], assets, release)
        path = Path(tmp) / "course.sql"
        path.write_bytes(sql)
        db = sqlite3.connect(path)
        count = 0
        for name, text in db.execute("SELECT name, text FROM course_file"):
            if not COURSE_PATH.match(name):
                sys.exit(f"course: unexpected file {name}")
            json.loads(text)
            (FILES / name).write_text(text, encoding="utf-8", newline="\n")
            count += 1
        db.close()
        constants = set_constant(constants, "BundledCourseDataVersion", manifest["version"])
        print(f"  course v{manifest['version']}: {count} files")

        # Audio: the kana voice.
        sql, manifest = fetch_category("audio", categories["audio"], assets, release)
        path = Path(tmp) / "audio.sql"
        path.write_bytes(sql)
        db = sqlite3.connect(path)
        for name, blob in db.execute("SELECT name, data FROM audio_file"):
            if AUDIO_NAME.match(name) and name.endswith(".opus"):
                ANDROID_FILES.mkdir(parents=True, exist_ok=True)
                (ANDROID_FILES / name).write_bytes(blob)
        db.close()
        constants = set_constant(constants, "BundledAudioDataVersion", manifest["version"])
        print(f"  audio v{manifest['version']}")

    APP_ASSETS_KT.write_text(constants, encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
