package com.ritmada.keyboard

enum class KeyAction {
    CHAR,
    SHIFT,
    BACKSPACE,
    SPACE,
    ENTER,
    PAGE_SYMBOLS,
    PAGE_LETTERS,
    PAGE_EMOJI,
    EMOJI_CATEGORY
}

enum class KeyboardPage { LETTERS, SYMBOLS, EMOJI }

data class Key(
    val label: String,
    val action: KeyAction,
    val code: String = "",
    val weight: Float = 1f,
    val longPressLabels: List<String> = emptyList()
)

object KeyboardLayout {

    private val LETTER_LONG_PRESS: Map<Char, List<String>> = mapOf(
        'q' to listOf("1"),
        'w' to listOf("2"),
        'e' to listOf("3", "è", "é", "ê", "ë"),
        'r' to listOf("4"),
        't' to listOf("5"),
        'y' to listOf("6", "ý", "ÿ"),
        'u' to listOf("7", "ù", "ú", "û", "ü"),
        'i' to listOf("8", "ì", "í", "î", "ï"),
        'o' to listOf("9", "ò", "ó", "ô", "õ", "ö"),
        'p' to listOf("0"),
        'a' to listOf("à", "á", "â", "ã", "ä", "å"),
        's' to listOf("ß", "§"),
        'd' to listOf("ð", "$"),
        'f' to listOf("£", "ƒ"),
        'g' to listOf("ğ", "@"),
        'h' to listOf("ħ", "#"),
        'j' to listOf("ĵ", "%"),
        'k' to listOf("ķ", "&"),
        'l' to listOf("ł", "*"),
        'z' to listOf("ž", "+", "="),
        'x' to listOf("×", "<", ">"),
        'c' to listOf("ç", "©"),
        'v' to listOf("√", "/"),
        'b' to listOf("β", "\\"),
        'n' to listOf("ñ", "~"),
        'm' to listOf("µ", "^")
    )

    fun build(
        page: KeyboardPage,
        shift: Boolean,
        numberRow: Boolean,
        emojiCategory: Int
    ): List<List<Key>> {
        return when (page) {
            KeyboardPage.LETTERS -> letters(shift, numberRow)
            KeyboardPage.SYMBOLS -> symbols()
            KeyboardPage.EMOJI -> emoji(emojiCategory)
        }
    }

    private fun letters(shift: Boolean, numberRow: Boolean): List<List<Key>> {
        val rows = ArrayList<List<Key>>()
        if (numberRow) {
            rows.add("1234567890".map { ch ->
                Key(
                    label = ch.toString(),
                    action = KeyAction.CHAR,
                    code = ch.toString(),
                    weight = 1f
                )
            })
        }
        rows.add("qwertyuiop".map { ch -> letterKey(ch, shift) })
        rows.add("asdfghjkl".map { ch -> letterKey(ch, shift) })

        val bottom = ArrayList<Key>()
        bottom.add(Key(label = "⇧", action = KeyAction.SHIFT, weight = 1.5f))
        bottom.addAll("zxcvbnm".map { ch -> letterKey(ch, shift) })
        bottom.add(Key(label = "⌫", action = KeyAction.BACKSPACE, weight = 1.5f))
        rows.add(bottom)

        rows.add(
            listOf(
                Key(label = "?123", action = KeyAction.PAGE_SYMBOLS, weight = 1.5f),
                Key(label = "😀", action = KeyAction.PAGE_EMOJI, weight = 1f),
                Key(label = "space", action = KeyAction.SPACE, code = " ", weight = 4.5f),
                Key(label = "⏎", action = KeyAction.ENTER, code = "\n", weight = 1.5f)
            )
        )
        return rows
    }

    private fun symbols(): List<List<Key>> {
        val rows = ArrayList<List<Key>>()
        rows.add("!@#$%^&*()".map { symbolKey(it.toString()) })
        rows.add("-_=+[]{};:".map { symbolKey(it.toString()) })
        rows.add(
            listOf("'", "\"", "<", ">", "/", "\\", "|", "~", "`", ",", ".")
                .map { symbolKey(it) }
        )
        rows.add(
            listOf(
                Key(label = "ABC", action = KeyAction.PAGE_LETTERS, weight = 1.6f),
                Key(label = "😀", action = KeyAction.PAGE_EMOJI, weight = 1f),
                Key(label = "space", action = KeyAction.SPACE, code = " ", weight = 4.5f),
                Key(label = "⌫", action = KeyAction.BACKSPACE, weight = 1.4f),
                Key(label = "⏎", action = KeyAction.ENTER, code = "\n", weight = 1.4f)
            )
        )
        return rows
    }

    private fun emoji(categoryIndex: Int): List<List<Key>> {
        val rows = ArrayList<List<Key>>()
        val safeIndex = categoryIndex.coerceIn(0, EmojiData.categories.size - 1)
        rows.add(
            EmojiData.categories.mapIndexed { index, category ->
                Key(
                    label = category.name,
                    action = KeyAction.EMOJI_CATEGORY,
                    code = index.toString(),
                    weight = 1f
                )
            }
        )
        val category = EmojiData.categories[safeIndex]
        category.emojis.chunked(8).forEach { chunk ->
            rows.add(chunk.map { item ->
                Key(
                    label = item.emoji,
                    action = KeyAction.CHAR,
                    code = item.emoji,
                    weight = 1f
                )
            })
        }
        rows.add(
            listOf(
                Key(label = "ABC", action = KeyAction.PAGE_LETTERS, weight = 1.6f),
                Key(label = "?123", action = KeyAction.PAGE_SYMBOLS, weight = 1.2f),
                Key(label = "space", action = KeyAction.SPACE, code = " ", weight = 4.5f),
                Key(label = "⌫", action = KeyAction.BACKSPACE, weight = 1.4f),
                Key(label = "⏎", action = KeyAction.ENTER, code = "\n", weight = 1.4f)
            )
        )
        return rows
    }

    private fun letterKey(ch: Char, shift: Boolean): Key {
        val committed = if (shift) ch.uppercaseChar().toString() else ch.toString()
        return Key(
            label = committed,
            action = KeyAction.CHAR,
            code = committed,
            weight = 1f,
            longPressLabels = LETTER_LONG_PRESS[ch] ?: emptyList()
        )
    }

    private fun symbolKey(symbol: String): Key {
        return Key(label = symbol, action = KeyAction.CHAR, code = symbol, weight = 1f)
    }
}
