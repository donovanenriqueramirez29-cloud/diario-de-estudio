package com.boveda.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boveda.app.BovedaApp
import com.boveda.app.VaultState
import com.boveda.app.data.GoalWithMovements
import com.boveda.app.data.SavingsGoal
import com.boveda.app.data.SavingsMath
import com.boveda.app.data.SavingsMovement
import com.boveda.app.data.VaultRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class GoalTab(val label: String) { ACTIVE("En progreso"), COMPLETED("Cumplidas"), ARCHIVED("Archivadas") }

data class SavingsSummary(
    /** Lo ahorrado en metas no archivadas, por moneda. */
    val totals: Map<String, Long> = emptyMap(),
    val activeGoals: Int = 0,
    val completedGoals: Int = 0,
    /** Semanas seguidas con al menos un depósito. */
    val streakWeeks: Int = 0,
    /** Depósitos por mes (últimos 6) en la moneda predeterminada. */
    val monthly: List<Pair<LocalDate, Long>> = emptyList(),
    val monthlyCurrency: String = "C$",
)

/** Lo que se muestra al cruzar un hito (25/50/75/100 %). */
data class Celebration(val goalName: String, val emoji: String, val percent: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class SavingsViewModel(app: Application) : AndroidViewModel(app) {

    private val vault = (app as BovedaApp).vault
    val settings = vault.settings

    private val repo: VaultRepository?
        get() = (vault.state.value as? VaultState.Unlocked)?.repository

    val tab = MutableStateFlow(GoalTab.ACTIVE)

    private val all: Flow<List<GoalWithMovements>> = vault.state
        .flatMapLatest { (it as? VaultState.Unlocked)?.repository?.goals ?: flowOf(emptyList()) }
        .catch { emit(emptyList()) }

    val goals: StateFlow<List<GoalWithMovements>> = combine(all, tab) { list, t ->
        val today = LocalDate.now().toEpochDay()
        when (t) {
            // En progreso: primero las que tienen fecha límite más cercana.
            GoalTab.ACTIVE -> list.filter { !it.goal.archived && !it.isReached }
                .sortedWith(compareBy<GoalWithMovements> { it.goal.deadline ?: Long.MAX_VALUE }.thenByDescending { it.goal.createdAt })
            GoalTab.COMPLETED -> list.filter { !it.goal.archived && it.isReached }
                .sortedByDescending { it.reachedOn ?: today }
            GoalTab.ARCHIVED -> list.filter { it.goal.archived }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val summary: StateFlow<SavingsSummary> = combine(all, settings.currency) { list, currency ->
        val today = LocalDate.now().toEpochDay()
        val visible = list.filter { !it.goal.archived }
        val allMovements = list.flatMap { it.movements }
        SavingsSummary(
            totals = visible.groupBy { it.goal.currency }
                .mapValues { (_, gs) -> gs.sumOf { it.balanceCents } }
                .filterValues { it != 0L },
            activeGoals = visible.count { !it.isReached },
            completedGoals = visible.count { it.isReached },
            streakWeeks = SavingsMath.weeklyStreak(allMovements.filter { it.amountCents > 0 }.map { it.date }, today),
            monthly = SavingsMath.monthlyDeposits(
                list.filter { it.goal.currency == currency }.flatMap { it.movements }, today,
            ),
            monthlyCurrency = currency,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsSummary())

    fun observeGoal(id: Long): Flow<GoalWithMovements?> =
        vault.state.flatMapLatest { (it as? VaultState.Unlocked)?.repository?.observeGoal(id) ?: flowOf(null) }
            .catch { emit(null) }

    fun save(goal: SavingsGoal, initialCents: Long = 0) = viewModelScope.launch { repo?.saveGoal(goal, initialCents) }

    fun delete(goal: SavingsGoal) = viewModelScope.launch { repo?.deleteGoal(goal) }

    fun setArchived(goal: SavingsGoal, archived: Boolean) = viewModelScope.launch { repo?.saveGoal(goal.copy(archived = archived)) }

    fun deleteMovement(m: SavingsMovement) = viewModelScope.launch { repo?.deleteMovement(m) }

    // ------------------------------------------------------------ Celebración

    private val _celebration = MutableStateFlow<Celebration?>(null)
    val celebration = _celebration.asStateFlow()
    fun dismissCelebration() { _celebration.value = null }

    /**
     * Depósito (cents > 0) o retiro (cents < 0). Si el depósito cruza un hito,
     * se prepara la celebración del hito más alto que se cruzó.
     */
    fun addMovement(g: GoalWithMovements, cents: Long, note: String = "", date: Long = LocalDate.now().toEpochDay()) =
        viewModelScope.launch {
            val before = g.balanceCents
            repo?.addMovement(SavingsMovement(goalId = g.goal.id, amountCents = cents, note = note.trim(), date = date))
            val crossed = SavingsMath.milestonesCrossed(before, before + cents, g.goal.targetCents)
            crossed.maxOrNull()?.let { _celebration.value = Celebration(g.goal.name, g.goal.emoji, it) }
        }
}
