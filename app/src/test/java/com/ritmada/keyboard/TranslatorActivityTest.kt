package com.ritmada.keyboard

import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class TranslatorActivityTest {

    private var controller: ActivityController<TranslatorActivity>? = null

    @Before
    fun clearPrefs() {
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("ritmada_keyboard_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        controller?.pause()?.stop()?.destroy()
        controller = null
    }

    @Test
    fun defaultsAndPrefillAreShownWithoutStartingTranslation() {
        val intent = Intent(RuntimeEnvironment.getApplication(), TranslatorActivity::class.java)
            .putExtra(TranslatorActivity.EXTRA_INPUT_TEXT, "Hello world")
        controller = Robolectric.buildActivity(TranslatorActivity::class.java, intent).setup()
        val activity = controller!!.get()
        val root = activity.window.decorView

        assertEquals(
            "Hello world",
            (viewByDescription(root, "Text to translate") as EditText).text.toString()
        )
        assertEquals(
            "English",
            (viewByDescription(root, "Source language") as Spinner).selectedItem
        )
        assertEquals(
            "Hinglish",
            (viewByDescription(root, "Target language") as Spinner).selectedItem
        )
        assertEquals(
            "Your translation will appear here.",
            (viewByDescription(root, "Translation result") as TextView).text.toString()
        )
        val copy = buttonWithText(root, "Copy translation")
        assertNotNull(copy)
        assertFalse(copy!!.isEnabled)
    }

    @Test
    fun intentLanguageExtrasSetInitialSelectorsAndPrefs() {
        val intent = Intent(RuntimeEnvironment.getApplication(), TranslatorActivity::class.java)
            .putExtra(TranslatorActivity.EXTRA_INPUT_TEXT, "Bonjour")
            .putExtra(TranslatorActivity.EXTRA_SOURCE_LANGUAGE, "French")
            .putExtra(TranslatorActivity.EXTRA_TARGET_LANGUAGE, "Arabic")
        controller = Robolectric.buildActivity(TranslatorActivity::class.java, intent).setup()
        val root = controller!!.get().window.decorView

        assertEquals(
            "French",
            (viewByDescription(root, "Source language") as Spinner).selectedItem
        )
        assertEquals(
            "Arabic",
            (viewByDescription(root, "Target language") as Spinner).selectedItem
        )
        val prefs = Prefs(RuntimeEnvironment.getApplication())
        assertEquals("French", prefs.translateSource)
        assertEquals("Arabic", prefs.translateTarget)
    }

    @Test
    fun swapButtonReversesDirectionAndPersistsPreferences() {
        val intent = Intent(RuntimeEnvironment.getApplication(), TranslatorActivity::class.java)
        controller = Robolectric.buildActivity(TranslatorActivity::class.java, intent).setup()
        val root = controller!!.get().window.decorView
        val swap = viewByDescription(root, "Swap languages") as Button

        swap.performClick()

        assertEquals(
            "Hinglish",
            (viewByDescription(root, "Source language") as Spinner).selectedItem
        )
        assertEquals(
            "English",
            (viewByDescription(root, "Target language") as Spinner).selectedItem
        )
        val prefs = Prefs(RuntimeEnvironment.getApplication())
        assertEquals("Hinglish", prefs.translateSource)
        assertEquals("English", prefs.translateTarget)

        swap.performClick()

        assertEquals(
            "English",
            (viewByDescription(root, "Source language") as Spinner).selectedItem
        )
        assertEquals(
            "Hinglish",
            (viewByDescription(root, "Target language") as Spinner).selectedItem
        )
    }

    @Test
    fun blankInputShowsErrorAndEditingResetsToIdle() {
        val intent = Intent(RuntimeEnvironment.getApplication(), TranslatorActivity::class.java)
        controller = Robolectric.buildActivity(TranslatorActivity::class.java, intent).setup()
        val root = controller!!.get().window.decorView
        val input = viewByDescription(root, "Text to translate") as EditText
        val result = viewByDescription(root, "Translation result") as TextView
        val translate = buttonWithText(root, "Translate")!!
        val copy = buttonWithText(root, "Copy translation")!!

        translate.performClick()

        assertEquals("Enter text to translate.", result.text.toString())
        assertTrue(translate.isEnabled)
        assertFalse(copy.isEnabled)

        input.setText("Hi")

        assertEquals("Your translation will appear here.", result.text.toString())
        assertFalse(copy.isEnabled)
    }

    private fun viewByDescription(root: View, description: String): View? {
        if (root.contentDescription?.toString() == description) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                val match = viewByDescription(root.getChildAt(index), description)
                if (match != null) return match
            }
        }
        return null
    }

    private fun buttonWithText(root: View, label: String): Button? {
        if (root is Button && root.text?.toString() == label) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                val match = buttonWithText(root.getChildAt(index), label)
                if (match != null) return match
            }
        }
        return null
    }
}
