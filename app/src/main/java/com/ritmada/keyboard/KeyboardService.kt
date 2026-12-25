package com.ritmada.keyboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo

class KeyboardService : InputMethodService(), KeyboardView.Listener {

    private lateinit var prefs: Prefs
    private var container: KeyboardContainer? = null
    private var shift: Boolean = false
    private var passwordField: Boolean = false

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
    }

    override fun onCreateInputView(): View {
        shift = false
        val view = KeyboardContainer(this, prefs, this)
        container = view
        view.applyPreferences()
        view.setShift(false)
        view.setPasswordMode(passwordField)
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        passwordField = isPasswordField(info)
        container?.applyPreferences()
        container?.setPasswordMode(passwordField)
        shift = false
        container?.setShift(false)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        container?.keyboardView?.cancelTouches()
        super.onFinishInputView(finishingInput)
    }

    private fun isPasswordField(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputType = info.inputType
        val inputClass = inputType and EditorInfo.TYPE_MASK_CLASS
        val variation = inputType and EditorInfo.TYPE_MASK_VARIATION
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) return true
        if (inputClass == EditorInfo.TYPE_CLASS_TEXT) {
            if (variation == EditorInfo.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            ) {
                return true
            }
        }
        if (inputClass == EditorInfo.TYPE_CLASS_NUMBER &&
            variation == EditorInfo.TYPE_NUMBER_VARIATION_PASSWORD
        ) {
            return true
        }
        return false
    }

    override fun onTextCommit(text: String) {
        currentInputConnection?.commitText(text, 1)
        if (shift) {
            shift = false
            container?.setShift(false)
        }
    }

    override fun onShift() {
        shift = !shift
        container?.setShift(shift)
    }

    override fun onResetShift() {
        shift = false
        container?.setShift(false)
    }

    override fun onReplaceLastChar(text: String) {
        val ic = currentInputConnection ?: return
        ic.deleteSurroundingText(1, 0)
        ic.commitText(text, 1)
    }

    override fun onBackspace() {
        currentInputConnection?.deleteSurroundingText(1, 0)
    }

    override fun onDeleteWord() {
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
    }

    override fun onSpace() {
        currentInputConnection?.commitText(" ", 1)
    }

    override fun onEnter() {
        val ic = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
            ?: EditorInfo.IME_ACTION_NONE
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
    }

    override fun onCursorWord(direction: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        val meta = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        ic.sendKeyEvent(KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(0L, 0L, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }
}
