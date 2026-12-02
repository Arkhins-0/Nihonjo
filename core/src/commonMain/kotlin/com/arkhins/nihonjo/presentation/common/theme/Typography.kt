package com.arkhins.nihonjo.presentation.common.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.sp

// Kanji not covered by the text font fall back to the system's Japanese glyphs, not Chinese ones.
private val defaultLocaleList = LocaleList("ja")

/**
 * [text] is the interface font (Plus Jakarta Sans): bold titles, semi-bold
 * labels, regular body. [japanese] carries the display sizes, which the app
 * uses for large kana and kanji.
 */
fun appTypography(text: FontFamily, japanese: FontFamily) = Typography(
    displayLarge = TextStyle(
        fontFamily = japanese,
        fontWeight = FontWeight.W400,
        fontSize = 57.sp,
        letterSpacing = -0.25.sp,
        localeList = defaultLocaleList
    ),
    displayMedium = TextStyle(
        fontFamily = japanese,
        fontWeight = FontWeight.W400,
        fontSize = 45.sp,
        letterSpacing = 0.sp,
        localeList = defaultLocaleList
    ),
    displaySmall = TextStyle(
        fontFamily = japanese,
        fontWeight = FontWeight.W400,
        fontSize = 36.sp,
        letterSpacing = 0.sp,
        localeList = defaultLocaleList
    ),
    headlineLarge = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = (-0.5).sp,
        localeList = defaultLocaleList
    ),
    // Page titles.
    headlineMedium = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = (-0.4).sp,
        localeList = defaultLocaleList
    ),
    headlineSmall = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = (-0.2).sp,
        localeList = defaultLocaleList
    ),
    titleLarge = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = 0.sp,
        localeList = defaultLocaleList
    ),
    // Row titles.
    titleMedium = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = 0.sp,
        localeList = defaultLocaleList
    ),
    titleSmall = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.sp,
        localeList = defaultLocaleList
    ),
    labelLarge = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp,
        localeList = defaultLocaleList
    ),
    bodyLarge = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.W400,
        fontSize = 16.sp,
        letterSpacing = 0.15.sp,
        localeList = defaultLocaleList
    ),
    bodyMedium = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.W400,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp,
        localeList = defaultLocaleList
    ),
    bodySmall = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.W400,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp,
        localeList = defaultLocaleList
    ),
    labelMedium = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.3.sp,
        localeList = defaultLocaleList
    ),
    labelSmall = TextStyle(
        fontFamily = text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp,
        localeList = defaultLocaleList
    ),
)
