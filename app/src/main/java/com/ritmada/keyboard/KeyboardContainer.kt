package com.ritmada.keyboard

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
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
    private val clipboardShortcut: TextView
    private val emojiSearchShortcut: TextView
    private val translateShortcut: TextView
    private val micShortcut: TextView
    private val settingsShortcut: TextView
    private val shortcutViews: List<TextView>
    private val undoView: TextView
    private val clipboardPanel: LinearLayout
    private val clipboardHeaderTitle: TextView
    private val clipboardClose: TextView
    private val clipboardList: LinearLayout
    private val searchPanel: LinearLayout
    private val emojiTab: TextView
    private val gifTab: TextView
    private val searchQueryView: TextView
    private val searchClose: TextView
    private val searchResults: LinearLayout
    private var pendingUndoHide: Runnable? = null
    val keyboardView: KeyboardView
    private var passwordMode: Boolean = false
    private var oneHanded: String = "off"
    private var currentTheme: KeyboardTheme = Themes.DARK
    private var clipboardEntries: List<ClipEntry> = emptyList()
    private var searchOpen: Boolean = false
    private var gifMode: Boolean = false
    private var searchQuery: String = ""
    private var gifResults: List<GifResult> = emptyList()
    private var gifError: String? = null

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

        clipboardShortcut = createShortcut("📋") {
            if (!passwordMode) toggleClipboardPanel()
        }
        emojiSearchShortcut = createShortcut("🔎") {
            if (!passwordMode) toggleSearchPanel()
        }
        translateShortcut = createShortcut("🌐") {
            if (!passwordMode) listener.onTranslatePressed()
        }
        translateShortcut.setOnLongClickListener {
            if (!passwordMode) {
                listener.onTranslateTargetCycle()
                true
            } else {
                false
            }
        }
        micShortcut = createShortcut("🎤") {
            if (!passwordMode) listener.onMicPressed()
        }
        settingsShortcut = createShortcut("⚙") { openSettings() }
        shortcutViews = listOf(
            clipboardShortcut,
            emojiSearchShortcut,
            translateShortcut,
            micShortcut,
            settingsShortcut
        )
        shortcutViews.forEach { topBar.addView(it) }

        clipboardPanel = LinearLayout(appContext).apply {
            orientation = VERTICAL
            visibility = GONE
        }
        val clipboardHeader = LinearLayout(appContext).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(4))
        }
        clipboardHeaderTitle = TextView(appContext).apply {
            text = "Clipboard"
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        clipboardClose = TextView(appContext).apply {
            text = "✕"
            textSize = 16f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            isClickable = true
            setOnClickListener { hideClipboardPanel() }
        }
        clipboardHeader.addView(clipboardHeaderTitle)
        clipboardHeader.addView(clipboardClose)
        clipboardList = LinearLayout(appContext).apply {
            orientation = VERTICAL
            setPadding(dp(6), 0, dp(6), dp(6))
        }
        val clipboardScroll = ScrollView(appContext).apply {
            addView(clipboardList)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(160)
            )
        }
        clipboardPanel.addView(
            clipboardHeader,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        clipboardPanel.addView(clipboardScroll)

        searchPanel = LinearLayout(appContext).apply {
            orientation = VERTICAL
            visibility = GONE
        }
        val searchHeader = LinearLayout(appContext).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(4))
        }
        emojiTab = TextView(appContext).apply {
            text = "Emoji"
            textSize = 14f
            setPadding(dp(8), dp(4), dp(8), dp(4))
            isClickable = true
            setOnClickListener { if (gifMode) switchSearchMode(false) }
        }
        gifTab = TextView(appContext).apply {
            text = "GIF"
            textSize = 14f
            setPadding(dp(8), dp(4), dp(8), dp(4))
            isClickable = true
            setOnClickListener { if (!gifMode) switchSearchMode(true) }
        }
        searchQueryView = TextView(appContext).apply {
            text = "Type letters to search"
            textSize = 14f
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        searchClose = TextView(appContext).apply {
            text = "✕"
            textSize = 16f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            isClickable = true
            setOnClickListener { closeSearchPanel() }
        }
        searchHeader.addView(emojiTab)
        searchHeader.addView(gifTab)
        searchHeader.addView(searchQueryView)
        searchHeader.addView(searchClose)
        searchResults = LinearLayout(appContext).apply {
            orientation = VERTICAL
            setPadding(dp(6), 0, dp(6), dp(6))
        }
        val searchScroll = ScrollView(appContext).apply {
            addView(searchResults)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(180)
            )
        }
        searchPanel.addView(
            searchHeader,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        searchPanel.addView(searchScroll)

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

        keyboardView = KeyboardView(appContext).apply {
            this.listener = this@KeyboardContainer.listener
            soundEnabled = prefs.soundEnabled
            hapticsEnabled = prefs.vibrationEnabled
            glideEnabled = prefs.glideEnabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        addView(
            topBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        addView(
            clipboardPanel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        addView(
            searchPanel,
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
        addView(keyboardView)

        applyPreferences()
    }

    fun applyPreferences() {
        val theme = Themes.byName(prefs.theme)
        applyTheme(theme)
        keyboardView.setNumberRow(prefs.numberRow)
        keyboardView.soundEnabled = prefs.soundEnabled
        keyboardView.hapticsEnabled = prefs.vibrationEnabled
        keyboardView.glideEnabled = prefs.glideEnabled
        keyboardView.glideBlocked = passwordMode || searchOpen
        oneHanded = prefs.oneHanded
        setKeyboardHeightDp(prefs.keyboardHeightDp)
        applyOneHanded(width)
        updateLanguageLabel(prefs.currentLanguage)
        updateTranslateTarget(prefs.translateTarget)
    }

    fun setGlideWords(words: List<String>) {
        keyboardView.setGlideWords(words)
    }

    private fun applyTheme(theme: KeyboardTheme) {
        currentTheme = theme
        setBackgroundColor(theme.background)
        topBar.setBackgroundColor(theme.topBar)
        clipboardPanel.setBackgroundColor(theme.topBar)
        searchPanel.setBackgroundColor(theme.topBar)
        languageView.setTextColor(theme.topBarText)
        suggestionViews.forEach { it.setTextColor(theme.topBarText) }
        shortcutViews.forEach { it.setTextColor(theme.topBarText) }
        clipboardHeaderTitle.setTextColor(theme.topBarText)
        clipboardClose.setTextColor(theme.topBarText)
        emojiTab.setTextColor(theme.topBarText)
        gifTab.setTextColor(theme.topBarText)
        searchQueryView.setTextColor(theme.topBarText)
        searchClose.setTextColor(theme.topBarText)
        undoView.setBackgroundColor(theme.accent)
        undoView.setTextColor(0xFFFFFFFF.toInt())
        keyboardView.setTheme(theme)
        if (clipboardPanel.visibility == VISIBLE) renderClipboardPanel()
        if (searchPanel.visibility == VISIBLE) renderSearchPanel()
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
        for (view in listOf(topBar, clipboardPanel, searchPanel, undoView, keyboardView)) {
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
            setPadding(dp(8), dp(6), dp(8), dp(6))
            isClickable = true
            setOnClickListener { onClick() }
        }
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

    fun updateTranslateTarget(target: String) {
        translateShortcut.contentDescription =
            "Translate text to $target. Long-press to change the target language."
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
        keyboardView.glideBlocked = password || searchOpen
        if (password) {
            suggestionViews.forEach { it.text = "" }
            hideUndo()
            hideClipboardPanel()
            closeSearchPanel()
        }
        shortcutViews.forEachIndexed { index, view ->
            val disabled = password && index != shortcutViews.lastIndex
            view.isEnabled = !disabled
            view.alpha = if (disabled) 0.4f else 1f
        }
    }

    fun updateClipboard(entries: List<ClipEntry>) {
        clipboardEntries = entries
        if (clipboardPanel.visibility == VISIBLE) renderClipboardPanel()
    }

    private fun toggleClipboardPanel() {
        if (passwordMode) return
        if (clipboardPanel.visibility == VISIBLE) {
            hideClipboardPanel()
        } else {
            closeSearchPanel()
            renderClipboardPanel()
            clipboardPanel.visibility = VISIBLE
        }
    }

    fun hideClipboardPanel() {
        clipboardPanel.visibility = GONE
    }

    private fun renderClipboardPanel() {
        clipboardList.removeAllViews()
        val textColor = currentTheme.topBarText
        if (clipboardEntries.isEmpty()) {
            clipboardList.addView(TextView(appContext).apply {
                text = "Clipboard history is empty"
                textSize = 13f
                setTextColor(textColor)
                setPadding(dp(8), dp(10), dp(8), dp(10))
            })
            return
        }
        clipboardEntries.forEach { entry ->
            val row = LinearLayout(appContext).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val textView = TextView(appContext).apply {
                text = entry.text.replace('\n', ' ').take(120)
                textSize = 13f
                maxLines = 1
                setTextColor(textColor)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
                setPadding(dp(6), dp(8), dp(6), dp(8))
                isClickable = true
                setOnClickListener {
                    hideClipboardPanel()
                    listener.onClipboardPaste(entry.text)
                }
            }
            val pinView = TextView(appContext).apply {
                text = if (entry.pinned) "📌" else "📍"
                textSize = 16f
                setTextColor(textColor)
                setPadding(dp(8), dp(6), dp(8), dp(6))
                isClickable = true
                setOnClickListener { listener.onClipboardPin(entry.text) }
            }
            val deleteView = TextView(appContext).apply {
                text = "✕"
                textSize = 16f
                setTextColor(textColor)
                setPadding(dp(8), dp(6), dp(8), dp(6))
                isClickable = true
                setOnClickListener { listener.onClipboardDelete(entry.text) }
            }
            row.addView(textView)
            row.addView(pinView)
            row.addView(deleteView)
            clipboardList.addView(row)
        }
    }

    private fun toggleSearchPanel() {
        if (passwordMode) return
        if (searchOpen) closeSearchPanel() else openSearchPanel()
    }

    private fun openSearchPanel() {
        if (passwordMode) return
        hideClipboardPanel()
        searchOpen = true
        keyboardView.glideBlocked = true
        suggestionViews.forEach { it.text = "" }
        gifMode = false
        searchQuery = ""
        gifResults = emptyList()
        gifError = null
        searchPanel.visibility = VISIBLE
        renderSearchPanel()
    }

    fun closeSearchPanel() {
        searchOpen = false
        keyboardView.glideBlocked = passwordMode
        searchQuery = ""
        gifResults = emptyList()
        gifError = null
        searchPanel.visibility = GONE
    }

    fun isSearchPanelOpen(): Boolean = searchOpen

    fun appendSearch(text: String) {
        if (!searchOpen || text.isEmpty()) return
        searchQuery += text
        onSearchQueryChanged()
    }

    fun deleteSearchChar() {
        if (!searchOpen || searchQuery.isEmpty()) return
        searchQuery = searchQuery.dropLast(1)
        onSearchQueryChanged()
    }

    fun clearSearchText() {
        if (!searchOpen || searchQuery.isEmpty()) return
        searchQuery = ""
        onSearchQueryChanged()
    }

    fun setGifResults(results: List<GifResult>, error: String?) {
        if (!searchOpen || !gifMode) return
        gifResults = results
        gifError = error
        renderSearchPanel()
    }

    private fun switchSearchMode(useGif: Boolean) {
        gifMode = useGif
        gifResults = emptyList()
        gifError = null
        if (gifMode && searchQuery.isNotBlank()) {
            renderSearchPanel()
            listener.onGifSearch(searchQuery)
        } else {
            renderSearchPanel()
        }
    }

    private fun onSearchQueryChanged() {
        if (gifMode && searchQuery.isNotBlank()) {
            gifResults = emptyList()
            gifError = null
            renderSearchPanel()
            listener.onGifSearch(searchQuery)
        } else {
            if (gifMode) {
                gifResults = emptyList()
                gifError = null
            }
            renderSearchPanel()
        }
    }

    private fun renderSearchPanel() {
        emojiTab.text = if (!gifMode) "[Emoji]" else "Emoji"
        gifTab.text = if (gifMode) "[GIF]" else "GIF"
        emojiTab.setTextColor(if (!gifMode) currentTheme.accent else currentTheme.topBarText)
        gifTab.setTextColor(if (gifMode) currentTheme.accent else currentTheme.topBarText)
        searchQueryView.text = if (searchQuery.isEmpty()) {
            "Type letters to search"
        } else {
            searchQuery
        }
        searchResults.removeAllViews()
        if (!gifMode) {
            val results = EmojiData.search(searchQuery, 24)
            if (results.isEmpty()) {
                addSearchMessage("No emoji found")
            } else {
                results.chunked(8).forEach { chunk ->
                    val row = LinearLayout(appContext).apply {
                        orientation = HORIZONTAL
                    }
                    chunk.forEach { item ->
                        val emojiView = TextView(appContext).apply {
                            text = item.emoji
                            textSize = 22f
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                1f
                            )
                            setPadding(0, dp(6), 0, dp(6))
                            isClickable = true
                            setOnClickListener {
                                closeSearchPanel()
                                listener.onResultCommit(item.emoji)
                            }
                        }
                        row.addView(emojiView)
                    }
                    searchResults.addView(row)
                }
            }
            return
        }
        val error = gifError
        when {
            error != null -> addSearchMessage(error)
            searchQuery.isBlank() -> addSearchMessage("Type letters to search GIFs")
            gifResults.isEmpty() -> addSearchMessage("Searching GIFs…")
            else -> gifResults.forEach { gif ->
                val itemView = TextView(appContext).apply {
                    text = "GIF: ${gif.title.ifBlank { gif.url }}"
                    textSize = 13f
                    maxLines = 2
                    setTextColor(currentTheme.topBarText)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    isClickable = true
                    setOnClickListener {
                        closeSearchPanel()
                        listener.onGifSelected(gif.url)
                    }
                }
                searchResults.addView(itemView)
            }
        }
    }

    private fun addSearchMessage(message: String) {
        searchResults.addView(TextView(appContext).apply {
            text = message
            textSize = 13f
            setTextColor(currentTheme.topBarText)
            setPadding(dp(8), dp(10), dp(8), dp(10))
        })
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
