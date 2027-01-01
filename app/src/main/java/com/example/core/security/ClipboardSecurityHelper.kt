package com.example.core.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Copies OTP codes with Android 13+ sensitive flag so keyboard/clipboard previews mask them,
 * and schedules automatic clipboard clearing after the user's configured timeout.
 */
class ClipboardSecurityHelper(private val context: Context) {
    private var clearJob: Job? = null
    private var lastCopiedCode: String? = null

    fun copySensitiveCode(
        label: String,
        code: String,
        clearAfterSeconds: Int,
        scope: CoroutineScope,
        onCleared: (() -> Unit)? = null
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, code)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
        lastCopiedCode = code

        clearJob?.cancel()
        if (clearAfterSeconds > 0) {
            clearJob = scope.launch {
                delay(clearAfterSeconds * 1000L)
                clearIfUnchanged(clipboard)
                onCleared?.invoke()
            }
        }
    }

    private fun clearIfUnchanged(clipboard: ClipboardManager) {
        val expected = lastCopiedCode ?: return
        val current = try {
            clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        } catch (_: Exception) {
            null
        }
        if (current == expected) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            } else {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
        lastCopiedCode = null
    }
}
