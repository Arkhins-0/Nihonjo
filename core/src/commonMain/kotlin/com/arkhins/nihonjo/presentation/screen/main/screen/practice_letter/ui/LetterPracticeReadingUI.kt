package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import androidx.compose.foundation.layout.Box
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.formattedVocabDefinition
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.presentation.common.FuriganaWordHeadline
import com.arkhins.nihonjo.presentation.common.JapaneseWordUI
import com.arkhins.nihonjo.presentation.common.speakText
import com.arkhins.nihonjo.presentation.common.PaginateableState
import com.arkhins.nihonjo.presentation.common.PaginationLoadLaunchedEffect
import com.arkhins.nihonjo.presentation.common.collectAsState
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.Dimens
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.common.ui.TinyCircularProgressBar
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.swipeToAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.FlashcardPracticeAnswerButtonsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.LetterPracticeScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeExampleWord
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState

@Composable
fun LetterPracticeReadingUI(
    reviewState: LetterPracticeReviewState.Reading,
    onNextClick: (PracticeAnswer) -> Unit,
    onLessonDoneClick: () -> Unit,
    speakKana: (KanaReading) -> Unit,
    onWordClick: (JapaneseWord) -> Unit
) {

    var wordToAddToVocabDeck by remember { mutableStateOf<JapaneseWord?>(null) }
    wordToAddToVocabDeck?.let {
        SaveWordDialog(
            word = it,
            onDismissRequest = { wordToAddToVocabDeck = null }
        )
    }

    // A new character is taught in steps the learner swipes up through.
    if (reviewState.isLesson) {
        LetterPracticeLessonUI(
            data = reviewState.itemData,
            kanaAutoPlay = reviewState.layout.kanaAutoPlay,
            examples = reviewState.itemData.examples.collectAsState(),
            speakKana = speakKana,
            onWordClick = onWordClick,
            addWordToDeck = { wordToAddToVocabDeck = it },
            onLessonDoneClick = onLessonDoneClick
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {

        val listState = rememberSaveable(
            reviewState.itemData.character,
            saver = LazyListState.Saver
        ) { LazyListState(0) }

        val examples = reviewState.itemData.examples.collectAsState()

        PaginationLoadLaunchedEffect(
            listState = listState,
            prefetchDistance = LetterPracticeScreenContract.EXAMPLES_PRELOAD_DISTANCE
        ) { examples.loadMore() }

        if (LocalOrientation.current == Orientation.Portrait) {

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Once the answer is shown: swipe left for Again, right for Good.
                    .swipeToAnswer(
                        enabled = reviewState.revealed.value,
                        onAgain = { onNextClick(reviewState.answers.again) },
                        onGood = { onNextClick(reviewState.answers.good) }
                    ),
                state = listState
            ) {
                item {
                    LetterPracticeReadingInfoSection(
                        state = reviewState,
                        speakKana = speakKana,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)
                    )
                }
                // Spotting the twin, the examples would show the kanji: they wait for the answer.
                if (reviewState.twins.isEmpty() || reviewState.revealed.value) addWordItems(
                    examples = examples,
                    revealed = reviewState.revealed,
                    onWordClick = onWordClick,
                    addWordToDeck = { wordToAddToVocabDeck = it }
                )
            }
        } else {

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {

                LetterPracticeReadingInfoSection(
                    state = reviewState,
                    speakKana = speakKana,
                    modifier = Modifier.weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 20.dp)
                )

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    state = listState
                ) {
                    if (reviewState.twins.isEmpty() || reviewState.revealed.value) addWordItems(
                        examples = examples,
                        revealed = reviewState.revealed,
                        onWordClick = onWordClick
                    ) { wordToAddToVocabDeck = it }
                }

            }

        }

        FlashcardPracticeAnswerButtonsRow(
            answers = reviewState.answers,
            showAnswer = reviewState.revealed,
            onRevealAnswerClick = { reviewState.revealed.value = true },
            onAnswerClick = onNextClick,
            // Back to the question, to test yourself again; only the grade picked counts.
            onHideAnswerClick = { reviewState.revealed.value = false }
        )

    }


}


@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.addWordItems(
    examples: PaginateableState<LetterPracticeExampleWord>,
    revealed: MutableState<Boolean>,
    onWordClick: (JapaneseWord) -> Unit,
    addWordToDeck: (JapaneseWord) -> Unit
) {

    stickyHeader {

        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            EditorialSection(
                english = "Examples · ${examples.total}",
                japanese = "例"
            )
        }

    }

    itemsIndexed(examples.list) { index, word ->
        JapaneseWordUI(
            index = index,
            headline = { VocabExampleHeader(word, revealed.value) },
            onClick = { onWordClick(word.word) }.takeIf { revealed.value },
            addWordToVocabDeckClick = { addWordToDeck(word.word) }.takeIf { revealed.value },
            // Hearing the word would give its reading away, so it waits for the answer.
            speakText = remember(word) { word.word.speakText() }.takeIf { revealed.value }
        )
    }

    if (examples.canLoadMore) item {
        TinyCircularProgressBar(
            strokeWidth = Dimens.SpacingTiny,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth()
                .padding(vertical = Dimens.SpacingMid)
                .size(Dimens.IconSmall)
        )
    }

    item { Spacer(modifier = Modifier.height(20.dp)) }

}

@Composable
private fun VocabExampleHeader(
    word: LetterPracticeExampleWord,
    revealed: Boolean
) {
    when {
        revealed && word.romaji != null -> {
            Text(
                text = formattedVocabDefinition(word.romaji, word.word.combinedGlossary())
            )
        }

        revealed && word.romaji == null -> {
            FuriganaWordHeadline(
                reading = word.word.reading,
                glossary = word.word.combinedGlossary()
            )
        }

        word.romaji != null -> {
            Text(word.romaji)
        }

        else -> {
            val reading = word.word.reading.run { kanjiReading ?: kanaReading }
            Text(reading)
        }
    }
}
