package com.ritmada.keyboard

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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

    @Test
    fun sourceLanguageIsExplicitWhenNotDetecting() {
        val prompt = TranslateHelper.systemPrompt("English", "Hinglish")

        assertTrue(prompt.contains("source language is English"))
        assertTrue(prompt.contains("from English into Hinglish"))
        assertTrue(prompt.contains("natural, conversational Hinglish"))
        assertFalse(prompt.contains("Detect the source language automatically"))
    }

    @Test
    fun hinglishToEnglishPromptMakesDirectionExplicit() {
        val prompt = TranslateHelper.systemPrompt("Hinglish", "English")

        assertTrue(prompt.contains("source language is Hinglish"))
        assertTrue(prompt.contains("from Hinglish into English"))
        assertTrue(prompt.contains("Hinglish written in Latin letters"))
        assertTrue(prompt.contains("natural, fluent English"))
    }

    @Test
    fun detectLanguageUsesSourceAgnosticPromptForOtherTargets() {
        val prompt = TranslateHelper.systemPrompt("Detect language", "Arabic")

        assertTrue(prompt.contains("Detect the source language automatically"))
        assertTrue(prompt.contains("Translate into Arabic"))
        assertTrue(prompt.contains("natural, fluent phrasing"))
    }

    @Test
    fun sameLanguagePromptKeepsInputUnchanged() {
        val prompt = TranslateHelper.systemPrompt("French", "French")

        assertTrue(prompt.contains("already French"))
        assertTrue(prompt.contains("rather than switching languages"))
        assertTrue(prompt.contains("Output only the translation"))
        assertFalse(prompt.contains("Translate into French"))
    }

    @Test
    fun maxTokensGrowsWithTextAndStaysBounded() {
        assertEquals(1024, TranslateHelper.maxTokensFor("short"))
        val medium = TranslateHelper.maxTokensFor("word ".repeat(1600))
        assertTrue(medium > 1024)
        assertTrue(medium < 8192)
        assertEquals(8192, TranslateHelper.maxTokensFor("word ".repeat(20_000)))
    }

    @Test
    fun truncatedResponseReturnsClearErrorInsteadOfPartialTranslation() {
        listOf("length", "max_tokens").forEach { reason ->
            val body = JSONObject()
                .put(
                    "choices",
                    JSONArray().put(
                        JSONObject()
                            .put("finish_reason", reason)
                            .put(
                                "message",
                                JSONObject().put("content", "partial translation")
                            )
                    )
                )
                .toString()

            val result = TranslateHelper.parseResponse(body)

            assertNull(result.text)
            assertTrue(result.error.orEmpty().contains("too long"))
            assertTrue(result.error.orEmpty().contains("shorter section"))
        }
    }

    @Test
    fun successfulResponseReturnsTrimmedTranslation() {
        val body = JSONObject()
            .put(
                "choices",
                JSONArray().put(
                    JSONObject()
                        .put("finish_reason", "stop")
                        .put(
                            "message",
                            JSONObject().put("content", "  Namaste, dost! \n")
                        )
                )
            )
            .toString()

        val result = TranslateHelper.parseResponse(body)

        assertEquals("Namaste, dost!", result.text)
        assertNull(result.error)
    }

    @Test
    fun emptyAndMalformedResponsesReturnFriendlyErrors() {
        assertEquals("Empty translation response", TranslateHelper.parseResponse("").error)
        assertEquals("Translation failed", TranslateHelper.parseResponse("not json").error)
        assertEquals(
            "Translation failed",
            TranslateHelper.parseResponse("{\"choices\":[]}").error
        )
    }
}
