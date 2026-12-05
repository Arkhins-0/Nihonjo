package com.arkhins.nihonjo.presentation.common.haptics

import androidx.compose.runtime.Composable

/** No vibrator of its own here: Compose's haptic feedback is used. */
@Composable
internal actual fun rememberDeviceHaptic(): ((Haptic) -> Unit)? = null
