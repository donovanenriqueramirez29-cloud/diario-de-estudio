package com.boveda.app.data

import android.content.Context
import androidx.room.AutoMigration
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
    @TypeConverter fun fromDirection(d: DebtDirection): String = d.name
    @TypeConverter fun toDirection(value: String): DebtDirection = DebtDirection.valueOf(value)
}

/*
 * Versión 3 agrega las tablas de deudas. Como solo son tablas NUEVAS (no se
 * modifica nada existente), Room puede generar la migración 2 -> 3 solo,
 * comparando los esquemas 2.json y 3.json: eso es una AutoMigration.
 * La 1 -> 2 la escribimos a mano porque además rellenaba datos (colores).
 */
@Database(
    entities = [
        Category::class, Item::class, Debt::class, DebtPayment::class,
        SavingsGoal::class, SavingsMovement::class, PasswordHistory::class,
    ],
    version = 5,
    exportSchema = true,
    // 2 -> 3: tablas de deudas.  3 -> 4: tablas de ahorros. Ambas solo agregan tablas.
    // 4 -> 5: columnas nuevas en items (con valor por defecto) + tabla de historial.
    autoMigrations = [AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao
    abstract fun debtDao(): DebtDao
    abstract fun savingsDao(): SavingsDao
    abstract fun passwordHistoryDao(): PasswordHistoryDao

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
