package com.ritmada.keyboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyGuardTest {

    @Test
    fun detectsPasswordVariationsForTextFields() {
        assertTrue(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_TEXT,
                PrivacyGuard.TYPE_TEXT_VARIATION_PASSWORD,
                false
            )
        )
        assertTrue(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_TEXT,
                PrivacyGuard.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                false
            )
        )
        assertTrue(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_TEXT,
                PrivacyGuard.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                false
            )
        )
    }

    @Test
    fun detectsNumberPasswordAndNoPersonalizedLearning() {
        assertTrue(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_NUMBER,
                PrivacyGuard.TYPE_NUMBER_VARIATION_PASSWORD,
                false
            )
        )
        assertTrue(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_TEXT,
                0,
                true
            )
        )
    }

    @Test
    fun allowsNormalTextAndNumberFields() {
        assertFalse(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_TEXT,
                0,
                false
            )
        )
        assertFalse(
            PrivacyGuard.isPasswordField(
                PrivacyGuard.TYPE_CLASS_NUMBER,
                0,
                false
            )
        )
    }

    @Test
    fun blocksClipboardAndNetworkInPasswordFields() {
        assertTrue(PrivacyGuard.allowsClipboardAndNetwork(false))
        assertFalse(PrivacyGuard.allowsClipboardAndNetwork(true))
    }
}
