package com.arkhins.nihonjo.presentation.common.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** Hands a picture (a chart or a stamp) to the device's share sheet, as a PNG. */
interface ImageSharer {
    /** False where the device can't share pictures; the share buttons are hidden there. */
    val available: Boolean

    /** [name] becomes the file name, without ".png". */
    fun share(image: ImageBitmap, name: String)
}

@Composable
expect fun rememberImageSharer(): ImageSharer
