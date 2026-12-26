package com.ritmada.keyboard

import android.content.Intent
import android.graphics.PointF
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class KeyboardInputTest {

    private lateinit var controller: ServiceController<KeyboardService>
    private lateinit var service: KeyboardService
    private lateinit var fake: FakeInputConnection
    private lateinit var container: KeyboardContainer
    private lateinit var editorInfo: EditorInfo

    @Before
    fun setUp() {
        controller = Robolectric.buildService(KeyboardService::class.java).create()
        service = controller.get()
        fake = FakeInputConnection()
        editorInfo = EditorInfo().apply {
            inputType = EditorInfo.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_NONE
        }
        setServiceField("mInputConnection", fake.connection)
        setServiceField("mInputEditorInfo", editorInfo)
        container = service.onCreateInputView() as KeyboardContainer
        layoutContainer()
    }

    @After
    fun tearDown() {
        controller.destroy()
    }

    @Test
    fun typingDeleteSpaceAndEnterCommitExpectedText() {
        fake.text = "hello"
        fake.cursor = fake.text.length

        tapLetter("q")
        assertEquals("helloq", fake.text)

        tapAction(KeyAction.BACKSPACE)
        assertEquals("hello", fake.text)

        tapAction(KeyAction.SPACE)
        assertEquals("hello ", fake.text)

        tapAction(KeyAction.ENTER)
        assertEquals("hello \n", fake.text)
    }

    @Test
    fun shiftAndSymbolsPageCommitExpectedText() {
        fake.text = "x"
        fake.cursor = fake.text.length

        tapAction(KeyAction.SHIFT)
        tapLetter("q", shift = true)
        assertEquals("xQ", fake.text)

        tapAction(KeyAction.PAGE_SYMBOLS)
        val bang = keyCenter(container.keyboardView, KeyboardPage.SYMBOLS) {
            it.action == KeyAction.CHAR && it.label == "!"
        }
        dispatchTap(container.keyboardView, bang)
        assertEquals("xQ!", fake.text)
    }

    @Test
    fun startInputViewResetsSymbolsPage() {
        fake.text = "x"
        fake.cursor = fake.text.length

        tapAction(KeyAction.PAGE_SYMBOLS)
        editorInfo.inputType = EditorInfo.TYPE_CLASS_TEXT
        service.onStartInputView(editorInfo, true)

        tapLetter("q")
        assertEquals("xq", fake.text)
    }

    @Test
    fun enterPerformsActionAndRespectsNoEnterActionFlag() {
        editorInfo.imeOptions = EditorInfo.IME_ACTION_DONE
        setServiceField("mInputEditorInfo", editorInfo)
        service.onEnter()
        assertEquals(EditorInfo.IME_ACTION_DONE, fake.lastEditorAction)
        assertEquals("", fake.text)

        fake.lastEditorAction = null
        editorInfo.imeOptions = EditorInfo.IME_ACTION_DONE or
            EditorInfo.IME_FLAG_NO_ENTER_ACTION
        setServiceField("mInputEditorInfo", editorInfo)
        service.onEnter()
        assertNull(fake.lastEditorAction)
        assertEquals("\n", fake.text)
    }

    @Test
    fun spaceAutocorrectPreservesCapitalizationAndShortWords() {
        fake.text = "Helllo"
        fake.cursor = fake.text.length
        service.onSpace()
        assertEquals("Hello ", fake.text)

        fake.text = "i"
        fake.cursor = fake.text.length
        service.onSpace()
        assertEquals("i ", fake.text)
    }

    @Test
    fun autoCapitalizationSkipsWhenBeforeCursorUnavailable() {
        fake.returnNullBeforeCursor = true
        service.onTextCommit("h")
        assertEquals("h", fake.text)

        fake.returnNullBeforeCursor = false
        fake.text = ""
        fake.cursor = 0
        service.onTextCommit("h")
        assertEquals("H", fake.text)
    }

    @Test
    fun glideIsOffByDefaultAndSmallDragStaysPlainText() {
        val prefs = Prefs(RuntimeEnvironment.getApplication())
        assertFalse(prefs.glideEnabled)
        prefs.glideEnabled = true
        container.applyPreferences()

        fake.text = "x"
        fake.cursor = fake.text.length
        val view = container.keyboardView
        val start = keyCenter(view, KeyboardPage.LETTERS) {
            it.action == KeyAction.CHAR && it.label == "h"
        }
        dispatchDrag(view, start, PointF(start.x + 30f, start.y))
        assertEquals("xh", fake.text)
    }

    @Test
    fun globeLaunchesTranslatorWithSelectedTextWithoutChangingComposer() {
        val prefs = Prefs(RuntimeEnvironment.getApplication())
        prefs.translateSource = TranslationLanguages.FRENCH
        prefs.translateTarget = TranslationLanguages.ARABIC
        fake.text = "Hello world"
        fake.cursor = 5
        fake.selectedText = "world"

        val globe = findViewByDescription(container, "Open translator")
        assertNotNull(globe)
        assertTrue(globe!!.performClick())

        val started = shadowOf(service).nextStartedActivity
        assertNotNull(started)
        assertEquals(TranslatorActivity::class.java.name, started.component?.className)
        assertEquals("world", started.getStringExtra(TranslatorActivity.EXTRA_INPUT_TEXT))
        assertEquals(
            "French",
            started.getStringExtra(TranslatorActivity.EXTRA_SOURCE_LANGUAGE)
        )
        assertEquals(
            "Arabic",
            started.getStringExtra(TranslatorActivity.EXTRA_TARGET_LANGUAGE)
        )
        assertTrue((started.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertEquals("Hello world", fake.text)
        assertEquals(5, fake.cursor)
        assertNull(fake.lastEditorAction)
    }

    @Test
    fun globeOpensTranslatorWithTextBeforeCursorWhenNothingSelected() {
        val prefs = Prefs(RuntimeEnvironment.getApplication())
        prefs.translateSource = TranslationLanguages.ENGLISH
        prefs.translateTarget = TranslationLanguages.HINGLISH
        fake.text = "draft message"
        fake.cursor = fake.text.length
        fake.selectedText = null

        val globe = findViewByDescription(container, "Open translator")
        assertNotNull(globe)
        assertTrue(globe!!.performClick())

        val started = shadowOf(service).nextStartedActivity
        assertNotNull(started)
        assertEquals(
            "draft message",
            started.getStringExtra(TranslatorActivity.EXTRA_INPUT_TEXT)
        )
        assertEquals("English", started.getStringExtra(TranslatorActivity.EXTRA_SOURCE_LANGUAGE))
        assertEquals("Hinglish", started.getStringExtra(TranslatorActivity.EXTRA_TARGET_LANGUAGE))
        assertEquals("draft message", fake.text)
        assertEquals(fake.text.length, fake.cursor)
    }

    @Test
    fun globeOpensEmptyTranslatorWhenComposerAndSelectionAreEmpty() {
        fake.text = ""
        fake.cursor = 0

        val globe = findViewByDescription(container, "Open translator")
        assertNotNull(globe)
        assertTrue(globe!!.performClick())

        val started = shadowOf(service).nextStartedActivity
        assertNotNull(started)
        assertEquals("", started.getStringExtra(TranslatorActivity.EXTRA_INPUT_TEXT))
        assertEquals("", fake.text)
        assertEquals(0, fake.cursor)
    }

    @Test
    fun passwordFieldBlocksTranslatorLaunch() {
        editorInfo.inputType = EditorInfo.TYPE_CLASS_TEXT or
            EditorInfo.TYPE_TEXT_VARIATION_PASSWORD
        setServiceField("mInputEditorInfo", editorInfo)
        service.onStartInputView(editorInfo, false)
        fake.text = "secret"
        fake.cursor = fake.text.length

        service.onTranslatePressed()

        assertNull(shadowOf(service).nextStartedActivity)
        val globe = findViewByDescription(container, "Open translator")
        assertNotNull(globe)
        assertFalse(globe!!.isEnabled)
        assertEquals("secret", fake.text)
        assertEquals(6, fake.cursor)
    }

    private fun findViewByDescription(root: View, description: String): View? {
        if (root.contentDescription?.toString() == description) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                val match = findViewByDescription(root.getChildAt(index), description)
                if (match != null) return match
            }
        }
        return null
    }

    private fun layoutContainer() {
        val width = 360
        val height = 700
        container.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        container.layout(0, 0, width, height)
    }

    private fun tapLetter(letter: String, shift: Boolean = false) {
        val label = if (shift) letter.uppercase() else letter.lowercase()
        val point = keyCenter(container.keyboardView, KeyboardPage.LETTERS, shift) {
            it.action == KeyAction.CHAR && it.label == label
        }
        dispatchTap(container.keyboardView, point)
    }

    private fun tapAction(
        action: KeyAction,
        page: KeyboardPage = KeyboardPage.LETTERS
    ) {
        val point = keyCenter(container.keyboardView, page) { it.action == action }
        dispatchTap(container.keyboardView, point)
    }

    private fun keyCenter(
        view: KeyboardView,
        page: KeyboardPage,
        shift: Boolean = false,
        predicate: (Key) -> Boolean
    ): PointF {
        val rows = KeyboardLayout.build(page, shift, false, 0)
        val density = view.resources.displayMetrics.density
        val sidePad = 4f * density
        val topPad = 8f * density
        val rowGap = 6f * density
        val keyGap = 5f * density
        val rowHeight = (view.height - topPad * 2f - rowGap * (rows.size - 1)) / rows.size
        var y = topPad
        for (row in rows) {
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val availableWidth = view.width - sidePad * 2f - keyGap * (row.size - 1)
            var x = sidePad
            for (key in row) {
                val keyWidth = availableWidth * (key.weight / totalWeight)
                if (predicate(key)) {
                    return PointF(x + keyWidth / 2f, y + rowHeight / 2f)
                }
                x += keyWidth + keyGap
            }
            y += rowHeight + rowGap
        }
        throw AssertionError("Key not found on $page")
    }

    private fun dispatchTap(view: KeyboardView, point: PointF) {
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(
            downTime,
            downTime,
            MotionEvent.ACTION_DOWN,
            point.x,
            point.y,
            0
        )
        assertTrue(view.dispatchTouchEvent(down))
        down.recycle()
        val up = MotionEvent.obtain(
            downTime,
            downTime + 20L,
            MotionEvent.ACTION_UP,
            point.x,
            point.y,
            0
        )
        assertTrue(view.dispatchTouchEvent(up))
        up.recycle()
    }

    private fun dispatchDrag(view: KeyboardView, start: PointF, end: PointF) {
        val steps = 6
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(
            downTime,
            downTime,
            MotionEvent.ACTION_DOWN,
            start.x,
            start.y,
            0
        )
        assertTrue(view.dispatchTouchEvent(down))
        down.recycle()
        for (step in 1..steps) {
            val fraction = step.toFloat() / steps
            val x = start.x + (end.x - start.x) * fraction
            val y = start.y + (end.y - start.y) * fraction
            val move = MotionEvent.obtain(
                downTime,
                downTime + step * 10L,
                MotionEvent.ACTION_MOVE,
                x,
                y,
                0
            )
            assertTrue(view.dispatchTouchEvent(move))
            move.recycle()
        }
        val up = MotionEvent.obtain(
            downTime,
            downTime + steps * 10L + 10L,
            MotionEvent.ACTION_UP,
            end.x,
            end.y,
            0
        )
        assertTrue(view.dispatchTouchEvent(up))
        up.recycle()
    }

    private fun setServiceField(name: String, value: Any?) {
        var type: Class<*>? = InputMethodService::class.java
        while (type != null) {
            try {
                val field = type.getDeclaredField(name)
                field.isAccessible = true
                field.set(service, value)
                return
            } catch (e: NoSuchFieldException) {
                type = type.superclass
            }
        }
        throw AssertionError("InputMethodService field $name not found")
    }

    private class FakeInputConnection(initialText: String = "") {
        var text: String = initialText
        var cursor: Int = initialText.length
        var selectedText: String? = null
        var returnNullBeforeCursor: Boolean = false
        var lastEditorAction: Int? = null

        val connection: InputConnection = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader
                ?: FakeInputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java)
        ) { proxy, method, args ->
            when (method.name) {
                "getTextBeforeCursor" -> {
                    if (returnNullBeforeCursor) {
                        null
                    } else {
                        val requested = (args?.getOrNull(0) as? Int) ?: 0
                        val start = if (requested < 0) {
                            0
                        } else {
                            (cursor - requested).coerceAtLeast(0)
                        }
                        SpannableStringBuilder(text.substring(start, cursor))
                    }
                }
                "getTextAfterCursor" -> SpannableStringBuilder("")
                "getSelectedText" -> selectedText?.let { SpannableStringBuilder(it) }
                "commitText" -> {
                    val value = args?.getOrNull(0)?.toString().orEmpty()
                    val position = cursor.coerceIn(0, text.length)
                    text = text.substring(0, position) + value + text.substring(position)
                    cursor = (position + value.length).coerceIn(0, text.length)
                    true
                }
                "deleteSurroundingText" -> {
                    val before = ((args?.getOrNull(0) as? Int) ?: 0).coerceAtLeast(0)
                    val after = ((args?.getOrNull(1) as? Int) ?: 0).coerceAtLeast(0)
                    val start = (cursor - before).coerceAtLeast(0)
                    val end = (cursor + after).coerceAtMost(text.length)
                    if (start < end) {
                        text = text.removeRange(start, end)
                        cursor = start
                    }
                    true
                }
                "performEditorAction" -> {
                    lastEditorAction = args?.getOrNull(0) as? Int
                    true
                }
                "beginBatchEdit", "endBatchEdit", "finishComposingText", "closeConnection" -> true
                "commitContent" -> false
                "equals" -> proxy === args?.getOrNull(0)
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "FakeInputConnection(text=$text)"
                else -> defaultValue(method.returnType)
            }
        } as InputConnection

        private fun defaultValue(type: Class<*>): Any? {
            return when (type) {
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                java.lang.Float.TYPE -> 0f
                java.lang.Double.TYPE -> 0.0
                java.lang.Short.TYPE -> 0.toShort()
                java.lang.Byte.TYPE -> 0.toByte()
                java.lang.Character.TYPE -> '\u0000'
                else -> null
            }
        }
    }
}
