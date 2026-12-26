package com.ritmada.keyboard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class TranslatorActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var theme: KeyboardTheme
    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner
    private lateinit var inputField: EditText
    private lateinit var translateButton: Button
    private lateinit var copyButton: Button
    private lateinit var resultView: TextView
    private val mainHandler = Handler(Looper.getMainLooper())
    private var requestId = 0
    private var isLoading = false
    private var lastTranslation: String? = null
    private var errorText: String? = null
    private var suppressLanguageCallbacks = false
    private var suppressInputWatcher = false
    private var boundSource = TranslationLanguages.DEFAULT_SOURCE
    private var boundTarget = TranslationLanguages.DEFAULT_TARGET

    private val inputWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        }

        override fun afterTextChanged(s: Editable?) {
            if (suppressInputWatcher) return
            if (isLoading || lastTranslation != null || errorText != null) {
                invalidateTranslation()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        theme = Themes.byName(prefs.theme)
        configureWindow()

        val initialText = savedInstanceState?.getString(STATE_INPUT)
            ?: intent.getStringExtra(EXTRA_INPUT_TEXT).orEmpty()
        val initialSource = TranslationLanguages.normalizeSource(
            savedInstanceState?.getString(STATE_SOURCE)
                ?: intent.getStringExtra(EXTRA_SOURCE_LANGUAGE)
                ?: prefs.translateSource
        )
        val initialTarget = TranslationLanguages.normalizeTarget(
            savedInstanceState?.getString(STATE_TARGET)
                ?: intent.getStringExtra(EXTRA_TARGET_LANGUAGE)
                ?: prefs.translateTarget
        )

        buildContentView()
        setupLanguageSelectors(initialSource, initialTarget)

        suppressInputWatcher = true
        inputField.setText(initialText)
        inputField.setSelection(inputField.text.length)
        suppressInputWatcher = false
        inputField.addTextChangedListener(inputWatcher)

        val savedResult = savedInstanceState?.getString(STATE_RESULT)
        val savedError = savedInstanceState?.getString(STATE_ERROR)
        if (savedInstanceState?.getBoolean(STATE_HAS_RESULT) == true && savedResult != null) {
            lastTranslation = savedResult
            showTranslation(savedResult)
        } else if (!savedError.isNullOrEmpty()) {
            errorText = savedError
            showError(savedError)
        } else {
            renderIdle()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_INPUT, inputField.text.toString())
        outState.putString(STATE_SOURCE, selectedSource())
        outState.putString(STATE_TARGET, selectedTarget())
        outState.putString(STATE_RESULT, lastTranslation)
        outState.putString(STATE_ERROR, errorText)
        outState.putBoolean(STATE_HAS_RESULT, lastTranslation != null)
    }

    override fun onDestroy() {
        requestId += 1
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun configureWindow() {
        window.statusBarColor = theme.topBar
        window.navigationBarColor = theme.background
        var flags = window.decorView.systemUiVisibility
        val lightStatusBar = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        val lightNavigationBar = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        flags = if (isDarkTheme()) {
            flags and lightStatusBar.inv() and lightNavigationBar.inv()
        } else {
            flags or lightStatusBar or lightNavigationBar
        }
        window.decorView.systemUiVisibility = flags
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }

    private fun buildContentView() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(theme.background)
            isFillViewport = true
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.background)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(theme.topBar)
            setPadding(dp(20), dp(12), dp(10), dp(12))
        }
        header.addView(TextView(this).apply {
            text = "Translate"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.topBarText)
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        })
        val closeButton = TextView(this).apply {
            text = "✕"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(theme.topBarText)
            contentDescription = "Close translator"
            isClickable = true
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { finish() }
        }
        header.addView(closeButton)
        page.addView(
            header,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
        }
        page.addView(
            content,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        content.addView(buildLanguageRow())
        content.addView(fieldLabel("Text to translate"), topMarginParams(16))
        inputField = EditText(this).apply {
            contentDescription = "Text to translate"
            hint = "Enter or paste text"
            textSize = 17f
            setTextColor(theme.text)
            setHintTextColor(withAlpha(theme.text, 0.55f))
            background = rounded(theme.key, 14f, withAlpha(theme.text, 0.14f), dp(1))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION
            minLines = 3
            maxLines = 8
            minHeight = dp(112)
            isVerticalScrollBarEnabled = true
        }
        content.addView(inputField, topMarginParams(4))

        translateButton = Button(this).apply {
            text = "Translate"
            contentDescription = "Translate text"
            textSize = 16f
            isAllCaps = false
            setTextColor(contrastTextFor(theme.accent))
            background = rounded(theme.accent, 14f)
            minHeight = dp(50)
            minimumWidth = 0
            stateListAnimator = null
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { startTranslation() }
        }
        content.addView(translateButton, topMarginParams(16))

        content.addView(fieldLabel("Translation"), topMarginParams(20))
        resultView = TextView(this).apply {
            contentDescription = "Translation result"
            textSize = 17f
            setTextColor(theme.text)
            setLineSpacing(0f, 1.18f)
            background = rounded(theme.key, 14f, withAlpha(theme.text, 0.14f), dp(1))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            minHeight = dp(96)
            gravity = Gravity.TOP or Gravity.START
            setTextIsSelectable(true)
        }
        content.addView(resultView, topMarginParams(4))

        copyButton = Button(this).apply {
            text = "Copy translation"
            contentDescription = "Copy translation"
            textSize = 15f
            isAllCaps = false
            setTextColor(theme.text)
            background = rounded(theme.key, 14f, theme.accent, dp(1))
            minHeight = dp(48)
            minimumWidth = 0
            stateListAnimator = null
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { copyTranslation() }
        }
        content.addView(copyButton, topMarginParams(12))

        scroll.addView(
            page,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        setContentView(scroll)
    }

    private fun buildLanguageRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }

        val sourceColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        sourceColumn.addView(fieldLabel("From"))
        sourceSpinner = createLanguageSpinner(
            "Source language",
            TranslationLanguages.sourceLanguages
        )
        sourceColumn.addView(
            sourceSpinner,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val swapButton = Button(this).apply {
            text = "⇄"
            contentDescription = "Swap languages"
            textSize = 18f
            isAllCaps = false
            setTextColor(theme.text)
            background = rounded(theme.key, 12f, withAlpha(theme.text, 0.14f), dp(1))
            minimumWidth = 0
            stateListAnimator = null
            setPadding(0, 0, 0, 0)
            setOnClickListener { swapLanguages() }
        }

        val targetColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        targetColumn.addView(fieldLabel("To"))
        targetSpinner = createLanguageSpinner(
            "Target language",
            TranslationLanguages.targetLanguages
        )
        targetColumn.addView(
            targetSpinner,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        row.addView(
            sourceColumn,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(
            swapButton,
            LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                setMargins(dp(6), 0, dp(6), dp(2))
            }
        )
        row.addView(
            targetColumn,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        return row
    }

    private fun createLanguageSpinner(
        description: String,
        labels: List<String>
    ): Spinner {
        return Spinner(this).apply {
            contentDescription = description
            background = null
            setPopupBackgroundDrawable(ColorDrawable(theme.topBar))
            adapter = LanguageAdapter(labels)
        }
    }

    private fun setupLanguageSelectors(initialSource: String, initialTarget: String) {
        boundSource = initialSource
        boundTarget = initialTarget
        suppressLanguageCallbacks = true
        sourceSpinner.setSelection(
            TranslationLanguages.sourceLanguages.indexOf(initialSource).coerceAtLeast(0)
        )
        targetSpinner.setSelection(
            TranslationLanguages.targetLanguages.indexOf(initialTarget).coerceAtLeast(0)
        )
        suppressLanguageCallbacks = false
        prefs.translateSource = initialSource
        prefs.translateTarget = initialTarget

        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (suppressLanguageCallbacks) return
                val source = selectedSource()
                val target = selectedTarget()
                if (source == boundSource && target == boundTarget) return
                boundSource = source
                boundTarget = target
                prefs.translateSource = source
                prefs.translateTarget = target
                invalidateTranslation()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        sourceSpinner.onItemSelectedListener = listener
        targetSpinner.onItemSelectedListener = listener
    }

    private fun selectedSource(): String {
        val item = sourceSpinner.selectedItem?.toString()
        if (item != null) return TranslationLanguages.normalizeSource(item)
        val index = sourceSpinner.selectedItemPosition
        return TranslationLanguages.sourceLanguages.getOrNull(index)
            ?: TranslationLanguages.DEFAULT_SOURCE
    }

    private fun selectedTarget(): String {
        val item = targetSpinner.selectedItem?.toString()
        if (item != null) return TranslationLanguages.normalizeTarget(item)
        val index = targetSpinner.selectedItemPosition
        return TranslationLanguages.targetLanguages.getOrNull(index)
            ?: TranslationLanguages.DEFAULT_TARGET
    }

    private fun swapLanguages() {
        val swapped = TranslationLanguages.swapPair(selectedSource(), selectedTarget())
        boundSource = swapped.first
        boundTarget = swapped.second
        suppressLanguageCallbacks = true
        sourceSpinner.setSelection(
            TranslationLanguages.sourceLanguages.indexOf(swapped.first).coerceAtLeast(0)
        )
        targetSpinner.setSelection(
            TranslationLanguages.targetLanguages.indexOf(swapped.second).coerceAtLeast(0)
        )
        suppressLanguageCallbacks = false
        prefs.translateSource = swapped.first
        prefs.translateTarget = swapped.second
        invalidateTranslation()
    }

    private fun startTranslation() {
        val text = inputField.text.toString()
        if (text.isBlank()) {
            errorText = "Enter text to translate."
            lastTranslation = null
            showError(errorText!!)
            inputField.requestFocus()
            return
        }
        val source = selectedSource()
        val target = selectedTarget()
        prefs.translateSource = source
        prefs.translateTarget = target
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(
            inputField.windowToken,
            0
        )
        inputField.clearFocus()

        val currentRequest = ++requestId
        isLoading = true
        lastTranslation = null
        errorText = null
        resultView.text = "Translating…"
        resultView.setTextColor(withAlpha(theme.text, 0.72f))
        copyButton.isEnabled = false
        copyButton.alpha = 0.45f
        translateButton.isEnabled = false
        translateButton.alpha = 0.55f
        translateButton.text = "Translating…"

        TranslateHelper.translate(text, source, target) { translated, error ->
            mainHandler.post {
                if (currentRequest != requestId || isFinishing || isDestroyed) return@post
                isLoading = false
                translateButton.isEnabled = true
                translateButton.alpha = 1f
                translateButton.text = "Translate"
                if (error != null) {
                    errorText = error
                    lastTranslation = null
                    showError(error)
                } else if (translated.isNullOrEmpty()) {
                    errorText = "Translation failed"
                    lastTranslation = null
                    showError(errorText!!)
                } else {
                    errorText = null
                    lastTranslation = translated
                    showTranslation(translated)
                }
            }
        }
    }

    private fun invalidateTranslation() {
        requestId += 1
        isLoading = false
        lastTranslation = null
        errorText = null
        translateButton.isEnabled = true
        translateButton.alpha = 1f
        translateButton.text = "Translate"
        renderIdle()
    }

    private fun renderIdle() {
        resultView.text = "Your translation will appear here."
        resultView.setTextColor(withAlpha(theme.text, 0.55f))
        copyButton.isEnabled = false
        copyButton.alpha = 0.45f
    }

    private fun showTranslation(translated: String) {
        resultView.text = translated
        resultView.setTextColor(theme.text)
        copyButton.isEnabled = true
        copyButton.alpha = 1f
    }

    private fun showError(message: String) {
        resultView.text = message
        resultView.setTextColor(errorColor())
        copyButton.isEnabled = false
        copyButton.alpha = 0.45f
    }

    private fun copyTranslation() {
        val translation = lastTranslation ?: return
        if (translation.isBlank()) return
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("Ritmada translation", translation))
        Toast.makeText(this, "Translation copied", Toast.LENGTH_SHORT).show()
    }

    private fun fieldLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 12f
            setTextColor(withAlpha(theme.topBarText, 0.75f))
            setPadding(dp(4), 0, dp(4), dp(4))
        }
    }

    private fun topMarginParams(topDp: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(topDp)
        }
    }

    private fun rounded(
        fillColor: Int,
        radiusDp: Float,
        strokeColor: Int? = null,
        strokeWidth: Int = 0
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp)
            setColor(fillColor)
            if (strokeColor != null && strokeWidth > 0) {
                setStroke(strokeWidth, strokeColor)
            }
        }
    }

    private fun isDarkTheme(): Boolean = Color.luminance(theme.background) < 0.5f

    private fun errorColor(): Int {
        return if (isDarkTheme()) 0xFFFFB4AB.toInt() else 0xFFB3261E.toInt()
    }

    private fun contrastTextFor(background: Int): Int {
        return if (Color.luminance(background) > 0.25f) Color.BLACK else Color.WHITE
    }

    private fun withAlpha(color: Int, fraction: Float): Int {
        return Color.argb(
            (Color.alpha(color) * fraction).toInt(),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private inner class LanguageAdapter(
        labels: List<String>
    ) : ArrayAdapter<String>(
        this@TranslatorActivity,
        android.R.layout.simple_spinner_item,
        labels
    ) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView as? TextView ?: TextView(this@TranslatorActivity).apply {
                textSize = 16f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(10), dp(12))
                minHeight = dp(48)
                setCompoundDrawablePadding(dp(6))
                setTextColor(theme.text)
                background = rounded(theme.key, 12f, withAlpha(theme.text, 0.14f), dp(1))
            }
            view.text = getItem(position).orEmpty()
            view.setTextColor(theme.text)
            view.background = rounded(theme.key, 12f, withAlpha(theme.text, 0.14f), dp(1))
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0,
                0,
                android.R.drawable.arrow_down_float,
                0
            )
            view.setCompoundDrawableTintList(ColorStateList.valueOf(theme.text))
            return view
        }

        override fun getDropDownView(
            position: Int,
            convertView: View?,
            parent: ViewGroup
        ): View {
            val view = convertView as? TextView ?: TextView(this@TranslatorActivity).apply {
                textSize = 16f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                minHeight = dp(48)
            }
            view.text = getItem(position).orEmpty()
            view.setTextColor(theme.topBarText)
            view.background = ColorDrawable(theme.topBar)
            view.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0)
            return view
        }
    }

    companion object {
        const val EXTRA_INPUT_TEXT = "com.ritmada.keyboard.extra.INPUT_TEXT"
        const val EXTRA_SOURCE_LANGUAGE = "com.ritmada.keyboard.extra.SOURCE_LANGUAGE"
        const val EXTRA_TARGET_LANGUAGE = "com.ritmada.keyboard.extra.TARGET_LANGUAGE"
        private const val STATE_INPUT = "state_input"
        private const val STATE_SOURCE = "state_source"
        private const val STATE_TARGET = "state_target"
        private const val STATE_RESULT = "state_result"
        private const val STATE_ERROR = "state_error"
        private const val STATE_HAS_RESULT = "state_has_result"
    }
}
