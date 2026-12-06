package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.Composable

/** Whether the phone asks for less motion (animations turned off in its settings). */
@Composable
expect fun rememberReducedMotion(): Boolean
