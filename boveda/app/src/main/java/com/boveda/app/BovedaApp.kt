package com.boveda.app

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * La clase Application vive mientras viva el proceso de la app.
 * Aquí creamos la bóveda (una sola para toda la app) y el bloqueo automático.
 */
class BovedaApp : Application() {

    lateinit var settings: AppSettings
        private set
    lateinit var vault: Vault
        private set

    private var backgroundedAt = 0L

    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        vault = Vault(this, settings)

        // ProcessLifecycleOwner avisa cuando TODA la app pasa a segundo plano y vuelve.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                backgroundedAt = SystemClock.elapsedRealtime()
                if (vault.autoLockSeconds == 0 && !vault.suspendAutoLock) vault.lock()
            }

            override fun onStart(owner: LifecycleOwner) {
                if (vault.suspendAutoLock || backgroundedAt == 0L) return
                val awaySeconds = (SystemClock.elapsedRealtime() - backgroundedAt) / 1000
                if (awaySeconds >= vault.autoLockSeconds) vault.lock()
            }
        })
    }
}
