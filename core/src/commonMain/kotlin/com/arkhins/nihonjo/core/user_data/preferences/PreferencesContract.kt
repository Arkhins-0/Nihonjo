package com.arkhins.nihonjo.core.user_data.preferences

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.suspended_property.SuspendedProperty


interface PreferencesContract {

    interface AppPreferences {

        val refreshToken: SuspendedProperty<String?>
        val idToken: SuspendedProperty<String?>
        /** The one-time code of a sign-in started on this device, until the website answers it. */
        val signInState: SuspendedProperty<String?>
        val userInfo: SuspendedProperty<PreferencesUserInfo?>

        val localDataId: SuspendedProperty<String>
        val localDataTimestamp: SuspendedProperty<Instant?>
        val lastSyncedDataInfo: SuspendedProperty<PreferencesSyncDataInfo?>

        val analyticsEnabled: SuspendedProperty<Boolean>

        val practiceType: SuspendedProperty<PreferencesLetterPracticeType>
        val filterNew: SuspendedProperty<Boolean>
        val filterDue: SuspendedProperty<Boolean>
        val filterDone: SuspendedProperty<Boolean>
        val sortOption: SuspendedProperty<PreferencesLetterSortOption>

        val isSortDescending: SuspendedProperty<Boolean>

        val practicePreviewLayout: SuspendedProperty<PreferencesDeckDetailsLetterLayout>

        val kanaGroupsEnabled: SuspendedProperty<Boolean>

        val theme: SuspendedProperty<PreferencesTheme>

        val dailyLimitEnabled: SuspendedProperty<Boolean>
        val dailyLimitConfigurationJson: SuspendedProperty<String>

        val reminderEnabled: SuspendedProperty<Boolean>
        val reminderTime: SuspendedProperty<LocalTime>

        val defaultHomeTab: SuspendedProperty<PreferencesDefaultHomeTab>

        val lastAppVersionWhenChangesDialogShown: SuspendedProperty<String>
        val tutorialSeen: SuspendedProperty<Boolean>
        val generalDashboardStudyTargets: SuspendedProperty<Map<String, Boolean>>

        val letterDashboardPracticeType: SuspendedProperty<PreferencesLetterPracticeType>
        val letterDashboardSortByTime: SuspendedProperty<Boolean>

        val vocabDashboardPracticeType: SuspendedProperty<PreferencesVocabPracticeType>
        val vocabDashboardSortByTime: SuspendedProperty<Boolean>

        val dailyResetTime: SuspendedProperty<LocalTime>

        val useSystemFont: SuspendedProperty<Boolean>

        /** The accent colour's key, see [com.arkhins.nihonjo.core.theme_manager.AccentColor]. */
        val accentColor: SuspendedProperty<String>

        val courseSettings: SuspendedProperty<com.arkhins.nihonjo.core.course.CourseSettings?>
        val courseProgress: SuspendedProperty<com.arkhins.nihonjo.core.course.CourseProgress>
        val examHistory: SuspendedProperty<com.arkhins.nihonjo.core.exam.ExamHistory>
        val confusionNotes: SuspendedProperty<com.arkhins.nihonjo.core.course.ConfusionNotes>
        val readerSentences: SuspendedProperty<com.arkhins.nihonjo.core.reader.ReaderSentenceBook>
        val examInProgress: SuspendedProperty<com.arkhins.nihonjo.core.exam.SavedExam?>
        val examInProgressAnswers: SuspendedProperty<com.arkhins.nihonjo.core.exam.SavedAnswers?>
        val examMistakes: SuspendedProperty<com.arkhins.nihonjo.core.exam.MistakeBank>

        /** Joined the weekly league (opt-in); the League page checks with the server each time it opens. */
        val leagueJoined: SuspendedProperty<Boolean>

        val speechRate: SuspendedProperty<com.arkhins.nihonjo.core.speech.SpeechRate>
        val speechAutoPlay: SuspendedProperty<Boolean>
        val speechVoices: SuspendedProperty<com.arkhins.nihonjo.core.speech.SpeechVoices>
        val listeningSetup: SuspendedProperty<com.arkhins.nihonjo.core.listening.ListeningSetup>
        val listeningSeen: SuspendedProperty<com.arkhins.nihonjo.core.listening.ListeningSeen>

        /** Small vibrations on taps (choices, answers, buttons). Kept in step with [hapticsStrength]. */
        val hapticsEnabled: SuspendedProperty<Boolean>

        /** How strong vibrations are, by name (Off, Light, Normal, Strong); null until picked. */
        val hapticsStrength: SuspendedProperty<String?>

        /** The moments that don't vibrate, by name; every moment vibrates until switched off. */
        val hapticsMomentsOff: SuspendedProperty<List<String>>
        val pitchLineEnabled: SuspendedProperty<Boolean>

        /** Readings over kanji in course text: "always", "known" (only over kanji not met yet) or "never". */
        val furiganaMode: SuspendedProperty<String>

        /** Kanji and words marked as known: kept out of lessons and reviews. */
        val knownItems: SuspendedProperty<com.arkhins.nihonjo.core.srs.KnownItems>

        /** The dictionary's last searches, newest first. */
        val dictionaryRecentSearches: SuspendedProperty<List<String>>

        /** Study days (ISO dates) spent on listening, a test or reading: they keep the streak too. */
        val otherStudyDays: SuspendedProperty<List<String>>
        /** The stamps on Progress already shown as new, by name, so each is celebrated once. */
        val seenStamps: SuspendedProperty<List<String>>
    }

    interface PracticePreferences {

        val shuffle: SuspendedProperty<Boolean>
        val newCardsOrder: SuspendedProperty<PreferencesNewCardsOrder>

        val noTranslationLayout: SuspendedProperty<Boolean>
        val leftHandMode: SuspendedProperty<Boolean>
        val altStrokeEvaluator: SuspendedProperty<Boolean>

        val highlightRadicals: SuspendedProperty<Boolean>
        val kanaAutoPlay: SuspendedProperty<Boolean>

        val writingInputMethod: SuspendedProperty<PreferencesLetterPracticeWritingInputMode>
        val writingRomajiInsteadOfKanaWords: SuspendedProperty<Boolean>

        /** When a character's strokes are shown to trace before it is written from memory. */
        val writingHintMode: SuspendedProperty<PreferencesWritingHintMode>

        val readingRomajiFuriganaForKanaWords: SuspendedProperty<Boolean>

        val vocabFlashcardMeaningInFront: SuspendedProperty<Boolean>
        val vocabReadingPickerShowMeaning: SuspendedProperty<Boolean>
        val vocabWritingShowKanaReading: SuspendedProperty<Boolean>

    }

}

enum class PreferencesNewCardsOrder { First, Last, Mixed }
enum class PreferencesLetterPracticeType { Writing, Reading }
enum class PreferencesLetterSortOption { AddOrder, Frequency, Name, ReviewTime }
enum class PreferencesDeckDetailsLetterLayout { Character, Groups }
enum class PreferencesTheme { System, Light, Dark, Amoled }
enum class PreferencesLetterPracticeWritingInputMode { Stroke, Character }
enum class PreferencesWritingHintMode { OnlyNew, All, None }
enum class PreferencesVocabPracticeType { Flashcard, ReadingPicker, Writing }
enum class PreferencesDefaultHomeTab { GeneralDashboard, Letters, Vocab }

@Serializable
data class PreferencesSyncDataInfo(
    val dataId: String,
    val dataVersion: Long,
    val dataTimestamp: Long?
)


@Serializable
data class PreferencesUserInfo(
    val email: String,
    val subscriptionEnabled: Boolean,
    val subscriptionDue: Long?,
    // The profile, from 1.0.1.2: saved accounts from before load with these empty.
    val name: String = "",
    val photo: String? = null,
    val providers: List<String> = emptyList(),
    val emailVerified: Boolean = true
)
