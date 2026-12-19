package com.example.floatingtranslator

import com.google.mlkit.nl.translate.TranslateLanguage

enum class Script { LATIN, CHINESE, JAPANESE, KOREAN }

data class Lang(val name: String, val code: String, val script: Script = Script.LATIN) {
    override fun toString() = name
}

object Langs {
    val all = listOf(
        Lang("Indonesia", TranslateLanguage.INDONESIAN),
        Lang("Inggris (English)", TranslateLanguage.ENGLISH),
        Lang("Mandarin (中文)", TranslateLanguage.CHINESE, Script.CHINESE),
        Lang("Jepang (日本語)", TranslateLanguage.JAPANESE, Script.JAPANESE),
        Lang("Korea (한국어)", TranslateLanguage.KOREAN, Script.KOREAN),
        Lang("Spanyol", TranslateLanguage.SPANISH),
        Lang("Prancis", TranslateLanguage.FRENCH),
        Lang("Jerman", TranslateLanguage.GERMAN),
        Lang("Portugis", TranslateLanguage.PORTUGUESE),
        Lang("Italia", TranslateLanguage.ITALIAN),
        Lang("Turki", TranslateLanguage.TURKISH),
        Lang("Vietnam", TranslateLanguage.VIETNAMESE),
    )
}
