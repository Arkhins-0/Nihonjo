package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.course.JlptLevel
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.KnownKanji
import com.arkhins.nihonjo.core.course.unmetKanjiParts
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText

/** Course pages keep to a readable column on wide windows. */
val CourseContentMaxWidth = 600.dp

// region Page

/**
 * A pushed course page: back button, a big title with the page's character
 * beside it, then the list.
 */
@Composable
fun CoursePage(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    glyph: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item { CoursePageHeader(title, onBack, subtitle, glyph, actions) }
                content()
            }
        }
    }
}

@Composable
fun CoursePageHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    glyph: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CourseBackButton(onBack)
            Spacer(Modifier.weight(1f))
            actions()
        }
        EditorialHeader(
            title = title,
            glyph = glyph ?: "",
            topPadding = 0.dp
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = EditorialMargin, end = EditorialMargin, bottom = 12.dp)
            )
        }
    }
}

@Composable
fun CourseBackButton(onBack: () -> Unit) {
    Box(
        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onBack),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowBackIosNew,
            contentDescription = "Back",
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun CourseLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

/** A short centred message with one way out, for empty and finished states. */
@Composable
fun CourseMessage(title: String, body: String, action: String, onAction: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            CoursePrimaryButton(action, onAction)
        }
    }
}

// endregion

// region Surfaces and rows

/** Flat card: no shadow, set apart from the page by a slightly lighter tone. */
@Composable
fun CourseCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun CourseSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
    )
}

/** The character that stands for a row, in the accent colour on a soft tile. */
@Composable
fun CourseGlyphTile(glyph: String) {
    Box(
        modifier = Modifier.size(40.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            fontSize = 20.sp,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/** Title in bold, a quieter description under it, and room for something on the right. */
@Composable
fun CourseRow(
    title: String,
    description: String?,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (glyph != null) CourseGlyphTile(glyph)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun CourseLevelBadge(level: JlptLevel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Text(
            text = level.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CourseProgressRow(label: String, done: Int, total: Int) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$done / $total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CourseProgressBar(fraction = if (total == 0) 0f else done.toFloat() / total)
    }
}

@Composable
fun CourseProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

// endregion

// region Controls

@Composable
fun CoursePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** A quieter action than the primary button, in a soft tint of the accent. */
@Composable
fun CourseTonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            contentColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

/** Chips pick up the accent when selected. */
@Composable
fun courseChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
)

@Composable
fun FuriganaToggle(showFurigana: Boolean, onToggle: () -> Unit) {
    FilterChip(
        selected = showFurigana,
        onClick = onToggle,
        label = { Text("Furigana") },
        colors = courseChipColors()
    )
}

enum class ChoiceState { Idle, Selected, Right, Wrong, Dimmed }

/** One answer to pick. After checking, the right one turns green and a wrong pick red. */
@Composable
fun CourseChoice(
    state: ChoiceState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val haptic = rememberHaptic()
    // A wrong pick is felt as well as seen.
    LaunchedEffect(state) { if (state == ChoiceState.Wrong) haptic(Haptic.Reject) }
    val scheme = MaterialTheme.colorScheme
    val success = MaterialTheme.extraColorScheme.success
    val container: Color
    val contentColor: Color
    val border: Color
    when (state) {
        ChoiceState.Idle -> {
            container = scheme.surfaceContainer; contentColor = scheme.onSurface; border = Color.Transparent
        }

        ChoiceState.Selected -> {
            container = scheme.primaryContainer; contentColor = scheme.onPrimaryContainer; border = scheme.primary
        }

        ChoiceState.Right -> {
            container = success.copy(alpha = 0.16f); contentColor = scheme.onSurface; border = success
        }

        ChoiceState.Wrong -> {
            container = scheme.errorContainer; contentColor = scheme.onErrorContainer; border = scheme.error
        }

        ChoiceState.Dimmed -> {
            container = scheme.surfaceContainer
            contentColor = scheme.onSurface.copy(alpha = 0.5f)
            border = Color.Transparent
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .border(1.5.dp, border, MaterialTheme.shapes.small)
            .clickable { haptic(Haptic.Tick); onClick() },
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
            when (state) {
                ChoiceState.Right -> Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = success)
                ChoiceState.Wrong -> Icon(Icons.Rounded.Close, null, Modifier.size(20.dp), tint = scheme.error)
                else -> Unit
            }
        }
    }
}

// endregion

// region Text

/**
 * Course text with its furigana markup shown above the kanji, or dropped.
 * Japanese sentences use the study font; pass [fontFamily] null for English
 * explanations that only quote Japanese.
 */
@Composable
fun CourseJapaneseText(
    markup: String,
    showFurigana: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontFamily: FontFamily? = MaterialTheme.japaneseFontFamily
) {
    val textStyle = if (fontFamily != null) style.copy(fontFamily = fontFamily) else style
    if (showFurigana) {
        val furigana = remember(markup) { parseFuriganaMarkup(markup) }
        // Inside ProvideKnownKanji, readings show only over kanji not met yet: the ones
        // already learned are left for the learner to read.
        val known = LocalKnownKanji.current
        if (known == null) {
            FuriganaText(
                furiganaString = furigana,
                color = color,
                textStyle = textStyle,
                modifier = modifier
            )
        } else {
            FuriganaText(
                furiganaString = furigana,
                color = color,
                annotationColor = Color.Transparent,
                alwaysShownParts = remember(furigana, known) { furigana.unmetKanjiParts(known) },
                textStyle = textStyle,
                modifier = modifier
            )
        }
    } else {
        Text(
            text = remember(markup) { stripFuriganaMarkup(markup) },
            style = textStyle,
            color = color,
            modifier = modifier
        )
    }
}

/**
 * The kanji the learner has met, for course text that shows readings only over the rest.
 * Null (the default, and when no course runs) shows every reading.
 */
val LocalKnownKanji = compositionLocalOf<Set<Char>?> { null }

/** Course text inside [content] shows furigana only over kanji the learner hasn't met yet. */
@Composable
fun ProvideKnownKanji(content: @Composable () -> Unit) {
    val source = koinInject<KnownKanji>()
    val known by produceState<Set<Char>?>(null) { value = source.get() }
    CompositionLocalProvider(LocalKnownKanji provides known, content = content)
}

fun LocalDate.courseFormat(): String {
    val month = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    return "$dayOfMonth ${month[monthNumber - 1]} $year"
}

/** "1 word", "4 words". */
fun countOf(count: Int, noun: String, plural: String = noun + "s"): String =
    "$count " + if (count == 1) noun else plural

fun readingKindLabel(kind: String) = when (kind) {
    "short" -> "Short passage"
    "medium" -> "Medium passage"
    "long" -> "Long passage"
    "notice" -> "Information retrieval"
    "opinion" -> "Author's argument"
    "compare" -> "Comparing two texts"
    else -> kind
}

// endregion
