package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Path
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.app_data.data.CharacterRadical
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesLetterPracticeWritingInputMode
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesWritingHintMode
import com.arkhins.nihonjo.presentation.common.Paginateable
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DisplayableEnum
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationCard
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationCardsSelectorState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.LetterPracticeCardConfigurationData

@Serializable
data class LetterPracticeScreenConfiguration(
    val practiceType: ScreenLetterPracticeType,
    val cards: List<Card>,
    /** Skip the options page (card count, shuffle) and begin: the course has already picked the day's cards. */
    val startAtOnce: Boolean = false,
    /** Learn cards again, as a refresher: each is taught first and their review schedule isn't changed. */
    val relearn: Boolean = false
) {

    @Serializable
    data class Card(
        val letter: String,
        val deckId: Long
    ) : PracticeConfigurationCard

}

sealed interface LetterPracticeConfiguration {

    val practiceType: ScreenLetterPracticeType
    val selectorState: PracticeConfigurationCardsSelectorState
    val unfilteredResultCardsList: State<List<LetterPracticeCardConfigurationData>>

    data class Writing(
        override val selectorState: PracticeConfigurationCardsSelectorState,
        override val unfilteredResultCardsList: State<List<LetterPracticeCardConfigurationData>>,
        val hintMode: MutableState<WritingPracticeHintMode>,
        val inputMode: MutableState<WritingPracticeInputMode>,
        val useRomajiForKanaWords: MutableState<Boolean>,
        val noTranslationsLayout: MutableState<Boolean>,
        val leftHandedMode: MutableState<Boolean>,
        val altStrokeEvaluatorEnabled: MutableState<Boolean>,
    ) : LetterPracticeConfiguration {
        override val practiceType: ScreenLetterPracticeType = ScreenLetterPracticeType.Writing
    }

    data class Reading(
        override val selectorState: PracticeConfigurationCardsSelectorState,
        override val unfilteredResultCardsList: State<List<LetterPracticeCardConfigurationData>>,
        val useRomajiForKanaWords: MutableState<Boolean>
    ) : LetterPracticeConfiguration {
        override val practiceType: ScreenLetterPracticeType = ScreenLetterPracticeType.Reading
    }

}

sealed interface LetterPracticeLayoutConfiguration {

    val kanaAutoPlay: MutableState<Boolean>

    data class WritingLayoutConfiguration(
        val noTranslationsLayout: Boolean,
        val radicalsHighlight: MutableState<Boolean>,
        override val kanaAutoPlay: MutableState<Boolean>,
        val leftHandedMode: Boolean
    ) : LetterPracticeLayoutConfiguration

    data class ReadingLayoutConfiguration(
        override val kanaAutoPlay: MutableState<Boolean>
    ) : LetterPracticeLayoutConfiguration

}


sealed interface LetterPracticeReviewState {

    val layout: LetterPracticeLayoutConfiguration
    val itemData: LetterPracticeItemData

    data class Writing(
        override val layout: LetterPracticeLayoutConfiguration.WritingLayoutConfiguration,
        override val itemData: LetterPracticeItemData.WritingData,
        val answers: PracticeAnswers,
        val studyWriterState: CharacterWriterState?,
        val reviewWriterState: CharacterWriterState,
        /** A new character: taught in steps (meet it, its readings, its words) before it is written. */
        val isLesson: Boolean = false,
        /**
         * "Write from the picture": this review shows the kanji's picture, where it has one, beside
         * its meaning, so the kanji is recalled from the picture it was learned with.
         */
        val fromPicture: Boolean = false
    ) : LetterPracticeReviewState {
        val lessonPending = mutableStateOf(isLesson)
        val isStudyMode = mutableStateOf(value = studyWriterState != null)
        val writerState: State<CharacterWriterState> = derivedStateOf {
            if (isStudyMode.value) studyWriterState!! else reviewWriterState
        }
    }

    data class Reading(
        override val layout: LetterPracticeLayoutConfiguration.ReadingLayoutConfiguration,
        override val itemData: LetterPracticeItemData.ReadingData,
        val answers: PracticeAnswers,
        val revealed: MutableState<Boolean> = mutableStateOf(false),
        /** A new character being taught: everything is shown and "Got it" moves on; no grade yet. */
        val isLesson: Boolean = false,
        /**
         * "Spot the twin": the kanji and the ones it is mixed up with, in a mixed order. When not
         * empty the card asks the other way round: the meaning and readings show, and the kanji is
         * picked among these. It is graded with the same four buttons.
         */
        val twins: List<String> = emptyList()
    ) : LetterPracticeReviewState

}

enum class WritingPracticeHintMode(
    override val titleResolver: StringResolveScope<String>,
    val repoType: PreferencesWritingHintMode
) : DisplayableEnum {
    OnlyNew(
        titleResolver = { letterPractice.hintStrokeNewOnlyMode },
        repoType = PreferencesWritingHintMode.OnlyNew
    ),
    All(
        titleResolver = { letterPractice.hintStrokeAllMode },
        repoType = PreferencesWritingHintMode.All
    ),
    None(
        titleResolver = { letterPractice.hintStrokeNoneMode },
        repoType = PreferencesWritingHintMode.None
    )
}

fun PreferencesWritingHintMode.toScreenType(): WritingPracticeHintMode =
    WritingPracticeHintMode.entries.first { it.repoType == this }

enum class WritingPracticeInputMode(
    override val titleResolver: StringResolveScope<String>,
    val repoType: PreferencesLetterPracticeWritingInputMode
) : DisplayableEnum {
    Stroke(
        titleResolver = { letterPractice.inputModeStroke },
        repoType = PreferencesLetterPracticeWritingInputMode.Stroke
    ),
    Character(
        titleResolver = { letterPractice.inputModeCharacter },
        repoType = PreferencesLetterPracticeWritingInputMode.Character
    )
}

fun PreferencesLetterPracticeWritingInputMode.toScreenType(): WritingPracticeInputMode =
    WritingPracticeInputMode.entries.first { it.repoType == this }

interface LetterPracticeItemData {

    interface KanaData : LetterPracticeItemData {
        val kanaSystem: CharacterClassification.Kana
        val reading: KanaReading
    }

    interface KanjiData : LetterPracticeItemData {
        val radicals: List<CharacterRadical>
        val on: List<String>
        val kun: List<String>
        val meanings: List<String>
        val variants: String?
    }

    sealed interface WritingData : LetterPracticeItemData {
        val strokes: List<Path>
    }

    sealed interface ReadingData : LetterPracticeItemData {
        /** For the stroke order shown when the character is taught. */
        val strokes: List<Path>
    }

    val character: String
    val examples: Paginateable<LetterPracticeExampleWord>

    data class KanaWritingData(
        override val character: String,
        override val strokes: List<Path>,
        override val examples: Paginateable<LetterPracticeExampleWord>,
        override val kanaSystem: CharacterClassification.Kana,
        override val reading: KanaReading
    ) : WritingData, KanaData

    data class KanaReadingData(
        override val character: String,
        override val strokes: List<Path>,
        override val examples: Paginateable<LetterPracticeExampleWord>,
        override val kanaSystem: CharacterClassification.Kana,
        override val reading: KanaReading
    ) : ReadingData, KanaData

    data class KanjiWritingData(
        override val character: String,
        override val strokes: List<Path>,
        override val examples: Paginateable<LetterPracticeExampleWord>,
        override val radicals: List<CharacterRadical>,
        override val on: List<String>,
        override val kun: List<String>,
        override val meanings: List<String>,
        override val variants: String?
    ) : WritingData, KanjiData

    data class KanjiReadingData(
        override val character: String,
        override val strokes: List<Path>,
        override val examples: Paginateable<LetterPracticeExampleWord>,
        override val radicals: List<CharacterRadical>,
        override val on: List<String>,
        override val kun: List<String>,
        override val meanings: List<String>,
        override val variants: String?
    ) : ReadingData, KanjiData

}

data class LetterPracticeExampleWord(
    val word: JapaneseWord,
    val romaji: String?
)
