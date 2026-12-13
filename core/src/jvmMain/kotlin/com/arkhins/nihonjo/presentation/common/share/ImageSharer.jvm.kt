package com.arkhins.nihonjo.presentation.common.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import java.awt.Desktop
import java.io.File
import javax.imageio.ImageIO

/** On a computer there is no share sheet: the picture is saved to Pictures/Nihonjo and the folder opened. */
@Composable
actual fun rememberImageSharer(): ImageSharer = remember {
    object : ImageSharer {
        override val available = true

        override fun share(image: ImageBitmap, name: String) {
            val dir = File(System.getProperty("user.home"), "Pictures/Nihonjo").apply { mkdirs() }
            val file = File(dir, "$name.png")
            runCatching {
                ImageIO.write(image.toAwtImage(), "png", file)
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir)
            }
        }
    }
}
