package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.course.GrammarSessionItem
import kotlin.time.Duration
import kotlin.time.TimeSource

sealed interface GrammarStep {
    val item: GrammarSessionItem

    data class Lesson(override val item: GrammarSessionItem, val recap: Boolean) : GrammarStep

    /** The last quiz of a [group] records the review: right only if the whole group was right. */
    data class Quiz(
        override val item: GrammarSessionItem,
        val quiz: GrammarQuizItem,
        val group: Int,
        val lastInGroup: Boolean
    ) : GrammarStep
}

/** The review to save once every question about a point has been answered. */
data class GrammarReviewResult(
    val pointId: String,
    val correct: Boolean,
    val mistakes: Int,
    val duration: Duration
)

/**
 * A run through a set of grammar points. New points: lesson, every quiz
 * item, and one more quiz at the end of the session. Due points: one quiz
 * item; a miss shows the lesson again and asks once more at the end.
 */
class GrammarSession(
    items: List<GrammarSessionItem>,
    /** The lesson was just read elsewhere: new points start at their quiz (a miss still shows it). */
    skipLessons: Boolean = false
) {

    val steps = mutableStateListOf<GrammarStep>()

    var position by mutableStateOf(0)
        private set
    var pointsDone by mutableStateOf(0)
        private set
    var pointsRight by mutableStateOf(0)
        private set

    private var nextGroup = 0
    private val groupMistakes = mutableMapOf<Int, Int>()
    private val groupStart = mutableMapOf<Int, TimeSource.Monotonic.ValueTimeMark>()

    init {
        val recaps = mutableListOf<GrammarStep>()
        // Reviews come in a mixed order, not the course's: points that look alike (ために and
        // ように) then meet in one session and have to be told apart, which keeps them better
        // than asking them in a fixed sequence.
        val (new, due) = items.partition { it.isNew }
        due.shuffled().forEach { item ->
            steps.addAll(groupOf(item, listOf(item.point.quiz.random())))
        }
        new.forEach { item ->
            if (!skipLessons) steps.add(GrammarStep.Lesson(item, recap = false))
            steps.addAll(groupOf(item, item.point.quiz))
            recaps.addAll(groupOf(item, listOf(item.point.quiz.random())))
        }
        steps.addAll(recaps.shuffled())
    }

    val current: GrammarStep? get() = steps.getOrNull(position)

    val progress: Float get() = if (steps.isEmpty()) 0f else position.toFloat() / steps.size

    private fun groupOf(item: GrammarSessionItem, quizzes: List<GrammarQuizItem>): List<GrammarStep> {
        val group = nextGroup++
        return quizzes.mapIndexed { i, quiz -> GrammarStep.Quiz(item, quiz, group, i == quizzes.lastIndex) }
    }

    fun onQuizShown(step: GrammarStep.Quiz) {
        groupStart.getOrPut(step.group) { TimeSource.Monotonic.markNow() }
    }

    /** Returns the review to record when [step] closes its group. */
    fun onAnswered(step: GrammarStep.Quiz, correct: Boolean): GrammarReviewResult? {
        if (!correct) groupMistakes[step.group] = (groupMistakes[step.group] ?: 0) + 1
        if (!step.lastInGroup) return null
        val mistakes = groupMistakes[step.group] ?: 0
        val duration = groupStart[step.group]?.elapsedNow() ?: Duration.ZERO
        if (mistakes > 0) {
            steps.add(position + 1, GrammarStep.Lesson(step.item, recap = true))
            val retry = step.item.point.quiz.filter { it != step.quiz }.randomOrNull() ?: step.quiz
            steps.addAll(groupOf(step.item, listOf(retry)))
        }
        pointsDone++
        if (mistakes == 0) pointsRight++
        return GrammarReviewResult(step.item.point.id, mistakes == 0, mistakes, duration)
    }

    fun next() {
        position++
    }

}
