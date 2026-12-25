package com.ritmada.keyboard

import android.content.ClipDescription
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import android.widget.Toast

class KeyboardService : InputMethodService(), KeyboardView.Listener {

    private lateinit var prefs: Prefs
    private lateinit var engine: SuggestionEngine
    private lateinit var clipboardHelper: ClipboardHelper
    private lateinit var voiceInput: VoiceInput
    private var container: KeyboardContainer? = null
    private val dictionaryWords = mutableMapOf<String, List<String>>()
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var shift: Boolean = false
    private var passwordField: Boolean = false
    private var currentLanguage: String = "en"
    private var subtypeSyncedLanguage: String = ""
    private var pendingUndo: UndoState? = null
    private var gifRequestId: Int = 0

    private data class UndoState(val original: String, val corrected: String)

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        engine = SuggestionEngine()
        loadDictionaries()
        currentLanguage = prefs.currentLanguage
        clipboardHelper = ClipboardHelper(this) { entries ->
            mainHandler.post { container?.updateClipboard(entries) }
        }
        voiceInput = VoiceInput(
            this,
            { text ->
                mainHandler.post { commitVoiceResult(text) }
            },
            { message ->
                mainHandler.post {
                    if (!passwordField) {
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    override fun onDestroy() {
        clipboardHelper.stop()
        voiceInput.destroy()
        super.onDestroy()
    }

    private fun loadDictionaries() {
        for (language in SUPPORTED_LANGUAGES) {
            try {
                assets.open("dict/$language.txt").bufferedReader().use { reader ->
                    val lines = reader.readLines()
                    dictionaryWords[language] = lines
                    engine.loadWords(language, lines)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to load dictionary for $language", e)
            }
        }
    }

    private fun syncPersonalDictionary() {
        for (language in SUPPORTED_LANGUAGES) {
            engine.setPersonalWords(prefs.personalDictionary(language), language)
        }
    }

    override fun onCreateInputView(): View {
        shift = false
        currentLanguage = prefs.currentLanguage
        val view = KeyboardContainer(this, prefs, this)
        container = view
        view.setGlideWords(dictionaryWords[currentLanguage] ?: emptyList())
        view.applyPreferences()
        view.setShift(false)
        view.setPasswordMode(passwordField)
        view.updateClipboard(clipboardHelper.history())
        if (passwordField) view.setSuggestions(emptyList()) else refreshSuggestions()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        container?.keyboardView?.resetToLetters()
        passwordField = isPasswordField(info)
        currentLanguage = prefs.currentLanguage
        clipboardHelper.setPasswordField(passwordField)
        if (passwordField) {
            clipboardHelper.stop()
            gifRequestId += 1
            voiceInput.stop()
        } else {
            clipboardHelper.start()
        }
        container?.applyPreferences()
        container?.setGlideWords(dictionaryWords[currentLanguage] ?: emptyList())
        container?.setPasswordMode(passwordField)
        container?.closeSearchPanel()
        container?.hideClipboardPanel()
        container?.updateClipboard(clipboardHelper.history())
        syncPersonalDictionary()
        shift = false
        container?.setShift(false)
        pendingUndo = null
        container?.hideUndo()
        if (currentLanguage != subtypeSyncedLanguage) {
            subtypeSyncedLanguage = currentLanguage
            updateSubtype(currentLanguage)
        }
        if (passwordField) container?.setSuggestions(emptyList()) else refreshSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        clipboardHelper.stop()
        voiceInput.stop()
        container?.closeSearchPanel()
        container?.hideClipboardPanel()
        container?.keyboardView?.cancelTouches()
        super.onFinishInputView(finishingInput)
    }

    private fun isPasswordField(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputType = info.inputType
        val inputClass = inputType and EditorInfo.TYPE_MASK_CLASS
        val variation = inputType and EditorInfo.TYPE_MASK_VARIATION
        val noPersonalizedLearning =
            (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        return PrivacyGuard.isPasswordField(inputClass, variation, noPersonalizedLearning)
    }

    override fun onTextCommit(text: String) {
        val ic = currentInputConnection
        if (ic == null) {
            resetShift()
            return
        }
        if (passwordField) {
            ic.commitText(text, 1)
            resetShift()
            container?.setSuggestions(emptyList())
            return
        }
        val currentContainer = container
        if (currentContainer?.isSearchPanelOpen() == true) {
            currentContainer.appendSearch(text)
            resetShift()
            return
        }
        if (text.length == 1 && isFinalizerPunctuation(text[0])) {
            handlePunctuation(text[0])
            return
        }
        var toCommit = text
        if (toCommit.length == 1 && toCommit[0].isLetter()) {
            val before = ic.getTextBeforeCursor(8, 0)?.toString()
            if (toCommit[0].isLowerCase() && before != null &&
                engine.shouldAutoCapitalize(before)
            ) {
                toCommit = toCommit[0].uppercaseChar().toString()
            }
        }
        ic.commitText(toCommit, 1)
        resetShift()
        pendingUndo = null
        container?.hideUndo()
        refreshSuggestions()
    }

    private fun handlePunctuation(punctuation: Char) {
        val ic = currentInputConnection ?: return
        pendingUndo = null
        container?.hideUndo()
        val before = ic.getTextBeforeCursor(200, 0)?.toString().orEmpty()
        val word = currentWord(before)
        if (word.isNotEmpty()) {
            val result = engine.autocorrect(word, currentLanguage)
            if (result.undoToken != null && result.word != word) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(result.word, 1)
                pendingUndo = UndoState(result.undoToken, result.word)
                container?.showUndo("Undo")
                learnAndPersist(result.word)
            } else {
                learnAndPersist(word)
            }
        }
        ic.commitText(punctuation.toString(), 1)
        resetShift()
        refreshSuggestions()
    }

    override fun onReplaceLastChar(text: String) {
        if (!passwordField && container?.isSearchPanelOpen() == true) {
            container?.appendSearch(text)
            return
        }
        val ic = currentInputConnection ?: return
        ic.deleteSurroundingText(1, 0)
        ic.commitText(text, 1)
        if (!passwordField) refreshSuggestions()
    }

    override fun onShift() {
        shift = !shift
        container?.setShift(shift)
    }

    override fun onResetShift() {
        resetShift()
    }

    private fun resetShift() {
        if (shift) {
            shift = false
            container?.setShift(false)
        }
    }

    override fun onBackspace() {
        val ic = currentInputConnection ?: return
        if (!passwordField && container?.isSearchPanelOpen() == true) {
            container?.deleteSearchChar()
            return
        }
        ic.deleteSurroundingText(1, 0)
        pendingUndo = null
        container?.hideUndo()
        if (!passwordField) refreshSuggestions()
    }

    override fun onDeleteWord() {
        if (!passwordField && container?.isSearchPanelOpen() == true) {
            container?.clearSearchText()
            return
        }
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1000, 0)?.toString() ?: return
        if (before.isEmpty()) return
        val trimmedEnd = before.trimEnd { it.isWhitespace() }
        val count = if (trimmedEnd.isEmpty()) {
            before.length
        } else {
            val lastSpace = trimmedEnd.indexOfLast { it.isWhitespace() }
            if (lastSpace < 0) before.length else before.length - (lastSpace + 1)
        }
        if (count > 0) ic.deleteSurroundingText(count, 0)
        pendingUndo = null
        container?.hideUndo()
        if (!passwordField) refreshSuggestions()
    }

    override fun onSpace() {
        val ic = currentInputConnection ?: return
        if (passwordField) {
            ic.commitText(" ", 1)
            return
        }
        if (container?.isSearchPanelOpen() == true) {
            container?.appendSearch(" ")
            return
        }
        val before = ic.getTextBeforeCursor(200, 0)?.toString().orEmpty()
        val doubleReplacement = engine.doubleSpaceReplacement(before)
        if (doubleReplacement != null) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(doubleReplacement, 1)
            pendingUndo = null
            container?.hideUndo()
            refreshSuggestions()
            return
        }
        val word = currentWord(before)
        if (word.isNotEmpty()) {
            val shortcut = engine.expandShortcut(word, prefs.shortcuts())
            if (shortcut != null) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(shortcut, 1)
                ic.commitText(" ", 1)
                pendingUndo = null
                container?.hideUndo()
                refreshSuggestions()
                return
            }
            val result = engine.autocorrect(word, currentLanguage)
            var finalWord = word
            if (result.undoToken != null && result.word != word) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(result.word, 1)
                pendingUndo = UndoState(result.undoToken, result.word)
                container?.showUndo("Undo")
                finalWord = result.word
            } else {
                pendingUndo = null
                container?.hideUndo()
            }
            learnAndPersist(finalWord)
            ic.commitText(" ", 1)
            refreshSuggestions()
            return
        }
        pendingUndo = null
        container?.hideUndo()
        ic.commitText(" ", 1)
        refreshSuggestions()
    }

    private fun learnAndPersist(word: String) {
        if (word.isEmpty() || passwordField) return
        engine.learnWord(word, currentLanguage)
        prefs.addPersonalWord(currentLanguage, word)
    }

    override fun onEnter() {
        if (!passwordField && container?.isSearchPanelOpen() == true) {
            container?.closeSearchPanel()
            return
        }
        val ic = currentInputConnection ?: return
        resetShift()
        val action = enterActionFor(currentInputEditorInfo?.imeOptions ?: 0)
        if (action != null) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
        pendingUndo = null
        container?.hideUndo()
        if (!passwordField) refreshSuggestions()
    }

    override fun onCursorWord(direction: Int) {
        if (!passwordField && container?.isSearchPanelOpen() == true) return
        val ic = currentInputConnection ?: return
        val keyCode = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        val meta = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        ic.sendKeyEvent(KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(0L, 0L, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    override fun onRemovePersonalWord(word: String) {
        if (passwordField) return
        engine.removePersonalWord(word, currentLanguage)
        prefs.removePersonalWord(currentLanguage, word)
        refreshSuggestions()
    }

    override fun onUndoAutocorrect() {
        val undo = pendingUndo ?: return
        pendingUndo = null
        container?.hideUndo()
        if (passwordField) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(200, 0)?.toString().orEmpty()
        val index = before.lastIndexOf(undo.corrected)
        if (index >= 0) {
            val trailing = before.substring(index + undo.corrected.length)
            val validTrailing = trailing.length <= 3 &&
                trailing.all { it.isWhitespace() || !it.isLetterOrDigit() }
            if (validTrailing) {
                ic.deleteSurroundingText(undo.corrected.length + trailing.length, 0)
                ic.commitText(undo.original + trailing, 1)
            }
        }
        refreshSuggestions()
    }

    override fun onCycleLanguage() {
        val enabled = SUPPORTED_LANGUAGES
            .filter { it in prefs.languagesEnabled }
            .ifEmpty { SUPPORTED_LANGUAGES }
        val index = enabled.indexOf(currentLanguage)
        val next = enabled[(index + 1) % enabled.size]
        currentLanguage = next
        prefs.currentLanguage = next
        container?.updateLanguageLabel(next)
        container?.setGlideWords(dictionaryWords[next] ?: emptyList())
        subtypeSyncedLanguage = next
        updateSubtype(next)
        pendingUndo = null
        container?.hideUndo()
        refreshSuggestions()
        Toast.makeText(this, "Language: ${languageName(next)}", Toast.LENGTH_SHORT).show()
    }

    override fun onGlideWord(word: String) {
        if (passwordField || word.isEmpty()) return
        val ic = currentInputConnection ?: return
        ic.deleteSurroundingText(1, 0)
        ic.commitText("$word ", 1)
        pendingUndo = null
        container?.hideUndo()
        learnAndPersist(word)
        refreshSuggestions()
    }

    override fun onClipboardPaste(text: String) {
        if (passwordField || text.isEmpty()) return
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        resetShift()
        pendingUndo = null
        container?.hideUndo()
        refreshSuggestions()
    }

    override fun onClipboardPin(text: String) {
        if (passwordField) return
        clipboardHelper.togglePinned(text)
        container?.updateClipboard(clipboardHelper.history())
    }

    override fun onClipboardDelete(text: String) {
        if (passwordField) return
        clipboardHelper.delete(text)
        container?.updateClipboard(clipboardHelper.history())
    }

    override fun onGifSearch(query: String) {
        if (passwordField) return
        val requestId = ++gifRequestId
        GifProvider.search(query) { results, error ->
            mainHandler.post {
                if (requestId != gifRequestId || passwordField) return@post
                container?.setGifResults(results ?: emptyList(), error)
            }
        }
    }

    override fun onGifSelected(url: String) {
        if (passwordField) return
        val ic = currentInputConnection ?: return
        val committed = try {
            val info = InputContentInfo(
                Uri.parse(url),
                ClipDescription("GIF", arrayOf("image/gif"))
            )
            ic.commitContent(
                info,
                InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                null
            )
        } catch (e: Exception) {
            false
        }
        if (!committed) ic.commitText(url, 1)
        resetShift()
        pendingUndo = null
        container?.hideUndo()
        refreshSuggestions()
    }

    override fun onResultCommit(text: String) {
        if (passwordField) return
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        resetShift()
        pendingUndo = null
        container?.hideUndo()
        refreshSuggestions()
    }

    override fun onMicPressed() {
        if (passwordField) return
        if (!VoiceInput.hasPermission(this)) {
            Toast.makeText(
                this,
                "Microphone permission not granted. Enable it in Ritmada settings.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        voiceInput.start(voiceLocale(currentLanguage))
        Toast.makeText(this, "Listening...", Toast.LENGTH_SHORT).show()
    }

    override fun onTranslatePressed() {
        translateCurrentInput()
    }

    override fun onTranslateTargetCycle() {
        if (passwordField) return
        val index = TRANSLATE_TARGETS.indexOf(prefs.translateTarget)
        val next = if (index >= 0) {
            TRANSLATE_TARGETS[(index + 1) % TRANSLATE_TARGETS.size]
        } else {
            TRANSLATE_TARGETS.first()
        }
        prefs.translateTarget = next
        container?.updateTranslateTarget(next)
        Toast.makeText(this, "Translate target: $next", Toast.LENGTH_SHORT).show()
    }

    private fun commitVoiceResult(text: String) {
        if (passwordField || text.isBlank()) return
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        resetShift()
        pendingUndo = null
        container?.hideUndo()
        refreshSuggestions()
    }

    private fun translateCurrentInput() {
        if (passwordField) return
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        val fromSelection = selected.isNotEmpty()
        val source = if (fromSelection) {
            selected
        } else {
            ic.getTextBeforeCursor(4000, 0)?.toString().orEmpty()
        }
        if (source.isBlank()) {
            Toast.makeText(this, "Nothing to translate", Toast.LENGTH_SHORT).show()
            return
        }
        val target = prefs.translateTarget
        TranslateHelper.translate(source, target) { translated, error ->
            mainHandler.post {
                if (passwordField) return@post
                if (error != null) {
                    Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                    return@post
                }
                if (translated.isNullOrEmpty()) {
                    Toast.makeText(this, "Translation failed", Toast.LENGTH_SHORT).show()
                    return@post
                }
                val connection = currentInputConnection ?: return@post
                if (connection !== ic) return@post
                if (fromSelection) {
                    if (connection.getSelectedText(0)?.toString() != source) {
                        Toast.makeText(
                            this,
                            "Text changed before translation finished. Try again.",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@post
                    }
                    connection.commitText(translated, 1)
                } else {
                    if (connection.getTextBeforeCursor(source.length, 0)?.toString() != source) {
                        Toast.makeText(
                            this,
                            "Text changed before translation finished. Try again.",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@post
                    }
                    connection.deleteSurroundingText(source.length, 0)
                    connection.commitText(translated, 1)
                }
                resetShift()
                pendingUndo = null
                container?.hideUndo()
                refreshSuggestions()
            }
        }
    }

    private fun updateSubtype(language: String) {
        try {
            val manager = getSystemService(InputMethodManager::class.java) ?: return
            val token = window?.window?.attributes?.token ?: return
            val locale = when (language) {
                "pcm" -> "en_NG"
                "yo" -> "yo_NG"
                "ha" -> "ha_NG"
                "ig" -> "ig_NG"
                else -> "en_US"
            }
            val subtype = InputMethodSubtype.InputMethodSubtypeBuilder()
                .setSubtypeLocale(locale)
                .setSubtypeMode("keyboard")
                .build()
            val imeId = "$packageName/${KeyboardService::class.java.name}"
            manager.setInputMethodAndSubtype(token, imeId, subtype)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to update subtype", e)
        }
    }

    private fun refreshSuggestions() {
        val view = container ?: return
        if (passwordField || view.isSearchPanelOpen()) {
            view.setSuggestions(emptyList())
            return
        }
        val ic = currentInputConnection
        if (ic == null) {
            view.setSuggestions(emptyList())
            return
        }
        val before = ic.getTextBeforeCursor(200, 0)?.toString().orEmpty()
        val word = currentWord(before)
        if (word.isNotEmpty()) {
            view.setSuggestions(engine.suggestions(word, currentLanguage, 3))
            return
        }
        val trimmedEnd = before.trimEnd()
        val lastWord = currentWord(trimmedEnd)
        if (lastWord.isNotEmpty() && before.isNotEmpty() && before.last().isWhitespace()) {
            view.setSuggestions(engine.nextWords(lastWord, currentLanguage, 3))
        } else {
            view.setSuggestions(emptyList())
        }
    }

    private fun currentWord(text: String): String {
        if (text.isEmpty()) return ""
        val last = text[text.length - 1]
        if (!last.isLetterOrDigit() && last != '\'') return ""
        var start = text.length
        while (start > 0) {
            val c = text[start - 1]
            if (c.isLetterOrDigit() || c == '\'') {
                start--
            } else {
                break
            }
        }
        return text.substring(start)
    }

    private fun isFinalizerPunctuation(c: Char): Boolean {
        return c == '.' || c == ',' || c == '!' || c == '?' || c == ';' || c == ':'
    }

    private fun languageName(code: String): String {
        return when (code) {
            "en" -> "English"
            "pcm" -> "Pidgin"
            "yo" -> "Yoruba"
            "ha" -> "Hausa"
            "ig" -> "Igbo"
            else -> "English"
        }
    }

    private fun voiceLocale(language: String): String {
        return when (language) {
            "pcm" -> "en-NG"
            "yo" -> "yo-NG"
            "ha" -> "ha-NG"
            "ig" -> "ig-NG"
            else -> "en-US"
        }
    }

    companion object {
        private const val TAG = "KeyboardService"
        private val SUPPORTED_LANGUAGES = listOf("en", "pcm", "yo", "ha", "ig")
        private val TRANSLATE_TARGETS =
            listOf("English", "Hinglish", "Pidgin", "Yoruba", "Hausa", "Igbo", "French", "Arabic")

        fun enterActionFor(imeOptions: Int): Int? {
            if ((imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return null
            val action = imeOptions and EditorInfo.IME_MASK_ACTION
            return if (action == EditorInfo.IME_ACTION_NONE ||
                action == EditorInfo.IME_ACTION_UNSPECIFIED
            ) {
                null
            } else {
                action
            }
        }
    }
}
