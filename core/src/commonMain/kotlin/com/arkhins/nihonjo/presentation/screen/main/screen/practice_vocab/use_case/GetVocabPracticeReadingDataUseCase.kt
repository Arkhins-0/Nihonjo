package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case

import com.arkhins.nihonjo.core.VocabCardResolver
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.core.ResolvedVocabCard
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabChatGap
import com.arkhins.nihonjo.core.app_data.data.buildFuriganaString
import com.arkhins.nihonjo.core.app_data.data.formattedVocabReading
import com.arkhins.nihonjo.core.app_data.data.toFurigana
import com.arkhins.nihonjo.core.app_data.data.withEncodedText
import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.course.hasKanji
import com.arkhins.nihonjo.core.course.hasUnmetKanji
import com.arkhins.nihonjo.core.japanese.isKanji
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import kotlin.random.Random
import com.arkhins.nihonjo.core.toInfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor

/**
 * The sentence with [word] taken out and [gap] in its place, or null when the word isn't there
 * or cutting it out would cut through a part that has a reading.
 */
internal fun FuriganaString.withGap(word: String, gap: String = "＿＿"): FuriganaString? {
    val text = compounds.joinToString("") { it.text }
    val start = text.indexOf(word)
    if (start < 0 || word.isEmpty()) return null
    val end = start + word.length
    val out = mutableListOf<FuriganaStringCompound>()
    var at = 0
    var placed = false
    for (part in compounds) {
        val partEnd = at + part.text.length
        if (partEnd <= start || at >= end) {
            out.add(part)
        } else {
            if (at < start) {
                if (part.annotation != null) return null
                out.add(FuriganaStringCompound(part.text.substring(0, start - at)))
            }
            if (!placed) {
                out.add(FuriganaStringCompound(gap))
                placed = true
            }
            if (partEnd > end) {
                if (part.annotation != null) return null
                out.add(FuriganaStringCompound(part.text.substring(end - at)))
            }
        }
        at = partEnd
    }
    return FuriganaString(out)
}

interface GetVocabPracticeReadingDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData.Reading
}

class DefaultGetVocabPracticeReadingDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val courseWordForms: CourseWordForms,
    private val speech: JapaneseSpeech,
) : GetVocabPracticeReadingDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData.Reading {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)

        // Now and then the question is turned round: the word in kana with its meaning, said aloud,
        // and its kanji is picked. Always picking the reading trains only one way of knowing a word.
        // Some of those are by ear alone, where the device has a Japanese voice: the word is only
        // said, and its kana and meaning come once the kanji is picked.
        val written = card.kanjiReading
        if (written != null && written.hasKanji() && Random.nextInt(100) < PICK_KANJI_SHARE) {
            val others = otherWrittenWords(written, card.kanaReading)
            val heard = speech.availability.value == SpeechAvailability.Ready && Random.nextInt(100) < HEARD_SHARE
            if (others.size >= MIN_KANJI_CHOICES - 1) return VocabPracticeItemData.Reading(
                question = card.kanaReading,
                revealedReading = card.furigana ?: formattedVocabReading(card.kanaReading, written),
                hiddenReading = card.kanaReading.toFurigana(),
                meaning = card.meaning,
                answers = (listOf(written) + others).shuffled(),
                correctAnswer = written,
                showMeaning = !heard,
                vocabReference = card.toInfoScreenData(),
                pickKanji = true,
                heard = heard
            )
        }

        // Fill the chat: a sentence that uses the word, with the word taken out, and the word is
        // picked among others. It shows the word at work, which a word on its own never does.
        if (written != null && written.hasKanji() && Random.nextInt(100) < CHAT_SHARE) {
            runCatching { chat(descriptor, card, written) }.getOrNull()?.let { return it }
        }

        val revealedReading: FuriganaString
        val hiddenReading: FuriganaString

        val question: String
        val correctAnswer: String

        var forceShowMeaning = false

        when {
            card.furigana != null -> {
                revealedReading = card.furigana
                val testCompound = revealedReading.compounds
                    .filter { it.annotation != null }
                    .random()
                question = testCompound.text
                correctAnswer = testCompound.annotation!!
                hiddenReading = revealedReading.withEncodedText(correctAnswer)
            }

            card.kanjiReading != null -> {
                revealedReading = formattedVocabReading(card.kanaReading, card.kanjiReading)
                hiddenReading = buildFuriganaString { append(card.kanjiReading) }
                question = card.kanaReading
                correctAnswer = card.kanaReading
            }

            else -> {
                val letter = card.kanaReading.random().toString()
                question = letter
                correctAnswer = letter
                revealedReading = card.kanaReading.toFurigana()
                hiddenReading = revealedReading.withEncodedText(letter)
                forceShowMeaning = card.kanaReading.length == 1
            }
        }

        val answers = listOf(correctAnswer)
            .plus(getSimilarKanjiReadings(correctAnswer))
            .distinct()
            .take(ANSWERS_COUNT)
            .shuffled()

        return VocabPracticeItemData.Reading(
            question = question,
            revealedReading = revealedReading,
            hiddenReading = hiddenReading,
            meaning = card.meaning,
            answers = answers,
            correctAnswer = correctAnswer,
            showMeaning = descriptor.showMeaning || forceShowMeaning,
            vocabReference = card.toInfoScreenData()
        )
    }

    /**
     * Other words to pick the kanji from: those of the learner's decks that look most like [written]
     * first (a kanji in common, then the same length), so the pick is made by knowing the kanji and
     * not by their number. With a course, only words whose kanji are all learned, or an unknown
     * kanji would give the wrong ones away. Words read the same way are left out: both would be right.
     */
    private suspend fun otherWrittenWords(written: String, kana: String): List<String> {
        val known = courseWordForms.load()?.known
        val kanji = written.filter { it.isKanji() }.toSet()
        return vocabCardResolver.cardsCache.await().values.asSequence()
            .filter { it.data.kanaReading != kana }
            .mapNotNull { it.data.kanjiReading }
            .filter { it != written && it.hasKanji() && (known == null || !it.hasUnmetKanji(known)) }
            .distinct()
            .toList()
            .shuffled()
            .sortedBy { other ->
                when {
                    other.any { it in kanji } -> 0
                    other.length == written.length -> 1
                    else -> 2
                }
            }
            .take(ANSWERS_COUNT - 1)
    }

    /**
     * Fill the chat, or null when the word has no sentence that fits: only a word written in kanji
     * (a kana word cut out of a sentence could be a piece of another word), in a short sentence,
     * with three other words that are not in the sentence to choose from.
     */
    private suspend fun chat(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker,
        card: ResolvedVocabCard,
        written: String
    ): VocabPracticeItemData.Reading? {
        val view = courseWordForms.load()
        // A course word still taught in kana isn't asked by its kanji.
        if (view?.isKanaForNow(descriptor.deckId, written) == true) return null

        val sentence = appDataRepository.getSentencesWithText(text = written, limit = CHAT_SENTENCES)
            .filter { it.translation.isNotBlank() && it.furigana.usesWord(written, card.kanaReading) }
            // A short sentence fits the bubble and leaves one thing to work out.
            .sortedBy { it.value.length }
            .take(3)
            .randomOrNull() ?: return null
        val question = sentence.furigana.withGap(written) ?: return null

        val known = view?.known
        // Words that end as this one does come first: a verb among verbs is a fairer choice.
        val others = vocabCardResolver.cardsCache.await().values.asSequence()
            .filter { it.data.kanaReading != card.kanaReading }
            .mapNotNull { it.data.kanjiReading }
            .filter { it != written && it.hasKanji() && it !in sentence.value && (known == null || !it.hasUnmetKanji(known)) }
            .distinct()
            .toList()
            .shuffled()
            .sortedByDescending { it.last() == written.last() }
            .take(CHAT_CHOICES - 1)
        if (others.size < CHAT_CHOICES - 1) return null

        val revealed = card.furigana ?: formattedVocabReading(card.kanaReading, written)
        return VocabPracticeItemData.Reading(
            question = written,
            revealedReading = revealed,
            hiddenReading = revealed,
            meaning = card.meaning,
            answers = others + written,
            correctAnswer = written,
            showMeaning = false,
            vocabReference = card.toInfoScreenData(),
            chat = VocabChatGap(
                question = question,
                full = sentence.furigana,
                reading = sentence.furigana.compounds.joinToString("") { it.annotation ?: it.text },
                translation = sentence.translation
            )
        )
    }

    private suspend fun getSimilarKanjiReadings(text: String): List<String> {
        val readings = mutableListOf<String>()
        readings.addAll(
            appDataRepository.getCharacterReadingsOfLength(text.length, ANSWERS_COUNT)
        )
        if (text.length > 1)
            readings.addAll(
                appDataRepository.getCharacterReadingsOfLength(text.length - 1, ANSWERS_COUNT)
            )
        return readings.shuffled()
    }

    companion object {
        private const val ANSWERS_COUNT = 8

        /** Out of a hundred questions about a word written in kanji, how many ask for the kanji. */
        private const val PICK_KANJI_SHARE = 35

        /** Out of a hundred of those, how many are asked by ear alone. */
        private const val HEARD_SHARE = 35

        /** Fewer words to pick from than this, and the reading is asked as usual. */
        private const val MIN_KANJI_CHOICES = 4

        /** Out of a hundred questions left for the reading, how many are asked as Fill the chat. */
        private const val CHAT_SHARE = 25

        /** The words to fill the gap from. */
        private const val CHAT_CHOICES = 4

        /** The sentences looked through for a short one. */
        private const val CHAT_SENTENCES = 30
    }

}