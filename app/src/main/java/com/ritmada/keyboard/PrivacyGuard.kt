package com.ritmada.keyboard

object PrivacyGuard {

    const val TYPE_MASK_CLASS = 0x0000000f
    const val TYPE_CLASS_TEXT = 0x00000001
    const val TYPE_CLASS_NUMBER = 0x00000002
    const val TYPE_MASK_VARIATION = 0x00000ff0
    const val TYPE_TEXT_VARIATION_PASSWORD = 0x00000080
    const val TYPE_TEXT_VARIATION_VISIBLE_PASSWORD = 0x00000090
    const val TYPE_TEXT_VARIATION_WEB_PASSWORD = 0x000000e0
    const val TYPE_NUMBER_VARIATION_PASSWORD = 0x00000010

    fun isPasswordField(
        inputClass: Int,
        variation: Int,
        noPersonalizedLearning: Boolean
    ): Boolean {
        if (noPersonalizedLearning) return true
        if (inputClass == TYPE_CLASS_TEXT) {
            return variation == TYPE_TEXT_VARIATION_PASSWORD ||
                variation == TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        }
        if (inputClass == TYPE_CLASS_NUMBER) {
            return variation == TYPE_NUMBER_VARIATION_PASSWORD
        }
        return false
    }

    fun allowsClipboardAndNetwork(isPasswordField: Boolean): Boolean = !isPasswordField
}
