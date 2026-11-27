package com.boveda.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** ¿Quién le debe a quién? */
enum class DebtDirection(val label: String) {
    OWED_TO_ME("Me deben"),
    I_OWE("Yo debo"),
}

/**
 * Una deuda. Las fechas se guardan como "epochDay": el número de días desde
 * el 1 de enero de 1970. Es un Long simple y no tiene problemas de zona horaria
 * (una fecha de vencimiento es un DÍA, no un instante exacto).
 */
@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: DebtDirection,
    val person: String,
    val concept: String,
    val amountCents: Long,
    val currency: String,
    val date: Long = LocalDate.now().toEpochDay(),
    val dueDate: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Un abono (pago parcial). Si borras la deuda, sus abonos se borran
 * también (CASCADE): no tiene sentido un abono sin su deuda.
 */
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(entity = Debt::class, parentColumns = ["id"], childColumns = ["debtId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("debtId")],
)
data class DebtPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amountCents: Long,
    val date: Long = LocalDate.now().toEpochDay(),
    val note: String = "",
)

/**
 * Una deuda junto con TODOS sus abonos. @Relation hace que Room busque
 * los abonos automáticamente (es como un JOIN, pero devuelve objetos).
 *
 * Lo pagado y lo pendiente NO se guardan: se CALCULAN. Así nunca pueden
 * quedar desincronizados con los abonos.
 */
data class DebtWithPayments(
    @Embedded val debt: Debt,
    @Relation(parentColumn = "id", entityColumn = "debtId")
    val payments: List<DebtPayment>,
) {
    val paidCents: Long get() = payments.sumOf { it.amountCents }
    val remainingCents: Long get() = (debt.amountCents - paidCents).coerceAtLeast(0)
    val isSettled: Boolean get() = paidCents >= debt.amountCents
    val progress: Float get() = if (debt.amountCents == 0L) 1f else (paidCents.toFloat() / debt.amountCents).coerceIn(0f, 1f)
    val settledOn: Long? get() = if (isSettled) payments.maxOfOrNull { it.date } else null
}

@Dao
interface DebtDao {
    // @Transaction: la deuda y sus abonos se leen juntos, de forma consistente.
    @Transaction
    @Query("SELECT * FROM debts ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<DebtWithPayments>>

    @Transaction
    @Query("SELECT * FROM debts WHERE id = :id")
    fun observeById(id: Long): Flow<DebtWithPayments?>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: Long): Debt?

    @Query("SELECT * FROM debts")
    suspend fun getAllDebts(): List<Debt>

    @Query("SELECT * FROM debt_payments")
    suspend fun getAllPayments(): List<DebtPayment>

    @Insert suspend fun insert(debt: Debt): Long
    @Update suspend fun update(debt: Debt)
    @Delete suspend fun delete(debt: Debt)

    @Insert suspend fun insertPayment(payment: DebtPayment): Long
    @Insert suspend fun insertPayments(payments: List<DebtPayment>)
    @Delete suspend fun deletePayment(payment: DebtPayment)
}
