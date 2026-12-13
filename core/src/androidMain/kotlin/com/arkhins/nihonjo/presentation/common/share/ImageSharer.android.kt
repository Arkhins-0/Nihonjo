package com.arkhins.nihonjo.presentation.common.share

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/** Writes the picture to the app's cache and opens the share sheet with it. */
@Composable
actual fun rememberImageSharer(): ImageSharer {
    val context = LocalContext.current
    return remember(context) {
        object : ImageSharer {
            override val available = true

            override fun share(image: ImageBitmap, name: String) {
                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                // Only the latest picture is kept.
                dir.listFiles()?.forEach { it.delete() }
                val file = File(dir, "$name.png")
                file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
                // The same provider as Photo text, with a "shared" folder of its own.
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.phototext", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri(null, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
