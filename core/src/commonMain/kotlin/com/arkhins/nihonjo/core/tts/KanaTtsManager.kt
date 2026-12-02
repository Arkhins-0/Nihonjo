package com.arkhins.nihonjo.core.tts

import com.arkhins.nihonjo.core.japanese.KanaReading

interface KanaVoiceData {
    val assetPath: String
    val clips: List<KanaCharacterVoiceClipData>
}

data class KanaCharacterVoiceClipData(
    val romaji: String,
    val clipStartSec: Double,
    val clipEndSec: Double?
)

interface KanaTtsManager {
    suspend fun speak(reading: KanaReading)
}