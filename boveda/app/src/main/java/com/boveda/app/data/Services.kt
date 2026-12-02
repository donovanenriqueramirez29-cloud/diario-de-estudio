package com.boveda.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** ¿Qué tipo de cuenta es? Sirve para agrupar y elegir un ícono por defecto. */
enum class ServiceKind(val label: String, val emoji: String) {
    APP("App", "📱"),
    WEB("Sitio web", "🌐"),
    COURSE("Curso / plataforma", "🎓"),
    EMAIL("Correo", "✉️"),
    SOCIAL("Red social", "💬"),
    BANK("Banco / pagos", "🏦"),
    GAME("Juego", "🎮"),
    DEV("Desarrollo", "💻"),
    WORK("Trabajo", "💼"),
    OTHER("Otro", "🔑"),
}

/**
 * Un servicio conocido. NO usamos los logos oficiales (son marcas registradas
 * y descargarlos exigiría internet): mostramos una RÉPLICA simple con el color
 * de la marca y un símbolo o inicial. Si quieres el logo real, puedes elegir
 * una imagen de tu galería para cada cuenta.
 */
data class Service(
    val id: String,
    val name: String,
    val kind: ServiceKind,
    val color: Long,
    val glyph: String,
    val domains: List<String>,
    val glyphColor: Long = 0xFFFFFFFF,
)

object ServiceCatalog {
    val all = listOf(
        // Correo y cuentas
        Service("google", "Google", ServiceKind.EMAIL, 0xFF4285F4, "G", listOf("google.com", "accounts.google.com")),
        Service("gmail", "Gmail", ServiceKind.EMAIL, 0xFFEA4335, "M", listOf("gmail.com", "mail.google.com")),
        Service("outlook", "Outlook / Microsoft", ServiceKind.EMAIL, 0xFF0078D4, "O", listOf("outlook.com", "live.com", "hotmail.com", "microsoft.com")),
        Service("icloud", "iCloud / Apple", ServiceKind.EMAIL, 0xFF1C1C1E, "iC", listOf("icloud.com", "apple.com")),
        // Redes y contenido
        Service("youtube", "YouTube", ServiceKind.SOCIAL, 0xFFFF0000, "▶", listOf("youtube.com", "youtu.be", "studio.youtube.com")),
        Service("instagram", "Instagram", ServiceKind.SOCIAL, 0xFFE1306C, "IG", listOf("instagram.com")),
        Service("facebook", "Facebook", ServiceKind.SOCIAL, 0xFF1877F2, "f", listOf("facebook.com", "fb.com")),
        Service("whatsapp", "WhatsApp", ServiceKind.SOCIAL, 0xFF25D366, "W", listOf("whatsapp.com", "web.whatsapp.com")),
        Service("tiktok", "TikTok", ServiceKind.SOCIAL, 0xFF111111, "♪", listOf("tiktok.com")),
        Service("x", "X (Twitter)", ServiceKind.SOCIAL, 0xFF000000, "X", listOf("x.com", "twitter.com")),
        Service("linkedin", "LinkedIn", ServiceKind.SOCIAL, 0xFF0A66C2, "in", listOf("linkedin.com")),
        Service("discord", "Discord", ServiceKind.SOCIAL, 0xFF5865F2, "D", listOf("discord.com", "discord.gg")),
        Service("telegram", "Telegram", ServiceKind.SOCIAL, 0xFF26A5E4, "T", listOf("telegram.org", "t.me")),
        Service("spotify", "Spotify", ServiceKind.APP, 0xFF1DB954, "S", listOf("spotify.com", "open.spotify.com")),
        Service("netflix", "Netflix", ServiceKind.APP, 0xFFE50914, "N", listOf("netflix.com")),
        Service("canva", "Canva", ServiceKind.APP, 0xFF00C4CC, "C", listOf("canva.com")),
        Service("notion", "Notion", ServiceKind.APP, 0xFF191919, "N", listOf("notion.so", "notion.com")),
        // Cursos y estudio
        Service("platzi", "Platzi", ServiceKind.COURSE, 0xFF98CA3F, "P", listOf("platzi.com"), glyphColor = 0xFF0B1D06),
        Service("udemy", "Udemy", ServiceKind.COURSE, 0xFFA435F0, "U", listOf("udemy.com")),
        Service("coursera", "Coursera", ServiceKind.COURSE, 0xFF0056D2, "C", listOf("coursera.org")),
        Service("edx", "edX", ServiceKind.COURSE, 0xFF02262B, "edX", listOf("edx.org")),
        Service("netacad", "Cisco NetAcad", ServiceKind.COURSE, 0xFF049FD9, "NA", listOf("netacad.com")),
        Service("duolingo", "Duolingo", ServiceKind.COURSE, 0xFF58CC02, "D", listOf("duolingo.com")),
        Service("khan", "Khan Academy", ServiceKind.COURSE, 0xFF14BF96, "K", listOf("khanacademy.org")),
        Service("moodle", "Aula virtual (Moodle)", ServiceKind.COURSE, 0xFFF98012, "m", listOf("moodle")),
        Service("tryhackme", "TryHackMe", ServiceKind.COURSE, 0xFF212C42, "THM", listOf("tryhackme.com"), glyphColor = 0xFF88CC14),
        Service("htb", "Hack The Box", ServiceKind.COURSE, 0xFF111927, "HTB", listOf("hackthebox.com", "hackthebox.eu"), glyphColor = 0xFF9FEF00),
        // Desarrollo
        Service("github", "GitHub", ServiceKind.DEV, 0xFF181717, "GH", listOf("github.com")),
        Service("gitlab", "GitLab", ServiceKind.DEV, 0xFFFC6D26, "GL", listOf("gitlab.com")),
        Service("stackoverflow", "Stack Overflow", ServiceKind.DEV, 0xFFF48024, "SO", listOf("stackoverflow.com")),
        Service("claude", "Claude", ServiceKind.DEV, 0xFFD97757, "✳", listOf("claude.ai")),
        Service("chatgpt", "ChatGPT", ServiceKind.DEV, 0xFF10A37F, "AI", listOf("chatgpt.com", "openai.com")),
        // Pagos y compras
        Service("paypal", "PayPal", ServiceKind.BANK, 0xFF003087, "P", listOf("paypal.com")),
        Service("amazon", "Amazon", ServiceKind.WEB, 0xFFFF9900, "a", listOf("amazon.com"), glyphColor = 0xFF111111),
        Service("mercadolibre", "Mercado Libre", ServiceKind.WEB, 0xFFFFE600, "ML", listOf("mercadolibre.com"), glyphColor = 0xFF2D3277),
        // Juegos
        Service("steam", "Steam", ServiceKind.GAME, 0xFF171A21, "S", listOf("steampowered.com", "steamcommunity.com")),
        Service("epic", "Epic Games", ServiceKind.GAME, 0xFF2A2A2A, "E", listOf("epicgames.com")),
        Service("playstation", "PlayStation", ServiceKind.GAME, 0xFF003791, "PS", listOf("playstation.com")),
        Service("xbox", "Xbox", ServiceKind.GAME, 0xFF107C10, "X", listOf("xbox.com")),
    )

    fun byId(id: String?): Service? = all.firstOrNull { it.id == id }

    /** Intenta adivinar el servicio por la URL o el nombre ("github.com/..." -> GitHub). */
    fun detect(url: String, title: String): Service? {
        val u = url.lowercase()
        if (u.isNotBlank()) all.firstOrNull { s -> s.domains.any { u.contains(it) } }?.let { return it }
        val t = title.trim().lowercase()
        if (t.length < 3) return null
        return all.firstOrNull { s -> s.name.lowercase().startsWith(t) || t.startsWith(s.name.lowercase().substringBefore(' ')) }
    }

    /** "https://www.platzi.com/clases/..." -> "platzi.com" */
    fun domainOf(url: String): String =
        url.trim().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/').substringBefore('?')
}

/** Contraseña anterior de una cuenta (se guarda al cambiarla). */
@Entity(
    tableName = "password_history",
    foreignKeys = [ForeignKey(entity = Item::class, parentColumns = ["id"], childColumns = ["itemId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("itemId")],
)
data class PasswordHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val password: String,
    /** Cuándo dejó de usarse (milisegundos). */
    val changedAt: Long = System.currentTimeMillis(),
)

@Dao
interface PasswordHistoryDao {
    @Query("SELECT * FROM password_history WHERE itemId = :itemId ORDER BY changedAt DESC")
    fun observeFor(itemId: Long): Flow<List<PasswordHistory>>

    @Query("SELECT * FROM password_history")
    suspend fun getAll(): List<PasswordHistory>

    @Insert suspend fun insert(h: PasswordHistory)
    @Insert suspend fun insertAll(h: List<PasswordHistory>)
}

/**
 * Revisión de seguridad de tus contraseñas. Código puro: se prueba sin Android.
 *  - Débiles: puntuación de fuerza 0 o 1.
 *  - Repetidas: la misma contraseña en 2 o más cuentas (si una se filtra, caen todas).
 *  - Antiguas: más de un año sin cambiarla.
 */
object PasswordHealth {
    const val OLD_DAYS = 365L
    private const val DAY_MS = 86_400_000L

    data class Report(val weak: Set<Long>, val reused: Set<Long>, val old: Set<Long>) {
        val total get() = (weak + reused + old).size
    }

    fun changedAt(item: Item): Long = item.passwordChangedAt ?: item.createdAt

    fun ageDays(item: Item, now: Long): Long = (now - changedAt(item)) / DAY_MS

    fun analyze(items: List<Item>, now: Long, strength: (String) -> Int): Report {
        val pw = items.filter { it.type == ItemType.PASSWORD && it.password.isNotEmpty() }
        val weak = pw.filter { strength(it.password) <= 1 }.map { it.id }.toSet()
        val reused = pw.groupBy { it.password }.values.filter { it.size > 1 }.flatten().map { it.id }.toSet()
        val old = pw.filter { ageDays(it, now) > OLD_DAYS }.map { it.id }.toSet()
        return Report(weak, reused, old)
    }

    /** Otras cuentas que usan la misma contraseña que [item]. */
    fun sharedWith(item: Item, items: List<Item>): List<Item> =
        if (item.password.isEmpty()) emptyList()
        else items.filter { it.id != item.id && it.type == ItemType.PASSWORD && it.password == item.password }
}
