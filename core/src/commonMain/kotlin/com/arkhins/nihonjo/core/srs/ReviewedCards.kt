package com.arkhins.nihonjo.core.srs

import com.arkhins.nihonjo.core.course.CourseSettings

/**
 * The cards that are still asked in reviews, out of every card kept. The others keep their history
 * but no longer come up, so the charts, the review forecast and the review spreading count only these.
 *
 * - Grammar points are learned once and never reviewed: their card only marks them learned.
 * - With a course running, a word's flashcard is asked until its reading quiz takes over (the first
 *   quiz comes when the flashcard falls due). Once the word has a quiz card, the flashcard stays behind.
 * - With a course running, kanji writing cards only while the course teaches by writing, and no word
 *   writing cards: the course doesn't ask them.
 *
 * Without a course every other card can still come up in deck practice.
 */
fun Map<SrsCardKey, SrsCard>.reviewed(settings: CourseSettings?): Map<SrsCardKey, SrsCard> {
    val quizzed = if (settings == null) emptySet()
    else keys.asSequence()
        .filter { it.practiceType == SrsPracticeType.VocabReadingPicker.value }
        .map { it.itemKey }
        .toSet()
    return filterKeys { it.isReviewed(settings, quizzed) }
}

/**
 * These cards without those of the course words waiting for a kanji ([held], by card id: see
 * CourseWordForms.heldWords). Such a word keeps its cards and its memory, but its quiz waits until
 * its kanji are learned, so it is due on no day: every count of reviews to come leaves it out.
 */
fun Map<SrsCardKey, SrsCard>.withoutHeld(held: Set<Long>): Map<SrsCardKey, SrsCard> {
    if (held.isEmpty()) return this
    val wordTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
    val heldKeys = held.mapTo(HashSet()) { it.toString() }
    return filterKeys { it.practiceType !in wordTypes || it.itemKey !in heldKeys }
}

/** True when [key] is still asked in reviews: see [reviewed]. [quizzed]: the words with a quiz card. */
fun SrsCardKey.isReviewed(settings: CourseSettings?, quizzed: Set<String>): Boolean = when (practiceType) {
    SrsPracticeType.Grammar.value -> false
    SrsPracticeType.VocabFlashcard.value -> settings == null || itemKey !in quizzed
    SrsPracticeType.LetterWriting.value -> settings == null || settings.writes
    SrsPracticeType.VocabWriting.value -> settings == null
    else -> true
}
