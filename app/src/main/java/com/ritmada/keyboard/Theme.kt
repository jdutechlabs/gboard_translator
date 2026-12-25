package com.ritmada.keyboard

data class KeyboardTheme(
    val name: String,
    val background: Int,
    val key: Int,
    val keyPressed: Int,
    val actionKey: Int,
    val text: Int,
    val accent: Int,
    val popup: Int,
    val popupText: Int,
    val topBar: Int,
    val topBarText: Int
)

object Themes {

    val LIGHT = KeyboardTheme(
        name = "light",
        background = 0xFFECEFF1.toInt(),
        key = 0xFFFFFFFF.toInt(),
        keyPressed = 0xFFCFD8DC.toInt(),
        actionKey = 0xFFE0E0E0.toInt(),
        text = 0xFF111111.toInt(),
        accent = 0xFF2E7D32.toInt(),
        popup = 0xFFFFFFFF.toInt(),
        popupText = 0xFF111111.toInt(),
        topBar = 0xFFDDE3E6.toInt(),
        topBarText = 0xFF111111.toInt()
    )

    val DARK = KeyboardTheme(
        name = "dark",
        background = 0xFF1A1A1A.toInt(),
        key = 0xFF2F2F2F.toInt(),
        keyPressed = 0xFF545454.toInt(),
        actionKey = 0xFF262626.toInt(),
        text = 0xFFFFFFFF.toInt(),
        accent = 0xFF2E7D32.toInt(),
        popup = 0xFF3E3E3E.toInt(),
        popupText = 0xFFFFFFFF.toInt(),
        topBar = 0xFF202020.toInt(),
        topBarText = 0xFFFFFFFF.toInt()
    )

    val OCEAN = KeyboardTheme(
        name = "ocean",
        background = 0xFF0B2638.toInt(),
        key = 0xFF123B56.toInt(),
        keyPressed = 0xFF1E6288.toInt(),
        actionKey = 0xFF0E3047.toInt(),
        text = 0xFFE6F7FF.toInt(),
        accent = 0xFF26A69A.toInt(),
        popup = 0xFF174A67.toInt(),
        popupText = 0xFFFFFFFF.toInt(),
        topBar = 0xFF0E3047.toInt(),
        topBarText = 0xFFE6F7FF.toInt()
    )

    val SUNSET = KeyboardTheme(
        name = "sunset",
        background = 0xFF2D1B2E.toInt(),
        key = 0xFF4A2C4D.toInt(),
        keyPressed = 0xFF6A3D6E.toInt(),
        actionKey = 0xFF38203A.toInt(),
        text = 0xFFFFF1E6.toInt(),
        accent = 0xFFE07A5F.toInt(),
        popup = 0xFF5A355D.toInt(),
        popupText = 0xFFFFF1E6.toInt(),
        topBar = 0xFF38203A.toInt(),
        topBarText = 0xFFFFF1E6.toInt()
    )

    val FOREST = KeyboardTheme(
        name = "forest",
        background = 0xFF14261A.toInt(),
        key = 0xFF234231.toInt(),
        keyPressed = 0xFF356349.toInt(),
        actionKey = 0xFF1B3324.toInt(),
        text = 0xFFE8F5E9.toInt(),
        accent = 0xFF66BB6A.toInt(),
        popup = 0xFF2C513B.toInt(),
        popupText = 0xFFE8F5E9.toInt(),
        topBar = 0xFF1B3324.toInt(),
        topBarText = 0xFFE8F5E9.toInt()
    )

    val all: List<KeyboardTheme> = listOf(LIGHT, DARK, OCEAN, SUNSET, FOREST)

    fun byName(name: String): KeyboardTheme {
        return all.firstOrNull { it.name == name } ?: DARK
    }
}
