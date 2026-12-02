"""Every file location the tool uses, in one place."""

from pathlib import Path

DICT_DIR = Path(__file__).resolve().parent.parent          # <repo>/dictionary
REPO_DIR = DICT_DIR.parent                                 # <repo>

# The base database everything is built on: release "data-v1" of github.com/Arkhins-0/Nihonjo
# (git-ignored here, downloaded on demand and checked against BASE_SHA256).
BASE_VERSION = 1
BASE_FILE = DICT_DIR / "base" / f"nihonjo-base-v{BASE_VERSION}.sql"
BASE_URL = (
    "https://github.com/Arkhins-0/Nihonjo/releases/download/"
    f"data-v{BASE_VERSION}/nihonjo-base-v{BASE_VERSION}.sql"
)
BASE_SHA256 = "95971d78a2d0cd395f29bdaa2bed707dee2e2bea7f66dc4756c121be3bbb2732"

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
