package com.arkhins.nihonjo.presentation.common

import androidx.compose.runtime.Composable

@Composable
expect fun MultiplatformBackHandler(onBack: () -> Unit)