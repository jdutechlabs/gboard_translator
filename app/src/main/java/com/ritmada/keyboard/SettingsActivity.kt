package com.ritmada.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        scroll.addView(root)

        root.addView(title("Ritmada Keyboard"))

        root.addView(sectionLabel("Theme"))
        val themeNames = Themes.all.map { it.name }
        val themeSpinner = Spinner(this)
        val themeAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, themeNames)
        themeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        themeSpinner.adapter = themeAdapter
        themeSpinner.setSelection(themeNames.indexOf(prefs.theme).coerceAtLeast(0))
        themeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                prefs.theme = themeNames[position]
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        root.addView(themeSpinner)

        root.addView(sectionLabel("Keyboard height"))
        val heightValue = TextView(this).apply {
            text = "${prefs.keyboardHeightDp} dp"
            textSize = 14f
            setTextColor(0xFF444444.toInt())
        }
        root.addView(heightValue)
        val heightBar = SeekBar(this)
        heightBar.max = 160
        heightBar.progress = (prefs.keyboardHeightDp - 200).coerceIn(0, 160)
        heightBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val height = 200 + progress
                prefs.keyboardHeightDp = height
                heightValue.text = "$height dp"
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
            }
        })
        root.addView(heightBar)

        root.addView(checkBox("Number row", prefs.numberRow) { prefs.numberRow = it })
        root.addView(checkBox("Sound", prefs.soundEnabled) { prefs.soundEnabled = it })
        root.addView(checkBox("Vibration", prefs.vibrationEnabled) { prefs.vibrationEnabled = it })

        root.addView(sectionLabel("One-handed mode"))
        val oneHandedOptions = listOf("off", "left", "right")
        val oneHandedSpinner = Spinner(this)
        val oneHandedAdapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_item, oneHandedOptions)
        oneHandedAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        oneHandedSpinner.adapter = oneHandedAdapter
        oneHandedSpinner.setSelection(
            oneHandedOptions.indexOf(prefs.oneHanded).coerceAtLeast(0)
        )
        oneHandedSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                prefs.oneHanded = oneHandedOptions[position]
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        root.addView(oneHandedSpinner)

        root.addView(Button(this).apply {
            text = "Enable Keyboard"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        })
        root.addView(Button(this).apply {
            text = "Switch Keyboard"
            setOnClickListener {
                getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
            }
        })
        root.addView(TextView(this).apply {
            text = "Ritmada Keyboard 2.0"
            textSize = 12f
            setTextColor(0xFF777777.toInt())
            setPadding(0, dp(24), 0, 0)
        })

        setContentView(scroll)
    }

    private fun title(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 24f
            setTextColor(0xFF1A1A1A.toInt())
            setPadding(0, 0, 0, dp(12))
        }
    }

    private fun sectionLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(0xFF1A1A1A.toInt())
            setPadding(0, dp(16), 0, dp(4))
        }
    }

    private fun checkBox(
        label: String,
        checked: Boolean,
        onChange: (Boolean) -> Unit
    ): CheckBox {
        return CheckBox(this).apply {
            text = label
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
