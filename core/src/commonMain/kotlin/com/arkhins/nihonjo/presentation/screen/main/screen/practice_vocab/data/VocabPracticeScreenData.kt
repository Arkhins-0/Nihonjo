package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationCard
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import kotlin.time.Duration

@Serializable
data class VocabPracticeScreenConfiguration(
    val cards: List<Card>,
    val practiceType: ScreenVocabPracticeType,
    /** Skip the options page (card count, shuffle) and begin: the course has already picked the day's cards. */
    val startAtOnce: Boolean = false,
    /** Learn cards again, as a refresher: each is taught first and their review schedule isn't changed. */
    val relearn: Boolean = false
) {

    @Serializable
    data class Card(
        val cardId: Long,
        val deckId: Long
    ) : PracticeConfigurationCard

}

data class VocabPracticeCardConfigurationData(
    val cardId: Long,
    val deckId: Long,
    val srsCardKey: SrsCardKey,
    val isNew: Boolean
)

sealed interface VocabPracticeConfiguration {

    data class Flashcard(
        val translationInFront: MutableState<Boolean>
    ) : VocabPracticeConfiguration

    data class ReadingPicker(
        val showMeaning: MutableState<Boolean>
    ) : VocabPracticeConfiguration

    data class Writing(
        val showKanaReading: MutableState<Boolean>
    ) : VocabPracticeConfiguration

}

sealed interface VocabReviewState {

    val meaning: String
    val vocabReference: InfoScreenData.Vocab

    interface Flashcard : VocabReviewState {
        val reading: FuriganaString
        val noFuriganaReading: FuriganaString
        val exampleSentence: VocabExampleSentence?
        val showMeaningInFront: Boolean
        val showAnswer: State<Boolean>
        /** A new word being taught: everything is shown and "Got it" moves on; no grade yet. */
        val isLesson: Boolean
        /** Parts of [reading] holding a kanji not met yet: their furigana shows on the question too. */
        val readingHelp: Set<Int>
        /**
         * What each kanji of the word means, in order and repeats included (日曜日 is sun,
         * weekday, day), shown under its tile in a lesson; empty where it has none.
         */
        val kanjiMeanings: List<String>
        /**
         * A course word whose kanji aren't all met yet is shown in kana ([reading] is its kana):
         * this is how it is written, and it is learned so once its kanji are. Null otherwise.
         */
        val writtenLater: String?
        /** Taught in kana before, its kanji are all met now: its lesson teaches it again with them. */
        val withKanjiAgain: Boolean
    }

    interface Reading : VocabReviewState {
        val questionCharacter: String
        val showMeaning: Boolean
        val displayReading: State<FuriganaString>
        val answers: List<String>
        val correctAnswer: String
        val selectedAnswer: State<SelectedReadingAnswer?>

        /** The kana and the meaning are shown and the word's kanji is picked, not its reading. */
        val pickKanji: Boolean

        /** With [pickKanji]: the word is only said aloud, its kana and meaning come after the pick. */
        val heard: Boolean

        /** Fill the chat: the sentence the word is missing from; the word is picked to fill it. */
        val chat: VocabChatGap?
    }

    interface Writing : VocabReviewState {
        val charactersData: List<VocabCharacterWritingData>
        val selected: MutableState<VocabCharacterWritingData>
        val kanaReading: String
        val showKanaReading: Boolean
    }

}

sealed interface VocabCharacterWritingData {

    val character: String

    data class NoStrokes(
        override val character: String
    ) : VocabCharacterWritingData

    data class WithStrokes(
        override val character: String,
        val writerState: CharacterWriterState
    ) : VocabCharacterWritingData

}

/** A sentence with the word taken out ([question]), whole again once the word is picked ([full]). */
data class VocabChatGap(
    val question: FuriganaString,
    val full: FuriganaString,
    /** [full] all in kana, for reading it aloud. */
    val reading: String,
    val translation: String
)

data class SelectedReadingAnswer(
    val selected: String,
    val correct: String
) {
    val isCorrect = selected == correct
}

data class VocabExampleSentence(
    val text: String,
    val furigana: FuriganaString,
    val translation: String,
    /** Parts of [furigana] holding a kanji not met yet: their reading shows on the question too. */
    val help: Set<Int> = emptySet()
)

data class VocabPracticeReviewState(
    val progress: PracticeQueueProgress,
    val reviewState: VocabReviewState,
    val answers: PracticeAnswers
)

data class VocabSummaryItem(
    val reading: FuriganaString,
    val vocabReference: InfoScreenData.Vocab,
    override val totalReviews: Deferred<Int>,
    override val nextInterval: Duration
) : PracticeSummaryItem
