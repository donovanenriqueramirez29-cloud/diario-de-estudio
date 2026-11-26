package com.boveda.app.data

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
    Category(name = "Trabajo", emoji = "💼", sortOrder = 0),
    Category(name = "Universidad", emoji = "🎓", sortOrder = 1),
    Category(name = "Canal", emoji = "🎬", sortOrder = 2),
    Category(name = "Cuentas", emoji = "👤", sortOrder = 3),
    Category(name = "GitHub", emoji = "💻", sortOrder = 4),
    Category(name = "Negocio", emoji = "📈", sortOrder = 5),
    Category(name = "Personal", emoji = "🏠", sortOrder = 6),
)
