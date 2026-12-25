package com.ritmada.keyboard

enum class KeyAction { CHAR, SHIFT, BACKSPACE, SPACE, ENTER }

data class Key(
    val label: String,
    val action: KeyAction,
    val code: String = "",
    val weight: Float = 1f,
    val longPressLabels: List<String> = emptyList()
)

object KeyboardLayout {

    fun qwerty(shift: Boolean): List<List<Key>> {
        val top = "qwertyuiop".mapIndexed { index, ch ->
            letterKey(ch, shift, listOf(((index + 1) % 10).toString()))
        }
        val middle = "asdfghjkl".map { ch -> letterKey(ch, shift, emptyList()) }
        val bottomLetters = "zxcvbnm".map { ch -> letterKey(ch, shift, emptyList()) }
        val bottom = ArrayList<Key>()
        bottom.add(Key(label = "⇧", action = KeyAction.SHIFT, weight = 1.5f))
        bottom.addAll(bottomLetters)
        bottom.add(Key(label = "⌫", action = KeyAction.BACKSPACE, weight = 1.5f))
        val spaceRow = listOf(
            Key(label = "space", action = KeyAction.SPACE, code = " ", weight = 5f),
            Key(label = "⏎", action = KeyAction.ENTER, code = "\n", weight = 1.5f)
        )
        return listOf(top, middle, bottom, spaceRow)
    }

    private fun letterKey(ch: Char, shift: Boolean, longPress: List<String>): Key {
        val committed = if (shift) ch.uppercaseChar().toString() else ch.toString()
        return Key(
            label = committed,
            action = KeyAction.CHAR,
            code = committed,
            weight = 1f,
            longPressLabels = longPress
        )
    }
}
