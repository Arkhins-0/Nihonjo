"""Every file location the tool uses, in one place."""

from pathlib import Path

DICT_DIR = Path(__file__).resolve().parent.parent          # <repo>/dictionary
REPO_DIR = DICT_DIR.parent                                 # <repo>

# The base database everything is built on: release "data-v2" of github.com/Arkhins-0/Nihonjo
# (git-ignored here, downloaded on demand and checked against BASE_SHA256).
BASE_VERSION = 2
BASE_FILE = DICT_DIR / "base" / f"nihonjo-base-v{BASE_VERSION}.sql"
BASE_URL = (
    "https://github.com/Arkhins-0/Nihonjo/releases/download/"
    f"data-v{BASE_VERSION}/nihonjo-base-v{BASE_VERSION}.sql"
)
# v1: Kanji Dojo's data of July 2025. v2: rebuilt 2026-12-13 from that day's JMdict, KANJIDIC2 and
# RADKFILE, KanjiVG r20260714 and JmdictFurigana 2.3.1 (Nihonjo-Data, 15 words JMdict removed dropped).
BASE_SHA256 = "1cd27ee7e7abcafb5c84a719fb626c321f42d01b252609c3bebe096362a1c33e"

# Your changes, committed to git.
EDITS_DIR = DICT_DIR / "edits"
BUILD_INFO_FILE = DICT_DIR / "build-info.json"

# Scratch copy (base + edits) the website reads and writes. Git-ignored.
WORK_DIR = DICT_DIR / ".work"
WORKING_DB = WORK_DIR / "working.sqlite"

WEB_DIR = DICT_DIR / "web"

# Where the app picks the database up, and where its version number lives.
APP_FILES_DIR = REPO_DIR / "core" / "src" / "commonMain" / "composeResources" / "files"
APP_ASSETS_KT = REPO_DIR / "buildSrc" / "src" / "main" / "kotlin" / "AppAssets.kt"


def app_db_file(version: int) -> Path:
    return APP_FILES_DIR / f"nihonjo-data-base-v{version}.sql"
