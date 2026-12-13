package com.arkhins.nihonjo.presentation.common.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap

/** Not on iOS yet: the share buttons stay hidden. */
@Composable
actual fun rememberImageSharer(): ImageSharer = remember {
    object : ImageSharer {
        override val available = false
        override fun share(image: ImageBitmap, name: String) = Unit
    }
}
