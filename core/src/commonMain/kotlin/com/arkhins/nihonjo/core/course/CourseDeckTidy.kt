package com.arkhins.nihonjo.core.course

/** A card of a course word deck: how the word is written and the dictionary word it points at. */
data class DeckWord(val cardId: Long, val kanji: String?, val kana: String, val wordId: Long?)

/**
 * The cards to take out of a course word deck after the dictionary's list for its level was
 * corrected: a card pointing at a word the list no longer has, while another card of the deck is
 * written the same (same kanji and kana) and points at a word the list has. ボタン was once listed
 * twice, and one of the two pointed at 牡丹, the peony.
 *
 * A card the learner added themselves is written like no listed card's twin, so it is left alone,
 * and nothing is taken out when the list could not be read ([listed] empty).
 */
fun supersededCards(deck: List<DeckWord>, listed: Set<Long>): List<Long> {
    if (listed.isEmpty()) return emptyList()
    val kept = deck.filter { it.wordId != null && it.wordId in listed }.map { it.kanji to it.kana }.toSet()
    return deck
        .filter { it.wordId != null && it.wordId !in listed && (it.kanji to it.kana) in kept }
        .map { it.cardId }
}
