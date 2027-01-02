package com.arkhins.nihonjo.core.theme_manager

/**
 * The accent the app is drawn in: the main button, the current tab, page kanji and progress.
 * Each is named after a traditional Japanese colour and has a deep shade for light pages (white
 * text sits on it) and a bright one for dark pages. Rose is the house colour and the default.
 */
enum class AccentColor(
    val key: String,
    val title: String,
    val glyph: String,
    val light: Long,
    val dark: Long
) {
    Rose("rose", "Rose", "紅", 0xFFC2102F, 0xFFFF4F6D),
    Vermilion("vermilion", "Vermilion", "朱", 0xFFC22A12, 0xFFFF6B52),
    Persimmon("persimmon", "Persimmon", "柿", 0xFFB45300, 0xFFFF9F45),
    Gold("gold", "Gold", "金", 0xFF8A6500, 0xFFF2C14B),
    Bamboo("bamboo", "Bamboo", "竹", 0xFF2C7A2B, 0xFF7FD672),
    Ocean("ocean", "Ocean", "海", 0xFF00716B, 0xFF4FDAD2),
    Sky("sky", "Sky", "空", 0xFF0062A8, 0xFF6BB8FF),
    Indigo("indigo", "Indigo", "藍", 0xFF4A52C9, 0xFFA5ABFF),
    Wisteria("wisteria", "Wisteria", "藤", 0xFF7C4997, 0xFFD9A3FF),
    Sakura("sakura", "Sakura", "桜", 0xFFB5247C, 0xFFFF8AC9);

    companion object {
        fun from(key: String): AccentColor = entries.firstOrNull { it.key == key } ?: Rose
    }
}
