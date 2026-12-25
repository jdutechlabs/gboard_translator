package com.ritmada.keyboard

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class KeyboardContainer(
    context: Context,
    prefs: Prefs,
    listener: KeyboardView.Listener
) : LinearLayout(context) {

    private val topBar: LinearLayout
    private val suggestionViews: List<TextView>
    val keyboardView: KeyboardView

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.rgb(26, 26, 26))

        topBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            visibility = GONE
        }
        suggestionViews = List(3) {
            TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
                setTextColor(Color.WHITE)
                textSize = 14f
                gravity = Gravity.CENTER
                maxLines = 1
                setOnClickListener {
                    val text = text.toString()
                    if (text.isNotEmpty()) listener.onTextCommit(text)
                }
            }.also { topBar.addView(it) }
        }
        addView(
            topBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        keyboardView = KeyboardView(context).apply {
            this.listener = listener
            soundEnabled = prefs.soundEnabled
            hapticsEnabled = prefs.vibrationEnabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        addView(keyboardView)
    }

    fun setShift(shift: Boolean) {
        keyboardView.setShift(shift)
    }

    fun setPasswordMode(password: Boolean) {
        if (password) {
            suggestionViews.forEach { it.text = "" }
        }
    }
}
