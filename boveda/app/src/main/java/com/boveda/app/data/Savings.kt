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

/**
 * Una meta de ahorro.
 *  - Con targetCents: una META ("Laptop: C$ 25,000").
 *  - Sin targetCents (null): una ALCANCÍA, solo acumula ("Ahorro libre").
 */
@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "🐷",
    val color: Int = 0,
    val targetCents: Long? = null,
    val currency: String = "C$",
    val deadline: Long? = null,          // epochDay
    val notes: String = "",
    val archived: Boolean = false,
    val createdAt: Long = LocalDate.now().toEpochDay(),
)

/**
 * Un movimiento: depósito (monto positivo) o retiro (monto negativo).
 * Guardar el signo en el monto hace que el saldo sea simplemente la suma.
 */
@Entity(
    tableName = "savings_movements",
    foreignKeys = [
        ForeignKey(entity = SavingsGoal::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("goalId")],
)
data class SavingsMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amountCents: Long,
    val date: Long = LocalDate.now().toEpochDay(),
    val note: String = "",
)

/** Meta + todos sus movimientos. El saldo y el progreso se CALCULAN. */
data class GoalWithMovements(
    @Embedded val goal: SavingsGoal,
    @Relation(parentColumn = "id", entityColumn = "goalId")
    val movements: List<SavingsMovement>,
) {
    val balanceCents: Long get() = movements.sumOf { it.amountCents }
    val hasTarget: Boolean get() = (goal.targetCents ?: 0) > 0
    val remainingCents: Long get() = if (hasTarget) (goal.targetCents!! - balanceCents).coerceAtLeast(0) else 0
    val progress: Float get() = if (!hasTarget) 0f else (balanceCents.toFloat() / goal.targetCents!!).coerceIn(0f, 1f)
    val isReached: Boolean get() = hasTarget && balanceCents >= goal.targetCents!!

    /** Fecha en que se alcanzó la meta (el día del movimiento que la completó). */
    val reachedOn: Long? get() {
        if (!isReached) return null
        var running = 0L
        movements.sortedWith(compareBy({ it.date }, { it.id })).forEach {
            running += it.amountCents
            if (running >= goal.targetCents!!) return it.date
        }
        return null
    }
}

@Dao
interface SavingsDao {
    @Transaction
    @Query("SELECT * FROM savings_goals ORDER BY archived, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<GoalWithMovements>>

    @Transaction
    @Query("SELECT * FROM savings_goals WHERE id = :id")
    fun observeById(id: Long): Flow<GoalWithMovements?>

    @Query("SELECT * FROM savings_goals") suspend fun getAllGoals(): List<SavingsGoal>
    @Query("SELECT * FROM savings_movements") suspend fun getAllMovements(): List<SavingsMovement>

    @Insert suspend fun insert(goal: SavingsGoal): Long
    @Update suspend fun update(goal: SavingsGoal)
    @Delete suspend fun delete(goal: SavingsGoal)

    @Insert suspend fun insertMovement(m: SavingsMovement): Long
    @Insert suspend fun insertMovements(m: List<SavingsMovement>)
    @Delete suspend fun deleteMovement(m: SavingsMovement)
}

/** Plantilla para crear una meta con un toque. */
data class GoalTemplate(val name: String, val emoji: String, val color: Int, val hint: String)

/**
 * Sugerencias pensadas para un estudiante de Ingeniería en Sistemas con
 * canal de YouTube y un negocio. El monto lo pones tú: los precios cambian.
 */
val GOAL_TEMPLATES = listOf(
    GoalTemplate("Laptop para la carrera", "💻", 0xFF4C8DFF.toInt(), "Para programar, máquinas virtuales y laboratorios"),
    GoalTemplate("Fondo de emergencia", "🛟", 0xFFFF5A5F.toInt(), "Lo ideal: de 3 a 6 meses de tus gastos"),
    GoalTemplate("Certificación de ciberseguridad", "🛡️", 0xFF46C46E.toInt(), "Examen o curso de hacking ético"),
    GoalTemplate("Equipo para mi canal", "🎙️", 0xFFFF6B9D.toInt(), "Micrófono, luces o mejoras de edición"),
    GoalTemplate("Capital para mi negocio", "📈", 0xFFFF9F43.toInt(), "Inventario, publicidad o herramientas"),
    GoalTemplate("Matrícula y útiles", "🎓", 0xFF9B7BFF.toInt(), "Inicio de semestre sin sustos"),
    GoalTemplate("Componentes / homelab", "🖥️", 0xFF2EC4B6.toInt(), "RAM, SSD, Raspberry Pi para practicar"),
    GoalTemplate("Ahorro libre", "🐷", 0xFFFFC53D.toInt(), "Alcancía sin meta: lo que vayas guardando"),
)

val GOAL_EMOJIS = listOf(
    "🐷", "💰", "💻", "🛡️", "🎙️", "📈", "🎓", "🖥️", "📱", "🎧",
    "🎮", "📷", "🚗", "🏍️", "✈️", "🏠", "🛟", "🎁", "💍", "📚",
    "⌚", "👟", "🎸", "🏋️", "🩺", "🌎", "🧳", "🛠️", "☕", "🎯",
)
