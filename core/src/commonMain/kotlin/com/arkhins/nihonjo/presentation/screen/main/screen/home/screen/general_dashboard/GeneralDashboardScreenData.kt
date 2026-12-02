package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard

import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.PracticeType
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.practice_type_flashcard
import com.arkhins.nihonjo.practice_type_reading_picker
import com.arkhins.nihonjo.practice_type_writing
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationCard
import com.arkhins.nihonjo.social_instagram
import com.arkhins.nihonjo.social_telegram
import com.arkhins.nihonjo.study_category_letter
import com.arkhins.nihonjo.study_category_vocab
import com.arkhins.nihonjo.instagram
import com.arkhins.nihonjo.telegram


sealed interface StudyTargetProgress {

    object NoDecks : StudyTargetProgress

    data class WithDecks(
        val options: StudyTargetPracticeOptions,
        val totalProgress: Float
    ) : StudyTargetProgress

}

data class StudyTargetPracticeOptions(
    val newCards: List<PracticeConfigurationCard>,
    val dueCards: List<PracticeConfigurationCard>,
    val combinedCards: List<PracticeConfigurationCard>
)

data class StudyTargetState(
    val studyTarget: StudyTarget,
    val enabled: Boolean,
    val progress: StudyTargetProgress
)

enum class StudyTarget(
    val categoryTitle: StringResource,
    val typeTitleRes: StringResource,
    val practiceType: PracticeType
) {

    LetterWriting(
        Res.string.study_category_letter,
        Res.string.practice_type_writing,
        LetterPracticeType.Writing
    ),
    LetterFlashcards(
        Res.string.study_category_letter,
        Res.string.practice_type_flashcard,
        LetterPracticeType.Reading
    ),
    VocabFlashcard(
        Res.string.study_category_vocab,
        Res.string.practice_type_flashcard,
        VocabPracticeType.Flashcard
    ),
    VocabWriting(
        Res.string.study_category_vocab,
        Res.string.practice_type_writing,
        VocabPracticeType.Writing
    ),
    VocabReadingPicker(
        Res.string.study_category_vocab,
        Res.string.practice_type_reading_picker,
        VocabPracticeType.ReadingPicker
    )

}

data class StreakCalendarItem(
    val date: LocalDate,
    val anyReviews: Boolean
)

data class GeneralDashboardStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val reviewsToday: Int
)

enum class SocialButton(
    val url: String,
    val title: StringResource,
    val icon: DrawableResource
) {
    Telegram(
        url = "https://t.me/arkhins",
        title = Res.string.social_telegram,
        icon = Res.drawable.telegram
    ),
    Instagram(
        url = "https://www.instagram.com/arkhins/",
        title = Res.string.social_instagram,
        icon = Res.drawable.instagram
    )
}
