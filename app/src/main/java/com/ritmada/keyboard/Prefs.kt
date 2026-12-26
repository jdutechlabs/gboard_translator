package com.ritmada.keyboard

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("ritmada_keyboard_prefs", Context.MODE_PRIVATE)

    init {
        migrateTranslationDefaults()
    }

    var theme: String
        get() = sp.getString("theme", "dark") ?: "dark"
        set(value) {
            sp.edit().putString("theme", value).apply()
        }

    var keyboardHeightDp: Int
        get() = sp.getInt("keyboard_height_dp", 260)
        set(value) {
            sp.edit().putInt("keyboard_height_dp", value.coerceIn(200, 360)).apply()
        }

    var numberRow: Boolean
        get() = sp.getBoolean("number_row", false)
        set(value) {
            sp.edit().putBoolean("number_row", value).apply()
        }

    var soundEnabled: Boolean
        get() = sp.getBoolean("sound_enabled", true)
        set(value) {
            sp.edit().putBoolean("sound_enabled", value).apply()
        }

    var vibrationEnabled: Boolean
        get() = sp.getBoolean("vibration_enabled", true)
        set(value) {
            sp.edit().putBoolean("vibration_enabled", value).apply()
        }

    var oneHanded: String
        get() = sp.getString("one_handed", "off") ?: "off"
        set(value) {
            sp.edit().putString("one_handed", value).apply()
        }

    var glideEnabled: Boolean
        get() = sp.getBoolean("glide_enabled", false)
        set(value) {
            sp.edit().putBoolean("glide_enabled", value).apply()
        }

    var languagesEnabled: Set<String>
        get() = sp.getStringSet("languages_enabled", null)?.toSet()
            ?: setOf("en", "pcm", "yo", "ha", "ig")
        set(value) {
            sp.edit().putStringSet("languages_enabled", value).apply()
        }

    var currentLanguage: String
        get() = sp.getString("current_language", "en") ?: "en"
        set(value) {
            sp.edit().putString("current_language", value).apply()
        }

    var translateSource: String
        get() = TranslationLanguages.normalizeSource(sp.getString(KEY_TRANSLATE_SOURCE, null))
        set(value) {
            sp.edit()
                .putString(
                    KEY_TRANSLATE_SOURCE,
                    TranslationLanguages.normalizeSource(value)
                )
                .apply()
        }

    var translateTarget: String
        get() = TranslationLanguages.normalizeTarget(sp.getString(KEY_TRANSLATE_TARGET, null))
        set(value) {
            sp.edit()
                .putString(
                    KEY_TRANSLATE_TARGET,
                    TranslationLanguages.normalizeTarget(value)
                )
                .apply()
        }

    private fun migrateTranslationDefaults() {
        if (sp.getInt(KEY_TRANSLATE_DEFAULTS_VERSION, 0) >= TRANSLATE_DEFAULTS_VERSION) return
        val storedTarget = sp.getString(KEY_TRANSLATE_TARGET, null)
        val migratedTarget = if (storedTarget == null) {
            TranslationLanguages.DEFAULT_TARGET
        } else {
            val normalized = TranslationLanguages.normalizeTarget(storedTarget)
            if (normalized == TranslationLanguages.ENGLISH) {
                TranslationLanguages.DEFAULT_TARGET
            } else {
                normalized
            }
        }
        val editor = sp.edit()
            .putString(KEY_TRANSLATE_TARGET, migratedTarget)
            .putInt(KEY_TRANSLATE_DEFAULTS_VERSION, TRANSLATE_DEFAULTS_VERSION)
        if (!sp.contains(KEY_TRANSLATE_SOURCE)) {
            editor.putString(KEY_TRANSLATE_SOURCE, TranslationLanguages.DEFAULT_SOURCE)
        }
        editor.apply()
    }

    fun personalDictionary(lang: String): Set<String> {
        return sp.getStringSet("dict_$lang", null)?.toSet() ?: emptySet()
    }

    fun addPersonalWord(lang: String, word: String) {
        val normalized = word.trim().lowercase()
        if (normalized.isEmpty()) return
        val updated = personalDictionary(lang) + normalized
        sp.edit().putStringSet("dict_$lang", updated).apply()
    }

    fun removePersonalWord(lang: String, word: String) {
        val normalized = word.trim().lowercase()
        val updated = personalDictionary(lang) - normalized
        sp.edit().putStringSet("dict_$lang", updated).apply()
    }

    fun shortcuts(): Map<String, String> {
        val raw = sp.getString("shortcuts", "") ?: ""
        if (raw.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, String>()
        raw.split("\n").forEach { line ->
            val index = line.indexOf('=')
            if (index > 0) {
                val key = line.substring(0, index).trim()
                val value = line.substring(index + 1)
                if (key.isNotEmpty()) result[key] = value
            }
        }
        return result
    }

    fun setShortcuts(map: Map<String, String>) {
        val raw = map.entries.joinToString("\n") { "${it.key}=${it.value}" }
        sp.edit().putString("shortcuts", raw).apply()
    }

    private companion object {
        const val KEY_TRANSLATE_SOURCE = "translate_source"
        const val KEY_TRANSLATE_TARGET = "translate_target"
        const val KEY_TRANSLATE_DEFAULTS_VERSION = "translate_defaults_version"
        const val TRANSLATE_DEFAULTS_VERSION = 2
    }
}
