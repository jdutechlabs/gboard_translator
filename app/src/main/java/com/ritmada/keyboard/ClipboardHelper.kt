package com.ritmada.keyboard

import android.content.ClipboardManager
import android.content.Context

data class ClipEntry(
    val text: String,
    val pinned: Boolean = false,
    val time: Long = 0L
)

class ClipboardHelper(
    private val context: Context,
    private val onHistoryChanged: (List<ClipEntry>) -> Unit
) : ClipboardManager.OnPrimaryClipChangedListener {

    private val manager = context.getSystemService(ClipboardManager::class.java)
    private val entries = mutableListOf<ClipEntry>()
    private var active = false
    private var listening = false
    private var passwordField = false

    fun start() {
        active = true
        if (!passwordField) attach()
    }

    fun stop() {
        active = false
        detach()
    }

    fun setPasswordField(password: Boolean) {
        passwordField = password
        if (password) {
            detach()
        } else if (active) {
            attach()
        }
    }

    fun history(): List<ClipEntry> = ClipboardHelper.filterHistory(entries, "")

    fun addText(text: String?): Boolean {
        if (!ClipboardHelper.isAllowed(passwordField, text)) return false
        val updated = ClipboardHelper.addToHistory(entries, text!!, System.currentTimeMillis())
        entries.clear()
        entries.addAll(updated)
        notifyChanged()
        return true
    }

    fun delete(text: String) {
        val updated = ClipboardHelper.removeFromHistory(entries, text)
        entries.clear()
        entries.addAll(updated)
        notifyChanged()
    }

    fun togglePinned(text: String) {
        val updated = ClipboardHelper.togglePinned(entries, text)
        entries.clear()
        entries.addAll(updated)
        notifyChanged()
    }

    override fun onPrimaryClipChanged() {
        if (!active || passwordField) return
        captureCurrent()
    }

    private fun captureCurrent() {
        if (!active || passwordField) return
        val clip = manager?.primaryClip ?: return
        if (clip.itemCount <= 0) return
        val text = clip.getItemAt(0).coerceToText(context)?.toString()
        if (addText(text)) {
            // Listener callback is delivered through notifyChanged.
        }
    }

    private fun attach() {
        if (listening) return
        val clipboardManager = manager ?: return
        clipboardManager.addPrimaryClipChangedListener(this)
        listening = true
    }

    private fun detach() {
        if (!listening) return
        manager?.removePrimaryClipChangedListener(this)
        listening = false
    }

    private fun notifyChanged() {
        onHistoryChanged(history())
    }

    companion object {
        const val MAX_HISTORY = 30

        fun isAllowed(passwordField: Boolean, text: String?): Boolean {
            return !passwordField && !text.isNullOrBlank()
        }

        fun addToHistory(
            entries: List<ClipEntry>,
            text: String,
            time: Long = 0L,
            max: Int = MAX_HISTORY
        ): List<ClipEntry> {
            val clean = text.trim()
            if (clean.isEmpty()) return entries
            val existing = entries.firstOrNull { it.text == clean }
            val updated = ArrayList<ClipEntry>()
            updated.add(ClipEntry(clean, existing?.pinned ?: false, time))
            for (entry in entries) {
                if (entry.text != clean) updated.add(entry)
            }
            return trim(updated, max)
        }

        fun removeFromHistory(entries: List<ClipEntry>, text: String): List<ClipEntry> {
            return entries.filterNot { it.text == text.trim() }
        }

        fun togglePinned(entries: List<ClipEntry>, text: String): List<ClipEntry> {
            val clean = text.trim()
            return entries.map { entry ->
                if (entry.text == clean) entry.copy(pinned = !entry.pinned) else entry
            }
        }

        fun filterHistory(entries: List<ClipEntry>, query: String): List<ClipEntry> {
            val ordered = entries.sortedByDescending { it.pinned }
            val cleanQuery = query.trim().lowercase()
            if (cleanQuery.isEmpty()) return ordered
            return ordered.filter { it.text.lowercase().contains(cleanQuery) }
        }

        private fun trim(entries: List<ClipEntry>, max: Int): List<ClipEntry> {
            val limit = max.coerceAtLeast(1)
            if (entries.size <= limit) return entries
            val pinned = entries.filter { it.pinned }
            val unpinned = entries.filterNot { it.pinned }
            val result = ArrayList<ClipEntry>(limit)
            for (entry in pinned) {
                if (result.size >= limit) break
                result.add(entry)
            }
            for (entry in unpinned) {
                if (result.size >= limit) break
                result.add(entry)
            }
            return result
        }
    }
}
