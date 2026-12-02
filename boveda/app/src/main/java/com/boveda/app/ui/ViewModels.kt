package com.boveda.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boveda.app.BovedaApp
import com.boveda.app.SortOrder
import com.boveda.app.VaultState
import com.boveda.app.data.Category
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.data.PasswordHealth
import com.boveda.app.data.PasswordHistory
import com.boveda.app.data.VaultRepository
import com.boveda.app.security.PasswordGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.boveda.app.security.BackupCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

// ======================================================================
// LockViewModel: crear la bóveda, desbloquear y bloquear.
// ======================================================================
class LockViewModel(app: Application) : AndroidViewModel(app) {

    val vault = (app as BovedaApp).vault
    val state: StateFlow<VaultState> = vault.state

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun clearError() { _error.value = null }

    fun setUp(password: String) = viewModelScope.launch {
        _busy.value = true
        vault.setUp(password.toCharArray())
        _busy.value = false
    }

    fun unlock(password: String) = viewModelScope.launch {
        _busy.value = true
        val ok = vault.unlock(password.toCharArray())
        _busy.value = false
        if (!ok) _error.value = "Contraseña incorrecta"
    }

    fun biometricCipher(): Cipher? = vault.keyVault.biometricDecryptCipher()

    fun onBiometricSuccess(cipher: Cipher) {
        if (!vault.unlockWithBiometric(cipher)) _error.value = "No se pudo desbloquear con la huella"
    }

    fun lock() = vault.lock()
}

// ======================================================================
// VaultViewModel: todo lo que pasa con la bóveda ya abierta.
// ======================================================================

/** Qué se está mostrando en la lista principal. */
sealed interface Filter {
    data object All : Filter
    data object Favorites : Filter
    data class ByCategory(val categoryId: Long) : Filter
    data class ByType(val type: ItemType) : Filter
    /** Revisión de seguridad: solo las contraseñas con ese problema. */
    data class Security(val issue: SecurityIssue) : Filter
}

enum class SecurityIssue(val label: String) { WEAK("Débiles"), REUSED("Repetidas"), OLD("Antiguas") }

/** Un link que llegó desde "Compartir" de otra app. */
data class SharedLink(val title: String, val url: String)

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(app: Application) : AndroidViewModel(app) {

    private val vault = (app as BovedaApp).vault

    /** Preferencias de personalización (tema, color, orden, etc.). */
    val settings = vault.settings

    /** El repositorio solo existe mientras la bóveda está abierta. */
    private val repo: VaultRepository?
        get() = (vault.state.value as? VaultState.Unlocked)?.repository

    val query = MutableStateFlow("")
    val filter = MutableStateFlow<Filter>(Filter.All)

    // flatMapLatest: cada vez que cambia el estado de la bóveda, cambiamos de fuente.
    // Abierta -> datos de Room. Cerrada -> lista vacía.
    val categories: StateFlow<List<Category>> = vault.state
        .flatMapLatest { (it as? VaultState.Unlocked)?.repository?.categories ?: flowOf(emptyList()) }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val allItems = vault.state
        .flatMapLatest { (it as? VaultState.Unlocked)?.repository?.items ?: flowOf(emptyList()) }
        .catch { emit(emptyList()) }

    /** Todos los elementos sin filtrar (para detectar contraseñas repetidas). */
    val everything: StateFlow<List<Item>> = allItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Revisión de seguridad: débiles, repetidas y antiguas. */
    val health: StateFlow<PasswordHealth.Report> = allItems
        .map { PasswordHealth.analyze(it, System.currentTimeMillis(), PasswordGenerator::strength) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PasswordHealth.Report(emptySet(), emptySet(), emptySet()))

    /** Lista filtrada por la búsqueda y el filtro, y ordenada según la preferencia. */
    val items: StateFlow<List<Item>> = combine(allItems, query, filter, settings.sortOrder, health) { list, q, f, sort, h ->
        val filtered = list.filter { item ->
            val matchesFilter = when (f) {
                Filter.All -> true
                Filter.Favorites -> item.favorite
                is Filter.ByCategory -> item.categoryId == f.categoryId
                is Filter.ByType -> item.type == f.type
                is Filter.Security -> when (f.issue) {
                    SecurityIssue.WEAK -> item.id in h.weak
                    SecurityIssue.REUSED -> item.id in h.reused
                    SecurityIssue.OLD -> item.id in h.old
                }
            }
            val text = q.trim()
            val matchesQuery = text.isEmpty() ||
                item.title.contains(text, ignoreCase = true) ||
                item.url.contains(text, ignoreCase = true) ||
                item.username.contains(text, ignoreCase = true) ||
                item.notes.contains(text, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        // Los favoritos siempre van primero; dentro de cada grupo se aplica el orden elegido.
        val byOrder = when (sort) {
            SortOrder.RECENT -> compareByDescending<Item> { it.updatedAt }
            SortOrder.ALPHABETICAL -> compareBy<Item> { it.title.lowercase() }
            SortOrder.TYPE -> compareBy<Item>({ it.type.ordinal }, { it.title.lowercase() })
        }
        filtered.sortedWith(compareByDescending<Item> { it.favorite }.then(byOrder))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ------------------------------------------------------------ Elementos

    suspend fun getItem(id: Long): Item? = repo?.getItem(id)

    fun observeItem(id: Long): Flow<Item?> =
        vault.state.flatMapLatest { (it as? VaultState.Unlocked)?.repository?.observeItem(id) ?: flowOf(null) }
            .catch { emit(null) }

    fun passwordHistory(id: Long): Flow<List<PasswordHistory>> =
        vault.state.flatMapLatest { (it as? VaultState.Unlocked)?.repository?.passwordHistory(id) ?: flowOf(emptyList()) }
            .catch { emit(emptyList()) }

    fun save(item: Item) = viewModelScope.launch { repo?.saveItem(item) }

    fun delete(item: Item) = viewModelScope.launch { repo?.deleteItem(item) }

    fun toggleFavorite(item: Item) = viewModelScope.launch { repo?.toggleFavorite(item) }

    // ----------------------------------------------------------- Categorías

    fun addCategory(name: String, emoji: String, color: Int) = viewModelScope.launch { repo?.addCategory(name, emoji, color) }

    fun updateCategory(c: Category) = viewModelScope.launch { repo?.updateCategory(c) }

    fun deleteCategory(c: Category) = viewModelScope.launch {
        repo?.deleteCategory(c)
        if ((filter.value as? Filter.ByCategory)?.categoryId == c.id) filter.value = Filter.All
    }

    // ---------------------------------------------------- Compartir hacia Bóveda

    private val _pendingShare = MutableStateFlow<SharedLink?>(null)
    val pendingShare = _pendingShare.asStateFlow()

    fun onShared(subject: String?, text: String?) {
        if (text.isNullOrBlank()) return
        val url = Regex("""https?://\S+""").find(text)?.value ?: text.trim()
        val title = subject?.takeIf { it.isNotBlank() }
            ?: text.replace(url, "").trim().takeIf { it.isNotBlank() }
            ?: runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull()
            ?: "Link"
        _pendingShare.value = SharedLink(title.take(120), url)
    }

    fun consumeShare(): SharedLink? = _pendingShare.value.also { _pendingShare.value = null }

    // ------------------------------------------------------------ Ajustes

    var autoLockSeconds: Int
        get() = settings.autoLockSeconds
        set(value) { settings.autoLockSeconds = value }

    val isBiometricEnabled: Boolean get() = vault.keyVault.isBiometricEnabled

    fun biometricEnableCipher(): Cipher = vault.keyVault.biometricEncryptCipher()

    fun enableBiometric(cipher: Cipher) = vault.enableBiometric(cipher)

    fun disableBiometric() = vault.keyVault.disableBiometric()

    suspend fun changePassword(old: String, new: String): Boolean =
        vault.changePassword(old.toCharArray(), new.toCharArray())

    suspend fun verifyPassword(password: String): Boolean = vault.verifyPassword(password.toCharArray())

    fun setSuspendAutoLock(value: Boolean) { vault.suspendAutoLock = value }

    /** Exporta todo a un archivo cifrado con [password]. Devuelve un mensaje para el usuario. */
    suspend fun export(uri: Uri, password: String): String {
        val r = repo ?: return "La bóveda está bloqueada"
        return try {
            val json = r.exportJson()
            val encrypted = withContext(Dispatchers.Default) { BackupCrypto.encrypt(password.toCharArray(), json) }
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(encrypted) }
            }
            "Respaldo guardado ✅"
        } catch (e: Exception) {
            "Error al exportar: ${e.message}"
        }
    }

    suspend fun import(uri: Uri, password: String): String {
        val r = repo ?: return "La bóveda está bloqueada"
        return try {
            val bytes = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            }
            when (val result = withContext(Dispatchers.Default) { BackupCrypto.decrypt(password.toCharArray(), bytes) }) {
                is BackupCrypto.Result.Ok -> "Se importaron ${r.importJson(result.plaintext)} elementos ✅"
                BackupCrypto.Result.WrongPassword -> "Contraseña incorrecta para este respaldo"
                BackupCrypto.Result.NotABackup -> "Ese archivo no es un respaldo de Bóveda"
            }
        } catch (e: Exception) {
            "Error al importar: ${e.message}"
        }
    }
}
