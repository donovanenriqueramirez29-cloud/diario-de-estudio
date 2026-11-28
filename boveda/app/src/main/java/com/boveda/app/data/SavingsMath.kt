package com.boveda.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil

/**
 * Cálculos de ahorro. Es código "puro" (sin Android) para poder probarlo
 * con pruebas unitarias normales. Todo en centavos (Long) y fechas en epochDay.
 */
object SavingsMath {

    enum class Period(val label: String, val plural: String, val days: Int) {
        DAY("día", "días", 1), WEEK("semana", "semanas", 7), MONTH("mes", "meses", 30)
    }

    /**
     * ¿Cuánto hay que ahorrar por período para llegar a tiempo?
     *
     * Ejemplo: faltan C$ 10,000 y quedan 70 días.
     *   Por semana: 70 / 7 = 10 semanas  ->  10,000 / 10 = C$ 1,000 por semana.
     * Redondeamos HACIA ARRIBA (ceil) para no quedarnos cortos, y a unidades
     * enteras (C$ 723 en vez de C$ 722.23): es más fácil de recordar y separar.
     * Devuelve null si no hay fecha límite o ya pasó.
     */
    fun requiredPer(remainingCents: Long, today: Long, deadline: Long?, period: Period): Long? {
        if (deadline == null || remainingCents <= 0) return null
        val daysLeft = deadline - today
        if (daysLeft <= 0) return null
        val periods = ceil(daysLeft.toDouble() / period.days).coerceAtLeast(1.0)
        return roundUpToUnit(ceil(remainingCents / periods).toLong())
    }

    /** Redondea hacia arriba a unidades enteras: 72223 centavos -> 72300. */
    fun roundUpToUnit(cents: Long): Long = ((cents + 99) / 100) * 100

    /**
     * Ritmo promedio en centavos por día, contando desde el primer movimiento
     * hasta hoy (mínimo 7 días, para que un solo depósito grande no dispare el promedio).
     */
    fun dailyPace(movements: List<SavingsMovement>, today: Long): Double {
        if (movements.isEmpty()) return 0.0
        val first = movements.minOf { it.date }
        val days = (today - first + 1).coerceAtLeast(7)
        val net = movements.sumOf { it.amountCents }
        return if (net <= 0) 0.0 else net.toDouble() / days
    }

    /** A este ritmo, ¿qué día llegas? null si el ritmo es 0. */
    fun projectedDate(remainingCents: Long, pacePerDay: Double, today: Long): Long? {
        if (remainingCents <= 0) return today
        if (pacePerDay <= 0.0) return null
        return today + ceil(remainingCents / pacePerDay).toLong()
    }

    /** Si ahorras [amount] cada [period], ¿qué día llegas? (el simulador) */
    fun dateIfSaving(remainingCents: Long, amountCents: Long, period: Period, today: Long): Long? {
        if (remainingCents <= 0) return today
        if (amountCents <= 0) return null
        val periods = ceil(remainingCents.toDouble() / amountCents).toLong()
        return today + periods * period.days
    }

    enum class Status { REACHED, ON_TRACK, BEHIND, OVERDUE, NO_DEADLINE, NOT_STARTED }

    fun status(g: GoalWithMovements, today: Long): Status {
        if (g.isReached) return Status.REACHED
        val deadline = g.goal.deadline ?: return Status.NO_DEADLINE
        if (deadline < today) return Status.OVERDUE
        if (g.movements.isEmpty()) return Status.NOT_STARTED
        val projected = projectedDate(g.remainingCents, dailyPace(g.movements, today), today)
        return if (projected != null && projected <= deadline) Status.ON_TRACK else Status.BEHIND
    }

    /** Hitos (25, 50, 75, 100 %) que se cruzan al pasar de [before] a [after] centavos. */
    fun milestonesCrossed(before: Long, after: Long, target: Long?): List<Int> {
        if (target == null || target <= 0 || after <= before) return emptyList()
        return listOf(25, 50, 75, 100).filter { pct ->
            val threshold = ceil(target * pct / 100.0).toLong()
            before < threshold && after >= threshold
        }
    }

    /**
     * Racha: cuántas semanas SEGUIDAS (lunes a domingo) tienen al menos un depósito.
     * Si esta semana aún no depositas, la racha no se rompe todavía: se cuenta
     * desde la semana pasada (tienes hasta el domingo).
     */
    fun weeklyStreak(depositDays: Collection<Long>, today: Long): Int {
        if (depositDays.isEmpty()) return 0
        fun weekStart(day: Long) = LocalDate.ofEpochDay(day).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        val weeks = depositDays.map(::weekStart).toSet()
        var week = weekStart(today)
        if (week !in weeks) week -= 7
        var streak = 0
        while (week in weeks) { streak++; week -= 7 }
        return streak
    }

    /** Total depositado por mes en los últimos [months] meses (incluye el actual). Clave: primer día del mes. */
    fun monthlyDeposits(movements: List<SavingsMovement>, today: Long, months: Int = 6): List<Pair<LocalDate, Long>> {
        val current = LocalDate.ofEpochDay(today).withDayOfMonth(1)
        val starts = (months - 1 downTo 0).map { current.minusMonths(it.toLong()) }
        val byMonth = movements.filter { it.amountCents > 0 }
            .groupBy { LocalDate.ofEpochDay(it.date).withDayOfMonth(1) }
            .mapValues { (_, ms) -> ms.sumOf { it.amountCents } }
        return starts.map { it to (byMonth[it] ?: 0L) }
    }

    /** Montos rápidos sugeridos según la moneda (los dólares y euros valen más por unidad). */
    fun quickAmounts(currency: String): List<Long> = when (currency) {
        "US$", "€" -> listOf(500L, 1_000L, 2_000L, 5_000L)
        else -> listOf(5_000L, 10_000L, 50_000L, 100_000L)
    }
}
