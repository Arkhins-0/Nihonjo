package com.arkhins.nihonjo.presentation.screen.main

import com.arkhins.nihonjo.presentation.screen.main.screen.course.numbers.NumbersScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.league.LeagueScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.charts.ChartsScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.memory.MemoryScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.memory.ReviewsAheadScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.memory.WaitingWordsScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.exam.ExamSessionScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.exam.ExamHomeScreen
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningHomeScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningListScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningSessionScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.reader.ReaderScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.koinInject
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.about.AboutScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.haptics.HapticsScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.history.HistoryScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.BackupScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs.ManageDecksScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point.GrammarPointScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.confusion.ConfusionNotebookScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.lookalikes.LookalikeGroupScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.lookalikes.LookalikesScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage.ReadingPassageScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.daily_limit.DailyLimitScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.DeckPickerScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackTopic
import com.arkhins.nihonjo.presentation.screen.main.screen.home.HomeScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.LetterPracticeScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.VocabPracticeScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.sync.SyncScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.SuggestedVocabCardData
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardScreenMode
import kotlin.reflect.KClass

interface MainNavigationState {
    val currentDestination: State<MainDestination?>
    fun navigateBack()
    fun popUpToHome()
    fun navigate(destination: MainDestination)
    fun navigateToTop(destination: MainDestination)
}

@Composable
expect fun rememberMainNavigationState(): MainNavigationState

@Composable
expect fun MainNavigation(state: MainNavigationState)

interface MainDestination {

    val analyticsName: String?

    @Composable
    fun Content(state: MainNavigationState)


    @Serializable
    object Home : MainDestination {

        override val analyticsName: String? = null

        @Composable
        override fun Content(state: MainNavigationState) {
            HomeScreen(mainNavigationState = state)
        }

    }

    @Serializable
    object About : MainDestination {

        override val analyticsName: String = "about"

        @Composable
        override fun Content(state: MainNavigationState) {
            AboutScreen(
                mainNavigationState = state
            )
        }

    }


    @Serializable
    data class DeckPicker(
        val configuration: DeckPickerScreenConfiguration
    ) : MainDestination {

        override val analyticsName: String = "deck_picker"

        @Composable
        override fun Content(state: MainNavigationState) {
            DeckPickerScreen(
                configuration = configuration,
                mainNavigationState = state
            )
        }

    }

    @Serializable
    data class DeckEdit(
        val configuration: DeckEditScreenConfiguration
    ) : MainDestination {

        override val analyticsName: String = "deck_edit"

        @Composable
        override fun Content(state: MainNavigationState) {
            DeckEditScreen(
                configuration = configuration,
                mainNavigationState = state
            )
        }

    }

    @Serializable
    data class DeckDetails(
        val configuration: DeckDetailsScreenConfiguration
    ) : MainDestination {

        override val analyticsName: String = "deck_details"

        @Composable
        override fun Content(state: MainNavigationState) {
            DeckDetailsScreen(
                configuration = configuration,
                mainNavigationState = state
            )
        }
    }

    @Serializable
    data class LetterPractice(
        val configuration: LetterPracticeScreenConfiguration
    ) : MainDestination {

        override val analyticsName: String = when (configuration.practiceType) {
            ScreenLetterPracticeType.Writing -> "writing_practice"
            ScreenLetterPracticeType.Reading -> "reading_practice"
        }

        @Composable
        override fun Content(state: MainNavigationState) {
            val content = koinInject<LetterPracticeScreenContract.Content>()
            content(
                configuration = configuration,
                mainNavigationState = state,
                viewModel = getMultiplatformViewModel()
            )
        }

    }

    @Serializable
    data class VocabPractice(
        val configuration: VocabPracticeScreenConfiguration
    ) : MainDestination {

        override val analyticsName: String = "vocab_practice"

        @Composable
        override fun Content(state: MainNavigationState) {
            VocabPracticeScreen(
                configuration = configuration,
                mainNavigationState = state
            )
        }

    }

    @Serializable
    data class Info(
        val data: InfoScreenData
    ) : MainDestination {

        override val analyticsName: String = "info"

        @Composable
        override fun Content(state: MainNavigationState) {
            InfoScreen(
                screenData = data,
                mainNavigationState = state
            )
        }

    }

    @Serializable
    object Backup : MainDestination {

        override val analyticsName: String = "backup"

        @Composable
        override fun Content(state: MainNavigationState) {
            val content = koinInject<BackupScreenContract.Content>()
            content(state)
        }

    }

    @Serializable
    data class Feedback(
        val topic: FeedbackTopic
    ) : MainDestination {

        override val analyticsName: String = "feedback"

        @Composable
        override fun Content(state: MainNavigationState) {
            FeedbackScreen(
                feedbackTopic = topic,
                mainNavigationState = state
            )
        }

    }

    @Serializable
    object DailyLimit : MainDestination {

        override val analyticsName: String = "daily_limit"

        @Composable
        override fun Content(state: MainNavigationState) {
            DailyLimitScreen(state)
        }

    }

    @Serializable
    data class Account(
        val screenData: AccountScreenContract.ScreenData? = null
    ) : MainDestination {

        override val analyticsName: String = "account"

        @Composable
        override fun Content(state: MainNavigationState) {
            val content = koinInject<AccountScreenContract.Content>()
            content(state, screenData)
        }

    }

    @Serializable
    object Sync : MainDestination {

        override val analyticsName: String = "sync"

        @Composable
        override fun Content(state: MainNavigationState) {
            SyncScreen(
                mainNavigationState = state
            )
        }

    }

    @Serializable
    data class VocabCard(
        val screenMode: VocabCardScreenMode,
        val cardData: SuggestedVocabCardData
    ) : MainDestination {

        override val analyticsName: String = "vocab_card"

        @Composable
        override fun Content(state: MainNavigationState) {
            VocabCardScreen(
                navigationState = state,
                screenMode = screenMode,
                cardData = cardData
            )
        }

    }

    /** The full kanji or word deck list, with sorting, merging and every deck, course ones included. */
    @Serializable
    data class ManageDecks(
        val kanji: Boolean
    ) : MainDestination {

        override val analyticsName: String = "manage_decks"

        @Composable
        override fun Content(state: MainNavigationState) {
            ManageDecksScreen(kanji = kanji, mainNavigationState = state)
        }

    }

    @Serializable
    data class GrammarStudy(
        val pointIds: List<String>? = null,
        /** The points' lesson was just read (from the grammar point page): start at the quiz. */
        val lessonSeen: Boolean = false
    ) : MainDestination {

        override val analyticsName: String = "grammar_study"

        @Composable
        override fun Content(state: MainNavigationState) {
            GrammarStudyScreen(pointIds = pointIds, lessonSeen = lessonSeen, mainNavigationState = state)
        }

    }

    @Serializable
    data class GrammarList(
        val level: Int
    ) : MainDestination {

        override val analyticsName: String = "grammar_list"

        @Composable
        override fun Content(state: MainNavigationState) {
            GrammarListScreen(levelNumber = level, mainNavigationState = state)
        }

    }

    @Serializable
    data class GrammarPointInfo(
        val pointId: String
    ) : MainDestination {

        override val analyticsName: String = "grammar_point"

        @Composable
        override fun Content(state: MainNavigationState) {
            GrammarPointScreen(pointId = pointId, mainNavigationState = state)
        }

    }

    @Serializable
    data class ReadingList(
        val level: Int
    ) : MainDestination {

        override val analyticsName: String = "reading_list"

        @Composable
        override fun Content(state: MainNavigationState) {
            ReadingListScreen(levelNumber = level, mainNavigationState = state)
        }

    }

    @Serializable
    data object Lookalikes : MainDestination {

        override val analyticsName: String = "lookalikes"

        @Composable
        override fun Content(state: MainNavigationState) {
            LookalikesScreen(mainNavigationState = state)
        }

    }

    @Serializable
    data class LookalikeGroup(
        val groupId: String
    ) : MainDestination {

        override val analyticsName: String = "lookalike_group"

        @Composable
        override fun Content(state: MainNavigationState) {
            LookalikeGroupScreen(groupId = groupId, mainNavigationState = state)
        }

    }

    @Serializable
    data object Numbers : MainDestination {

        override val analyticsName: String = "numbers"

        @Composable
        override fun Content(state: MainNavigationState) {
            NumbersScreen(mainNavigationState = state)
        }

    }

    /** The weekly league (opt-in), opened from Progress. */
    @Serializable
    data object League : MainDestination {

        override val analyticsName: String = "league"

        @Composable
        override fun Content(state: MainNavigationState) {
            LeagueScreen(mainNavigationState = state)
        }

    }

    @Serializable
    data object ConfusionNotebook : MainDestination {

        override val analyticsName: String = "confusion_notebook"

        @Composable
        override fun Content(state: MainNavigationState) {
            ConfusionNotebookScreen(mainNavigationState = state)
        }

    }

    @Serializable
    data object Exam : MainDestination {

        override val analyticsName: String = "exam"

        @Composable
        override fun Content(state: MainNavigationState) {
            ExamHomeScreen(mainNavigationState = state)
        }

    }

    @Serializable
    data class ExamSession(
        val config: ExamConfig
    ) : MainDestination {

        override val analyticsName: String = "exam_session"

        @Composable
        override fun Content(state: MainNavigationState) {
            ExamSessionScreen(config = config, mainNavigationState = state)
        }

    }

    @Serializable
    data object Listening : MainDestination {

        override val analyticsName: String = "listening"

        @Composable
        override fun Content(state: MainNavigationState) {
            ListeningHomeScreen(mainNavigationState = state)
        }

    }

    /** Read anything: pasted text with furigana and tap-to-look-up. */
    @Serializable
    data object Reader : MainDestination {

        override val analyticsName: String = "reader"

        @Composable
        override fun Content(state: MainNavigationState) {
            ReaderScreen(mainNavigationState = state)
        }

    }

    /** The Progress charts over the whole record or any range, opened from Progress. */
    @Serializable
    data object Charts : MainDestination {

        override val analyticsName: String = "charts"

        @Composable
        override fun Content(state: MainNavigationState) {
            ChartsScreen(mainNavigationState = state)
        }

    }

    /** Memory: every kanji and word by how firmly it is held, opened from the Memory chart, at a band or all. */
    @Serializable
    data class Memory(
        val band: String? = null
    ) : MainDestination {

        override val analyticsName: String = "memory"

        @Composable
        override fun Content(state: MainNavigationState) {
            MemoryScreen(bandName = band, mainNavigationState = state)
        }

    }

    /** Reviews ahead: what comes back on each day, opened from the Coming up chart. */
    @Serializable
    data object ReviewsAhead : MainDestination {

        override val analyticsName: String = "reviews_ahead"

        @Composable
        override fun Content(state: MainNavigationState) {
            ReviewsAheadScreen(mainNavigationState = state)
        }

    }

    /** Waiting for kanji: the words learned in kana, by the kanji they wait for, opened from Progress. */
    @Serializable
    data object WaitingWords : MainDestination {

        override val analyticsName: String = "waiting_words"

        @Composable
        override fun Content(state: MainNavigationState) {
            WaitingWordsScreen(mainNavigationState = state)
        }

    }

    /** Your history: everything studied since the first day, opened from You > Data and account. */
    @Serializable
    data object History : MainDestination {

        override val analyticsName: String = "history"

        @Composable
        override fun Content(state: MainNavigationState) {
            HistoryScreen(mainNavigationState = state)
        }

    }

    /** Vibration: its strength and which moments vibrate, opened from You > Vibration on touch. */
    @Serializable
    data object Haptics : MainDestination {

        override val analyticsName: String = "haptics"

        @Composable
        override fun Content(state: MainNavigationState) {
            HapticsScreen(mainNavigationState = state)
        }

    }

    /** Every listening item of a level, ticked once finished. */
    @Serializable
    data class ListeningList(
        val level: Int
    ) : MainDestination {

        override val analyticsName: String = "listening_list"

        @Composable
        override fun Content(state: MainNavigationState) {
            ListeningListScreen(levelNumber = level, mainNavigationState = state)
        }

    }

    @Serializable
    data class ListeningSession(
        val config: ListeningConfig
    ) : MainDestination {

        override val analyticsName: String = "listening_session"

        @Composable
        override fun Content(state: MainNavigationState) {
            ListeningSessionScreen(config = config, mainNavigationState = state)
        }

    }

    @Serializable
    data class ReadingPassage(
        val passageId: String
    ) : MainDestination {

        override val analyticsName: String = "reading_passage"

        @Composable
        override fun Content(state: MainNavigationState) {
            ReadingPassageScreen(passageId = passageId, mainNavigationState = state)
        }

    }

}

sealed interface MainDestinationConfiguration<T : MainDestination> {

    val clazz: KClass<T>
    val subclassRegisterer: (PolymorphicModuleBuilder<MainDestination>) -> Unit

    data class NoParams<T : MainDestination>(
        val instance: T,
        override val clazz: KClass<T>,
        override val subclassRegisterer: (PolymorphicModuleBuilder<MainDestination>) -> Unit
    ) : MainDestinationConfiguration<T>

    data class WithArguments<T : MainDestination>(
        override val clazz: KClass<T>,
        override val subclassRegisterer: (PolymorphicModuleBuilder<MainDestination>) -> Unit
    ) : MainDestinationConfiguration<T>

}

inline fun <reified T : MainDestination> T.configuration(): MainDestinationConfiguration.NoParams<T> {
    return MainDestinationConfiguration.NoParams(
        instance = this,
        clazz = T::class,
        subclassRegisterer = {
            it.subclass(
                subclass = T::class,
                serializer = kotlinx.serialization.serializer()
            )
        }
    )
}

inline fun <reified T : MainDestination> KClass<T>.configuration(): MainDestinationConfiguration.WithArguments<T> {
    return MainDestinationConfiguration.WithArguments(
        clazz = this,
        subclassRegisterer = {
            it.subclass(
                subclass = this@configuration,
                serializer = kotlinx.serialization.serializer()
            )
        }
    )
}

val defaultMainDestinations: List<MainDestinationConfiguration<*>> = listOf(
    MainDestination.Home.configuration(),
    MainDestination.Backup.configuration(),
    MainDestination.About.configuration(),
    MainDestination.DailyLimit.configuration(),
    MainDestination.Sync.configuration(),
    MainDestination.VocabCard::class.configuration(),
    MainDestination.DeckPicker::class.configuration(),
    MainDestination.DeckDetails::class.configuration(),
    MainDestination.DeckEdit::class.configuration(),
    MainDestination.Feedback::class.configuration(),
    MainDestination.Info::class.configuration(),
    MainDestination.LetterPractice::class.configuration(),
    MainDestination.VocabPractice::class.configuration(),
    MainDestination.Account::class.configuration(),
    MainDestination.ManageDecks::class.configuration(),
    MainDestination.GrammarStudy::class.configuration(),
    MainDestination.GrammarList::class.configuration(),
    MainDestination.GrammarPointInfo::class.configuration(),
    MainDestination.ReadingList::class.configuration(),
    MainDestination.ReadingPassage::class.configuration(),
    MainDestination.Exam.configuration(),
    MainDestination.ConfusionNotebook.configuration(),
    MainDestination.Lookalikes.configuration(),
    MainDestination.Numbers.configuration(),
    MainDestination.League.configuration(),
    MainDestination.LookalikeGroup::class.configuration(),
    MainDestination.ExamSession::class.configuration(),
    MainDestination.Listening.configuration(),
    MainDestination.ListeningList::class.configuration(),
    MainDestination.ListeningSession::class.configuration(),
    MainDestination.Reader.configuration(),
    MainDestination.Haptics.configuration(),
    MainDestination.History.configuration(),
    MainDestination.Charts.configuration(),
    MainDestination.Memory::class.configuration(),
    MainDestination.ReviewsAhead.configuration(),
    MainDestination.WaitingWords.configuration(),
)
