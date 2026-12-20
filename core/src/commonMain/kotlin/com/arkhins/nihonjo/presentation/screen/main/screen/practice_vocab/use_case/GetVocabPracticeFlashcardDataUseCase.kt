package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case

import com.arkhins.nihonjo.core.VocabCardResolver
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.formattedVocabReading
import com.arkhins.nihonjo.core.app_data.data.toFurigana
import com.arkhins.nihonjo.core.app_data.data.withEmptyFurigana
import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.course.unmetKanjiParts
import com.arkhins.nihonjo.core.reader.ReaderSentences
import com.arkhins.nihonjo.core.reader.TextReader
import com.arkhins.nihonjo.core.toInfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabExampleSentence
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import com.arkhins.nihonjo.core.japanese.isKanji
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

interface GetVocabPracticeFlashcardDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard
}

class DefaultGetVocabPracticeFlashcardDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val courseWordForms: CourseWordForms,
    private val readerSentences: ReaderSentences
) : GetVocabPracticeFlashcardDataUseCase {

    private val textReader by lazy { TextReader(appDataRepository) }

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)

        // While the course runs, kanji not met yet keep their furigana on the question side,
        // so the word and its sentence can always be read. A course word with fewer than half of
        // its kanji met is taught and asked in kana; once half are met, it is taught again with them.
        val view = courseWordForms.load()
        val known = view?.known
        val kanaForNow = view?.isKanaForNow(descriptor.deckId, card.kanjiReading) == true
        val withKanjiAgain = view?.needsKanjiLesson(descriptor.deckId, card.kanjiReading, card.kanaReading) == true

        val revealedReading = if (kanaForNow) card.kanaReading.toFurigana() else card.run {
            formattedVocabReading(kanaReading, kanjiReading, furigana)
        }
        val hiddenReading = if (kanaForNow) card.kanaReading.toFurigana() else card.furigana?.withEmptyFurigana()
            ?: card.kanjiReading?.toFurigana()
            ?: card.kanaReading.toFurigana()

        // A sentence that uses this word, read as this word: 人 (ひと) is not the 人 of 大人.
        // A word in kanji gets no sentence rather than a wrong one.
        val candidates = appDataRepository.getSentencesWithText(
            text = card.kanjiReading ?: card.kanaReading,
            limit = SentenceCandidates
        )
        // A different sentence each day the word comes back: meeting a word in several contexts
        // teaches it better than one sentence seen again and again, which ends up learned by heart.
        val sentences = when (val kanji = card.kanjiReading) {
            null -> candidates
            else -> candidates.filter { it.furigana.usesWord(kanji, card.kanaReading) }
        }.take(VariedSentences)
        val day = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()
        val sentence = sentences.takeIf { it.isNotEmpty() }?.let { it[(day % it.size).toInt().let { i -> if (i < 0) i + it.size else i }] }

        // A word saved from Read anything keeps the sentence it was met in, every time.
        val ownSentence = readerSentences.get(card.kanjiReading, card.kanaReading)?.let { text ->
            runCatching { textReader.furigana(text) }.getOrNull()?.let { furigana ->
                VocabExampleSentence(
                    text = text,
                    furigana = furigana,
                    translation = OwnSentenceNote,
                    help = furigana.unmetKanjiParts(known)
                )
            }
        }

        return VocabPracticeItemData.Flashcard(
            reading = revealedReading,
            readingHelp = revealedReading.unmetKanjiParts(known),
            hiddenReading = hiddenReading,
            meaning = card.meaning,
            exampleSentence = ownSentence ?: sentence?.let {
                VocabExampleSentence(
                    text = it.value,
                    it.furigana,
                    translation = it.translation,
                    help = it.furigana.unmetKanjiParts(known)
                )
            },
            showMeaningInFront = descriptor.translationInFont,
            vocabReference = card.toInfoScreenData(),
            // What each kanji means, so a new word can be worked out from them (電 + 車).
            kanjiMeanings = if (kanaForNow) emptyList() else kanjiMeanings(card.kanjiReading.orEmpty(), card.meaning),
            writtenLater = card.kanjiReading.takeIf { kanaForNow },
            withKanjiAgain = withKanjiAgain
        )
    }


    /**
     * What each kanji of [word] means, in order and repeats included: its main meaning, but a
     * kanji written twice takes, the first time, the meaning that starts a word of [gloss] when it
     * has one. So 日曜日 (Sunday) is sun + weekday + day, not day + weekday + day.
     */
    private suspend fun kanjiMeanings(word: String, gloss: String?): List<String> {
        val kanji = word.filter { it.isKanji() }.map { it.toString() }
        val glossWords = gloss.orEmpty().lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        val meanings = kanji.distinct().associateWith { k ->
            appDataRepository.getMeanings(k).filter { "radical (no" !in it }
        }
        val seen = mutableSetOf<String>()
        return kanji.map { k ->
            val options = meanings[k].orEmpty()
            val repeated = kanji.count { it == k } > 1
            val fromGloss = options.drop(1).firstOrNull { meaning ->
                val m = meaning.lowercase()
                m.length >= 3 && glossWords.any { it.startsWith(m) }
            }
            if (repeated && seen.add(k) && fromGloss != null) fromGloss else options.firstOrNull().orEmpty()
        }
    }
}

private const val SentenceCandidates = 30

/** In place of a translation under a sentence the learner saved from their own reading. */
private const val OwnSentenceNote = "From your reading"

/** How many sentences a word goes round, a different one each day. */
private const val VariedSentences = 5

/**
 * Whether the sentence has [kanji] as a word of its own read [kana]: it never cuts through a part
 * of the sentence that has a reading, and what it covers is read [kana]. 人 read ひと passes; the
 * 人 inside 大人 (おとな) does not. Okurigana may run on into the kana after it: 食べる in 食べる。
 */
internal fun FuriganaString.usesWord(kanji: String, kana: String): Boolean {
    val text = compounds.joinToString("") { it.text }
    var from = text.indexOf(kanji)
    while (from >= 0) {
        if (readingOf(from, from + kanji.length) == kana) return true
        from = text.indexOf(kanji, from + 1)
    }
    return false
}

/** How the text from [start] to [end] is read, or null where that cuts through a part with a reading. */
private fun FuriganaString.readingOf(start: Int, end: Int): String? {
    val out = StringBuilder()
    var at = 0
    for (part in compounds) {
        val partEnd = at + part.text.length
        val from = maxOf(start, at)
        val to = minOf(end, partEnd)
        if (from < to) {
            when {
                part.annotation == null -> out.append(part.text, from - at, to - at)
                from == at && to == partEnd -> out.append(part.annotation)
                else -> return null
            }
        }
        at = partEnd
    }
    return out.toString()
}
