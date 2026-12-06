package com.arkhins.nihonjo.core.exam

/**
 * How a timed test's minutes divide between its written sections, for the pacing lines in the
 * result ("Reading took 3 min over"). A reading question takes longer than a word question, so the
 * time is shared by weight, not evenly. Listening gets no share: its recordings set the pace.
 */
object ExamPace {

    /** About how long each kind of question takes, relative to a vocabulary question. */
    fun weight(question: ExamQuestion): Double = when {
        question.section == ExamSection.Reading -> 4.5
        question.kind == QuestionKind.TextGrammar -> 1.6
        question.kind == QuestionKind.WordUsage -> 1.4
        question.section == ExamSection.Grammar -> 1.3
        else -> 1.0
    }

    /** Seconds each written section may take, or an empty map for an untimed test. */
    fun budget(exam: Exam): Map<ExamSection, Long> {
        val config = exam.config
        val shares = mutableMapOf<ExamSection, Double>()
        fun share(questions: List<ExamQuestion>, seconds: Double) {
            val written = questions.filter { it.section != ExamSection.Listening }
            val total = written.sumOf { weight(it) }
            if (total <= 0.0 || seconds <= 0.0) return
            written.forEach { q -> shares[q.section] = (shares[q.section] ?: 0.0) + seconds * weight(q) / total }
        }
        if (config.examDay) {
            exam.periods.forEach { period ->
                val minutes = period.minutes ?: return@forEach
                share(exam.questions.filter { it.section in period.sections }, minutes * 60.0)
            }
        } else {
            val minutes = config.minutes ?: return emptyMap()
            val listening = exam.questions.count { it.section == ExamSection.Listening }
            val listeningSeconds = when {
                listening == 0 -> 0.0
                config.mock -> MockShape.listeningMinutes(config.level) * 60.0
                else -> minutes * 60.0 * listening / exam.questions.size.coerceAtLeast(1)
            }
            share(exam.questions, minutes * 60.0 - listeningSeconds)
        }
        return shares.mapValues { it.value.toLong() }
    }

    /** Seconds spent per section, from milliseconds per question id. */
    fun spent(exam: Exam, spent: Map<String, Long>): Map<ExamSection, Long> =
        exam.questions.groupBy { it.section }
            .mapValues { (_, questions) -> questions.sumOf { spent[it.id] ?: 0L } / 1000 }

    /** "2 min 5 s", "40 s". */
    fun duration(seconds: Long): String = when {
        seconds < 60 -> "$seconds s"
        seconds % 60 == 0L -> "${seconds / 60} min"
        else -> "${seconds / 60} min ${seconds % 60} s"
    }

    /** "3 min over", "1 min under", or "on time" within half a minute. */
    fun against(spent: Long, budget: Long): String {
        val difference = spent - budget
        return when {
            kotlin.math.abs(difference) < 30 -> "on time"
            difference > 0 -> "${duration(roundToHalfMinute(difference))} over"
            else -> "${duration(roundToHalfMinute(-difference))} under"
        }
    }

    private fun roundToHalfMinute(seconds: Long): Long = if (seconds < 60) seconds else (seconds + 15) / 30 * 30
}
