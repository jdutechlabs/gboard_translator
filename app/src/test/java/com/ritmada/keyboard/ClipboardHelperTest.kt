package com.ritmada.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardHelperTest {

    @Test
    fun passwordFieldAndBlankTextAreFiltered() {
        assertFalse(ClipboardHelper.isAllowed(true, "secret"))
        assertFalse(ClipboardHelper.isAllowed(false, null))
        assertFalse(ClipboardHelper.isAllowed(false, "   "))
        assertTrue(ClipboardHelper.isAllowed(false, "hello"))
    }

    @Test
    fun historyFiltersDuplicatesAndKeepsPinnedEntries() {
        var history = emptyList<ClipEntry>()
        history = ClipboardHelper.addToHistory(history, "hello", 1L)
        history = ClipboardHelper.addToHistory(history, "secret", 2L)
        history = ClipboardHelper.togglePinned(history, "secret")
        history = ClipboardHelper.addToHistory(history, "hello", 3L)

        assertEquals(2, history.size)
        assertEquals("hello", history.first().text)
        assertTrue(history.any { it.text == "secret" && it.pinned })
    }

    @Test
    fun historyKeepsPinnedWhenTrimmingToLimitAndCapsSize() {
        var history = emptyList<ClipEntry>()
        history = ClipboardHelper.addToHistory(history, "keep me", 0L)
        history = ClipboardHelper.togglePinned(history, "keep me")
        for (i in 1..40) {
            history = ClipboardHelper.addToHistory(history, "item $i", i.toLong(), max = 30)
        }
        assertEquals(30, history.size)
        assertTrue(history.any { it.text == "keep me" && it.pinned })
        assertTrue(history.first().pinned)
        assertEquals("item 40", history.first { !it.pinned }.text)
    }

    @Test
    fun filterHistoryMatchesCaseInsensitiveQueryAndOrdersPinnedFirst() {
        val entries = listOf(
            ClipEntry("Hello World", pinned = false, time = 3L),
            ClipEntry("pinned note", pinned = true, time = 1L),
            ClipEntry("world peace", pinned = false, time = 2L)
        )
        val all = ClipboardHelper.filterHistory(entries, "")
        assertEquals("pinned note", all.first().text)

        val matching = ClipboardHelper.filterHistory(entries, "WORLD")
        assertEquals(listOf("Hello World", "world peace"), matching.map { it.text })
    }

    @Test
    fun removeAndTogglePinUpdateMatchingEntries() {
        val entries = listOf(
            ClipEntry("one", pinned = false, time = 1L),
            ClipEntry("two", pinned = false, time = 2L)
        )
        val pinned = ClipboardHelper.togglePinned(entries, "one")
        assertTrue(pinned.first { it.text == "one" }.pinned)
        assertFalse(pinned.first { it.text == "two" }.pinned)

        val removed = ClipboardHelper.removeFromHistory(pinned, "one")
        assertEquals(listOf("two"), removed.map { it.text })
    }

    @Test
    fun addToHistoryIgnoresBlankText() {
        val existing = listOf(ClipEntry("one"))
        assertEquals(existing, ClipboardHelper.addToHistory(existing, "  "))
    }
}
