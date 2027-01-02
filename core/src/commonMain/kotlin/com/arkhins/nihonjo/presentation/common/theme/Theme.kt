package com.arkhins.nihonjo.presentation.common.theme

import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.jakarta
import com.arkhins.nihonjo.jakarta_bold
import com.arkhins.nihonjo.jakarta_light
import com.arkhins.nihonjo.jakarta_semi_bold
import com.arkhins.nihonjo.noto_sans_jp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationConstants
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.ColorScheme
import com.arkhins.nihonjo.core.theme_manager.AccentColor
import com.arkhins.nihonjo.presentation.common.resources.string.LocalStrings
import com.arkhins.nihonjo.presentation.common.resources.string.getStrings
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation

private val LightThemeColors = lightColorScheme(
    primary = md_theme_light_primary,
    onPrimary = md_theme_light_onPrimary,
    primaryContainer = md_theme_light_primaryContainer,
    onPrimaryContainer = md_theme_light_onPrimaryContainer,
    secondary = md_theme_light_secondary,
    onSecondary = md_theme_light_onSecondary,
    secondaryContainer = md_theme_light_secondaryContainer,
    onSecondaryContainer = md_theme_light_onSecondaryContainer,
    tertiary = md_theme_light_tertiary,
    onTertiary = md_theme_light_onTertiary,
    tertiaryContainer = md_theme_light_tertiaryContainer,
    onTertiaryContainer = md_theme_light_onTertiaryContainer,
    error = md_theme_light_error,
    errorContainer = md_theme_light_errorContainer,
    onError = md_theme_light_onError,
    onErrorContainer = md_theme_light_onErrorContainer,
    background = md_theme_light_background,
    onBackground = md_theme_light_onBackground,
    surface = md_theme_light_surface,
    onSurface = md_theme_light_onSurface,
    surfaceVariant = md_theme_light_surfaceVariant,
    onSurfaceVariant = md_theme_light_onSurfaceVariant,
    surfaceContainerLowest = md_theme_light_surfaceContainerLowest,
    surfaceContainerLow = md_theme_light_surfaceContainerLow,
    surfaceContainer = md_theme_light_surfaceContainer,
    surfaceContainerHigh = md_theme_light_surfaceContainerHigh,
    surfaceContainerHighest = md_theme_light_surfaceContainerHighest,
    surfaceDim = lightSurfaceDim,
    surfaceBright = md_theme_light_surfaceBright,
    outline = md_theme_light_outline,
    outlineVariant = md_theme_light_outline_variant,
    inverseOnSurface = md_theme_light_inverseOnSurface,
    inverseSurface = md_theme_light_inverseSurface,
    inversePrimary = md_theme_light_inversePrimary,
)

private val DarkThemeColors = darkColorScheme(
    primary = md_theme_dark_primary,
    onPrimary = md_theme_dark_onPrimary,
    primaryContainer = md_theme_dark_primaryContainer,
    onPrimaryContainer = md_theme_dark_onPrimaryContainer,
    secondary = md_theme_dark_secondary,
    onSecondary = md_theme_dark_onSecondary,
    secondaryContainer = md_theme_dark_secondaryContainer,
    onSecondaryContainer = md_theme_dark_onSecondaryContainer,
    tertiary = md_theme_dark_tertiary,
    onTertiary = md_theme_dark_onTertiary,
    tertiaryContainer = md_theme_dark_tertiaryContainer,
    onTertiaryContainer = md_theme_dark_onTertiaryContainer,
    error = md_theme_dark_error,
    errorContainer = md_theme_dark_errorContainer,
    onError = md_theme_dark_onError,
    onErrorContainer = md_theme_dark_onErrorContainer,
    background = md_theme_dark_background,
    onBackground = md_theme_dark_onBackground,
    surface = md_theme_dark_surface,
    surfaceDim = darkSurfaceDim,
    onSurface = md_theme_dark_onSurface,
    surfaceVariant = md_theme_dark_surfaceVariant,
    surfaceContainerLowest = md_theme_dark_surfaceContainerLowest,
    surfaceContainerLow = md_theme_dark_surfaceContainerLow,
    surfaceContainer = md_theme_dark_surfaceContainer,
    surfaceContainerHigh = md_theme_dark_surfaceContainerHigh,
    surfaceContainerHighest = md_theme_dark_surfaceContainerHighest,
    surfaceBright = md_theme_dark_surfaceBright,
    onSurfaceVariant = md_theme_dark_onSurfaceVariant,
    outline = md_theme_dark_outline,
    outlineVariant = md_theme_dark_outline_variant,
    inverseOnSurface = md_theme_dark_inverseOnSurface,
    inverseSurface = md_theme_dark_inverseSurface,
    inversePrimary = md_theme_dark_inversePrimary,
)

private val AmoledThemeColors = DarkThemeColors.copy(
    background = amoled_theme_background,
    surface = amoled_theme_surface,
    surfaceDim = amoledSurfaceDim,
    surfaceContainerLowest = amoled_theme_surfaceContainerLowest,
    surfaceContainerLow = amoled_theme_surfaceContainerLow,
    surfaceContainer = amoled_theme_surfaceContainer,
    surfaceContainerHigh = amoled_theme_surfaceContainerHigh,
    surfaceContainerHighest = amoled_theme_surfaceContainerHighest,
    surfaceVariant = amoled_theme_surfaceVariant,
    outlineVariant = amoled_theme_outline_variant,
)

/** Soft rounded surfaces: 12dp controls, 16dp cards. Cards stay flat and are set apart by tone. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Font for Japanese study text (sentences, passages), wherever the interface font would not carry it. */
val LocalJapaneseFontFamily = compositionLocalOf<FontFamily> { FontFamily.Default }

val MaterialTheme.japaneseFontFamily: FontFamily
    @Composable
    get() = LocalJapaneseFontFamily.current

class ExtraColorsScheme(
    val link: Color,
    val success: Color,
    val pending: Color,
    val due: Color,
    val new: Color
)

val LightExtraColorScheme = ExtraColorsScheme(
    link = lightThemeLinkColor,
    success = lightThemeSuccessColor,
    pending = lightThemePendingColor,
    due = lightThemeDueColor,
    new = lightThemeNewColor
)

val DarkExtraColorScheme = ExtraColorsScheme(
    link = darkThemeLinkColor,
    success = darkThemeSuccessColor,
    pending = darkThemePendingColor,
    due = darkThemeDueColor,
    new = darkThemeNewColor
)

val LocalExtraColors = compositionLocalOf { LightExtraColorScheme }

val MaterialTheme.extraColorScheme: ExtraColorsScheme
    @Composable
    get() = LocalExtraColors.current

@Composable
fun AppTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    useAmoledTheme: Boolean = false,
    orientation: Orientation = Orientation.Portrait,
    useSystemFont: Boolean = false,
    accent: AccentColor = AccentColor.Rose,
    content: @Composable () -> Unit
) {
    val textFont = if (useSystemFont) FontFamily.Default else plusJakartaSans()
    val japaneseFont = if (useSystemFont) FontFamily.Default else notoSansJp()

    val (colors, extraColors) = if (useAmoledTheme) {
        AmoledThemeColors to DarkExtraColorScheme
    } else if (!useDarkTheme) {
        LightThemeColors to LightExtraColorScheme
    } else {
        DarkThemeColors to DarkExtraColorScheme
    }

    val dark = useAmoledTheme || useDarkTheme
    val accented = remember(colors, accent, dark) { colors.withAccent(accent, dark) }

    MaterialTheme(
        colorScheme = accented,
        typography = remember(textFont, japaneseFont) { appTypography(textFont, japaneseFont) },
        shapes = AppShapes,
        content = {
            CompositionLocalProvider(
                LocalExtraColors provides extraColors,
                LocalJapaneseFontFamily provides japaneseFont,
                LocalOrientation provides orientation,
                LocalStrings provides getStrings(),
                LocalTextSelectionColors provides neutralTextSelectionColors()
            ) {
                content()
            }
        }
    )
}

/**
 * The scheme with its accent swapped: the main colour and the roles made from it. Pages, cards
 * and text keep their own tones, so every accent sits on the same warm paper or black.
 */
private fun ColorScheme.withAccent(accent: AccentColor, dark: Boolean): ColorScheme {
    if (accent == AccentColor.Rose) return this
    val main = Color(if (dark) accent.dark else accent.light)
    return copy(
        primary = main,
        onPrimary = if (dark) lerp(main, Color.Black, 0.8f) else Color.White,
        primaryContainer = if (dark) lerp(main, Color.Black, 0.55f) else lerp(main, Color.White, 0.82f),
        onPrimaryContainer = if (dark) lerp(main, Color.White, 0.7f) else lerp(main, Color.Black, 0.7f),
        inversePrimary = Color(if (dark) accent.light else accent.dark)
    )
}

/** The accent's own shade for this page: deep on light, bright on dark. */
@Composable
fun AccentColor.color(): Color =
    Color(if (MaterialTheme.colorScheme.background.luminance() < 0.5f) dark else light)

@Composable
private fun neutralTextSelectionColors() = TextSelectionColors(
    handleColor = MaterialTheme.colorScheme.onSurface,
    backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
)

@Composable
fun ButtonDefaults.neutralButtonColors(): ButtonColors {
    return MaterialTheme.colorScheme.run {
        buttonColors(
            containerColor = surfaceVariant,
            contentColor = onSurfaceVariant
        )
    }
}

@Composable
fun ButtonDefaults.neutralTextButtonColors(): ButtonColors {
    return MaterialTheme.colorScheme.run {
        textButtonColors(
            contentColor = onSurface
        )
    }
}


@Composable
fun TextFieldDefaults.neutralColors(): TextFieldColors = MaterialTheme.colorScheme.run {
    val labelColor = onSurface.copy(alpha = 0.4f)
    colors(
        unfocusedIndicatorColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        unfocusedLabelColor = labelColor,
        focusedLabelColor = labelColor,
        disabledLabelColor = labelColor,
        cursorColor = onSurface
    )
}

@Composable
fun ListItemDefaults.errorColors(): ListItemColors {
    return colors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        headlineColor = MaterialTheme.colorScheme.onErrorContainer,
        supportingColor = MaterialTheme.colorScheme.onErrorContainer,
        leadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
        trailingIconColor = MaterialTheme.colorScheme.onErrorContainer
    )
}

fun snapSizeTransform(): SizeTransform = SizeTransform() { _, _ -> snap() }

fun snapToBiggerSizeTransform(
    snapToSmallerContainerDelay: Int = AnimationConstants.DefaultDurationMillis
): SizeTransform = SizeTransform { initial, target ->
    if (target.width > initial.width || target.height > initial.height) snap()
    else snap(snapToSmallerContainerDelay)
}

fun <S> snapToBiggerContainerCrossfadeTransitionSpec(
    snapToSmallerContainerDelay: Int = AnimationConstants.DefaultDurationMillis
): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
    fadeIn() togetherWith fadeOut() using snapToBiggerSizeTransform(snapToSmallerContainerDelay)
}

/** Plus Jakarta Sans, the interface font: light, regular, semi-bold and bold. */
@Composable
private fun plusJakartaSans(): FontFamily = FontFamily(
    Font(Res.font.jakarta_light, weight = FontWeight.Light),
    Font(Res.font.jakarta, weight = FontWeight.Normal),
    Font(Res.font.jakarta_semi_bold, weight = FontWeight.SemiBold),
    Font(Res.font.jakarta_bold, weight = FontWeight.Bold)
)

/** Bundled Noto Sans JP: one variable font file covering every weight. */
@Composable
private fun notoSansJp(): FontFamily = FontFamily(
    listOf(FontWeight.W300, FontWeight.W400, FontWeight.W500, FontWeight.W700).map {
        Font(Res.font.noto_sans_jp, weight = it)
    }
)
