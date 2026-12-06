package com.arkhins.nihonjo.presentation.screen.main.screen.account

import androidx.compose.runtime.Composable

/**
 * Opens the photo picker and hands back the chosen photo as a small square JPEG (256 px), or null
 * when nothing was chosen or it couldn't be read. Null itself where there's no picker (then the
 * account page hides "Change photo").
 */
@Composable
expect fun rememberProfilePhotoPicker(onPicked: (ByteArray?) -> Unit): (() -> Unit)?
