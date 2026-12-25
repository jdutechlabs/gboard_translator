package com.ritmada.translatorime

import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout

class TranslatorIME : InputMethodService() {

    private val targets = listOf("English", "Hinglish", "Pidgin", "Yoruba", "French", "Arabic")
    private var targetIndex = 0
    private var caps = false

    private var targetButton: Button? = null
    private val letterButtons = mutableListOf<Pair<Char, Button>>()

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF1A1A1A.toInt())
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val targetBtn = makeButton("→ ${targets[targetIndex]}").apply {
            layoutParams = rowParams(1.0f)
            textSize = 14f
            setOnClickListener {
                targetIndex = (targetIndex + 1) % targets.size
                text = "→ ${targets[targetIndex]}"
            }
        }
        targetButton = targetBtn
        topBar.addView(targetBtn)

        val translateBtn = makeButton("TRANSLATE").apply {
            layoutParams = rowParams(1.6f)
            textSize = 14f
            setBackgroundColor(0xFF2E7D32.toInt())
            setOnClickListener { translateField() }
        }
        topBar.addView(translateBtn)
        root.addView(topBar)

        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").forEach { row ->
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            row.forEach { ch ->
                val btn = makeButton(ch.uppercaseChar().toString()).apply {
                    layoutParams = rowParams(1.0f)
                    setOnClickListener {
                        val text = if (caps) ch.uppercaseChar().toString() else ch.toString()
                        currentInputConnection?.commitText(text, 1)
                    }
                }
                letterButtons.add(ch to btn)
                rowView.addView(btn)
            }
            root.addView(rowView)
        }

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val shiftBtn = makeButton("⇧").apply {
            layoutParams = rowParams(1.0f)
            setOnClickListener {
                caps = !caps
                letterButtons.forEach { (ch, btn) ->
                    btn.text = if (caps) ch.uppercaseChar().toString() else ch.toString()
                }
            }
        }
        bottomRow.addView(shiftBtn)

        val backspaceBtn = makeButton("⌫").apply {
            layoutParams = rowParams(1.0f)
            setOnClickListener {
                currentInputConnection?.deleteSurroundingText(1, 0)
            }
        }
        bottomRow.addView(backspaceBtn)

        val spaceBtn = makeButton(" ").apply {
            layoutParams = rowParams(3.0f)
            setOnClickListener {
                currentInputConnection?.commitText(" ", 1)
            }
        }
        bottomRow.addView(spaceBtn)

        val enterBtn = makeButton("⏎").apply {
            layoutParams = rowParams(1.0f)
            setOnClickListener {
                val ic = currentInputConnection
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
                if (action == EditorInfo.IME_ACTION_SEND) {
                    ic?.performEditorAction(EditorInfo.IME_ACTION_SEND)
                } else {
                    ic?.commitText("\n", 1)
                }
            }
        }
        bottomRow.addView(enterBtn)

        root.addView(bottomRow)
        return root
    }

    private fun translateField() {
        val ic = currentInputConnection
        val before = ic?.getTextBeforeCursor(4000, 0)?.toString()
        if (before.isNullOrEmpty()) return
        TranslatorApi.translate(before, targets[targetIndex]) { out ->
            Handler(Looper.getMainLooper()).post {
                if (!out.isNullOrEmpty()) {
                    ic?.deleteSurroundingText(before.length, 0)
                    ic?.commitText(out, 1)
                }
            }
        }
    }

    private fun makeButton(label: String): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            isFocusable = false
            isFocusableInTouchMode = false
            setBackgroundColor(0xFF2B2B2B.toInt())
        }
    }

    private fun rowParams(weight: Float): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
    }
}
