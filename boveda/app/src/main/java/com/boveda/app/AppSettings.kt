package com.boveda.app

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), DARK("Oscuro"), LIGHT("Claro") }

/** Palabra con la que empieza la bienvenida (para que cada quien elija la suya). */
enum class GreetingWord(val text: String) { BIENVENIDO("Bienvenido"), BIENVENIDA("Bienvenida"), HOLA("Hola") }

/**
 * Nombre con el que viene la app de fábrica. Quien la instale verá este
 * nombre la primera vez, y luego puede cambiarlo en Ajustes → Personalización.
 */
const val DEFAULT_USER_NAME = "Donovan Ramírez"

enum class SortOrder(val label: String) { RECENT("Recientes"), ALPHABETICAL("A–Z"), TYPE("Por tipo") }

/** Colores de acento disponibles (ARGB). */
val ACCENT_COLORS = listOf(
    0xFF2EC4B6.toInt(), // turquesa
    0xFF4C8DFF.toInt(), // azul
    0xFF9B7BFF.toInt(), // morado
    0xFFFF6B9D.toInt(), // rosa
    0xFFFF5A5F.toInt(), // rojo
    0xFFFF9F43.toInt(), // naranja
    0xFFFFC53D.toInt(), // amarillo
    0xFF46C46E.toInt(), // verde
)

/**
 * Preferencias de personalización. NO son secretas, por eso van en
 * SharedPreferences normales y no dentro de la base de datos cifrada.
 *
 * Cada preferencia es un StateFlow: cuando cambia, la interfaz se
 * actualiza sola (por ejemplo, el color de acento cambia al instante).
 */
class AppSettings(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null)!!) }.getOrDefault(ThemeMode.DARK)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _accent = MutableStateFlow(prefs.getInt("accent", ACCENT_COLORS[0]))
    val accent: StateFlow<Int> = _accent.asStateFlow()

    private val _sortOrder = MutableStateFlow(
        runCatching { SortOrder.valueOf(prefs.getString("sort_order", null)!!) }.getOrDefault(SortOrder.RECENT)
    )
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _compact = MutableStateFlow(prefs.getBoolean("compact", false))
    val compact: StateFlow<Boolean> = _compact.asStateFlow()

    // Si nunca se ha guardado un nombre, se usa el de fábrica.
    private val _userName = MutableStateFlow(prefs.getString("user_name", DEFAULT_USER_NAME) ?: DEFAULT_USER_NAME)
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _currency = MutableStateFlow(prefs.getString("currency", "C$") ?: "C$")
    /** Moneda que se propone al crear una deuda. */
    val currency: StateFlow<String> = _currency.asStateFlow()

    private val _greeting = MutableStateFlow(
        runCatching { GreetingWord.valueOf(prefs.getString("greeting", null)!!) }.getOrDefault(GreetingWord.BIENVENIDO)
    )
    val greeting: StateFlow<GreetingWord> = _greeting.asStateFlow()

    private val _welcomeEnabled = MutableStateFlow(prefs.getBoolean("welcome_enabled", true))
    /** ¿Mostrar la animación de bienvenida al abrir la app? */
    val welcomeEnabled: StateFlow<Boolean> = _welcomeEnabled.asStateFlow()

    fun setGreeting(v: GreetingWord) { prefs.edit().putString("greeting", v.name).apply(); _greeting.value = v }
    fun setWelcomeEnabled(v: Boolean) { prefs.edit().putBoolean("welcome_enabled", v).apply(); _welcomeEnabled.value = v }
    fun setCurrency(v: String) { prefs.edit().putString("currency", v).apply(); _currency.value = v }
    fun setThemeMode(v: ThemeMode) { prefs.edit().putString("theme_mode", v.name).apply(); _themeMode.value = v }
    fun setAccent(v: Int) { prefs.edit().putInt("accent", v).apply(); _accent.value = v }
    fun setSortOrder(v: SortOrder) { prefs.edit().putString("sort_order", v.name).apply(); _sortOrder.value = v }
    fun setCompact(v: Boolean) { prefs.edit().putBoolean("compact", v).apply(); _compact.value = v }
    // Se guarda tal cual (sin trim) para poder escribir espacios; se recorta al mostrarlo.
    fun setUserName(v: String) { prefs.edit().putString("user_name", v).apply(); _userName.value = v }

    /** Segundos fuera de la app antes de bloquear. 0 = inmediato. */
    var autoLockSeconds: Int
        get() = prefs.getInt("auto_lock_seconds", 60)
        set(value) { prefs.edit().putInt("auto_lock_seconds", value).apply() }

    /** Recordatorio semanal de ahorro. */
    var reminderEnabled: Boolean
        get() = prefs.getBoolean("reminder_enabled", false)
        set(value) { prefs.edit().putBoolean("reminder_enabled", value).apply() }

    /** Día del recordatorio: 1 = lunes … 7 = domingo (como java.time.DayOfWeek). */
    var reminderDay: Int
        get() = prefs.getInt("reminder_day", 5)
        set(value) { prefs.edit().putInt("reminder_day", value).apply() }

    /** Para ofrecer activar la huella una sola vez. */
    var biometricOffered: Boolean
        get() = prefs.getBoolean("biometric_offered", false)
        set(value) { prefs.edit().putBoolean("biometric_offered", value).apply() }
}
