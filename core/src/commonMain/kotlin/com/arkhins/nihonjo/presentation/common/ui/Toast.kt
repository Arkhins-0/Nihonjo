package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.Composable

/**
 * The platform's short pop-up message (an Android toast), or null where there is none;
 * then the caller shows the message itself.
 */
@Composable
expect fun rememberToast(): ((String) -> Unit)?
