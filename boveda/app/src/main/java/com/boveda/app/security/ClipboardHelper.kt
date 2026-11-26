package com.boveda.app.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle

/**
 * Copia texto al portapapeles. Si es sensible (una contraseña):
 *  - lo marca como sensible para que Android no lo muestre en la vista previa;
 *  - lo borra automáticamente a los 30 segundos.
 */
object ClipboardHelper {

    private const val CLEAR_AFTER_MS = 30_000L
    private val handler = Handler(Looper.getMainLooper())

    fun copy(context: Context, label: String, text: String, sensitive: Boolean) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val clip = ClipData.newPlainText(label, text)
        if (sensitive) {
            clip.description.extras = PersistableBundle().apply {
                val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    "android.content.extra.IS_SENSITIVE"
                }
                putBoolean(key, true)
            }
        }
        clipboard.setPrimaryClip(clip)

        if (sensitive) {
            val appContext = context.applicationContext
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({ clear(appContext) }, CLEAR_AFTER_MS)
        }
    }

    private fun clear(context: Context) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}
