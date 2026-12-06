data class Asset(
    val fileName: String,
    val url: String?
)

data class AssetLocation(
    val expectedAssets: List<Asset>
)

object AppAssets {

    // Managed by the dictionary tool (dictionary/dictionary.py build); it raises this when the dictionary changes.
    const val AppDataDatabaseVersion = 2
    const val AppDataAssetFileName = "nihonjo-data-base-v$AppDataDatabaseVersion.sql"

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
                // Built from the base database (release data-v1 of github.com/Arkhins-0/Nihonjo) plus our edits:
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
