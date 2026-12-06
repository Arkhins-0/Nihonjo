package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.Composable

/** Whether the app may use the microphone, and how to ask for it. */
class MicPermission(
    val granted: Boolean,
    /** Asks; [onResult] hears whether it was given. */
    val request: (onResult: (Boolean) -> Unit) -> Unit
)

/** The microphone permission; null where there is no microphone to use (desktop, iOS for now). */
@Composable
expect fun rememberMicPermission(): MicPermission?
