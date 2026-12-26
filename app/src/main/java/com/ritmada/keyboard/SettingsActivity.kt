package com.ritmada.keyboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private var voiceStatusView: TextView? = null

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
        root.addView(checkBox("Glide typing", prefs.glideEnabled) { prefs.glideEnabled = it })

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

        root.addView(sectionLabel("Languages"))
        val languageOrder = listOf("en", "pcm", "yo", "ha", "ig")
        val languageLabels = mapOf(
            "en" to "English",
            "pcm" to "Pidgin",
            "yo" to "Yoruba",
            "ha" to "Hausa",
            "ig" to "Igbo"
        )
        for (code in languageOrder) {
            root.addView(CheckBox(this).apply {
                text = "Enable ${languageLabels[code] ?: code}"
                isChecked = prefs.languagesEnabled.contains(code)
                setOnCheckedChangeListener { _, checked ->
                    val updated = prefs.languagesEnabled.toMutableSet()
                    if (checked) updated.add(code) else updated.remove(code)
                    if (updated.isEmpty()) updated.add("en")
                    prefs.languagesEnabled = updated
                }
            })
        }
        root.addView(sectionLabel("Active language"))
        val currentLanguageSpinner = Spinner(this)
        val languageNames = languageOrder.map { languageLabels[it] ?: it }
        val languageAdapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_item, languageNames)
        languageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        currentLanguageSpinner.adapter = languageAdapter
        currentLanguageSpinner.setSelection(
            languageOrder.indexOf(prefs.currentLanguage).coerceAtLeast(0)
        )
        var refreshDictionaryDisplay: () -> Unit = {}
        currentLanguageSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    prefs.currentLanguage = languageOrder[position]
                    refreshDictionaryDisplay()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {
                }
            }
        root.addView(currentLanguageSpinner)

        root.addView(sectionLabel("Personal dictionary"))
        val dictInput = EditText(this).apply {
            hint = "Word"
        }
        val dictList = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF555555.toInt())
        }
        refreshDictionaryDisplay = {
            val words = prefs.personalDictionary(prefs.currentLanguage).sorted()
            dictList.text = if (words.isEmpty()) "(empty)" else words.joinToString(", ")
        }
        refreshDictionaryDisplay()
        root.addView(dictInput)
        root.addView(Button(this).apply {
            text = "Add word"
            setOnClickListener {
                val word = dictInput.text.toString().trim()
                if (word.isNotEmpty()) {
                    prefs.addPersonalWord(prefs.currentLanguage, word)
                    dictInput.text.clear()
                    refreshDictionaryDisplay()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "Remove word"
            setOnClickListener {
                val word = dictInput.text.toString().trim()
                if (word.isNotEmpty()) {
                    prefs.removePersonalWord(prefs.currentLanguage, word)
                    dictInput.text.clear()
                    refreshDictionaryDisplay()
                }
            }
        })
        root.addView(dictList)

        root.addView(sectionLabel("Text shortcuts"))
        val shortcutKeyInput = EditText(this).apply {
            hint = "Shortcut (e.g. brb)"
        }
        val shortcutValueInput = EditText(this).apply {
            hint = "Expansion (e.g. be right back)"
        }
        val shortcutList = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF555555.toInt())
        }
        val refreshShortcuts = {
            val map = prefs.shortcuts()
            shortcutList.text = if (map.isEmpty()) {
                "(empty)"
            } else {
                map.entries.joinToString("\n") { "${it.key} -> ${it.value}" }
            }
        }
        refreshShortcuts()
        root.addView(shortcutKeyInput)
        root.addView(shortcutValueInput)
        root.addView(Button(this).apply {
            text = "Add shortcut"
            setOnClickListener {
                val key = shortcutKeyInput.text.toString().trim()
                val value = shortcutValueInput.text.toString().trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    val updated = prefs.shortcuts().toMutableMap()
                    updated[key] = value
                    prefs.setShortcuts(updated)
                    shortcutKeyInput.text.clear()
                    shortcutValueInput.text.clear()
                    refreshShortcuts()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "Remove shortcut"
            setOnClickListener {
                val key = shortcutKeyInput.text.toString().trim()
                if (key.isNotEmpty()) {
                    val updated = prefs.shortcuts().toMutableMap()
                    val existing = updated.keys.firstOrNull { it.equals(key, ignoreCase = true) }
                    if (existing != null) updated.remove(existing)
                    prefs.setShortcuts(updated)
                    shortcutKeyInput.text.clear()
                    refreshShortcuts()
                }
            }
        })
        root.addView(shortcutList)

        root.addView(sectionLabel("Translation"))
        val translationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        translationRow.addView(
            translationColumn(
                "From",
                TranslationLanguages.sourceLanguages,
                prefs.translateSource
            ) { selected ->
                prefs.translateSource = selected
            },
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                rightMargin = dp(8)
            }
        )
        translationRow.addView(
            translationColumn(
                "To",
                TranslationLanguages.targetLanguages,
                prefs.translateTarget
            ) { selected ->
                prefs.translateTarget = selected
            },
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                leftMargin = dp(8)
            }
        )
        root.addView(translationRow)
        root.addView(TextView(this).apply {
            text = "Defaults are English to Hinglish. Select text before tapping the globe " +
                "to prefill the translator, or use the text before the cursor. The dedicated " +
                "translator screen has language selectors, a swap button, and a copy button, " +
                "and never replaces your message text."
            textSize = 13f
            setTextColor(0xFF555555.toInt())
            setPadding(0, dp(4), 0, dp(8))
        })

        root.addView(sectionLabel("Voice input"))
        val voiceStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF555555.toInt())
            setPadding(0, dp(4), 0, dp(4))
        }
        voiceStatusView = voiceStatus
        refreshVoiceStatus()
        root.addView(voiceStatus)
        root.addView(Button(this).apply {
            text = "Grant microphone permission"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    Toast.makeText(
                        this@SettingsActivity,
                        "Microphone permission already granted",
                        Toast.LENGTH_SHORT
                    ).show()
                    refreshVoiceStatus()
                } else {
                    requestPermissions(
                        arrayOf(Manifest.permission.RECORD_AUDIO),
                        REQUEST_RECORD_AUDIO
                    )
                }
            }
        })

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

        root.addView(sectionLabel("About"))
        root.addView(TextView(this).apply {
            text = "Ritmada Keyboard 2.0\n" +
                "Offline typing, suggestions, glide typing, clipboard history, " +
                "voice input, translation, emoji search and GIF search.\n" +
                "Password fields are never learned, clipped, translated, or sent to voice."
            textSize = 12f
            setTextColor(0xFF777777.toInt())
            setPadding(0, dp(4), 0, dp(16))
        })

        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refreshVoiceStatus()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_RECORD_AUDIO) {
            refreshVoiceStatus()
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            Toast.makeText(
                this,
                if (granted) "Microphone permission granted" else "Microphone permission denied",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun refreshVoiceStatus() {
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        voiceStatusView?.text = if (granted) {
            "Microphone permission: granted"
        } else {
            "Microphone permission: not granted"
        }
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

    private fun translationColumn(
        label: String,
        options: List<String>,
        current: String,
        onSelected: (String) -> Unit
    ): LinearLayout {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        column.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, dp(4))
        })
        val spinner = Spinner(this)
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            options
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(options.indexOf(current).coerceAtLeast(0))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                onSelected(options[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        column.addView(spinner)
        return column
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_RECORD_AUDIO = 1001
    }
}
