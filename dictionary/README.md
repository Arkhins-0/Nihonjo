# Nihonjo dictionary

Everything the app knows about kanji, kana, words and example sentences comes from one
SQLite file, `core/src/commonMain/composeResources/files/nihonjo-data-base-vN.sql`.
This folder builds that file from the base database (release `data-v2` of this repository; `data-v1` keeps the kana audio) plus **your edits**.
Only Python 3.10+ is needed.

```
dictionary/
  dictionary.py     command line: serve | check | build | publish | jlpt
  edits/            YOUR CHANGES. Commit these.
    letters.json      kanji and kana, by character
    words.json        words, by id
    sentences.json    example sentences, by id
  build-info.json   last built version + fingerprint of the edits. Commit this.
  tool/             the Python code
  web/              the editing website
  base/             base database nihonjo-base-v2.sql (git-ignored, fetched automatically)
  .work/            scratch copies (git-ignored)
```

## Edit in the browser

```
python dictionary/dictionary.py serve
```

Opens <http://127.0.0.1:8765> (the next free port if that one is taken). Local only.

| Tab | What you can do |
|---|---|
| **Kanji & Kana** | Meanings, on/kun readings, frequency, decks, radicals, example words, strokes (with a live preview). **+ Letter** adds a new character. |
| **Words** | Spellings, readings, meanings (glosses, part of speech, notes), furigana, decks. **+ New** adds a word. |
| **Sentences** | Sentence, translation, furigana, and which words use it. **+ New** adds one. |
| **Decks** | See every built-in JLPT / grade / list deck, add or remove kanji and words. |
| **Checks** | Duplicates, broken links, malformed data, with one-click fixes where safe. |
| **Changes** | Everything you changed, with undo. |
| **Build for app** | Writes the database the app uses (see below). |

Every save goes straight to `edits/*.json`; nothing is lost if you close the server.
You can also edit those files by hand, then press **Reload from files** on the Changes tab.

Furigana is written as `{漢字|かな}`: `{食|た}べる`, `{何|なん}と{言|い}ったら…`.
Strokes are SVG paths in the [KanjiVG](https://github.com/KanjiVG/kanjivg) format (109×109 box),
one path per stroke in writing order.

## Check from the command line

```
python dictionary/dictionary.py check
```

Prints every problem; exits with 1 when there are errors.

## Build for the app

```
python dictionary/dictionary.py build
```

1. Takes the base database and applies every edit.
2. If the edits changed since the last build, raises the version (1 → 2 …) in
   `buildSrc/src/main/kotlin/AppAssets.kt`, so installed apps replace their old copy.
3. Writes `nihonjo-data-base-vN.sql` next to the app and removes the old version.

4. Adds the search tables (`tool/search_index.py`): which sentences and word spellings hold each kanji,
   so the app's "Words with it" and "Sentences" lists read only those rows instead of every one.

Then commit `dictionary/edits/`, `dictionary/build-info.json` and `AppAssets.kt`.

The table layout the app's queries expect is `AppDataSchemaVersion` in `AppAssets.kt` (2: with the search
tables). Change it by hand when the tables change (with `Vocab.sq` / `Letters.sq`); the next build then raises
the version too.
The `.sql` file itself is git-ignored: GitHub Actions rebuilds it with
`python dictionary/dictionary.py build --ci`, which fails if you edited without building.

## Study data releases (data-vN)

Everything the app studies from ships as one release per change, `data-vN` on this repository, with one zip
per category, each holding one SQLite file and a `manifest.json`:

| Zip | Holds |
|---|---|
| `dictionary.zip` | this dictionary (`dictionary.sql`) |
| `course.zip` | every file of `files/course` and `files/kanji`, one row each (`course.sql`) |
| `audio.zip` | the kana voice (`audio.sql`) |
| `pictures.zip` | the kanji pictures and stories (`pictures.sql`), used with their owners' permission |

```
python dictionary/dictionary.py build                       # after editing
python -X utf8 scripts/data/build_data.py --notes "..."      # -> ../data-vN (outside git)
gh release create data-vN ... --prerelease --latest=false   # the command build_data prints
```

A category whose content didn't change keeps its version (phones skip it). Removed items are listed in its
manifest, and renamed ones come from `scripts/data/renames.json` (`{"dictionary": {"kanji": {"old": "new"}}}`),
so the app moves a learner's cards, reviews and deck places to the new id and takes removed items out of decks.

GitHub Actions builds beta and main with the newest `data-vN` (`scripts/data/fetch_latest.py`), so publish the
data release before tagging an app release. Phones check for a newer `data-vN` at every start and must download
it before going on (they can go on offline when the download fails). Kanji pictures are not built into the app:
they come with the first data download.

## Dictionary updates without an app update (dict-vN, before 1.0.1.10)

```
python dictionary/dictionary.py publish --notes "Fixed the reading of 四日"
```

Builds (raising the version if the edits changed), gzips the database into
`dictionary/.work/publish/dict-vN/` with a `manifest.json`
(`version`, `schema`, `minAppVersionCode`, `file`, `sha256`, `size`, `databaseSha256`, `databaseSize`, `notes`)
and prints the `gh release create dict-vN ... --prerelease --latest=false` command. It never runs it.

Installed apps (Android) look for the `dict-vN` release with the highest N with their lesson check, at most once
a day and on Wi-Fi only. They download it when N is above the dictionary they use and `schema` is their own,
check the sha256 and that SQLite opens it with the main tables filled, and switch to it at their next start.
A broken download is deleted; an app update whose built-in dictionary is newer replaces an older download.
`data-v1` stays the base of every build and is never replaced.

## JLPT decks

No official JLPT list exists since 2010; the pre-2010 official list had 8,075 words (the often-quoted
"~10,000" is a rounded target, not a list). `sources/jlpt/` holds the three open lists that descend from it:

| Folder | List | License |
|---|---|---|
| `tanos/` | [yomitan-jlpt-vocab](https://github.com/stephenmk/yomitan-jlpt-vocab): Jonathan Waller's (Tanos) lists with JMdict ids | CC BY-SA 4.0 |
| `openjlpt/` | [OpenJLPT](https://github.com/evanclan/OpenJLPT): Waller's lists cleaned and JMdict-verified, plus kanji | CC BY-SA 4.0 |
| `open-anki/` | [open-anki-jlpt-decks](https://github.com/jamsinclair/open-anki-jlpt-decks): Waller-based, community-corrected | MIT |

```
python dictionary/dictionary.py jlpt --dry-run   # report only
python dictionary/dictionary.py jlpt             # remake the decks (as edits), then run build
```

Each word goes into exactly one deck, at the easiest level Waller's syllabus (Tanos or OpenJLPT) gives it;
words only open-anki has use its level. Words the dictionary lacks are added as new words. Kanji decks are
Tanos plus OpenJLPT's extra kanji. `sources/jlpt/REPORT.md` has the counts and every new word.
To update, replace the CSV files with newer versions and run it again.

## Data release (base database and kana audio)

Fresh clones and GitHub Actions download `nihonjo-base-v1.sql` and the kana audio from the release
`data-v1` of this repository. Publish it once, after the first push (`--latest=false` keeps the app's
in-app updater on the app releases):

```
gh release create data-v1 --repo Arkhins-0/Nihonjo --title "Data v1" --latest=false dictionary/base/nihonjo-base-v1.sql core/src/androidMain/composeResources/files/ja-JP-Neural2-B.opus core/src/jvmMain/composeResources/files/ja-JP-Neural2-B.wav
```
