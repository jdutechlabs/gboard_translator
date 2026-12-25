package com.ritmada.keyboard

import org.junit.Assert.assertTrue
import org.junit.Test

class TranslateHelperTest {

    @Test
    fun hinglishTargetClearlyRequestsNaturalRomanScriptInEitherDirection() {
        val prompt = TranslateHelper.systemPrompt("Hinglish")

        assertTrue(prompt.contains("For English input"))
        assertTrue(prompt.contains("Hindi or Hinglish input"))
        assertTrue(prompt.contains("Latin/Roman letters only, never Devanagari"))
        assertTrue(prompt.contains("natural, conversational Hinglish"))
    }

    @Test
    fun englishTargetTranslatesHinglishByMeaning() {
        val prompt = TranslateHelper.systemPrompt("English")

        assertTrue(prompt.contains("Hinglish written in Latin letters"))
        assertTrue(prompt.contains("natural, fluent English"))
    }

    @Test
    fun alreadyTargetLanguageDoesNotTriggerAnUnrequestedReverseTranslation() {
        val prompt = TranslateHelper.systemPrompt("Hinglish")

        assertTrue(prompt.contains("rather than switching languages"))
        assertTrue(prompt.contains("Output only the translation"))
    }
}
