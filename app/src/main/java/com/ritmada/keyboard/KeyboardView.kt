package com.ritmada.keyboard

import android.content.Context
import android.graphics.Canvas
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
import kotlin.math.sqrt

class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onTextCommit(text: String)
        fun onReplaceLastChar(text: String)
        fun onShift()
        fun onResetShift()
        fun onBackspace()
        fun onDeleteWord()
        fun onSpace()
        fun onEnter()
        fun onCursorWord(direction: Int)
        fun onRemovePersonalWord(word: String)
        fun onUndoAutocorrect()
        fun onCycleLanguage()
        fun onGlideWord(word: String)
        fun onClipboardPaste(text: String)
        fun onClipboardPin(text: String)
        fun onClipboardDelete(text: String)
        fun onGifSearch(query: String)
        fun onGifSelected(url: String)
        fun onResultCommit(text: String)
        fun onMicPressed()
        fun onTranslatePressed()
        fun onTranslateTargetCycle()
    }

    var listener: Listener? = null
    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true
    var glideEnabled: Boolean = false
    var glideBlocked: Boolean = false
    private var glideWords: List<String> = emptyList()
    private var glideDecoder: GlideDecoder? = null

    private var theme: KeyboardTheme = Themes.DARK
    private var shift: Boolean = false
    private var page: KeyboardPage = KeyboardPage.LETTERS
    private var numberRow: Boolean = false
    private var emojiCategory: Int = 0
    private var layout: List<List<Key>> =
        KeyboardLayout.build(KeyboardPage.LETTERS, false, false, 0)
    private var hits: List<Hit> = emptyList()

    private val pointers = mutableMapOf<Int, PointerState>()
    private val handler = Handler(Looper.getMainLooper())

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    init {
        setBackgroundColor(theme.background)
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
        var longPressRunnable: Runnable? = null
        var longPressActive: Boolean = false
        var longPressOptions: List<String> = emptyList()
        var wordDeleted: Boolean = false
        val glidePath: MutableList<GlidePoint> = mutableListOf()
    }

    fun setGlideWords(words: List<String>) {
        if (glideWords == words) return
        glideWords = words
        glideDecoder = null
    }

    fun setShift(shift: Boolean) {
        if (this.shift == shift) return
        this.shift = shift
        rebuildLayout()
    }

    fun setNumberRow(enabled: Boolean) {
        if (this.numberRow == enabled) return
        this.numberRow = enabled
        rebuildLayout()
    }

    fun setTheme(theme: KeyboardTheme) {
        this.theme = theme
        setBackgroundColor(theme.background)
        invalidate()
    }

    fun resetToLetters() {
        cancelTouches()
        val wasShift = shift
        shift = false
        page = KeyboardPage.LETTERS
        emojiCategory = 0
        if (wasShift) listener?.onResetShift()
        rebuildLayout()
    }

    fun cancelTouches() {
        pointers.values.forEach { state ->
            state.repeatRunnable?.let { handler.removeCallbacks(it) }
            state.longPressRunnable?.let { handler.removeCallbacks(it) }
        }
        pointers.clear()
        invalidate()
    }

    private fun rebuildLayout() {
        layout = KeyboardLayout.build(page, shift, numberRow, emojiCategory)
        glideDecoder = null
        if (width > 0 && height > 0) computeHits()
        invalidate()
    }

    private fun switchPage(newPage: KeyboardPage) {
        val wasShift = shift
        shift = false
        if (wasShift) listener?.onResetShift()
        page = newPage
        rebuildLayout()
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
        glideDecoder = null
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
                    if (glideEnabled && !glideBlocked && isGlideStartKey(hit.key)) {
                        state.glidePath.add(GlidePoint(x, y))
                    }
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
                    if (state.glidePath.isNotEmpty() &&
                        !state.longPressActive &&
                        state.glidePath.size < 512
                    ) {
                        val last = state.glidePath.last()
                        val gdx = x - last.x
                        val gdy = y - last.y
                        if (sqrt(gdx * gdx + gdy * gdy) >= dp(2f)) {
                            state.glidePath.add(GlidePoint(x, y))
                        }
                    }
                    val dx = x - state.startX
                    val dy = y - state.startY
                    if (state.longPressActive) {
                        invalidate()
                    }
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
                scheduleLongPress(state, key)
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

            KeyAction.PAGE_SYMBOLS -> {
                switchPage(KeyboardPage.SYMBOLS)
                feedback()
            }

            KeyAction.PAGE_LETTERS -> {
                switchPage(KeyboardPage.LETTERS)
                feedback()
            }

            KeyAction.PAGE_EMOJI -> {
                switchPage(KeyboardPage.EMOJI)
                feedback()
            }

            KeyAction.EMOJI_CATEGORY -> {
                val requested = key.code.toIntOrNull() ?: 0
                emojiCategory = requested.coerceIn(0, EmojiData.categories.size - 1)
                rebuildLayout()
                feedback()
            }
        }
    }

    private fun scheduleLongPress(state: PointerState, key: Key) {
        val options = key.longPressLabels
        if (options.isEmpty()) return
        state.longPressOptions = options
        val runnable = Runnable {
            if (pointers[state.pointerId] === state) {
                state.longPressActive = true
                if (hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                invalidate()
            }
        }
        state.longPressRunnable = runnable
        handler.postDelayed(runnable, 350L)
    }

    private fun handleUp(state: PointerState) {
        state.repeatRunnable?.let { handler.removeCallbacks(it) }
        state.longPressRunnable?.let { handler.removeCallbacks(it) }
        if (state.longPressActive && state.longPressOptions.isNotEmpty()) {
            val rects = popupOptionRects(state.hit.rect, state.longPressOptions.size)
            for (i in rects.indices) {
                if (rects[i].contains(state.lastX, state.lastY)) {
                    listener?.onReplaceLastChar(state.longPressOptions[i])
                    feedback()
                    break
                }
            }
        }
        if (state.glidePath.isNotEmpty() && !state.longPressActive) {
            val last = state.glidePath.last()
            val gdx = state.lastX - last.x
            val gdy = state.lastY - last.y
            if (sqrt(gdx * gdx + gdy * gdy) >= dp(1f)) {
                state.glidePath.add(GlidePoint(state.lastX, state.lastY))
            }
            val word = decodeGlide(state)
            if (word != null) {
                listener?.onGlideWord(word)
                feedback()
                return
            }
        }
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
            if (state.longPressActive && state.longPressOptions.isNotEmpty()) {
                drawLongPressRow(canvas, state)
            } else {
                drawPopup(canvas, state.hit.key, state.hit.rect)
            }
        }
    }

    private fun drawKey(canvas: Canvas, hit: Hit, pressed: Boolean) {
        val rect = hit.rect
        val key = hit.key
        val isAction = key.action != KeyAction.CHAR
        val shiftActive = key.action == KeyAction.SHIFT && shift
        val categorySelected = key.action == KeyAction.EMOJI_CATEGORY &&
            key.code.toIntOrNull() == emojiCategory
        keyPaint.color = when {
            pressed -> theme.keyPressed
            shiftActive || categorySelected -> theme.accent
            isAction -> theme.actionKey
            else -> theme.key
        }
        val radius = dp(8f)
        canvas.drawRoundRect(rect, radius, radius, keyPaint)
        textPaint.color = if (shiftActive || categorySelected) {
            0xFFFFFFFF.toInt()
        } else {
            theme.text
        }
        textPaint.textSize = when {
            key.action == KeyAction.EMOJI_CATEGORY -> rect.height() * 0.24f
            page == KeyboardPage.EMOJI && key.action == KeyAction.CHAR -> rect.height() * 0.45f
            isAction -> rect.height() * 0.34f
            else -> rect.height() * 0.42f
        }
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
        popupPaint.color = theme.popup
        canvas.drawRoundRect(rect, radius, radius, popupPaint)
        popupTextPaint.color = theme.popupText
        popupTextPaint.textSize = popupHeight * 0.5f
        val baseline = rect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
        canvas.drawText(key.label, rect.centerX(), baseline, popupTextPaint)
    }

    private fun drawLongPressRow(canvas: Canvas, state: PointerState) {
        val rects = popupOptionRects(state.hit.rect, state.longPressOptions.size)
        val radius = dp(8f)
        for (i in rects.indices) {
            val rect = rects[i]
            val hovered = rect.contains(state.lastX, state.lastY)
            popupPaint.color = if (hovered) theme.accent else theme.popup
            canvas.drawRoundRect(rect, radius, radius, popupPaint)
            popupTextPaint.color = if (hovered) 0xFFFFFFFF.toInt() else theme.popupText
            popupTextPaint.textSize = minOf(rect.height() * 0.45f, rect.width() * 0.55f)
            val baseline = rect.centerY() -
                (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            canvas.drawText(state.longPressOptions[i], rect.centerX(), baseline, popupTextPaint)
        }
    }

    private fun popupOptionRects(keyRect: RectF, count: Int): List<RectF> {
        if (count <= 0) return emptyList()
        val baseWidth = dp(42f)
        val baseGap = dp(4f)
        val totalWidth = baseWidth * count + baseGap * (count - 1)
        val availableWidth = (width - dp(8f)).coerceAtLeast(dp(40f))
        val scale = if (totalWidth > availableWidth) availableWidth / totalWidth else 1f
        val boxWidth = baseWidth * scale
        val gap = baseGap * scale
        val actualWidth = boxWidth * count + gap * (count - 1)
        val leftLimit = dp(4f)
        val maxStart = (width - dp(4f) - actualWidth).coerceAtLeast(leftLimit)
        val startX = (keyRect.centerX() - actualWidth / 2f).coerceIn(leftLimit, maxStart)
        val top = (keyRect.top - dp(44f) - dp(8f)).coerceAtLeast(dp(2f))
        val rects = ArrayList<RectF>(count)
        for (i in 0 until count) {
            val left = startX + i * (boxWidth + gap)
            rects.add(RectF(left, top, left + boxWidth, top + dp(44f)))
        }
        return rects
    }

    private fun isGlideStartKey(key: Key): Boolean {
        return key.action == KeyAction.CHAR &&
            key.label.length == 1 &&
            key.label[0].isLetter()
    }

    private fun decodeGlide(state: PointerState): String? {
        if (!glideEnabled || glideBlocked) return null
        val path = state.glidePath
        if (path.size < MIN_GLIDE_POINTS) return null
        val first = path.first()
        val limit = dp(48f)
        val limitSquared = limit * limit
        var maxSpanSquared = 0f
        for (point in path) {
            val dx = point.x - first.x
            val dy = point.y - first.y
            val distanceSquared = dx * dx + dy * dy
            if (distanceSquared > maxSpanSquared) maxSpanSquared = distanceSquared
        }
        if (maxSpanSquared < limitSquared) return null
        if (countGlideLetterKeys(path) < 2) return null
        val decoder = glideDecoder ?: buildGlideDecoder().also { glideDecoder = it }
        return decoder?.decode(path)
    }

    private fun countGlideLetterKeys(path: List<GlidePoint>): Int {
        val letters = mutableSetOf<Char>()
        for (point in path) {
            val key = hitTest(point.x, point.y)?.key ?: continue
            if (isGlideStartKey(key)) {
                letters.add(key.label[0].lowercaseChar())
                if (letters.size >= 2) return letters.size
            }
        }
        return letters.size
    }

    private fun buildGlideDecoder(): GlideDecoder? {
        if (glideWords.isEmpty() || hits.isEmpty()) return null
        val centers = mutableMapOf<Char, GlidePoint>()
        for (hit in hits) {
            val key = hit.key
            if (key.action == KeyAction.CHAR && key.label.length == 1) {
                val ch = key.label[0].lowercaseChar()
                if (ch.isLetter()) {
                    centers[ch] = GlidePoint(hit.rect.centerX(), hit.rect.centerY())
                }
            }
        }
        if (centers.isEmpty()) return null
        return GlideDecoder(glideWords, centers)
    }

    private fun swipeThreshold(): Float = dp(36f)

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    companion object {
        private const val MIN_GLIDE_POINTS = 5
    }
}
