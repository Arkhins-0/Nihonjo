"""
Nihonjo dictionary tool. Needs only Python 3.10+.

  python dictionary/dictionary.py serve      open the editing website (http://127.0.0.1:8765)
  python dictionary/dictionary.py check      list problems (duplicates, broken links, ...)
  python dictionary/dictionary.py build      build the app's database from base + your edits
  python dictionary/dictionary.py build --ci same, but never bumps the version (GitHub Actions)
  python dictionary/dictionary.py publish    build, gzip and write manifest.json for a dict-vN release;
                                             prints the `gh release create` command, never runs it
"""

import argparse
import sqlite3
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from tool import builder, checks, paths  # noqa: E402


def _check() -> int:
    # Own copy, so this can run while the website has its working copy open.
    target = paths.WORK_DIR / "check.sqlite"
    builder.make_working_copy(target)
    conn = sqlite3.connect(target)
    errors = 0
    for result in checks.run(conn):
        if not result["count"]:
            continue
        if result["severity"] == "error":
            errors += result["count"]
        print(f"[{result['severity']:7}] {result['count']:6}  {result['title']}")
        for item in result["items"][:5]:
            print(f"                    {item['kind']}/{item['key']}  {item['label']}")
    conn.close()
    print("No errors." if not errors else f"{errors} error(s).")
    return 1 if errors else 0


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description="Edit and build the Nihonjo dictionary.")
    sub = parser.add_subparsers(dest="command", required=True)
    serve = sub.add_parser("serve", help="open the editing website")
    serve.add_argument("--port", type=int, default=8765)
    serve.add_argument("--no-browser", action="store_true")
    sub.add_parser("check", help="list data problems")
    build = sub.add_parser("build", help="build the app database")
    build.add_argument("--ci", action="store_true", help="fail instead of bumping the version")
    publish = sub.add_parser("publish", help="pack a dict-vN release (prints the gh command, runs nothing)")
    publish.add_argument("--min-app-version-code", type=int, default=0,
                         help="oldest app build that may use it (the schema already has to match)")
    publish.add_argument("--notes", default="", help="a line about what changed, shown in the app")
    jlpt = sub.add_parser("jlpt", help="remake the JLPT decks from the lists in sources/jlpt")
    jlpt.add_argument("--dry-run", action="store_true", help="only report, change nothing")
    args = parser.parse_args()

    if args.command == "jlpt":
        from tool import jlpt
        result = jlpt.remake(apply=not args.dry_run)
        text = jlpt.report(result)
        if not args.dry_run:
            jlpt.REPORT.write_text(text, encoding="utf-8", newline="\n")
        print(text.split("\n## New words")[0])
        return 0

    try:
        if args.command == "serve":
            from tool import server
            server.serve(args.port, not args.no_browser)
            return 0
        if args.command == "check":
            return _check()
        if args.command == "publish":
            from tool import publish as publisher
            publisher.publish(min_app_version_code=args.min_app_version_code, notes=args.notes)
            return 0
        builder.build(ci=args.ci)
        return 0
    except builder.BuildError as e:
        print(f"Error: {e}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
