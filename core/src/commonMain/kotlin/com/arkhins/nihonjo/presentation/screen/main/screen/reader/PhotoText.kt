package com.arkhins.nihonjo.presentation.screen.main.screen.reader

import androidx.compose.runtime.Composable

/**
 * Photo text: Japanese read off a photo, on the phone itself. [pickPhoto] opens the photo picker,
 * [takePhoto] the camera; either ends in the text found.
 */
class PhotoTextReader(
    val pickPhoto: () -> Unit,
    val takePhoto: () -> Unit
)

/**
 * The platform's photo text reader, or null where there is none (then the buttons stay hidden).
 * [onStart] runs once a photo is chosen and is being read; [onDone] gets the text found, empty
 * when the photo had none, or null when it couldn't be read.
 */
@Composable
expect fun rememberPhotoTextReader(onStart: () -> Unit, onDone: (String?) -> Unit): PhotoTextReader?
