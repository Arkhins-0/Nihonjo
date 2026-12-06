"""Publish the course files (grammar, lessons, reading, listening…) as a lesson update.

Edit the JSON files in core/src/commonMain/composeResources/files/course, then run:

    python scripts/content/release_content.py --dry-run          # see what changed
    python scripts/content/release_content.py --notes "Ten new N4 reading passages."

The script compares every file with the last lesson release (`content-vN` on GitHub), raises the
version of each file that changed, finds which items (grammar points, passages…) are new or changed,
and creates the pre-release `content-v(N+1)` with all the files and a manifest.json. Phones with
Nihonjo 1.0.1.2 or later download the changed files (at start, at most every 12 hours, or from
You › Check for updates) and show "New" or "Updated" beside those items until they are opened.

It also writes files/course/manifest.json, so the next app build knows which lesson versions it
carries: commit it with the course files when the app is released.

Needs the GitHub CLI (`gh`), signed in to the repository. Pre-releases never reach the app updater.
"""

import argparse
import hashlib
import json
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COURSE = ROOT / "core" / "src" / "commonMain" / "composeResources" / "files" / "course"
MANIFEST = "manifest.json"
TAG = re.compile(r"^content-v(\d+)$")
# The first app that downloads lessons; raise it when the files change in a way older apps can't read.
DEFAULT_MIN_APP_VERSION_CODE = 6


def run(*args: str, capture: bool = True) -> str:
    result = subprocess.run(args, cwd=ROOT, capture_output=capture, text=True, encoding="utf-8")
    if result.returncode != 0:
        sys.exit(f"Failed: {' '.join(args)}\n{result.stderr if capture else ''}")
    return result.stdout if capture else ""


def course_files() -> list[Path]:
    return sorted(p for p in COURSE.glob("*.json") if p.name != MANIFEST)


def latest_tag() -> tuple[int, str] | None:
    releases = json.loads(run("gh", "release", "list", "--limit", "200", "--json", "tagName"))
    found = [(int(m.group(1)), r["tagName"]) for r in releases if (m := TAG.match(r["tagName"]))]
    return max(found) if found else None


def last_app_tag() -> str | None:
    """The newest app release tag (v1.0.1.2…): phones on it have exactly its course files."""
    result = subprocess.run(["git", "describe", "--tags", "--abbrev=0", "--match", "v[0-9]*", "main"],
                            cwd=ROOT, capture_output=True, text=True)
    return result.stdout.strip() or None


def git_file(ref: str, path: Path) -> str | None:
    rel = path.relative_to(ROOT).as_posix()
    result = subprocess.run(["git", "show", f"{ref}:{rel}"], cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
    return result.stdout if result.returncode == 0 else None


def items_by_id(data) -> dict[str, str]:
    """The file's items by id: the first top-level list whose entries have an "id"."""
    if isinstance(data, dict):
        for value in data.values():
            if isinstance(value, list) and value and all(isinstance(v, dict) and "id" in v for v in value):
                return {str(v["id"]): json.dumps(v, sort_keys=True, ensure_ascii=False) for v in value}
    return {}


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--notes", default="", help="One line shown on the phone with the update.")
    parser.add_argument("--min-app", type=int, default=None, help="Lowest app versionCode that can read these files.")
    parser.add_argument("--dry-run", action="store_true", help="Show what would be released; change nothing.")
    parser.add_argument("--baseline", action="store_true",
                        help="First lesson release only: publish every file as the app carries it, even unchanged. "
                             "Phones download nothing; later releases compare with it.")
    args = parser.parse_args()

    files = course_files()
    for path in files:
        json.loads(path.read_text(encoding="utf-8"))  # stop on a broken file before anything else

    previous = latest_tag()
    number = (previous[0] if previous else 0) + 1
    tag = f"content-v{number}"

    with tempfile.TemporaryDirectory() as tmp:
        old_dir = Path(tmp)
        old_manifest = {"files": []}
        if previous:
            # The last lesson release: every release holds all the files.
            run("gh", "release", "download", previous[1], "--dir", str(old_dir), "--pattern", "*.json")
            old_manifest = json.loads((old_dir / MANIFEST).read_text(encoding="utf-8"))
        elif (app_tag := last_app_tag()) and git_file(app_tag, COURSE / MANIFEST):
            # No lesson release yet: compare with what the last app release carries.
            print(f"No lesson release yet; comparing with the app release {app_tag}.")
            old_manifest = json.loads(git_file(app_tag, COURSE / MANIFEST))
            for path in files:
                text = git_file(app_tag, path)
                if text is not None:
                    (old_dir / path.name).write_text(text, encoding="utf-8")
        else:
            sys.exit("No lesson release and no app release with files/course/manifest.json to compare with. "
                     "Release the app (1.0.1.2 or later) first: phones need it to download lessons.")
        old_entries = {e["name"]: e for e in old_manifest.get("files", [])}

        entries, changed, total_new, total_updated = [], [], 0, 0
        for path in files:
            old = old_entries.get(path.name)
            old_path = old_dir / path.name
            digest = sha256(path)
            if old and old.get("sha256") == digest:
                entries.append(old)  # unchanged: same version, same notes on what it brought
                continue
            new_items = items_by_id(json.loads(path.read_text(encoding="utf-8")))
            old_items = items_by_id(json.loads(old_path.read_text(encoding="utf-8"))) if old and old_path.exists() else {}
            new_ids = sorted(set(new_items) - set(old_items))
            updated_ids = sorted(i for i in new_items if i in old_items and new_items[i] != old_items[i])
            entry = {
                "name": path.name,
                "version": (old["version"] + 1) if old else 1,
                "tag": tag,
                "sha256": digest,
                "new": new_ids,
                "updated": updated_ids,
            }
            entries.append(entry)
            changed.append(entry)
            total_new += len(new_ids)
            total_updated += len(updated_ids)

    baseline = False
    if not changed:
        if not (args.baseline and previous is None):
            print("Nothing changed since the last release: no release made.")
            return
        # Every file as the app release carries it, at the same versions: nothing for phones to download.
        baseline = True
        entries = [dict(e, tag=tag) for e in entries]

    min_app = args.min_app or old_manifest.get("minAppVersionCode") or DEFAULT_MIN_APP_VERSION_CODE
    manifest = {"version": number, "minAppVersionCode": min_app, "notes": args.notes.strip(), "files": entries}

    if baseline:
        print(f"{tag}: first lesson release, {len(entries)} file(s) as the app carries them; phones download nothing")
    print(f"{tag}: {len(changed)} file(s) changed, {total_new} new item(s), {total_updated} updated item(s)")
    for e in changed:
        print(f"  {e['name']:28} v{e['version']}  new {len(e['new'])}  updated {len(e['updated'])}")
    if args.dry_run:
        print("Dry run: nothing published.")
        return

    # The app built next carries these versions.
    (COURSE / MANIFEST).write_text(json.dumps(manifest, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")

    with tempfile.TemporaryDirectory() as tmp:
        notes_file = Path(tmp) / "notes.md"
        shown = entries if baseline else changed
        lines = [
            "The lessons of Nihonjo as the app carries them (not an app release). Later lesson updates "
            "build on this one; the app downloads those by itself." if baseline else
            "Lesson update for Nihonjo (not an app release). The app downloads it by itself.",
            "",
            args.notes.strip(),
            "",
            "| File | Version | New | Updated |",
            "|---|---|---|---|",
            *[f"| `{e['name']}` | {e['version']} | {len(e['new'])} | {len(e['updated'])} |" for e in shown],
        ]
        notes_file.write_text("\n".join(lines) + "\n", encoding="utf-8")
        assets = [str(COURSE / MANIFEST)] + [str(p) for p in files]
        run("gh", "release", "create", tag, *assets, "--prerelease", "--title", f"Lessons {number}",
            "--notes-file", str(notes_file), capture=False)
    print(f"Published {tag}. Commit files/course (with manifest.json) so the next app build carries it.")


if __name__ == "__main__":
    main()
