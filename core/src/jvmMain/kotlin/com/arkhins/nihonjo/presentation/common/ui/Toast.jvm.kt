package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.Composable

/** No system toast here: the caller shows the message on the page. */
@Composable
actual fun rememberToast(): ((String) -> Unit)? = null
