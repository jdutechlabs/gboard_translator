package com.ritmada.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER_HORIZONTAL
        root.setPadding(dp(24), dp(32), dp(24), dp(24))

        val title = TextView(this).apply {
            text = "Ritmada Keyboard"
            textSize = 24f
            setTextColor(0xFF1A1A1A.toInt())
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Keyboard preferences will appear here in the next update."
            textSize = 16f
            setTextColor(0xFF555555.toInt())
            setPadding(0, dp(12), 0, dp(24))
        }
        root.addView(subtitle)

        val enable = Button(this).apply {
            text = "Enable Keyboard"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }
        root.addView(enable)

        val pick = Button(this).apply {
            text = "Switch Keyboard"
            setOnClickListener {
                getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
            }
        }
        root.addView(pick)

        setContentView(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
