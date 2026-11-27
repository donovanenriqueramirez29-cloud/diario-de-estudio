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
)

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
