package com.arkhins.nihonjo.presentation.screen.main.screen.account

import androidx.compose.runtime.Composable

/** No photo picker on iOS yet: the photo is changed on the website. */
@Composable
actual fun rememberProfilePhotoPicker(onPicked: (ByteArray?) -> Unit): (() -> Unit)? = null
