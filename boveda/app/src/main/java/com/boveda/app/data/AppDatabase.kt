package com.boveda.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class Converters {
    @TypeConverter fun fromType(type: ItemType): String = type.name
    @TypeConverter fun toType(value: String): ItemType = ItemType.valueOf(value)
}

@Database(entities = [Category::class, Item::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao

    companion object {
        const val FILE_NAME = "boveda.db"

        /**
         * MIGRACIÓN 1 -> 2: agrega la columna "color" a las categorías.
         * Sin esto, Room no podría abrir la base de datos que ya tienes en el
         * teléfono (tendría la estructura vieja) y tendríamos que borrarla.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
                // Damos color a las categorías que vienen por defecto.
                DEFAULT_CATEGORIES.forEach { c ->
                    db.execSQL("UPDATE categories SET color = ? WHERE name = ?", arrayOf<Any>(c.color, c.name))
                }
            }
        }

        /**
         * Abre la base de datos cifrada con SQLCipher.
         * [key] es la DEK (32 bytes). Sin ella, el archivo boveda.db es
         * ilegible: si alguien lo copia del teléfono solo ve bytes aleatorios.
         */
        fun open(context: Context, key: ByteArray): AppDatabase {
            System.loadLibrary("sqlcipher")
            // SupportOpenHelperFactory borra la clave que recibe después de usarla,
            // por eso le pasamos una copia.
            val factory = SupportOpenHelperFactory(key.copyOf())
            return Room.databaseBuilder(context, AppDatabase::class.java, FILE_NAME)
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2)
                .build()
        }

        fun delete(context: Context) {
            context.deleteDatabase(FILE_NAME)
        }
    }
}
