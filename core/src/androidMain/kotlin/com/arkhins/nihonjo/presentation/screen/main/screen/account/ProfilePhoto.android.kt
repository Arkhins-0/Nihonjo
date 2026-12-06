package com.arkhins.nihonjo.presentation.screen.main.screen.account

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import android.graphics.ImageDecoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

/** The system photo picker; the photo is cropped to a square in the middle and made 256 px. */
@Composable
actual fun rememberProfilePhotoPicker(onPicked: (ByteArray?) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jpeg = withContext(Dispatchers.Default) { runCatching { squareJpeg(context, uri) }.getOrNull() }
            currentOnPicked(jpeg)
        }
    }
    return remember(picker) {
        {
            runCatching {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }.onFailure { currentOnPicked(null) }
        }
    }
}

private const val Size = 256

private fun squareJpeg(context: Context, uri: Uri): ByteArray? {
    val decoded = decode(context, uri) ?: return null
    val side = min(decoded.width, decoded.height)
    val matrix = Matrix().apply { val scale = Size.toFloat() / side; postScale(scale, scale) }
    val square = Bitmap.createBitmap(
        decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side, matrix, true
    )
    val out = ByteArrayOutputStream()
    square.compress(Bitmap.CompressFormat.JPEG, 85, out)
    if (square !== decoded) square.recycle()
    decoded.recycle()
    return out.toByteArray().takeIf { it.isNotEmpty() }
}

/** A copy of the photo no smaller than [Size] on its short side; ImageDecoder also turns it upright. */
private fun decode(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val short = min(info.size.width, info.size.height)
            if (short > Size * 2) {
                val scale = Size * 2f / short
                decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= Size) sample *= 2
    return resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
