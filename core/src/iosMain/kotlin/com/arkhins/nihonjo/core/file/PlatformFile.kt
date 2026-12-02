package com.arkhins.nihonjo.core.file

import kotlinx.io.files.Path

actual class PlatformFile(
    val url: String
) {

    val path = Path(url)

}