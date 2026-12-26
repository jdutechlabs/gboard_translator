package com.ritmada.keyboard

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranslationPrefsTest {

    private lateinit var context: Context
    private lateinit var rawPrefs: SharedPreferences

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        rawPrefs = context.getSharedPreferences("ritmada_keyboard_prefs", Context.MODE_PRIVATE)
        rawPrefs.edit().clear().commit()
    }

    @Test
    fun defaultsAreEnglishToHinglish() {
        val prefs = Prefs(context)

        assertEquals("English", prefs.translateSource)
        assertEquals("Hinglish", prefs.translateTarget)
    }

    @Test
    fun migratesLegacyEnglishTargetToHinglish() {
        rawPrefs.edit().putString("translate_target", "English").commit()

        val prefs = Prefs(context)

        assertEquals("English", prefs.translateSource)
        assertEquals("Hinglish", prefs.translateTarget)
    }

    @Test
    fun preservesNonDefaultLegacyTarget() {
        rawPrefs.edit().putString("translate_target", "French").commit()

        val prefs = Prefs(context)

        assertEquals("English", prefs.translateSource)
        assertEquals("French", prefs.translateTarget)
    }

    @Test
    fun explicitEnglishAfterMigrationIsNotRemigrated() {
        val prefs = Prefs(context)
        prefs.translateTarget = "English"

        val reloaded = Prefs(context)

        assertEquals("English", reloaded.translateTarget)
    }

    @Test
    fun normalizesInvalidStoredValues() {
        val prefs = Prefs(context)
        prefs.translateSource = "Unknown"
        prefs.translateTarget = "Unknown"

        assertEquals("English", prefs.translateSource)
        assertEquals("Hinglish", prefs.translateTarget)
    }
}
