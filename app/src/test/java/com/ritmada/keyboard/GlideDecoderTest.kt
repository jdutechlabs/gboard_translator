package com.ritmada.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlideDecoderTest {

    private val centers = mapOf(
        'c' to GlidePoint(20f, 200f),
        'a' to GlidePoint(60f, 100f),
        't' to GlidePoint(200f, 40f),
        'd' to GlidePoint(40f, 200f),
        'o' to GlidePoint(120f, 60f),
        'g' to GlidePoint(180f, 100f)
    )

    @Test
    fun resampleProducesRequestedPointCount() {
        val resampled = GlideDecoder.resample(
            listOf(GlidePoint(0f, 0f), GlidePoint(100f, 0f)),
            16
        )
        assertEquals(16, resampled.size)
        assertEquals(0f, resampled.first().x, 0.01f)
        assertEquals(100f, resampled.last().x, 0.01f)
        assertEquals(0f, resampled.first().y, 0.01f)
    }

    @Test
    fun resampleHandlesSinglePoint() {
        val resampled = GlideDecoder.resample(listOf(GlidePoint(7f, 9f)), 16)
        assertEquals(16, resampled.size)
        assertTrue(resampled.all { it.x == 7f && it.y == 9f })
    }

    @Test
    fun normalizeFitsBoundingBoxAroundOrigin() {
        val normalized = GlideDecoder.normalize(
            listOf(
                GlidePoint(20f, 200f),
                GlidePoint(60f, 100f),
                GlidePoint(200f, 40f)
            )
        )
        assertEquals(3, normalized.size)
        assertTrue(normalized.all { it.x >= -0.5001f && it.x <= 0.5001f })
        assertTrue(normalized.all { it.y >= -0.5001f && it.y <= 0.5001f })
        assertEquals(-0.5f, normalized.first().x, 0.01f)
        assertEquals(0.5f, normalized.last().x, 0.01f)
    }

    @Test
    fun decodeExactGlidePathPicksBestWord() {
        val decoder = GlideDecoder(listOf("cat", "dog"), centers)
        val catPath = listOf(centers.getValue('c'), centers.getValue('a'), centers.getValue('t'))
        val dogPath = listOf(centers.getValue('d'), centers.getValue('o'), centers.getValue('g'))
        assertEquals("cat", decoder.decode(catPath))
        assertEquals("dog", decoder.decode(dogPath))
    }

    @Test
    fun decodeIgnoresWordsOutsideLengthLimitAndUnknownLetters() {
        val decoder = GlideDecoder(
            listOf("cat", "ca", "toolongword", "zzz", "CAT"),
            centers
        )
        val path = listOf(centers.getValue('c'), centers.getValue('a'), centers.getValue('t'))
        assertEquals("cat", decoder.decode(path))
    }

    @Test
    fun decodeReturnsNullForTinyOrFarPaths() {
        val decoder = GlideDecoder(listOf("cat", "dog"), centers)
        assertNull(decoder.decode(emptyList()))
        assertNull(decoder.decode(listOf(GlidePoint(10f, 10f))))
        assertNull(
            decoder.decode(
                listOf(
                    GlidePoint(50f, 50f),
                    GlidePoint(50f, 50f),
                    GlidePoint(50f, 50f)
                )
            )
        )
        assertNull(
            decoder.decode(
                listOf(
                    GlidePoint(0f, 0f),
                    GlidePoint(0f, 250f),
                    GlidePoint(0f, 500f)
                )
            )
        )
    }

    @Test
    fun shapeCacheReturnsEmptyForTooShortWords() {
        val decoder = GlideDecoder(listOf("cat"), centers)
        assertTrue(decoder.shapeFor("ca").isEmpty())
    }
}
