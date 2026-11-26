package com.boveda.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class Converters {
    @TypeConverter fun fromType(type: ItemType): String = type.name
    @TypeConverter fun toType(value: String): ItemType = ItemType.valueOf(value)
}

@Database(entities = [Category::class, Item::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao

    companion object {
        const val FILE_NAME = "boveda.db"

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
                .build()
        }

        fun delete(context: Context) {
            context.deleteDatabase(FILE_NAME)
        }
    }
}
