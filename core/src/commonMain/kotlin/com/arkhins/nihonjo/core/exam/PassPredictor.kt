package com.arkhins.nihonjo.core.exam

import com.arkhins.nihonjo.core.course.JlptLevel
import kotlin.math.roundToInt

/**
 * The real JLPT's scale: every scored part is out of 60, except that N5 and N4 score vocabulary,
 * grammar and reading together out of 120. A level is passed with its total out of 180 and at
 * least 19 in each part (38 in the joined part of N5 and N4).
 */
object JlptScale {
    const val max = 180
    const val partMax = 60
    const val partMinimum = 19

    fun passTotal(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 80
        JlptLevel.N4 -> 90
        JlptLevel.N3 -> 95
        JlptLevel.N2 -> 90
        JlptLevel.N1 -> 100
    }

    fun partMax(part: Set<ExamSection>): Int = partMax * if (part.size == 3) 2 else 1
    fun partMinimum(part: Set<ExamSection>): Int = partMinimum * if (part.size == 3) 2 else 1
}

/** One scored part of the prediction; [points] is null when no mock exam had it (Listening without a voice). */
data class PredictedPart(
    val sections: Set<ExamSection>,
    val points: Int?,
    val max: Int,
    val minimum: Int
) {
    val label: String
        get() = when {
            sections.size == 3 -> "Vocabulary, grammar & reading"
            sections == setOf(ExamSection.Vocabulary, ExamSection.Grammar) -> "Vocabulary & grammar"
            else -> sections.single().label
        }
    val underMinimum: Boolean get() = points != null && points < minimum
}

enum class PassChance(val label: String) {
    Likely("Likely to pass"),
    Borderline("Borderline"),
    NotYet("Not yet")
}

/**
 * Where the learner stands for one level, from its last few mock exams on the JLPT's own scale.
 * A part no mock had (Listening) is left out of [total]; [needed] is then the pass total less
 * what that part could add at most, so the verdict is about the parts that were tested.
 */
data class PassPrediction(
    val level: JlptLevel,
    val parts: List<PredictedPart>,
    val mocks: Int
) {
    val total: Int get() = parts.sumOf { it.points ?: 0 }
    val untested: List<PredictedPart> get() = parts.filter { it.points == null }
    val passTotal: Int get() = JlptScale.passTotal(level)

    /** What the tested parts need between them, giving the untested ones an average score. */
    val needed: Int
        get() = (passTotal - untested.sumOf { it.max } * passTotal / JlptScale.max).coerceAtLeast(0)

    val testedMax: Int get() = parts.filter { it.points != null }.sumOf { it.max }

    val chance: PassChance
        get() = when {
            parts.any { it.underMinimum } || total < needed -> PassChance.NotYet
            total >= needed + Margin * testedMax / JlptScale.max &&
                parts.none { it.points != null && it.points < it.minimum + PartMargin } -> PassChance.Likely
            else -> PassChance.Borderline
        }

    private companion object {
        /** Points above the pass total, out of 180, that count as a safe pass. */
        const val Margin = 15
        const val PartMargin = 6
    }
}

object PassPredictor {

    /** How many of the latest mock exams of a level count, the newest weighing most. */
    const val Window = 3

    /** Predictions for each level with at least one finished mock exam, lowest level first. */
    fun predict(attempts: List<ExamAttempt>): List<PassPrediction> =
        JlptLevel.entries.mapNotNull { level -> predict(level, attempts) }

    /** [attempts] are newest first, as the history keeps them. */
    fun predict(level: JlptLevel, attempts: List<ExamAttempt>): PassPrediction? {
        val mocks = attempts.filter { it.mock && it.levelNumber == level.number }.take(Window)
        if (mocks.isEmpty()) return null
        val parts = PassMark.scoredParts(level).map { part ->
            var correct = 0.0
            var total = 0.0
            mocks.forEachIndexed { index, attempt ->
                val weight = (Window - index).toDouble()
                attempt.sections.filter { score -> score.section?.let { it in part } == true }.forEach {
                    correct += it.correct * weight
                    total += it.total * weight
                }
            }
            val max = JlptScale.partMax(part)
            PredictedPart(
                sections = part,
                points = if (total == 0.0) null else (correct / total * max).roundToInt(),
                max = max,
                minimum = JlptScale.partMinimum(part)
            )
        }
        return PassPrediction(level, parts, mocks.size)
    }
}
