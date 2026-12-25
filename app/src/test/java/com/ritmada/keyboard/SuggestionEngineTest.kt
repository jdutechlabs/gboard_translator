package com.ritmada.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionEngineTest {

    private fun englishEngine(): SuggestionEngine {
        return SuggestionEngine(
            mapOf(
                "en" to mapOf(
                    "hello" to 100,
                    "help" to 50,
                    "world" to 80,
                    "morning" to 90,
                    "night" to 40,
                    "day" to 70,
                    "cat" to 30,
                    "cut" to 10
                )
            )
        )
    }

    @Test
    fun autocorrectFixesTypoAndReturnsUndoToken() {
        val engine = englishEngine()
        val result = engine.autocorrect("helo", "en")
        assertEquals("hello", result.word)
        assertEquals("helo", result.undoToken)
    }

    @Test
    fun autocorrectLeavesExactWordUnchanged() {
        val engine = englishEngine()
        val result = engine.autocorrect("hello", "en")
        assertEquals("hello", result.word)
        assertNull(result.undoToken)
    }

    @Test
    fun autocorrectChoosesHighestFrequencyCandidate() {
        val engine = englishEngine()
        val result = engine.autocorrect("cit", "en")
        assertEquals("cat", result.word)
        assertEquals("cit", result.undoToken)
    }

    @Test
    fun autocorrectIgnoresFarCandidates() {
        val engine = englishEngine()
        val result = engine.autocorrect("xyz", "en")
        assertEquals("xyz", result.word)
        assertNull(result.undoToken)
    }

    @Test
    fun autocorrectLeavesShortWordsAlone() {
        val engine = englishEngine()
        val result = engine.autocorrect("i", "en")
        assertEquals("i", result.word)
        assertNull(result.undoToken)
        val twoLetters = engine.autocorrect("im", "en")
        assertEquals("im", twoLetters.word)
        assertNull(twoLetters.undoToken)
    }

    @Test
    fun autocorrectUsesOnlyOneEditForShortWords() {
        val shortEngine = SuggestionEngine(mapOf("en" to mapOf("abxy" to 100)))
        val shortResult = shortEngine.autocorrect("abcd", "en")
        assertEquals("abcd", shortResult.word)
        assertNull(shortResult.undoToken)

        val longEngine = SuggestionEngine(mapOf("en" to mapOf("abcxy" to 100)))
        val longResult = longEngine.autocorrect("abcde", "en")
        assertEquals("abcxy", longResult.word)
        assertEquals("abcde", longResult.undoToken)
    }

    @Test
    fun autocorrectPreservesCapitalization() {
        val engine = englishEngine()
        val titleCase = engine.autocorrect("Helo", "en")
        assertEquals("Hello", titleCase.word)
        assertEquals("Helo", titleCase.undoToken)
        val allCaps = engine.autocorrect("HELO", "en")
        assertEquals("HELLO", allCaps.word)
        assertEquals("HELO", allCaps.undoToken)
    }

    @Test
    fun nextWordUsesBigramAndFallsBackToTopFrequency() {
        val engine = englishEngine()
        engine.learnBigram("good", "morning", "en")
        val afterGood = engine.nextWords("good", "en", 3)
        assertEquals("morning", afterGood.first())
        assertTrue(afterGood.contains("hello"))
        val fallback = engine.nextWords("unknown", "en", 3)
        assertEquals("hello", fallback.first())
        assertTrue(fallback.contains("morning"))
    }

    @Test
    fun doubleSpaceProducesPeriodSpace() {
        val engine = englishEngine()
        assertNull(engine.doubleSpaceReplacement("hello"))
        assertNull(engine.doubleSpaceReplacement(" "))
        assertNull(engine.doubleSpaceReplacement("hello. "))
        assertEquals(". ", engine.doubleSpaceReplacement("hello "))
    }

    @Test
    fun shortcutExpansionIsCaseInsensitive() {
        val engine = englishEngine()
        val shortcuts = mapOf("brb" to "be right back", "omw" to "on my way")
        assertEquals("be right back", engine.expandShortcut("brb", shortcuts))
        assertEquals("be right back", engine.expandShortcut("BRB", shortcuts))
        assertNull(engine.expandShortcut("unknown", shortcuts))
        assertNull(engine.expandShortcut("", shortcuts))
    }

    @Test
    fun personalDictionaryLearnsAndRemovesWords() {
        val engine = englishEngine()
        engine.learnWord("Ritmada", "yo")
        assertTrue(engine.personalDictionary("yo").contains("ritmada"))
        engine.addPersonalWord("Lagos", "yo")
        assertTrue(engine.personalDictionary("yo").contains("lagos"))
        engine.removePersonalWord("LAGOS", "yo")
        assertFalse(engine.personalDictionary("yo").contains("lagos"))
        engine.setPersonalWords(listOf("one", "Two"), "en")
        assertTrue(engine.personalDictionary("en").contains("one"))
        assertTrue(engine.personalDictionary("en").contains("two"))
    }

    @Test
    fun languageDataIsIsolated() {
        val engine = SuggestionEngine(
            mapOf(
                "en" to mapOf("hello" to 100, "help" to 80),
                "yo" to mapOf("yoyo" to 100)
            )
        )
        assertEquals(listOf("hello", "help"), engine.suggestions("hel", "en", 3))
        assertTrue(engine.suggestions("hel", "yo", 3).isEmpty())
        assertTrue(engine.suggestions("yo", "en", 3).isEmpty())
        assertEquals(listOf("yoyo"), engine.suggestions("yo", "yo", 3))

        engine.learnWord("alpha", "en")
        assertTrue(engine.personalDictionary("en").contains("alpha"))
        assertFalse(engine.personalDictionary("yo").contains("alpha"))

        val englishCorrection = engine.autocorrect("helo", "en")
        assertEquals("hello", englishCorrection.word)
        val yorubaCorrection = engine.autocorrect("helo", "yo")
        assertEquals("helo", yorubaCorrection.word)
        assertNull(yorubaCorrection.undoToken)
    }

    @Test
    fun autoCapitalizeDetectsStartAndSentenceEnd() {
        val engine = englishEngine()
        assertTrue(engine.shouldAutoCapitalize(""))
        assertTrue(engine.shouldAutoCapitalize("hello. "))
        assertTrue(engine.shouldAutoCapitalize("hi!"))
        assertTrue(engine.shouldAutoCapitalize("what?"))
        assertFalse(engine.shouldAutoCapitalize("hello"))
        assertFalse(engine.shouldAutoCapitalize("hello, "))
    }
}
