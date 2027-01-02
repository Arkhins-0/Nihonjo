# Nihonjo

Learn to read and write Japanese: kana and kanji with stroke-by-stroke writing practice, flashcards,
spaced repetition, JLPT and school-grade decks, and a built-in dictionary. Works offline.

**Download:** [GitHub releases](https://github.com/Arkhins-0/Nihonjo/releases/latest) (Android, Windows, macOS, Linux) ·
**Website:** [nihonjo.arkhins.com](https://nihonjo.arkhins.com)

## Project layout

| Folder | What |
|---|---|
| `core/` | Shared Kotlin Multiplatform code (UI, database, sync) |
| `app/` | Android app, released on GitHub (updates itself from GitHub releases) |
| `desktopApp/` | Windows / macOS / Linux app, plus the Linux AppImage packaging |
| `iosApp/` | iOS app (code only, not released) |
| `dictionary/` | Dictionary editor and builder (Python): edits on top of the base data, see [dictionary/README.md](dictionary/README.md) |
| `site/` | nihonjo.arkhins.com (Vercel): pages, account sign-in, and the sync API in `site/api/`, see [site/README.md](site/README.md) |

## Build

Requirements: JDK 17+, Android SDK, Python 3.10+.

```
python dictionary/dictionary.py build          # builds the dictionary database the app bundles
./gradlew :app:assembleDebug                   # Android APK (app/build/outputs/apk/debug/)
./gradlew :desktopApp:run                      # run the desktop app
```

The Android build needs `app/google-services.json` (Firebase) and signs release builds with
`nihonjo-release.jks` when `NIHONJO_KEYSTORE_PASSWORD` is set; both files are git-ignored.

## Releases

Pushing a tag like `v1.0.0` runs `.github/workflows/build-release.yml`, which builds every platform and
publishes a GitHub release. Repository secrets: `NIHONJO_KEYSTORE_BASE64` (the keystore as base64),
`NIHONJO_KEYSTORE_PASSWORD`, `NIHONJO_KEY_ALIAS`, `NIHONJO_KEY_PASSWORD` and `GOOGLE_SERVICES_JSON` (raw file contents).
The build also downloads the base dictionary and kana audio from the pre-release `data-v1`.

## License

GPL-3.0, see [LICENSE](LICENSE). Dictionary data comes from JMdict, KANJIDIC2, RADKFILE, KanjiVG, JmdictFurigana,
Tatoeba, the Leeds frequency list, Tanos JLPT lists, yomitan-jlpt-vocab, OpenJLPT and open-anki-jlpt-decks under
their own licenses, credited at [nihonjo.arkhins.com/credits](https://nihonjo.arkhins.com/credits/). The ancient
forms of kanji (`core/src/commonMain/composeResources/files/kanji_ancient/`) are public-domain images from Wikimedia
Commons' Ancient Chinese Characters project, after Richard Sears' collection.
