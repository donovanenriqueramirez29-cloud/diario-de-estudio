package com.boveda.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Los tres tipos de cosas que puedes guardar. */
enum class ItemType(val label: String, val emoji: String) {
    LINK("Link", "🔗"),
    PASSWORD("Contraseña", "🔑"),
    NOTE("Nota", "📝"),
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val sortOrder: Int = 0,
    /** Color ARGB de la categoría. 0 = usar el color de acento de la app. */
    @ColumnInfo(defaultValue = "0") val color: Int = 0,
)

/**
 * Un elemento de la bóveda. Usamos UNA tabla para los tres tipos:
 * cada tipo simplemente deja vacíos los campos que no usa.
 * (Para una app de este tamaño es más simple que tener tres tablas.)
 */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,  // si borras una categoría, sus elementos quedan "sin categoría"
        ),
    ],
    indices = [Index("categoryId")],
)
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: ItemType,
    val title: String,
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val notes: String = "",
    val categoryId: Long? = null,
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),

    // ---- Versión 1.5 (contraseñas mejoradas). Todas con valor por defecto,
    //      así Room puede agregar las columnas solo (AutoMigration 4 -> 5).
    /** Servicio del catálogo ("github", "platzi"...). Vacío = personalizado. */
    @ColumnInfo(defaultValue = "") val serviceId: String = "",
    /** Tipo de cuenta (ServiceKind.name). */
    @ColumnInfo(defaultValue = "") val serviceKind: String = "",
    /** Emoji elegido como ícono (si no hay imagen). */
    @ColumnInfo(defaultValue = "") val iconEmoji: String = "",
    /** Color del ícono. 0 = automático. */
    @ColumnInfo(defaultValue = "0") val iconColor: Int = 0,
    /** Imagen propia (de la galería), pequeña y guardada cifrada dentro de la base de datos. */
    val iconImage: ByteArray? = null,
    /** Códigos de respaldo de la verificación en dos pasos (2FA). */
    @ColumnInfo(defaultValue = "") val recoveryCodes: String = "",
    /** Cuándo se cambió la contraseña por última vez (milisegundos). */
    val passwordChangedAt: Long? = null,
) {
    // Un data class con ByteArray necesita equals/hashCode propios: los arreglos
    // se comparan por referencia, no por contenido.
    override fun equals(other: Any?): Boolean =
        other is Item && id == other.id && updatedAt == other.updatedAt && title == other.title &&
            favorite == other.favorite && password == other.password && iconImage.contentEquals(other.iconImage) &&
            serviceId == other.serviceId && iconEmoji == other.iconEmoji && iconColor == other.iconColor &&
            categoryId == other.categoryId && notes == other.notes && url == other.url && username == other.username &&
            recoveryCodes == other.recoveryCodes && serviceKind == other.serviceKind && type == other.type

    override fun hashCode(): Int = id.hashCode() * 31 + updatedAt.hashCode()
}

/** Categorías con las que empieza la app (se pueden editar o borrar). */
val DEFAULT_CATEGORIES = listOf(
    Category(name = "Trabajo", emoji = "💼", sortOrder = 0, color = 0xFF4C8DFF.toInt()),
    Category(name = "Universidad", emoji = "🎓", sortOrder = 1, color = 0xFF9B7BFF.toInt()),
    Category(name = "Canal", emoji = "🎬", sortOrder = 2, color = 0xFFFF5A5F.toInt()),
    Category(name = "Cuentas", emoji = "👤", sortOrder = 3, color = 0xFF2EC4B6.toInt()),
    Category(name = "GitHub", emoji = "💻", sortOrder = 4, color = 0xFF8FA8C8.toInt()),
    Category(name = "Negocio", emoji = "📈", sortOrder = 5, color = 0xFF46C46E.toInt()),
    Category(name = "Personal", emoji = "🏠", sortOrder = 6, color = 0xFFFF9F43.toInt()),
)

/** Colores que se pueden elegir para una categoría. */
val CATEGORY_COLORS = listOf(
    0xFF4C8DFF.toInt(), 0xFF9B7BFF.toInt(), 0xFFFF6B9D.toInt(), 0xFFFF5A5F.toInt(),
    0xFFFF9F43.toInt(), 0xFFFFC53D.toInt(), 0xFF46C46E.toInt(), 0xFF2EC4B6.toInt(),
    0xFF8FA8C8.toInt(), 0xFFB08968.toInt(),
)

/** Emojis sugeridos para categorías (también puedes escribir el tuyo). */
val CATEGORY_EMOJIS = listOf(
    "💼", "🎓", "🎬", "👤", "💻", "📈", "🏠", "🔐", "🔑", "🔗",
    "📝", "⭐", "📁", "💳", "🏦", "🛒", "🎮", "🎵", "📷", "📚",
    "✈️", "🏋️", "❤️", "🌐", "📱", "🧠", "⚙️", "🛡️", "💡", "🎯",
    "📅", "🧾", "🏢", "🎨", "🚀", "🍔", "🧪", "📺", "🐙", "☁️",
)
