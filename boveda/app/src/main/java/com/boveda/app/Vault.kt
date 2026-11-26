package com.boveda.app

import android.content.Context
import com.boveda.app.data.AppDatabase
import com.boveda.app.data.VaultRepository
import com.boveda.app.security.KeyVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

/** Los tres estados posibles de la bóveda. */
sealed interface VaultState {
    data object NotSetUp : VaultState
    data object Locked : VaultState
    data class Unlocked(val repository: VaultRepository) : VaultState
}

/**
 * Controla si la bóveda está abierta o cerrada.
 * Mientras está abierta, la clave de datos (DEK) vive SOLO en memoria.
 * Al bloquear, se borra de la memoria y se cierra la base de datos.
 */
class Vault(private val context: Context) {

    val keyVault = KeyVault(context)
    private val settingsPrefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<VaultState>(
        if (keyVault.isSetUp) VaultState.Locked else VaultState.NotSetUp
    )
    val state: StateFlow<VaultState> = _state.asStateFlow()

    private var db: AppDatabase? = null
    private var dek: ByteArray? = null

    /** Mientras es true no se bloquea al salir (ej. al elegir un archivo de respaldo). */
    @Volatile var suspendAutoLock = false

    /** Segundos fuera de la app antes de bloquear. 0 = inmediato. */
    var autoLockSeconds: Int
        get() = settingsPrefs.getInt("auto_lock_seconds", 60)
        set(value) { settingsPrefs.edit().putInt("auto_lock_seconds", value).apply() }

    suspend fun setUp(password: CharArray) = withContext(Dispatchers.Default) {
        AppDatabase.delete(context) // empezar limpio
        val key = keyVault.setUp(password)
        open(key)
        (state.value as VaultState.Unlocked).repository.insertDefaultCategoriesIfEmpty()
    }

    /** PBKDF2 es lento a propósito (~1 s), por eso corre fuera del hilo principal. */
    suspend fun unlock(password: CharArray): Boolean = withContext(Dispatchers.Default) {
        val key = keyVault.unlock(password) ?: return@withContext false
        open(key)
        true
    }

    fun unlockWithBiometric(authenticatedCipher: Cipher): Boolean {
        val key = keyVault.unlockWithBiometric(authenticatedCipher) ?: return false
        open(key)
        return true
    }

    suspend fun verifyPassword(password: CharArray): Boolean = withContext(Dispatchers.Default) {
        keyVault.unlock(password)?.also { it.fill(0) } != null
    }

    suspend fun changePassword(old: CharArray, new: CharArray): Boolean = withContext(Dispatchers.Default) {
        keyVault.changePassword(old, new)
    }

    fun enableBiometric(authenticatedCipher: Cipher) {
        val key = dek ?: return
        keyVault.enableBiometric(authenticatedCipher, key)
    }

    private fun open(key: ByteArray) {
        val database = AppDatabase.open(context, key)
        db = database
        dek = key
        _state.value = VaultState.Unlocked(VaultRepository(database))
    }

    fun lock() {
        if (_state.value !is VaultState.Unlocked) return
        _state.value = VaultState.Locked
        dek?.fill(0)
        dek = null
        db?.close()
        db = null
    }
}
