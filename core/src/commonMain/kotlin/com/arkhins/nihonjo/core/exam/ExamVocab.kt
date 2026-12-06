package com.arkhins.nihonjo.core.exam

import kotlinx.serialization.Serializable

/**
 * files/course/exam_vocab_nX.json: the written vocabulary questions of the real paper that can't be
 * made from the word list alone. 文脈規定 (a word that fits the blank), 言い換え類義 (the closest
 * meaning to the 【marked】 part) and, from N4, 用法 (the one sentence that uses the word rightly).
 */
@Serializable
data class ExamVocabFile(
    val level: String = "",
    val context: List<VocabItem> = emptyList(),
    val paraphrase: List<VocabItem> = emptyList(),
    val usage: List<UsageItem> = emptyList()
)

/** A sentence with a blank （　） or a 【marked】 part, four choices, and why each is right or not. */
@Serializable
data class VocabItem(
    val id: String,
    val sentence: String,
    val choices: List<String>,
    val answer: Int,
    val en: String = "",
    val reasons: List<String> = emptyList()
)

/** A word and four sentences that use it; one uses it rightly. */
@Serializable
data class UsageItem(
    val id: String,
    val word: String,
    val choices: List<String>,
    val answer: Int,
    val en: String = "",
    val reasons: List<String> = emptyList()
)
