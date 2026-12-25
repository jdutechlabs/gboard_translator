package com.ritmada.keyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class KeyboardContainer(
    context: Context,
    private val prefs: Prefs,
    private val listener: KeyboardView.Listener
) : LinearLayout(context) {

    private val appContext: Context = context
    private val handler = Handler(Looper.getMainLooper())
    private val topBar: LinearLayout
    private val languageView: TextView
    private val suggestionViews: List<TextView>
    private val shortcutViews: List<TextView>
    private val undoView: TextView
    private var pendingUndoHide: Runnable? = null
    val keyboardView: KeyboardView
    private var passwordMode: Boolean = false
    private var oneHanded: String = "off"

    init {
        orientation = VERTICAL
        setBackgroundColor(Themes.DARK.background)

        topBar = LinearLayout(appContext).apply {
            orientation = HORIZONTAL
        }

        languageView = TextView(appContext).apply {
            text = "EN"
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            isClickable = true
            setOnClickListener { this@KeyboardContainer.listener.onCycleLanguage() }
            setOnLongClickListener {
                this@KeyboardContainer.listener.onCycleLanguage()
                true
            }
        }
        topBar.addView(languageView)

        suggestionViews = List(3) {
            TextView(appContext).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
                textSize = 14f
                gravity = Gravity.CENTER
                maxLines = 1
                isClickable = true
                setOnClickListener {
                    val value = text.toString()
                    if (value.isNotEmpty()) this@KeyboardContainer.listener.onTextCommit(value)
                }
                setOnLongClickListener {
                    val value = text.toString()
                    if (value.isNotEmpty()) {
                        this@KeyboardContainer.listener.onRemovePersonalWord(value)
                        true
                    } else {
                        false
                    }
                }
            }.also { topBar.addView(it) }
        }

        val clipboardShortcut = createShortcut("📋") { pasteClipboard() }
        val micShortcut = createShortcut("🎤") { onMicShortcut() }
        val settingsShortcut = createShortcut("⚙") { openSettings() }
        shortcutViews = listOf(clipboardShortcut, micShortcut, settingsShortcut)
        shortcutViews.forEach { topBar.addView(it) }

        undoView = TextView(appContext).apply {
            text = "Undo"
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(6))
            visibility = GONE
            setOnClickListener {
                hideUndo()
                this@KeyboardContainer.listener.onUndoAutocorrect()
            }
        }

        addView(
            topBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        addView(
            undoView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        keyboardView = KeyboardView(appContext).apply {
            this.listener = this@KeyboardContainer.listener
            soundEnabled = prefs.soundEnabled
            hapticsEnabled = prefs.vibrationEnabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        addView(keyboardView)

        applyPreferences()
    }

    fun applyPreferences() {
        val theme = Themes.byName(prefs.theme)
        applyTheme(theme)
        keyboardView.setNumberRow(prefs.numberRow)
        keyboardView.soundEnabled = prefs.soundEnabled
        keyboardView.hapticsEnabled = prefs.vibrationEnabled
        oneHanded = prefs.oneHanded
        setKeyboardHeightDp(prefs.keyboardHeightDp)
        applyOneHanded(width)
        updateLanguageLabel(prefs.currentLanguage)
    }

    private fun applyTheme(theme: KeyboardTheme) {
        setBackgroundColor(theme.background)
        topBar.setBackgroundColor(theme.topBar)
        languageView.setTextColor(theme.topBarText)
        suggestionViews.forEach { it.setTextColor(theme.topBarText) }
        shortcutViews.forEach { it.setTextColor(theme.topBarText) }
        undoView.setBackgroundColor(theme.accent)
        undoView.setTextColor(0xFFFFFFFF.toInt())
        keyboardView.setTheme(theme)
    }

    private fun setKeyboardHeightDp(heightDp: Int) {
        val lp = keyboardView.layoutParams as? LinearLayout.LayoutParams ?: return
        lp.height = dp(heightDp.coerceIn(200, 360))
        lp.weight = 0f
        keyboardView.layoutParams = lp
    }

    private fun applyOneHanded(containerWidth: Int) {
        val limitWidth = if (containerWidth > 0) {
            containerWidth
        } else {
            resources.displayMetrics.widthPixels
        }
        val margin = (limitWidth * 0.16f).toInt()
        val left = if (oneHanded == "right") margin else 0
        val right = if (oneHanded == "left") margin else 0
        for (view in listOf(topBar, undoView, keyboardView)) {
            val lp = view.layoutParams as? LinearLayout.LayoutParams ?: continue
            if (lp.leftMargin != left || lp.rightMargin != right) {
                lp.leftMargin = left
                lp.rightMargin = right
                view.layoutParams = lp
            }
        }
    }

    private fun createShortcut(label: String, onClick: () -> Unit): TextView {
        return TextView(appContext).apply {
            text = label
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { onClick() }
        }
    }

    private fun pasteClipboard() {
        if (passwordMode) return
        val manager = appContext.getSystemService(ClipboardManager::class.java) ?: return
        val clip = manager.primaryClip ?: return
        if (clip.itemCount <= 0) return
        val text = clip.getItemAt(0).coerceToText(appContext).toString()
        if (text.isNotEmpty()) listener.onTextCommit(text)
    }

    private fun onMicShortcut() {
        Toast.makeText(appContext, "Voice input coming soon", Toast.LENGTH_SHORT).show()
    }

    private fun openSettings() {
        val intent = Intent(appContext, SettingsActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
    }

    fun setSuggestions(words: List<String>) {
        suggestionViews.forEachIndexed { index, view ->
            view.text = words.getOrElse(index) { "" }
        }
    }

    fun updateLanguageLabel(language: String) {
        val label = when (language) {
            "en" -> "EN"
            "pcm" -> "PCM"
            "yo" -> "YO"
            "ha" -> "HA"
            "ig" -> "IG"
            else -> language.uppercase()
        }
        languageView.text = label
    }

    fun showUndo(label: String) {
        pendingUndoHide?.let { handler.removeCallbacks(it) }
        undoView.text = label
        undoView.visibility = VISIBLE
        val runnable = Runnable { hideUndo() }
        pendingUndoHide = runnable
        handler.postDelayed(runnable, 3000L)
    }

    fun hideUndo() {
        pendingUndoHide?.let { handler.removeCallbacks(it) }
        pendingUndoHide = null
        undoView.visibility = GONE
    }

    fun setShift(shift: Boolean) {
        keyboardView.setShift(shift)
    }

    fun setPasswordMode(password: Boolean) {
        passwordMode = password
        if (password) {
            suggestionViews.forEach { it.text = "" }
            hideUndo()
        }
        if (shortcutViews.isNotEmpty()) {
            shortcutViews[0].isEnabled = !password
            shortcutViews[0].alpha = if (password) 0.4f else 1f
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyOneHanded(w)
    }

    override fun onDetachedFromWindow() {
        pendingUndoHide?.let { handler.removeCallbacks(it) }
        pendingUndoHide = null
        super.onDetachedFromWindow()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
