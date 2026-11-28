package com.boveda.app.data

import com.boveda.app.data.SavingsMath.Period
import com.boveda.app.data.SavingsMath.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SavingsMathTest {

    private val today = LocalDate.of(2026, 11, 26).toEpochDay() // jueves

    private fun goal(target: Long?, deadline: Long?, vararg movs: Pair<Long, Long>) = GoalWithMovements(
        SavingsGoal(id = 1, name = "Laptop", targetCents = target, deadline = deadline),
        movs.mapIndexed { i, (amount, day) -> SavingsMovement(id = i + 1L, goalId = 1, amountCents = amount, date = day) },
    )

    @Test
    fun `cuanto ahorrar por periodo`() {
        // Faltan C$ 10,000 y quedan 70 días -> 10 semanas -> C$ 1,000 por semana
        assertEquals(100_000L, SavingsMath.requiredPer(1_000_000, today, today + 70, Period.WEEK))
        // Por día: 10,000 / 70 = 142.857... -> se redondea hacia arriba a C$ 143
        assertEquals(14_300L, SavingsMath.requiredPer(1_000_000, today, today + 70, Period.DAY))
        // 10 días y por semana: son 2 semanas (la segunda incompleta cuenta)
        assertEquals(500_000L, SavingsMath.requiredPer(1_000_000, today, today + 10, Period.WEEK))
        assertNull(SavingsMath.requiredPer(1_000_000, today, null, Period.WEEK))
        assertNull(SavingsMath.requiredPer(1_000_000, today, today - 1, Period.WEEK))
    }

    @Test
    fun `redondeo a unidades`() {
        assertEquals(72_300L, SavingsMath.roundUpToUnit(72_223))
        assertEquals(72_200L, SavingsMath.roundUpToUnit(72_200))
        assertEquals(100L, SavingsMath.roundUpToUnit(1))
    }

    @Test
    fun `saldo con retiros`() {
        val g = goal(100_000, null, 60_000L to today, -10_000L to today, 20_000L to today)
        assertEquals(70_000L, g.balanceCents)
        assertEquals(30_000L, g.remainingCents)
        assertEquals(0.7f, g.progress, 0.0001f)
    }

    @Test
    fun `alcancia sin meta`() {
        val g = goal(null, null, 5_000L to today)
        assertEquals(false, g.hasTarget)
        assertEquals(0f, g.progress)
        assertEquals(Status.NO_DEADLINE, SavingsMath.status(g, today))
    }

    @Test
    fun `proyeccion y estado`() {
        // 30 días ahorrando C$ 100 diarios (3,000) para una meta de 6,000 -> faltan 30 días más
        val movs = (0 until 30).map { 10_000L to (today - 29 + it) }.toTypedArray()
        val onTime = goal(600_000, today + 40, *movs)
        val late = goal(600_000, today + 20, *movs)
        val pace = SavingsMath.dailyPace(onTime.movements, today)
        assertEquals(10_000.0, pace, 0.001)
        assertEquals(today + 30, SavingsMath.projectedDate(onTime.remainingCents, pace, today))
        assertEquals(Status.ON_TRACK, SavingsMath.status(onTime, today))
        assertEquals(Status.BEHIND, SavingsMath.status(late, today))
        assertEquals(Status.OVERDUE, SavingsMath.status(goal(600_000, today - 1, 1L to today), today))
        assertEquals(Status.REACHED, SavingsMath.status(goal(100, null, 100L to today), today))
    }

    @Test
    fun `simulador`() {
        // Faltan 1,000 y ahorro 300 por semana -> 4 semanas (la cuarta completa lo que falta)
        assertEquals(today + 28, SavingsMath.dateIfSaving(100_000, 30_000, Period.WEEK, today))
        assertNull(SavingsMath.dateIfSaving(100_000, 0, Period.WEEK, today))
    }

    @Test
    fun `hitos`() {
        assertEquals(listOf(25, 50), SavingsMath.milestonesCrossed(0, 50_000, 100_000))
        assertEquals(listOf(100), SavingsMath.milestonesCrossed(90_000, 120_000, 100_000))
        assertEquals(emptyList<Int>(), SavingsMath.milestonesCrossed(30_000, 40_000, 100_000))
        assertEquals(emptyList<Int>(), SavingsMath.milestonesCrossed(0, 50_000, null))
    }

    @Test
    fun `racha semanal`() {
        val lastWeek = today - 7
        val twoWeeksAgo = today - 14
        assertEquals(3, SavingsMath.weeklyStreak(listOf(today, lastWeek, twoWeeksAgo), today))
        // Esta semana aún sin depósito: no se rompe, cuenta desde la pasada
        assertEquals(2, SavingsMath.weeklyStreak(listOf(lastWeek, twoWeeksAgo), today))
        // Hueco de una semana: se corta
        assertEquals(1, SavingsMath.weeklyStreak(listOf(today, twoWeeksAgo), today))
        assertEquals(0, SavingsMath.weeklyStreak(emptyList(), today))
    }

    @Test
    fun `fecha en que se alcanzo`() {
        val g = goal(100_000, null, 50_000L to today - 5, 60_000L to today - 2)
        assertEquals(today - 2, g.reachedOn)
    }

    @Test
    fun `depositos por mes`() {
        val movs = listOf(
            SavingsMovement(1, 1, 10_000, LocalDate.of(2026, 11, 3).toEpochDay()),
            SavingsMovement(2, 1, 5_000, LocalDate.of(2026, 11, 20).toEpochDay()),
            SavingsMovement(3, 1, -2_000, LocalDate.of(2026, 11, 21).toEpochDay()), // retiro: no cuenta
            SavingsMovement(4, 1, 7_000, LocalDate.of(2026, 9, 1).toEpochDay()),
        )
        val months = SavingsMath.monthlyDeposits(movs, today, 3)
        assertEquals(listOf(7_000L, 0L, 15_000L), months.map { it.second })
        assertEquals(LocalDate.of(2026, 9, 1), months.first().first)
    }
}
