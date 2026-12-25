package com.ritmada.keyboard

import kotlin.math.sqrt

data class GlidePoint(val x: Float, val y: Float)

class GlideDecoder(
    words: Collection<String>,
    private val keyCenters: Map<Char, GlidePoint>
) {

    private val words: List<String> = words
        .asSequence()
        .map { it.trim().lowercase() }
        .filter { word ->
            word.length in 3..10 &&
                word.all { keyCenters.containsKey(it) }
        }
        .distinct()
        .toList()

    private val shapeCache = mutableMapOf<String, List<GlidePoint>>()

    fun decode(path: List<GlidePoint>): String? {
        if (path.size < 2) return null
        val normalizedPath = normalize(resample(path, SAMPLE_COUNT))
        var bestWord: String? = null
        var bestDistance = Float.MAX_VALUE
        for (word in words) {
            val shape = shapeFor(word)
            if (shape.size != SAMPLE_COUNT) continue
            val distance = averageDistance(normalizedPath, shape)
            if (distance < bestDistance) {
                bestDistance = distance
                bestWord = word
            }
        }
        return if (bestWord != null && bestDistance <= MAX_DISTANCE) bestWord else null
    }

    fun shapeFor(word: String): List<GlidePoint> {
        val key = word.trim().lowercase()
        if (key.length !in 3..10) return emptyList()
        return shapeCache.getOrPut(key) {
            val raw = key.mapNotNull { keyCenters[it] }
            if (raw.size != key.length) {
                emptyList()
            } else {
                normalize(resample(raw, SAMPLE_COUNT))
            }
        }
    }

    companion object {
        const val SAMPLE_COUNT = 16
        const val MAX_DISTANCE = 0.35f

        fun resample(points: List<GlidePoint>, count: Int = SAMPLE_COUNT): List<GlidePoint> {
            if (points.isEmpty()) return emptyList()
            val targetCount = count.coerceAtLeast(1)
            if (points.size == 1 || targetCount == 1) {
                return List(targetCount) { points.first() }
            }
            val cumulative = FloatArray(points.size)
            for (i in 1 until points.size) {
                val dx = points[i].x - points[i - 1].x
                val dy = points[i].y - points[i - 1].y
                cumulative[i] = cumulative[i - 1] + sqrt(dx * dx + dy * dy)
            }
            val total = cumulative.last()
            if (total <= 0.0001f) {
                return List(targetCount) { points.first() }
            }
            val result = ArrayList<GlidePoint>(targetCount)
            var segment = 1
            for (i in 0 until targetCount) {
                val target = total * i / (targetCount - 1)
                while (segment < points.size && cumulative[segment] < target) segment++
                if (segment >= points.size) {
                    result.add(points.last())
                } else {
                    val previous = cumulative[segment - 1]
                    val segmentLength = cumulative[segment] - previous
                    val fraction = if (segmentLength <= 0.0001f) {
                        0f
                    } else {
                        ((target - previous) / segmentLength).coerceIn(0f, 1f)
                    }
                    val start = points[segment - 1]
                    val end = points[segment]
                    result.add(
                        GlidePoint(
                            start.x + (end.x - start.x) * fraction,
                            start.y + (end.y - start.y) * fraction
                        )
                    )
                }
            }
            return result
        }

        fun normalize(points: List<GlidePoint>): List<GlidePoint> {
            if (points.isEmpty()) return emptyList()
            var minX = points.first().x
            var maxX = points.first().x
            var minY = points.first().y
            var maxY = points.first().y
            for (point in points) {
                if (point.x < minX) minX = point.x
                if (point.x > maxX) maxX = point.x
                if (point.y < minY) minY = point.y
                if (point.y > maxY) maxY = point.y
            }
            val width = maxX - minX
            val height = maxY - minY
            val maxDimension = maxOf(width, height)
            val scale = if (maxDimension > 0.0001f) maxDimension else 1f
            val centerX = (minX + maxX) / 2f
            val centerY = (minY + maxY) / 2f
            return points.map { point ->
                GlidePoint(
                    (point.x - centerX) / scale,
                    (point.y - centerY) / scale
                )
            }
        }

        private fun averageDistance(first: List<GlidePoint>, second: List<GlidePoint>): Float {
            val count = minOf(first.size, second.size)
            if (count == 0) return Float.MAX_VALUE
            var total = 0f
            for (i in 0 until count) {
                val dx = first[i].x - second[i].x
                val dy = first[i].y - second[i].y
                total += sqrt(dx * dx + dy * dy)
            }
            return total / count
        }
    }
}
