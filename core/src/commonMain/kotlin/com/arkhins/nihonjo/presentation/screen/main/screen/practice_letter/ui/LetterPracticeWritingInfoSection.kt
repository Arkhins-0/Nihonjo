package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticePrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.arkhins.nihonjo.core.kanji.AncientKanjiForms
import com.arkhins.nihonjo.core.kanji.BookPicture
import com.arkhins.nihonjo.core.kanji.KanjiBookPictures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.app_data.data.CharacterRadical
import com.arkhins.nihonjo.core.app_data.data.formattedFurigana
import com.arkhins.nihonjo.core.app_data.data.withEncodedText
import com.arkhins.nihonjo.core.getUnicodeHex
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.core.speech.speakTextOfReadings
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.PlayPill
import com.arkhins.nihonjo.presentation.common.speakText
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.common.ui.kanji.Kanji
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiReadingsContainer
import com.arkhins.nihonjo.presentation.common.ui.kanji.RadicalKanji
import com.arkhins.nihonjo.presentation.common.ui.kanji.getColoredKanjiStrokes
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWritingProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeExampleWord
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeLayoutConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState
import kotlin.math.min

private const val NoTranslationLayoutPreviewWordsLimit = 5

data class WritingPracticeInfoSectionData(
    val characterData: LetterPracticeItemData.WritingData,
    val isStudyMode: Boolean,
    val revealCharacter: Boolean,
    val layoutConfiguration: LetterPracticeLayoutConfiguration.WritingLayoutConfiguration,
    /** This review is asked as "write from the picture". */
    val fromPicture: Boolean = false
)

@Composable
fun State<LetterPracticeReviewState.Writing>.asInfoSectionState(
    layoutConfiguration: LetterPracticeLayoutConfiguration.WritingLayoutConfiguration
): State<WritingPracticeInfoSectionData> {
    return remember {
        derivedStateOf {
            val currentState = value
            val writerState = currentState.writerState.value
            val revealCharacter = writerState.progress.value !is CharacterWritingProgress.Writing

            when (val configuration = writerState.configuration) {
                CharacterWriterConfiguration.CharacterInput -> {
                    WritingPracticeInfoSectionData(
                        characterData = currentState.itemData,
                        isStudyMode = false,
                        revealCharacter = revealCharacter,
                        layoutConfiguration = layoutConfiguration,
                        fromPicture = currentState.fromPicture
                    )
                }

                is CharacterWriterConfiguration.StrokeInput -> {
                    WritingPracticeInfoSectionData(
                        characterData = currentState.itemData,
                        isStudyMode = configuration.isStudyMode,
                        revealCharacter = revealCharacter,
                        layoutConfiguration = layoutConfiguration,
                        fromPicture = currentState.fromPicture && !configuration.isStudyMode
                    )
                }
            }
        }
    }
}

private val MaxTransitionSlideDistance = 200.dp

@Composable
fun LetterPracticeWritingInfoSection(
    state: State<WritingPracticeInfoSectionData>,
    onExpressionsClick: () -> Unit,
    onExpressionSectionCoordinatesUpdate: (LayoutCoordinates?) -> Unit,
    speakKana: (KanaReading) -> Unit,
    extraBottomPaddingState: State<Dp> = rememberUpdatedState(0.dp),
    modifier: Modifier = Modifier,
) {

    val transition = updateTransition(
        targetState = state.value,
        label = "Content Change Transition"
    )

    val density = LocalDensity.current

    transition.AnimatedContent(
        contentKey = { it.characterData.character to it.isStudyMode },
        modifier = modifier,
        transitionSpec = {
            val enterTransition = slideInHorizontally {
                min(it / 3, with(density) { MaxTransitionSlideDistance.roundToPx() })
            } + fadeIn()
            val exitTransition = slideOutHorizontally {
                -min(it / 3, with(density) { MaxTransitionSlideDistance.roundToPx() })
            } + fadeOut()
            enterTransition togetherWith exitTransition using SizeTransform(clip = false)
        }
    ) { currentSectionData ->

        val scrollStateResetKey = currentSectionData.run { characterData.character to isStudyMode }
        val scrollState = remember(scrollStateResetKey) { ScrollState(0) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = EditorialMargin, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // Write from the picture: the picture the kanji was learned with (a book's, else its
            // oldest written form), for the reviews asked that way and the kanji that have one.
            val character = currentSectionData.characterData.character
            val picture by produceState<BookPicture?>(null, character, currentSectionData.fromPicture) {
                value = if (currentSectionData.fromPicture && !currentSectionData.layoutConfiguration.noTranslationsLayout &&
                    currentSectionData.characterData is LetterPracticeItemData.KanjiWritingData
                ) KanjiBookPictures.of(character).firstOrNull() ?: AncientKanjiForms.of(character)
                else null
            }

            PracticePrompt(
                when (currentSectionData.characterData) {
                    is LetterPracticeItemData.KanaWritingData ->
                        if (currentSectionData.isStudyMode) "Learn this kana" else "Write the kana"

                    is LetterPracticeItemData.KanjiWritingData -> when {
                        currentSectionData.isStudyMode -> "Learn this kanji"
                        picture != null -> "Write it from the picture"
                        else -> "Write the kanji"
                    }
                }
            )

            when (currentSectionData.characterData) {
                is LetterPracticeItemData.KanaWritingData -> {
                    val autoPlay = currentSectionData.layoutConfiguration.kanaAutoPlay
                    KanaDetails(
                        details = currentSectionData.characterData,
                        isStudyMode = currentSectionData.isStudyMode,
                        autoPlay = autoPlay,
                        toggleAutoPlay = { autoPlay.value = autoPlay.value.not() },
                        speakKana = speakKana
                    )
                }

                is LetterPracticeItemData.KanjiWritingData -> {
                    val highlightRadicals = currentSectionData.layoutConfiguration.radicalsHighlight
                    KanjiDetails(
                        details = currentSectionData.characterData,
                        isStudyMode = currentSectionData.isStudyMode,
                        noTranslationsLayout = currentSectionData.layoutConfiguration.noTranslationsLayout,
                        shouldHighlightRadicals = highlightRadicals,
                        toggleRadicalsHighlight = {
                            highlightRadicals.value = highlightRadicals.value.not()
                        },
                        picture = picture
                    )
                }
            }

            val examples = currentSectionData.characterData.examples

            if (examples.total != 0) {
                ExpressionsSection(
                    letter = currentSectionData.characterData.character,
                    reveal = state.value.run { revealCharacter || isStudyMode },
                    totalExamplesCount = examples.total,
                    examples = examples.list.value,
                    isNoTranslationLayout = currentSectionData.layoutConfiguration.noTranslationsLayout,
                    onClick = onExpressionsClick,
                    modifier = Modifier.onGloballyPositioned {
                        if (state.value == currentSectionData)
                            onExpressionSectionCoordinatesUpdate(it)
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    if (state.value == currentSectionData)
                        onExpressionSectionCoordinatesUpdate(null)
                }
            }

            Spacer(modifier = Modifier.height(extraBottomPaddingState.value))

        }

    }

}

@Composable
private fun ColumnScope.KanaDetails(
    details: LetterPracticeItemData.KanaWritingData,
    isStudyMode: Boolean,
    autoPlay: State<Boolean>,
    toggleAutoPlay: () -> Unit,
    speakKana: (KanaReading) -> Unit
) {

    if (isStudyMode) {
        Kanji(
            strokes = details.strokes,
            modifier = Modifier.size(80.dp).align(Alignment.CenterHorizontally)
        )
    }

    LetterPracticeKanaInfo(
        kanaSystem = details.kanaSystem,
        reading = details.reading,
        modifier = Modifier.align(Alignment.CenterHorizontally)
    )

    KanaVoiceMenu(
        autoPlayEnabled = autoPlay,
        clickable = true,
        onAutoPlayToggleClick = toggleAutoPlay,
        onSpeakClick = { speakKana(details.reading) }
    )

}

@Composable
private fun ColumnScope.KanjiDetails(
    details: LetterPracticeItemData.KanjiWritingData,
    isStudyMode: Boolean,
    noTranslationsLayout: Boolean,
    shouldHighlightRadicals: State<Boolean>,
    toggleRadicalsHighlight: () -> Unit,
    /** Write from the picture: shown beside the meaning while the kanji is being written. */
    picture: BookPicture? = null,
) {

    when {
        noTranslationsLayout -> {

            if (isStudyMode) {
                AnimatedKanjiSection(
                    strokes = details.strokes,
                    radicals = details.radicals,
                    shouldHighlightRadicals = shouldHighlightRadicals,
                    toggleRadicalsHighlight = toggleRadicalsHighlight,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

        }

        else -> {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                if (isStudyMode) {
                    AnimatedKanjiSection(
                        strokes = details.strokes,
                        radicals = details.radicals,
                        shouldHighlightRadicals = shouldHighlightRadicals,
                        toggleRadicalsHighlight = toggleRadicalsHighlight
                    )
                } else if (picture != null) {
                    BookPictureImage(picture, details.character, Modifier.weight(1f))
                }

                KanjiMeanings(
                    meanings = details.meanings,
                    modifier = if (picture != null && !isStudyMode) Modifier.weight(1f).align(Alignment.CenterVertically)
                    else Modifier.weight(1f)
                )

            }
            // The picture's own line, in English only: the Japanese under it would show the kanji.
            if (!isStudyMode && picture != null) {
                picture.hint?.lines()?.firstOrNull { it.isNotBlank() }
                    ?.takeUnless { details.character in it }
                    ?.let { BookDescription(it, StudyTint.Accent) }
            }
        }
    }

    KanjiReadingsContainer(
        on = details.on,
        kun = details.kun,
        modifier = Modifier.fillMaxWidth()
    )

    PlayPill(
        text = remember(details) { speakTextOfReadings(details.on, details.kun) },
        label = "Hear the readings"
    )

    if (details.variants != null) {

        KanjiVariantsRow(details.variants)

        val unicodeHex = details.character.first().getUnicodeHex()
        Text(text = resolveString { letterPractice.unicodeTitle(unicodeHex) })

        Text(text = resolveString { letterPractice.strokeCountTitle(details.strokes.size) })

    }

}

@Composable
private fun AnimatedKanjiSection(
    strokes: List<Path>,
    radicals: List<CharacterRadical>,
    shouldHighlightRadicals: State<Boolean>,
    toggleRadicalsHighlight: () -> Unit,
    modifier: Modifier = Modifier
) {

    val radicalsTransition = updateTransition(
        targetState = shouldHighlightRadicals.value,
        label = "Radical highlight transition"
    )

    radicalsTransition.AnimatedContent(
        modifier = modifier
            .size(84.dp)
            .plainCard(RoundedCornerShape(26.dp))
            .clickable(onClick = toggleRadicalsHighlight)
            .padding(6.dp),
        transitionSpec = { fadeIn() togetherWith fadeOut() }
    ) { shouldHighlight ->

        when (shouldHighlight) {
            true -> RadicalKanji(
                strokes = getColoredKanjiStrokes(
                    strokes = strokes,
                    radicalToStrokeRangeList = radicals.map {
                        val radicalStrokeRange =
                            it.startPosition until (it.startPosition + it.strokesCount)
                        it.radical to radicalStrokeRange
                    }
                ),
                modifier = Modifier.fillMaxSize()
            )

            false -> Kanji(
                strokes = strokes,
                modifier = Modifier.fillMaxSize()
            )
        }

    }

}

@Composable
private fun KanjiMeanings(
    meanings: List<String>,
    modifier: Modifier = Modifier
) {

    if (meanings.isNotEmpty()) {
        Text(
            text = meanings.withoutDictionaryNotes().joinToString(", "),
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = modifier
        )
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpressionsSection(
    letter: String,
    reveal: Boolean,
    totalExamplesCount: Int,
    examples: List<LetterPracticeExampleWord>,
    isNoTranslationLayout: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .plainCard(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 14.dp)
    ) {
        // The examples in the word blue, as everywhere words are listed.
        val wordColor = StudyTint.Words.color

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlyphTile("例", StudyTint.Words.block, 28.dp, fontSize = 14.sp)
            Text(
                text = "EXAMPLES",
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 1.4.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = totalExamplesCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        Row(verticalAlignment = Alignment.Bottom) {

            FlowRow(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 16.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                maxLines = 1
            ) {
                if (isNoTranslationLayout) {
                    examples.take(NoTranslationLayoutPreviewWordsLimit).forEach { exampleWord ->
                        when {
                            exampleWord.romaji != null -> Text(exampleWord.romaji)
                            else -> {
                                val string = exampleWord.word.reading.formattedFurigana()
                                    .let { if (reveal) it else it.withEncodedText(letter) }
                                FuriganaText(string)
                            }
                        }
                    }
                } else {
                    WritingPracticeVocabHeadline(
                        word = examples.first(),
                        reveal = reveal,
                        letter = letter
                    )
                }

            }

            // The first example can be heard without opening the list.
            examples.firstOrNull()?.takeIf { it.romaji == null }?.let { first ->
                PlayButton(
                    text = remember(first) { first.word.speakText() },
                    tint = wordColor,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            IconButton(
                onClick = onClick,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, "Show all examples", tint = wordColor)
            }

        }

    }

}
