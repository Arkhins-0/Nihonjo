package com.arkhins.nihonjo.core.srs

import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.course.studyDate
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.datetime.LocalDate

/** A card still asked in reviews, and the study day it comes up next. */
data class ComingCard(val key: SrsCardKey, val card: SrsCard, val day: LocalDate)

/**
 * When every card still reviewed comes up next, by study day, the way the course hands them out.
 * The Coming up chart, Reviews ahead, the forecast and the spreading of reviews all read this one
 * list, so they agree with each other and with what a session on that day really holds:
 * - a card comes up on the day it is due; one already overdue, today;
 * - a course word waiting for a kanji comes up on no day (CourseWordForms.heldWords);
 * - first word quizzes are paced, [FirstQuizzesPerDay] a day, the oldest first ([paceFirstQuizzes]).
 */
class ComingUp(
    private val srsCardRepository: SrsCardRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val courseWordForms: CourseWordForms,
    private val vocabSrsManager: VocabSrsManager,
    private val timeUtils: TimeUtils
) {

    suspend fun cards(): List<ComingCard> {
        val settings = appPreferences.courseSettings.get()
        val resetTime = appPreferences.dailyResetTime.get()
        val today = timeUtils.now().studyDate(resetTime)
        val cards = srsCardRepository.getAll().reviewed(settings).withoutHeld(courseWordForms.heldWords())
        val dueDays = cards.mapNotNull { (key, card) ->
            val due = card.expectedReview ?: return@mapNotNull null
            Triple(key, card, due.studyDate(resetTime).let { if (it < today) today else it })
        }
        if (settings == null) return dueDays.map { (key, card, day) -> ComingCard(key, card, day) }

        // With a course, a word flashcard still reviewed is one whose quiz hasn't started: its next
        // review is its first quiz, paced with the others. Those already asked today count.
        val flashcard = SrsPracticeType.VocabFlashcard.value
        val courseDecks = settings.vocabDeckIds.values.toSet()
        val doneToday = vocabSrsManager.getDecks().decks.filter { it.id in courseDecks }
            .sumOf { it.progressMap[VocabPracticeType.ReadingPicker]?.newStartedToday ?: 0 }
        val paced = paceFirstQuizzes(
            due = dueDays.filter { it.first.practiceType == flashcard }
                .mapNotNull { (key, _, day) -> key.itemKey.toLongOrNull()?.let { it to day } }.toMap(),
            today = today,
            leftToday = FirstQuizzesPerDay - doneToday
        )
        return dueDays.map { (key, card, day) ->
            val pacedDay = if (key.practiceType == flashcard) key.itemKey.toLongOrNull()?.let(paced::get) else null
            ComingCard(key, card, pacedDay ?: day)
        }
    }

}
