package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.Composable

/** Only Android has separate beta and alpha apps; here it's always the stable icon. */
@Composable
actual fun currentAppIconChannel(): AppIconChannel = AppIconChannel.Stable
