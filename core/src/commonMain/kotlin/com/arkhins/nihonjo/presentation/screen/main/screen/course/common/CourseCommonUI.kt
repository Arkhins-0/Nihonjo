package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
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
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.arkhins.nihonjo.core.course.unmetKanjiAsKana
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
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
    /** For a page that scrolls itself to a part, like a passage's questions. */
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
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
    // The press area stays 64dp; what shows is a small rounded tile with the arrow.
    Box(
        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onBack),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(plainCardColor()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ArrowBackIosNew,
                contentDescription = "Back",
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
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

/** Flat card: no shadow and no line, set apart from the page by a step of tone. */
@Composable
fun CourseCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    /** A soft background and edge in this colour; plain when null. */
    tint: StudyTint? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = tint?.soft ?: plainCardColor()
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

/**
 * The character that stands for a row, on a soft tile: in the part's colour when given a
 * [tint] (grammar amber, reading green), in the accent colour otherwise.
 */
@Composable
fun CourseGlyphTile(glyph: String, tint: StudyTint? = null) {
    Box(
        modifier = Modifier.size(40.dp)
            .background(tint?.soft ?: MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        // Two kana (じゃ, どれ) at the single-glyph size overflow the tile and get cut, so they shrink.
        Text(
            text = glyph,
            fontSize = if (glyph.length > 1) 15.sp else 20.sp,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            color = tint?.color ?: MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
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
    /** The colour of the glyph tile: the part the row belongs to. */
    tint: StudyTint? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier.fillMaxWidth()
            .then(
                if (tint != null) Modifier.padding(vertical = 4.dp).tintCard(tint.color, shape)
                else Modifier
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = if (tint != null) 12.dp else 16.dp, vertical = if (tint != null) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (glyph != null) {
            if (tint != null) {
                Box(
                    modifier = Modifier.size(44.dp).background(tint.block, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = glyph,
                        fontSize = if (glyph.length > 1) 15.sp else 20.sp,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else CourseGlyphTile(glyph, tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = if (tint != null) FontWeight.Bold else null)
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

/** The level as a small badge; [tinted] gives it the level's own colour (N5 green, N4 blue…). */
@Composable
fun CourseLevelBadge(level: JlptLevel, modifier: Modifier = Modifier, tinted: Boolean = false) {
    Surface(
        modifier = modifier,
        shape = if (tinted) CircleShape else RoundedCornerShape(8.dp),
        color = if (tinted) levelTint(level.label).block else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (tinted) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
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
fun CourseProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color? = null) {
    Box(
        modifier = modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape)
                .background(color ?: MaterialTheme.colorScheme.primary)
        )
    }
}

// endregion

// region Controls

/** The page's main action; [color] fills it in a part's colour (grammar amber, reading green). */
@Composable
fun CoursePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = if (color != null) ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White)
        else ButtonDefaults.buttonColors(),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** A quieter action than the primary button, in a soft tint of the accent. */
@Composable
fun CourseTonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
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
fun courseChipColors(tint: StudyTint? = null): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = tint?.soft ?: MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = tint?.color ?: MaterialTheme.colorScheme.onPrimaryContainer
)

/** A level's chip: picked, it is filled in the level's own colour. */
@Composable
fun levelChipColors(level: JlptLevel): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = levelTint(level.label).color,
    selectedLabelColor = Color.White
)

/** The furigana switch; with a [tint] it is on in the page's colour. */
@Composable
fun FuriganaToggle(showFurigana: Boolean, tint: StudyTint? = null, onToggle: () -> Unit) {
    FilterChip(
        selected = showFurigana,
        onClick = onToggle,
        label = { Text("Furigana") },
        colors = if (tint == null) courseChipColors() else FilterChipDefaults.filterChipColors(
            selectedContainerColor = tint.soft,
            selectedLabelColor = tint.color
        )
    )
}

enum class ChoiceState { Idle, Selected, Right, Wrong, Dimmed }

/** The colours of an answer in each state. */
data class CourseChoiceColors(val container: Color, val content: Color, val border: Color)

/**
 * An answer's colours: picked in the page's [tint] (the accent when none), right in the
 * sentences green, wrong in the "Again" red, the rest faded.
 */
@Composable
fun courseChoiceColors(state: ChoiceState, tint: StudyTint? = null, colourful: Boolean = false): CourseChoiceColors {
    val scheme = MaterialTheme.colorScheme
    val right = StudyTint.Sentences
    return when (state) {
        ChoiceState.Idle -> if (colourful && tint != null) {
            CourseChoiceColors(tint.soft, scheme.onSurface, Color.Transparent)
        } else CourseChoiceColors(plainCardColor(), scheme.onSurface, Color.Transparent)

        ChoiceState.Selected -> if (tint != null && colourful) {
            CourseChoiceColors(tint.color.copy(alpha = 0.3f).compositeOver(scheme.surface), scheme.onSurface, tint.color)
        } else if (tint != null) CourseChoiceColors(tint.soft, tint.color, tint.color)
        else CourseChoiceColors(scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary)

        ChoiceState.Right -> CourseChoiceColors(right.soft, scheme.onSurface, right.color)

        ChoiceState.Wrong -> CourseChoiceColors(
            WrongRed.copy(alpha = 0.13f).compositeOver(scheme.surface), WrongRed, WrongRed
        )

        ChoiceState.Dimmed -> CourseChoiceColors(plainCardColor(), scheme.onSurface.copy(alpha = 0.5f), Color.Transparent)
    }
}

/** The red of a wrong answer, the same as the "Again" button's. */
val WrongRed = Color(0xFFE5484D)

/** One answer to pick. After checking, the right one turns green and a wrong pick red. */
@Composable
fun CourseChoice(
    state: ChoiceState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The page's colour for a picked answer. */
    tint: StudyTint? = null,
    /** Each answer in its [tint] before picking too, not only once picked. */
    colourful: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val haptic = rememberHaptic()
    // A wrong pick is felt as well as seen.
    LaunchedEffect(state) { if (state == ChoiceState.Wrong) haptic(Haptic.Reject) }
    val colors = courseChoiceColors(state, tint, colourful)
    Surface(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.5.dp, colors.border, RoundedCornerShape(20.dp))
            .clickable { haptic(Haptic.Tick); onClick() },
        shape = RoundedCornerShape(20.dp),
        color = colors.container,
        contentColor = colors.content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
            when (state) {
                ChoiceState.Right -> Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = StudyTint.Sentences.color)
                ChoiceState.Wrong -> Icon(Icons.Rounded.Close, null, Modifier.size(20.dp), tint = WrongRed)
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
    // Inside ProvideKnownKanji, a word with a kanji not learned yet is written in kana: the
    // course shows only kanji it has taught.
    val met = LocalMetKanji.current
    val furigana = remember(markup, met) { parseFuriganaMarkup(markup).unmetKanjiAsKana(met) }
    if (showFurigana) {
        // Readings show over the kanji left on the page, unless the learner turned them off
        // everywhere (see ProvideKnownKanji).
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
            text = remember(furigana) { furigana.compounds.joinToString("") { it.text } },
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

/**
 * The kanji the course has taught, whatever the furigana setting: a word with any other kanji is
 * written in kana. Null (the default, and when no course runs) leaves the text as written.
 */
val LocalMetKanji = compositionLocalOf<Set<Char>?> { null }

/**
 * Course text inside [content] shows furigana as You › Look › Readings over kanji says: over the
 * kanji on the page, or over none (the room for them is kept, so the per-page furigana switch
 * still lines up).
 *
 * "Learned kanji" (the default) shows them too. A word with a kanji not learned yet is already written in kana
 * here ([LocalMetKanji]), so the kanji left on the page are all learned ones; hiding their
 * readings as well left course text with no reading anywhere and the page's switch doing nothing.
 * Knowing a kanji is not knowing how it is read in each word, so the readings stay until the
 * learner switches them off on the page. "Every kanji" writes those words in kanji as well.
 */
@Composable
fun ProvideKnownKanji(content: @Composable () -> Unit) {
    val source = koinInject<KnownKanji>()
    val preferences = koinInject<PreferencesContract.AppPreferences>()
    val kanji by produceState<Pair<Set<Char>?, Set<Char>?>>(null to null) {
        val met = source.get()
        value = when (preferences.furiganaMode.get()) {
            // Every word in its kanji, each with its reading.
            "always" -> null to null
            "never" -> met to EveryKanji
            else -> met to null
        }
    }
    CompositionLocalProvider(
        LocalMetKanji provides kanji.first,
        LocalKnownKanji provides kanji.second,
        content = content
    )
}

/** "Known" for every kanji: no reading is shown. Only asked whether it holds a kanji. */
private object EveryKanji : AbstractSet<Char>() {
    override val size: Int get() = 0
    override fun contains(element: Char): Boolean = true
    override fun iterator(): Iterator<Char> = emptyList<Char>().iterator()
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
    "text-grammar" -> "Text grammar"
    else -> kind
}

// endregion
