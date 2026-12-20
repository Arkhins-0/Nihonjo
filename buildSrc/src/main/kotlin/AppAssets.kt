data class Asset(
    val fileName: String,
    val url: String?
)

data class AssetLocation(
    val expectedAssets: List<Asset>
)

object AppAssets {

    // Managed by the dictionary tool (dictionary/dictionary.py build); it raises this when the dictionary changes.
    const val AppDataDatabaseVersion = 5
    const val AppDataAssetFileName = "nihonjo-data-base-v$AppDataDatabaseVersion.sql"

    // The dictionary's table layout the app's queries expect. Raise it by hand when the tables change
    // (Vocab.sq / Letters.sq and dictionary/tool); the build then raises the version above. A downloaded
    // dictionary (dict-vN release) is only used when its schema is this one.
    // 2: search tables sentence_character, vocab_kanji_element_character, vocab_kana_element_character.
    const val AppDataSchemaVersion = 2

    // The versions of the other study data built into the app, as in the data-vN release it was built from
    // (scripts/data/fetch_latest.py writes them in CI; scripts/data/build_data.py makes the releases).
    // The app downloads a category when a release has a newer version of it. Pictures are not built in.
    const val BundledCourseDataVersion = 1
    const val BundledAudioDataVersion = 1
    const val BundledPicturesDataVersion = 0

    val kanaVoiceOpus = Asset(
        fileName = "ja-JP-Neural2-B.opus",
        url = "https://github.com/Arkhins-0/Nihonjo/releases/download/data-v1/ja-JP-Neural2-B.opus"
    )

    val kanaVoiceWav = Asset(
        fileName = "ja-JP-Neural2-B.wav",
        url = "https://github.com/Arkhins-0/Nihonjo/releases/download/data-v1/ja-JP-Neural2-B.wav"
    )

    val CommonAssetsLocation = AssetLocation(
        expectedAssets = listOf(
            Asset(
                fileName = AppDataAssetFileName,
                // Built from the base database (release data-v2 of github.com/Arkhins-0/Nihonjo) plus our edits:
                //   python dictionary/dictionary.py build
                // (see dictionary/README.md). Not downloaded.
                url = null
            ),
            // Font licences shipped next to the bundled fonts.
            Asset(
                fileName = "noto_sans_jp_OFL.txt",
                url = null
            ),
            Asset(
                fileName = "plus_jakarta_sans_OFL.txt",
                url = null
            )
        )
    )

    val AndroidAssetsLocation = AssetLocation(
        expectedAssets = listOf(kanaVoiceOpus)
    )

    val DesktopAssetsLocation = AssetLocation(
        expectedAssets = listOf(kanaVoiceWav)
    )

    val IosAssetsLocation = AssetLocation(
        expectedAssets = listOf(kanaVoiceWav)
    )

}
