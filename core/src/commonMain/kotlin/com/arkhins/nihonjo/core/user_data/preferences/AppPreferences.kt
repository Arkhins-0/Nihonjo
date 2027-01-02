package com.arkhins.nihonjo.core.user_data.preferences

import com.arkhins.nihonjo.core.exam.SavedAnswers
import com.arkhins.nihonjo.core.exam.SavedExam
import com.arkhins.nihonjo.core.exam.ExamHistory
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import com.arkhins.nihonjo.core.course.CourseProgress
import com.arkhins.nihonjo.core.course.CourseSettings
import com.arkhins.nihonjo.core.listening.ListeningSeen
import com.arkhins.nihonjo.core.listening.ListeningSetup
import com.arkhins.nihonjo.core.speech.SpeechRate
import com.arkhins.nihonjo.core.speech.SpeechVoices
import com.arkhins.nihonjo.core.srs.KnownItems
import com.arkhins.nihonjo.core.suspended_property.BooleanSuspendedPropertyType
import com.arkhins.nihonjo.core.suspended_property.EnumSuspendedPropertyType.Companion.enumSuspendedPropertyType
import com.arkhins.nihonjo.core.suspended_property.InstantSuspendedPropertyType
import com.arkhins.nihonjo.core.suspended_property.LocalTimeSuspendedPropertyType
import com.arkhins.nihonjo.core.suspended_property.StringSuspendedPropertyType
import com.arkhins.nihonjo.core.suspended_property.SuspendedProperty
import com.arkhins.nihonjo.core.suspended_property.SuspendedPropertyCreatorScope
import com.arkhins.nihonjo.core.suspended_property.jsonPojoSuspendedPropertyType
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class AppPreferences(
    creatorScope: SuspendedPropertyCreatorScope
) : PreferencesContract.AppPreferences,
    SuspendedPropertyCreatorScope by creatorScope {

    override val refreshToken: SuspendedProperty<String?> = createNullableProperty(
        type = StringSuspendedPropertyType,
        key = "refresh_token",
        initialValue = { null },
        enableBackup = false
    )

    override val idToken: SuspendedProperty<String?> = createNullableProperty(
        type = StringSuspendedPropertyType,
        key = "id_token",
        initialValue = { null },
        enableBackup = false
    )

    override val signInState: SuspendedProperty<String?> = createNullableProperty(
        type = StringSuspendedPropertyType,
        key = "sign_in_state",
        initialValue = { null },
        enableBackup = false
    )

    override val userInfo: SuspendedProperty<PreferencesUserInfo?> = createNullableProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "user_info",
        enableBackup = false,
        initialValue = { null }
    )

    @OptIn(ExperimentalUuidApi::class)
    override val localDataId: SuspendedProperty<String> = createProperty(
        type = StringSuspendedPropertyType,
        key = "local_data_id",
        initialValue = { Uuid.random().toHexDashString() },
        saveInitialValue = true
    )

    override val localDataTimestamp: SuspendedProperty<Instant?> = createNullableProperty(
        type = InstantSuspendedPropertyType,
        key = "local_data_timestamp",
        initialValue = { null }
    )

    override val lastSyncedDataInfo: SuspendedProperty<PreferencesSyncDataInfo?> =
        createNullableProperty(
            type = jsonPojoSuspendedPropertyType(),
            key = "last_synced_data_info_json",
            initialValue = { null },
            enableBackup = false
        )

    override val analyticsEnabled: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "analytics_enabled",
        initialValue = { true },
        enableBackup = false
    )

    override val practiceType: SuspendedProperty<PreferencesLetterPracticeType> = createProperty(
        type = enumSuspendedPropertyType<PreferencesLetterPracticeType>(),
        key = "practice_type",
        initialValue = { PreferencesLetterPracticeType.Writing }
    )

    override val filterNew: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "filter_new",
        initialValue = { true }
    )

    override val filterDue: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "filter_due",
        initialValue = { true }
    )

    override val filterDone: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "filter_done",
        initialValue = { true }
    )

    override val sortOption: SuspendedProperty<PreferencesLetterSortOption> = createProperty(
        type = enumSuspendedPropertyType<PreferencesLetterSortOption>(),
        key = "sort_option",
        initialValue = { PreferencesLetterSortOption.AddOrder }
    )

    override val isSortDescending: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "is_desc",
        initialValue = { false }
    )

    override val practicePreviewLayout: SuspendedProperty<PreferencesDeckDetailsLetterLayout> =
        createProperty(
            type = enumSuspendedPropertyType<PreferencesDeckDetailsLetterLayout>(),
            key = "practice_preview_layout2",
            initialValue = { PreferencesDeckDetailsLetterLayout.Groups }
        )

    override val kanaGroupsEnabled: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "kana_groups_enabled",
        initialValue = { true }
    )

    override val theme: SuspendedProperty<PreferencesTheme> = createProperty(
        type = enumSuspendedPropertyType<PreferencesTheme>(),
        key = "theme",
        initialValue = { PreferencesTheme.System }
    )

    override val dailyLimitEnabled: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "daily_limit_enabled",
        initialValue = { true },
        affectSync = true
    )

    override val dailyLimitConfigurationJson: SuspendedProperty<String> = createProperty(
        type = StringSuspendedPropertyType,
        key = "daily_limit_configuration",
        initialValue = { "" },
        affectSync = true
    )

    override val reminderEnabled: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "reminder_enabled",
        initialValue = { false },
        enableBackup = false
    )

    override val reminderTime: SuspendedProperty<LocalTime> = createProperty(
        type = LocalTimeSuspendedPropertyType,
        key = "reminder_time",
        initialValue = { LocalTime(hour = 9, minute = 0) },
        affectSync = true
    )

    override val defaultHomeTab: SuspendedProperty<PreferencesDefaultHomeTab> = createProperty(
        type = enumSuspendedPropertyType(),
        key = "default_home_tab",
        affectSync = true,
        initialValue = { PreferencesDefaultHomeTab.GeneralDashboard }
    )

    override val lastAppVersionWhenChangesDialogShown: SuspendedProperty<String> = createProperty(
        type = StringSuspendedPropertyType,
        key = "last_changes_dialog_version_shown",
        initialValue = { "" }
    )

    override val tutorialSeen: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "tutorial_seen",
        initialValue = { false }
    )

    override val generalDashboardStudyTargets: SuspendedProperty<Map<String, Boolean>> =
        createProperty(
            type = jsonPojoSuspendedPropertyType(),
            key = "general_dashboard_study_targets",
            initialValue = { emptyMap() },
            affectSync = true
        )

    override val letterDashboardPracticeType: SuspendedProperty<PreferencesLetterPracticeType> =
        createProperty(
            type = enumSuspendedPropertyType<PreferencesLetterPracticeType>(),
            key = "letter_dashboard_practice_type",
            initialValue = { PreferencesLetterPracticeType.Writing }
        )

    override val letterDashboardSortByTime: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "letter_dashboard_sort_by_time",
        initialValue = { false }
    )

    override val vocabDashboardPracticeType: SuspendedProperty<PreferencesVocabPracticeType> =
        createProperty(
            type = enumSuspendedPropertyType<PreferencesVocabPracticeType>(),
            key = "vocab_dashboard_practice_type",
            initialValue = { PreferencesVocabPracticeType.Flashcard }
        )

    override val vocabDashboardSortByTime: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "vocab_dashboard_sort_by_time",
        initialValue = { false }
    )

    override val dailyResetTime: SuspendedProperty<LocalTime> = createProperty(
        type = LocalTimeSuspendedPropertyType,
        key = "daily_reset_time",
        // 4 AM, not midnight: late-night study still counts for the day it belongs to.
        initialValue = { LocalTime(4, 0) },
        affectSync = true
    )

    override val useSystemFont: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "use_system_font",
        initialValue = { false }
    )

    override val accentColor: SuspendedProperty<String> = createProperty(
        type = StringSuspendedPropertyType,
        key = "accent_color",
        initialValue = { "rose" }
    )

    override val courseSettings: SuspendedProperty<CourseSettings?> = createNullableProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "course_settings",
        initialValue = { null },
        affectSync = true
    )

    override val courseProgress: SuspendedProperty<CourseProgress> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "course_progress",
        initialValue = { CourseProgress() },
        affectSync = true
    )

    override val examHistory: SuspendedProperty<ExamHistory> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "exam_history",
        initialValue = { ExamHistory() },
        affectSync = true
    )

    // The wrong choices picked in grammar questions, kept with backups and sync like the exam history.
    override val confusionNotes: SuspendedProperty<com.arkhins.nihonjo.core.course.ConfusionNotes> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "confusion_notes",
        initialValue = { com.arkhins.nihonjo.core.course.ConfusionNotes() },
        affectSync = true
    )

    // The sentences words were saved from in Read anything, kept with backups and sync.
    override val readerSentences: SuspendedProperty<com.arkhins.nihonjo.core.reader.ReaderSentenceBook> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "reader_sentences",
        initialValue = { com.arkhins.nihonjo.core.reader.ReaderSentenceBook() },
        affectSync = true
    )

    // A test being taken right now, so it survives Android closing the app. It belongs to this
    // device only: never backed up or synced. The questions are written once when the test starts;
    // the small answers record is what each tap writes.
    override val examInProgress: SuspendedProperty<SavedExam?> = createNullableProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "exam_in_progress",
        enableBackup = false,
        affectSync = false,
        initialValue = { null }
    )

    override val examInProgressAnswers: SuspendedProperty<SavedAnswers?> = createNullableProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "exam_in_progress_answers",
        enableBackup = false,
        affectSync = false,
        initialValue = { null }
    )

    // The questions got wrong, for "Redo my mistakes". Backed up but not synced: each question
    // carries its whole passage or recording script.
    override val examMistakes: SuspendedProperty<com.arkhins.nihonjo.core.exam.MistakeBank> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "exam_mistakes",
        initialValue = { com.arkhins.nihonjo.core.exam.MistakeBank() },
        affectSync = false
    )

    // The league opt-in lives on the server with the account; this copy only lets the app skip sending
    // points when it opens. Not backed up or synced.
    override val leagueJoined: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "league_joined",
        enableBackup = false,
        affectSync = false,
        initialValue = { false }
    )

    // The voice belongs to the device (a phone may have one, a desktop has none): not synced.
    override val speechRate: SuspendedProperty<SpeechRate> = createProperty(
        type = enumSuspendedPropertyType(),
        key = "speech_rate",
        affectSync = false,
        initialValue = { SpeechRate.Normal }
    )

    override val speechAutoPlay: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "speech_autoplay",
        affectSync = false,
        initialValue = { false }
    )

    override val speechVoices: SuspendedProperty<SpeechVoices> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "speech_voices",
        affectSync = false,
        initialValue = { SpeechVoices() }
    )

    override val listeningSetup: SuspendedProperty<ListeningSetup> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "listening_setup",
        affectSync = false,
        initialValue = { ListeningSetup() }
    )

    override val listeningSeen: SuspendedProperty<ListeningSeen> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "listening_seen",
        affectSync = false,
        initialValue = { ListeningSeen() }
    )

    // A feel of this device: not synced.
    override val hapticsEnabled: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "haptics_enabled",
        affectSync = false,
        initialValue = { true }
    )

    // Unset until picked on the Haptics page; then the old switch above only follows it.
    override val hapticsStrength: SuspendedProperty<String?> = createNullableProperty(
        type = StringSuspendedPropertyType,
        key = "haptics_strength",
        affectSync = false,
        initialValue = { null }
    )

    override val hapticsMomentsOff: SuspendedProperty<List<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "haptics_moments_off",
        affectSync = false,
        initialValue = { emptyList() }
    )

    // The pitch line over word readings: off unless chosen in You > Settings.
    override val pitchLineEnabled: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "pitch_line_enabled",
        affectSync = false,
        initialValue = { false }
    )

    override val furiganaMode: SuspendedProperty<String> = createProperty(
        type = StringSuspendedPropertyType,
        key = "furigana_mode",
        affectSync = false,
        initialValue = { "known" }
    )

    override val knownItems: SuspendedProperty<KnownItems> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "known_items",
        affectSync = true,
        initialValue = { KnownItems() }
    )

    // What was looked up on this device: not synced.
    override val dictionaryRecentSearches: SuspendedProperty<List<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "dictionary_recent_searches",
        affectSync = false,
        initialValue = { emptyList() }
    )

    // Days studied without card reviews: synced, as the streak is.
    override val otherStudyDays: SuspendedProperty<List<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "other_study_days",
        affectSync = true,
        initialValue = { emptyList() }
    )

    // Stamps already celebrated on this device.
    override val seenStamps: SuspendedProperty<List<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "seen_stamps",
        affectSync = false,
        initialValue = { emptyList() }
    )

}
