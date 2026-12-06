package com.arkhins.nihonjo.presentation.screen.main.screen.reader

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Lends the camera app the file it saves its photo into (declared in the core manifest). */
class PhotoTextFileProvider : FileProvider()

/**
 * Photo text on Android: a photo from the system photo picker or the camera app, read on the phone
 * by ML Kit's Japanese text recognition (its model is built into the app, so it works offline).
 */
@Composable
actual fun rememberPhotoTextReader(onStart: () -> Unit, onDone: (String?) -> Unit): PhotoTextReader? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnDone by rememberUpdatedState(onDone)

    fun read(uri: Uri) {
        currentOnStart()
        scope.launch {
            val text = runCatching { recogniseJapanese(context, uri) }.getOrNull()
            currentOnDone(text)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) read(uri)
    }

    // Where the camera saves its photo; kept across the app being closed while the camera is open.
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = photoUri?.let(Uri::parse)
        if (taken && uri != null) read(uri)
    }

    return remember(picker, camera, context) {
        PhotoTextReader(
            pickPhoto = {
                runCatching {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.onFailure { currentOnDone(null) }
            },
            takePhoto = {
                runCatching {
                    val uri = newPhotoUri(context)
                    photoUri = uri.toString()
                    camera.launch(uri)
                }.onFailure { currentOnDone(null) }
            }
        )
    }
}

/** A fresh file in the cache for the camera's photo, as a uri the camera app may write to. */
private fun newPhotoUri(context: Context): Uri {
    val folder = File(context.cacheDir, "photo_text").apply { mkdirs() }
    val file = File(folder, "photo.jpg")
    if (file.exists()) file.delete()
    return FileProvider.getUriForFile(context, "${context.packageName}.phototext", file)
}

/** The Japanese text in the photo at [uri], each block of text as a line. */
private suspend fun recogniseJapanese(context: Context, uri: Uri): String {
    val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
    val recognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    try {
        val result = suspendCancellableCoroutine<Text> { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener { continuation.resumeWithException(it) }
        }
        return result.toReadingText()
    } finally {
        recognizer.close()
    }
}

/**
 * The text found, a block per line. ML Kit breaks a block where the printed line breaks, which in
 * Japanese is mid-sentence, so a block's lines are joined back up: with nothing between Japanese,
 * with a space between other letters (English words).
 */
private fun Text.toReadingText(): String = textBlocks.joinToString("\n") { block ->
    block.lines.map { it.text.trim() }.filter { it.isNotEmpty() }.fold("") { joined, line ->
        when {
            joined.isEmpty() -> line
            joined.last().isAsciiLetterOrDigit() && line.first().isAsciiLetterOrDigit() -> "$joined $line"
            else -> joined + line
        }
    }
}.trim()

private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
