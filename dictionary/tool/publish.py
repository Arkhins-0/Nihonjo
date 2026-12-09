"""
Dictionary updates without an app update: a `dict-vN` pre-release holds the built database,
gzipped, and manifest.json. Apps with the same schema download a newer N by themselves
(AndroidDictionaryUpdater.kt) and switch to it at their next start.

`publish` builds, packs and writes the manifest, then prints the `gh release create` command.
It never runs it: publish only when you mean to.
"""

import gzip
import hashlib
import json
import shutil

from . import builder, paths

REPOSITORY = "Arkhins-0/Nihonjo"
PUBLISH_DIR = paths.WORK_DIR / "publish"


def _sha256(path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def publish(min_app_version_code: int = 0, notes: str = "", log=print) -> dict:
    result = builder.build(log=log)
    version = result["version"]
    schema = result["schema"]
    database = paths.app_db_file(version)

    out_dir = PUBLISH_DIR / f"dict-v{version}"
    if out_dir.exists():
        shutil.rmtree(out_dir)
    out_dir.mkdir(parents=True)

    packed_name = f"nihonjo-dict-v{version}.sql.gz"
    packed = out_dir / packed_name
    # mtime=0 and no file name inside: the same database always packs to the same bytes.
    with open(database, "rb") as source, open(packed, "wb") as raw:
        with gzip.GzipFile(filename="", mode="wb", fileobj=raw, compresslevel=9, mtime=0) as out:
            shutil.copyfileobj(source, out, 1 << 20)

    manifest = {
        "version": version,
        "schema": schema,
        "minAppVersionCode": min_app_version_code,
        "file": packed_name,
        "sha256": _sha256(packed),
        "size": packed.stat().st_size,
        "databaseSha256": _sha256(database),
        "databaseSize": database.stat().st_size,
        "notes": notes.strip(),
    }
    manifest_file = out_dir / "manifest.json"
    manifest_file.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

    notes_file = out_dir / "release-notes.md"
    lines = [
        f"Dictionary v{version} for Nihonjo (not an app release). Apps with dictionary schema {schema} "
        "download it by themselves on Wi-Fi and use it from their next start.",
    ]
    if manifest["notes"]:
        lines += ["", manifest["notes"]]
    notes_file.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")

    tag = f"dict-v{version}"
    command = (
        f'gh release create {tag} --repo {REPOSITORY} --prerelease --latest=false '
        f'--title "Dictionary v{version}" --notes-file "{_display(notes_file)}" '
        f'"{_display(packed)}" "{_display(manifest_file)}"'
    )
    log(f"Packed {_display(packed)} ({manifest['size'] / 1_000_000:.1f} MB), manifest {_display(manifest_file)}")
    log("Not published. To publish, commit the build (edits, build-info.json, AppAssets.kt) and run:")
    log("  " + command)
    return {"version": version, "schema": schema, "dir": _display(out_dir), "command": command, "manifest": manifest}


def _display(path) -> str:
    try:
        return path.relative_to(paths.REPO_DIR).as_posix()
    except ValueError:
        return str(path)
