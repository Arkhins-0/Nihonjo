package com.arkhins.nihonjo.presentation.screen.main.screen.reader

import androidx.compose.runtime.Composable

/** No photo text on desktop: the buttons stay hidden. */
@Composable
actual fun rememberPhotoTextReader(onStart: () -> Unit, onDone: (String?) -> Unit): PhotoTextReader? = null
