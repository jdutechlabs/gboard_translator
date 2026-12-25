package com.ritmada.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import kotlin.math.abs

class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onTextCommit(text: String)
        fun onShift()
        fun onBackspace()
        fun onDeleteWord()
        fun onSpace()
        fun onEnter()
        fun onCursorWord(direction: Int)
    }

    var listener: Listener? = null
    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    private var shift: Boolean = false
    private var layout: List<List<Key>> = KeyboardLayout.qwerty(false)
    private var hits: List<Hit> = emptyList()

    private val pointers = mutableMapOf<Int, PointerState>()
    private val handler = Handler(Looper.getMainLooper())

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(62, 62, 62)
    }
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    init {
        setBackgroundColor(Color.rgb(26, 26, 26))
        isFocusable = false
        isFocusableInTouchMode = false
    }

    private class Hit(val key: Key, val rect: RectF)

    private class PointerState(
        val pointerId: Int,
        val hit: Hit,
        val startX: Float,
        val startY: Float,
        var lastX: Float,
        var lastY: Float
    ) {
        var repeatRunnable: Runnable? = null
        var wordDeleted: Boolean = false
    }

    fun setShift(shift: Boolean) {
        if (this.shift == shift) return
        this.shift = shift
        layout = KeyboardLayout.qwerty(shift)
        if (width > 0 && height > 0) computeHits()
        invalidate()
    }

    fun cancelTouches() {
        pointers.values.forEach { state ->
            state.repeatRunnable?.let { handler.removeCallbacks(it) }
        }
        pointers.clear()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        cancelTouches()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeHits()
    }

    private fun computeHits() {
        if (width <= 0 || height <= 0) {
            hits = emptyList()
            return
        }
        val rows = layout
        if (rows.isEmpty()) {
            hits = emptyList()
            return
        }
        val sidePad = dp(4f)
        val topPad = dp(8f)
        val rowGap = dp(6f)
        val keyGap = dp(5f)
        val rowHeight = (height - topPad * 2f - rowGap * (rows.size - 1)) / rows.size
        if (rowHeight <= 0f) {
            hits = emptyList()
            return
        }
        val list = ArrayList<Hit>()
        var y = topPad
        for (row in rows) {
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            if (totalWeight <= 0f) {
                y += rowHeight + rowGap
                continue
            }
            val availableWidth = width - sidePad * 2f - keyGap * (row.size - 1)
            var x = sidePad
            for (key in row) {
                val keyWidth = availableWidth * (key.weight / totalWeight)
                val rect = RectF(x, y, x + keyWidth, y + rowHeight)
                list.add(Hit(key, rect))
                x += keyWidth + keyGap
            }
            y += rowHeight + rowGap
        }
        hits = list
    }

    private fun hitTest(x: Float, y: Float): Hit? {
        val current = hits
        if (current.isEmpty()) return null
        for (hit in current) {
            if (hit.rect.contains(x, y)) return hit
        }
        var nearest: Hit? = null
        var bestDistSq = Float.MAX_VALUE
        for (hit in current) {
            val dx = x - hit.rect.centerX()
            val dy = y - hit.rect.centerY()
            val distSq = dx * dx + dy * dy
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                nearest = hit
            }
        }
        val maxDist = 1.2f * current.first().rect.height()
        return if (nearest != null && bestDistSq <= maxDist * maxDist) nearest else null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val x = event.getX(index)
                val y = event.getY(index)
                val hit = hitTest(x, y)
                if (hit != null) {
                    val id = event.getPointerId(index)
                    val state = PointerState(
                        pointerId = id,
                        hit = hit,
                        startX = x,
                        startY = y,
                        lastX = x,
                        lastY = y
                    )
                    pointers[id] = state
                    handleDown(state)
                    invalidate()
                }
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    val state = pointers[id] ?: continue
                    val x = event.getX(i)
                    val y = event.getY(i)
                    state.lastX = x
                    state.lastY = y
                    val dx = x - state.startX
                    val dy = y - state.startY
                    if (state.hit.key.action == KeyAction.BACKSPACE) {
                        if (dx < -swipeThreshold() && abs(dx) > abs(dy) && !state.wordDeleted) {
                            state.wordDeleted = true
                            state.repeatRunnable?.let { handler.removeCallbacks(it) }
                            listener?.onDeleteWord()
                            invalidate()
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                val id = event.getPointerId(index)
                val state = pointers.remove(id)
                if (state != null) {
                    state.lastX = event.getX(index)
                    state.lastY = event.getY(index)
                    handleUp(state)
                    invalidate()
                }
            }

            MotionEvent.ACTION_CANCEL -> cancelTouches()
        }
        return true
    }

    private fun handleDown(state: PointerState) {
        val key = state.hit.key
        when (key.action) {
            KeyAction.CHAR -> {
                listener?.onTextCommit(key.code)
                feedback()
            }

            KeyAction.SHIFT -> {
                listener?.onShift()
                feedback()
            }

            KeyAction.BACKSPACE -> {
                listener?.onBackspace()
                feedback()
                scheduleBackspaceRepeat(state)
            }

            KeyAction.SPACE -> {
                feedback()
            }

            KeyAction.ENTER -> {
                listener?.onEnter()
                feedback()
            }
        }
    }

    private fun handleUp(state: PointerState) {
        state.repeatRunnable?.let { handler.removeCallbacks(it) }
        val key = state.hit.key
        val dx = state.lastX - state.startX
        val dy = state.lastY - state.startY
        when (key.action) {
            KeyAction.SPACE -> {
                if (abs(dx) > swipeThreshold() && abs(dx) > abs(dy)) {
                    listener?.onCursorWord(if (dx < 0f) -1 else 1)
                } else {
                    listener?.onSpace()
                }
            }

            KeyAction.BACKSPACE -> {
                if (!state.wordDeleted && dx < -swipeThreshold() && abs(dx) > abs(dy)) {
                    listener?.onDeleteWord()
                }
            }

            else -> Unit
        }
    }

    private fun scheduleBackspaceRepeat(state: PointerState) {
        var repeats = 0
        val runnable = object : Runnable {
            override fun run() {
                if (pointers[state.pointerId] !== state || state.wordDeleted) return
                listener?.onBackspace()
                repeats += 1
                if (repeats >= 8) {
                    state.wordDeleted = true
                    listener?.onDeleteWord()
                    return
                }
                handler.postDelayed(this, 60L)
            }
        }
        state.repeatRunnable = runnable
        handler.postDelayed(runnable, 350L)
    }

    private fun feedback() {
        if (soundEnabled) playSoundEffect(SoundEffectConstants.CLICK)
        if (hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val current = hits
        for (hit in current) {
            val pressed = pointers.values.any { it.hit === hit }
            drawKey(canvas, hit, pressed)
        }
        for (state in pointers.values) {
            drawPopup(canvas, state.hit.key, state.hit.rect)
        }
    }

    private fun drawKey(canvas: Canvas, hit: Hit, pressed: Boolean) {
        val rect = hit.rect
        val key = hit.key
        val isAction = key.action != KeyAction.CHAR
        if (pressed) {
            keyPaint.color = Color.rgb(84, 84, 84)
        } else if (key.action == KeyAction.SHIFT && shift) {
            keyPaint.color = Color.rgb(46, 125, 50)
        } else {
            keyPaint.color = if (isAction) Color.rgb(38, 38, 38) else Color.rgb(47, 47, 47)
        }
        val radius = dp(8f)
        canvas.drawRoundRect(rect, radius, radius, keyPaint)
        textPaint.textSize = if (isAction) rect.height() * 0.34f else rect.height() * 0.42f
        val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(key.label, rect.centerX(), baseline, textPaint)
    }

    private fun drawPopup(canvas: Canvas, key: Key, keyRect: RectF) {
        val popupHeight = dp(44f)
        val popupWidth = maxOf(dp(44f), keyRect.width() + dp(12f)).coerceAtMost(dp(120f))
        val centerX = keyRect.centerX().coerceIn(popupWidth / 2f, width - popupWidth / 2f)
        val top = (keyRect.top - popupHeight - dp(6f)).coerceAtLeast(dp(2f))
        val rect = RectF(centerX - popupWidth / 2f, top, centerX + popupWidth / 2f, top + popupHeight)
        val radius = dp(10f)
        canvas.drawRoundRect(rect, radius, radius, popupPaint)
        popupTextPaint.textSize = popupHeight * 0.5f
        val baseline = rect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
        canvas.drawText(key.label, rect.centerX(), baseline, popupTextPaint)
    }

    private fun swipeThreshold(): Float = dp(36f)

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
