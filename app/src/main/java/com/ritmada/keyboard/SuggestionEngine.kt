package com.ritmada.keyboard

data class AutocorrectResult(val word: String, val undoToken: String?)

class SuggestionEngine(seed: Map<String, Map<String, Int>> = emptyMap()) {

    private val frequencies = mutableMapOf<String, MutableMap<String, Int>>()
    private val bigrams = mutableMapOf<String, MutableMap<String, MutableMap<String, Int>>>()
    private val personalWords = mutableMapOf<String, MutableSet<String>>()
    private val lastWordByLanguage = mutableMapOf<String, String>()

    init {
        seed.forEach { (language, words) ->
            val lang = normalizeLanguage(language)
            val map = linkedMapOf<String, Int>()
            words.forEach { (word, frequency) ->
                val normalized = normalizeWord(word)
                if (normalized.isNotEmpty()) map[normalized] = frequency
            }
            frequencies[lang] = map
        }
    }

    fun loadWords(language: String, words: List<String>) {
        val lang = normalizeLanguage(language)
        val map = frequencies.getOrPut(lang) { linkedMapOf() }
        var score = words.size + 1000
        for (raw in words) {
            val word = normalizeWord(raw)
            if (word.isEmpty()) continue
            val existing = map[word]
            if (existing == null || score > existing) map[word] = score
            score -= 1
        }
    }

    fun learnWord(word: String, language: String) {
        val lang = normalizeLanguage(language)
        val normalized = normalizeWord(word)
        if (normalized.isEmpty()) return
        val frequency = frequencies.getOrPut(lang) { linkedMapOf() }
        frequency[normalized] = (frequency[normalized] ?: 0) + 1
        personalWords.getOrPut(lang) { linkedSetOf() }.add(normalized)
        val previous = lastWordByLanguage[lang]
        if (previous != null && previous != normalized) {
            learnBigram(previous, normalized, lang)
        }
        lastWordByLanguage[lang] = normalized
    }

    fun learnBigram(previousWord: String, nextWord: String, language: String) {
        val lang = normalizeLanguage(language)
        val previous = normalizeWord(previousWord)
        val next = normalizeWord(nextWord)
        if (previous.isEmpty() || next.isEmpty()) return
        val languageBigrams = bigrams.getOrPut(lang) { mutableMapOf() }
        val nextMap = languageBigrams.getOrPut(previous) { mutableMapOf() }
        nextMap[next] = (nextMap[next] ?: 0) + 1
    }

    fun addPersonalWord(word: String, language: String) {
        val lang = normalizeLanguage(language)
        val normalized = normalizeWord(word)
        if (normalized.isEmpty()) return
        personalWords.getOrPut(lang) { linkedSetOf() }.add(normalized)
    }

    fun setPersonalWords(words: Collection<String>, language: String) {
        val lang = normalizeLanguage(language)
        val updated = linkedSetOf<String>()
        words.forEach { raw ->
            val normalized = normalizeWord(raw)
            if (normalized.isNotEmpty()) updated.add(normalized)
        }
        personalWords[lang] = updated
    }

    fun removePersonalWord(word: String, language: String) {
        val lang = normalizeLanguage(language)
        val normalized = normalizeWord(word)
        personalWords[lang]?.remove(normalized)
    }

    fun personalDictionary(language: String): Set<String> {
        val lang = normalizeLanguage(language)
        return personalWords[lang]?.toSet() ?: emptySet()
    }

    fun suggestions(prefix: String, language: String, limit: Int = 3): List<String> {
        val lang = normalizeLanguage(language)
        val cleanPrefix = normalizeWord(prefix)
        val frequency = frequencies[lang] ?: emptyMap()
        val personal = personalWords[lang] ?: emptySet()
        if (cleanPrefix.isEmpty()) return topWords(lang, limit)
        val candidates = LinkedHashSet<String>()
        candidates.addAll(frequency.keys.filter { it.startsWith(cleanPrefix) && it != cleanPrefix })
        candidates.addAll(personal.filter { it.startsWith(cleanPrefix) && it != cleanPrefix })
        return candidates.sortedWith(
            compareByDescending<String> { score(it, frequency, personal) }.thenBy { it }
        ).take(limit)
    }

    fun nextWords(previousWord: String, language: String, limit: Int = 3): List<String> {
        val lang = normalizeLanguage(language)
        val previous = normalizeWord(previousWord)
        val result = LinkedHashSet<String>()
        val bigramMap = bigrams[lang]?.get(previous)
        if (bigramMap != null) {
            bigramMap.entries.sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }
            ).forEach { entry ->
                if (result.size < limit && entry.key != previous) result.add(entry.key)
            }
        }
        if (result.size < limit) {
            val frequency = frequencies[lang] ?: emptyMap()
            val personal = personalWords[lang] ?: emptySet()
            val fallback = (frequency.keys + personal)
                .filter { it != previous }
                .sortedWith(
                    compareByDescending<String> { score(it, frequency, personal) }.thenBy { it }
                )
            for (candidate in fallback) {
                if (result.size >= limit) break
                result.add(candidate)
            }
        }
        return result.take(limit)
    }

    fun autocorrect(word: String, language: String): AutocorrectResult {
        val lang = normalizeLanguage(language)
        val original = word
        val normalized = normalizeWord(word)
        if (normalized.isEmpty()) return AutocorrectResult(original, null)
        if (normalized.length <= 2) return AutocorrectResult(original, null)
        val frequency = frequencies[lang] ?: emptyMap()
        val personal = personalWords[lang] ?: emptySet()
        if (frequency.containsKey(normalized) || personal.contains(normalized)) {
            return AutocorrectResult(original, null)
        }
        val maxEdits = if (normalized.length <= 4) 1 else 2
        var best: String? = null
        var bestScore = Int.MIN_VALUE
        val candidates = LinkedHashSet<String>()
        candidates.addAll(frequency.keys)
        candidates.addAll(personal)
        for (candidate in candidates) {
            if (candidate == normalized) continue
            if (kotlin.math.abs(candidate.length - normalized.length) > maxEdits) continue
            if (editDistance(normalized, candidate) <= maxEdits) {
                val candidateScore = score(candidate, frequency, personal)
                if (candidateScore > bestScore ||
                    (candidateScore == bestScore && best != null && candidate < best)
                ) {
                    bestScore = candidateScore
                    best = candidate
                }
            }
        }
        return if (best != null) {
            AutocorrectResult(matchCase(original, best), original)
        } else {
            AutocorrectResult(original, null)
        }
    }

    private fun matchCase(original: String, replacement: String): String {
        val letters = original.filter { it.isLetter() }
        if (letters.isEmpty()) return replacement
        if (letters.all { it.isUpperCase() }) return replacement.uppercase()
        val firstIndex = original.indexOfFirst { it.isLetter() }
        if (firstIndex >= 0 && original[firstIndex].isUpperCase()) {
            return replacement.replaceFirstChar { it.uppercaseChar() }
        }
        return replacement
    }

    fun shouldAutoCapitalize(textBeforeCursor: String): Boolean {
        val trimmed = textBeforeCursor.trimEnd()
        if (trimmed.isEmpty()) return true
        val last = trimmed.last()
        return last == '.' || last == '!' || last == '?'
    }

    fun doubleSpaceReplacement(textBeforeCursor: String): String? {
        if (textBeforeCursor.length < 2) return null
        if (!textBeforeCursor.endsWith(" ")) return null
        val beforeSpace = textBeforeCursor[textBeforeCursor.length - 2]
        if (!beforeSpace.isLetterOrDigit()) return null
        return ". "
    }

    fun expandShortcut(word: String, shortcuts: Map<String, String>): String? {
        if (word.isEmpty()) return null
        return shortcuts.entries
            .firstOrNull { it.key.equals(word, ignoreCase = true) }
            ?.value
    }

    private fun topWords(language: String, limit: Int): List<String> {
        val frequency = frequencies[language] ?: emptyMap()
        val personal = personalWords[language] ?: emptySet()
        return (frequency.keys + personal)
            .sortedWith(
                compareByDescending<String> { score(it, frequency, personal) }.thenBy { it }
            )
            .take(limit)
    }

    private fun score(word: String, frequency: Map<String, Int>, personal: Set<String>): Int {
        val base = frequency[word] ?: 0
        return base + if (personal.contains(word)) 100000 else 0
    }

    private fun normalizeWord(word: String): String = word.trim().lowercase()

    private fun normalizeLanguage(language: String): String = language.trim().lowercase()

    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                val insert = current[j - 1] + 1
                val delete = previous[j] + 1
                val replace = previous[j - 1] + cost
                current[j] = minOf(insert, delete, replace)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }
}
