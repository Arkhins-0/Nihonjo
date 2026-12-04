package com.arkhins.nihonjo.core.course

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import kotlin.random.Random

/** One question of the quick check: what does this word or kanji mean? */
data class PlacementQuestion(
    val level: JlptLevel,
    /** The word or kanji asked about. */
    val text: String,
    /** The word's reading in kana; null for a kanji. */
    val reading: String?,
    val choices: List<String>,
    val answer: Int
)

/**
 * The quick check at the start: a few words and kanji from each level, easiest level first.
 * The learner starts at the first level where fewer than [PassMark] of [PerLevel] are right.
 */
class PlacementCheck(private val appDataRepository: AppDataRepository) {

    suspend fun questions(level: JlptLevel, random: Random = Random.Default): List<PlacementQuestion> =
        withContext(Dispatchers.IO) {
            val words = appDataRepository.getImportDeckWords(level.dbValue)
                .filter { !it.meaning.isNullOrBlank() && it.kanji != null }
            val meanings = words.mapNotNull { it.meaning?.shortMeaning() }.distinct()
            val wordQuestions = words.shuffled(random).distinctBy { it.meaning?.shortMeaning() }.take(Words).map { word ->
                question(level, word.kanji!!, word.kana, word.meaning!!.shortMeaning(), meanings, random)
            }

            val kanjiQuestions = appDataRepository.getKanjiForClassification(level.dbValue)
                .shuffled(random).take(Kanji * 3)
                .mapNotNull { kanji -> appDataRepository.getMeanings(kanji).firstOrNull()?.let { kanji to it } }
                .take(Kanji)
            val kanjiMeanings = kanjiQuestions.map { it.second } +
                    appDataRepository.getKanjiForClassification(level.dbValue).shuffled(random).take(12)
                        .mapNotNull { appDataRepository.getMeanings(it).firstOrNull() }
            (wordQuestions + kanjiQuestions.map { (kanji, meaning) ->
                question(level, kanji, null, meaning, kanjiMeanings.distinct(), random)
            }).shuffled(random)
        }

    private fun question(
        level: JlptLevel,
        text: String,
        reading: String?,
        meaning: String,
        pool: List<String>,
        random: Random
    ): PlacementQuestion {
        val wrong = pool.filter { it != meaning }.shuffled(random).take(3)
        val choices = (wrong + meaning).shuffled(random)
        return PlacementQuestion(level, text, reading, choices, choices.indexOf(meaning))
    }

    companion object {
        const val Words = 5
        const val Kanji = 2
        const val PerLevel = Words + Kanji
        const val PassMark = 4

        /** The level to start at: the first one not passed, or the target when all are passed. */
        fun startLevel(scores: Map<JlptLevel, Int>, target: JlptLevel): JlptLevel =
            JlptLevel.upTo(target).firstOrNull { (scores[it] ?: 0) < PassMark } ?: target
    }
}

/** "to eat; to live on" → "to eat": the first sense, short enough for a choice. */
private fun String.shortMeaning(): String = split(';', ',').first().trim()
