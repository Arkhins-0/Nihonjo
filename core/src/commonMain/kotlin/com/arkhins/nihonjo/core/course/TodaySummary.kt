package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.VocabSrsManager

/**
 * What is left of today's study, in the words the Study tab uses. Read by the
 * reminder notification and the home-screen widget, so all three always agree.
 */
data class TodaySummary(
    val parts: List<Part>,
    /** True when the JLPT course is running; false means only the user's own decks count. */
    val courseRunning: Boolean
) {

    data class Part(
        val glyph: String,
        val title: String,
        val detail: String,
        val hasWork: Boolean
    )

    val partsLeft: List<Part> get() = parts.filter { it.hasWork }
    val allDone: Boolean get() = partsLeft.isEmpty()

    /** "Kanji next · 5 parts left", or the one part's detail when it is the last. */
    val headline: String
        get() {
            val left = partsLeft
            return when (left.size) {
                0 -> "All done for today"
                1 -> "${left[0].title} · ${left[0].detail}"
                else -> "${left[0].title} next · ${left.size} parts left"
            }
        }
}

/** Builds [TodaySummary] from the course when it runs, otherwise from the user's decks. */
suspend fun loadTodaySummary(
    courseManager: CourseManager,
    letterSrsManager: LetterSrsManager,
    vocabSrsManager: VocabSrsManager
): TodaySummary {
    val dashboard = courseManager.dashboard()
    if (dashboard != null) return dashboard.toTodaySummary()

    val letters = letterSrsManager.getDecks().dailyProgress.totalLeftover
    val words = vocabSrsManager.getDecks().dailyProgress.totalLeftover
    return TodaySummary(
        parts = listOf(
            TodaySummary.Part("字", "Kanji", countsDetail(letters.new, letters.due), letters.new + letters.due > 0),
            TodaySummary.Part("語", "Words", countsDetail(words.new, words.due), words.new + words.due > 0)
        ),
        courseRunning = false
    )
}

/** The same parts, in the same order, as the Study tab's Today list. */
fun CourseDashboard.toTodaySummary(): TodaySummary {
    fun cards(glyph: String, title: String, cards: TodayCards<*>) = TodaySummary.Part(
        glyph = glyph,
        title = title,
        detail = countsDetail(cards.new.size, cards.due.size),
        hasWork = cards.new.isNotEmpty() || cards.due.isNotEmpty()
    )

    val reading = nextReading
    val kanaPart = kana?.takeIf { kanaStage || it.all.isNotEmpty() }?.let { cards("あ", "Kana", it) }
    val kanaReviewPart = kanaReview?.takeIf { it.all.isNotEmpty() }?.let { cards("か", "Kana review", it) }
    // Kana first: until every kana has been started, kana is the whole day.
    if (kanaStage) return TodaySummary(listOfNotNull(kanaPart, kanaReviewPart), courseRunning = true)
    // Learning by writing: new kanji are written, and flashcards review them.
    val kanjiParts = if (kanjiWriting != null) listOf(
        TodaySummary.Part("書", "Write kanji", writingDetail(kanjiWriting.new.size, kanjiWriting.due.size), kanjiWriting.all.isNotEmpty()),
        TodaySummary.Part("字", "Kanji flashcards", flashcardsDetail(kanjiRecognition.due.size), kanjiRecognition.all.isNotEmpty())
    ) else listOf(cards("字", "Kanji", kanjiRecognition))
    val parts = listOfNotNull(
        kanaPart,
        kanaReviewPart,
        *kanjiParts.toTypedArray(),
        cards("語", "Words", vocab),
        TodaySummary.Part("問", "Word quiz", wordQuizDetail(vocabReview.due.size), vocabReview.all.isNotEmpty()),
        TodaySummary.Part(
            glyph = "文",
            title = "Grammar",
            detail = countsDetail(grammarNewLeft, grammarDue),
            hasWork = grammarNewLeft + grammarDue > 0
        ),
        ownKanji?.let { cards("自", "Your kanji decks", it) },
        ownVocab?.let { cards("単", "Your word decks", it) },
        TodaySummary.Part(
            glyph = "読",
            title = "Reading",
            detail = when {
                readingDoneToday -> "Done for today"
                readingKanjiToGo != null -> readingWaitsFor(readingKanjiToGo)
                reading == null -> "All passages read"
                else -> "${reading.first.label} · ${stripFuriganaMarkup(reading.second.title)}"
            },
            hasWork = !readingDoneToday && reading != null
        )
    )
    return TodaySummary(parts, courseRunning = true)
}

private fun countsDetail(new: Int, due: Int): String = when {
    new == 0 && due == 0 -> "Done for today"
    due == 0 -> "$new new"
    new == 0 -> "$due to review"
    else -> "$new new · $due to review"
}

/** What a reading passage still waiting needs: the kanji to meet before it can be read with ease. */
fun readingWaitsFor(kanjiToGo: Int): String =
    if (kanjiToGo == 1) "Opens after 1 more kanji" else "Opens after $kanjiToGo more kanji"

/** Kanji learned by writing: "2 new · 3 to write again". */
fun writingDetail(new: Int, due: Int): String = when {
    new == 0 && due == 0 -> "Done for today"
    due == 0 -> "$new new"
    new == 0 -> "$due to write again"
    else -> "$new new · $due to write again"
}

/** The flashcards for kanji already written: what each one means and how it is read. */
/** The word reviews: learned words, each asked by picking its reading. */
fun wordQuizDetail(cards: Int): String = when (cards) {
    0 -> "Nothing to review now"
    1 -> "1 word · pick its reading"
    else -> "$cards words · pick their reading"
}

fun flashcardsDetail(cards: Int): String = when (cards) {
    0 -> "Nothing to review now"
    1 -> "1 card · kanji you have written"
    else -> "$cards cards · kanji you have written"
}
