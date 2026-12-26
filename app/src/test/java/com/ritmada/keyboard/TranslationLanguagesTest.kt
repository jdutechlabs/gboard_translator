package com.ritmada.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationLanguagesTest {

    @Test
    fun defaultsAreEnglishToHinglish() {
        assertEquals("English", TranslationLanguages.DEFAULT_SOURCE)
        assertEquals("Hinglish", TranslationLanguages.DEFAULT_TARGET)
        assertEquals("English", TranslationLanguages.normalizeSource(null))
        assertEquals("Hinglish", TranslationLanguages.normalizeTarget("Unknown"))
    }

    @Test
    fun sourceListAllowsDetectionButTargetListDoesNot() {
        assertTrue(TranslationLanguages.sourceLanguages.contains(TranslationLanguages.DETECT))
        assertFalse(TranslationLanguages.targetLanguages.contains(TranslationLanguages.DETECT))
        assertTrue(TranslationLanguages.languages.containsAll(TranslationLanguages.targetLanguages))
    }

    @Test
    fun invalidValuesNormalizeToDefaults() {
        assertEquals("English", TranslationLanguages.normalizeSource("Klingon"))
        assertEquals("Hinglish", TranslationLanguages.normalizeTarget("Klingon"))
        assertEquals("Arabic", TranslationLanguages.normalizeTarget("Arabic"))
        assertEquals("Detect language", TranslationLanguages.normalizeSource("Detect language"))
    }

    @Test
    fun swapsConcreteLanguagePairsInBothDirections() {
        assertEquals(
            "Hinglish" to "English",
            TranslationLanguages.swapPair("English", "Hinglish")
        )
        assertEquals(
            "English" to "Hinglish",
            TranslationLanguages.swapPair("Hinglish", "English")
        )
        assertEquals(
            "English" to "French",
            TranslationLanguages.swapPair("French", "English")
        )
    }

    @Test
    fun swapsDetectionToConcretePair() {
        assertEquals(
            "English" to "Hinglish",
            TranslationLanguages.swapPair("Detect language", "English")
        )
        assertEquals(
            "Hinglish" to "English",
            TranslationLanguages.swapPair("Detect language", "Hinglish")
        )
        assertEquals(
            "French" to "English",
            TranslationLanguages.swapPair("Detect language", "French")
        )
    }
}
