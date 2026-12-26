package com.ritmada.keyboard

object TranslationLanguages {
    const val DETECT = "Detect language"
    const val ENGLISH = "English"
    const val HINGLISH = "Hinglish"
    const val PIDGIN = "Pidgin"
    const val YORUBA = "Yoruba"
    const val HAUSA = "Hausa"
    const val IGBO = "Igbo"
    const val FRENCH = "French"
    const val ARABIC = "Arabic"

    const val DEFAULT_SOURCE = ENGLISH
    const val DEFAULT_TARGET = HINGLISH

    val languages: List<String> = listOf(
        ENGLISH,
        HINGLISH,
        PIDGIN,
        YORUBA,
        HAUSA,
        IGBO,
        FRENCH,
        ARABIC
    )
    val sourceLanguages: List<String> = listOf(DETECT) + languages
    val targetLanguages: List<String> = languages

    fun normalizeSource(value: String?): String {
        return if (value != null && value in sourceLanguages) value else DEFAULT_SOURCE
    }

    fun normalizeTarget(value: String?): String {
        return if (value != null && value in targetLanguages) value else DEFAULT_TARGET
    }

    fun swapPair(source: String?, target: String?): Pair<String, String> {
        val from = normalizeSource(source)
        val to = normalizeTarget(target)
        if (from == DETECT) {
            val newTarget = if (to == ENGLISH) HINGLISH else ENGLISH
            return to to newTarget
        }
        return to to from
    }
}
