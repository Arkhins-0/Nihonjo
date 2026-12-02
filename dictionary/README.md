# Nihonjo dictionary

Everything the app knows about kanji, kana, words and example sentences comes from one
SQLite file, `core/src/commonMain/composeResources/files/nihonjo-data-base-vN.sql`.
This folder builds that file from the base database (release `data-v1` of this repository) plus **your edits**.
Only Python 3.10+ is needed.

```
dictionary/
  dictionary.py     command line: serve | check | build
  edits/            YOUR CHANGES. Commit these.
    letters.json      kanji and kana, by character
    words.json        words, by id
    sentences.json    example sentences, by id
  build-info.json   last built version + fingerprint of the edits. Commit this.
  tool/             the Python code
  web/              the editing website
  base/             base database nihonjo-base-v1.sql (git-ignored, fetched automatically)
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

Then commit `dictionary/edits/`, `dictionary/build-info.json` and `AppAssets.kt`.
The `.sql` file itself is git-ignored: GitHub Actions rebuilds it with
`python dictionary/dictionary.py build --ci`, which fails if you edited without building.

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
