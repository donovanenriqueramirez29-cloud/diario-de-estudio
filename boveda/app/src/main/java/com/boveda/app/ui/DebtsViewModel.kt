package com.boveda.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boveda.app.BovedaApp
import com.boveda.app.VaultState
import com.boveda.app.data.Debt
import com.boveda.app.data.DebtDirection
import com.boveda.app.data.DebtPayment
import com.boveda.app.data.DebtWithPayments
import com.boveda.app.data.VaultRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Pestañas de la lista de deudas. */
enum class DebtTab(val label: String) {
    ACTIVE("Activas"),
    OWED_TO_ME("Me deben"),
    I_OWE("Debo"),
    SETTLED("Saldadas"),
}

/**
 * Balance con una persona en una moneda.
 * net > 0: esa persona te debe.   net < 0: tú le debes.
 */
data class PersonBalance(val person: String, val currency: String, val net: Long)

/** Totales pendientes, separados por moneda (no se pueden sumar córdobas con dólares). */
data class DebtSummary(
    val owedToMe: Map<String, Long>,
    val iOwe: Map<String, Long>,
    val people: List<PersonBalance>,
    val overdueCount: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DebtsViewModel(app: Application) : AndroidViewModel(app) {

    private val vault = (app as BovedaApp).vault
    val settings = vault.settings

    private val repo: VaultRepository?
        get() = (vault.state.value as? VaultState.Unlocked)?.repository

    val tab = MutableStateFlow(DebtTab.ACTIVE)
    val query = MutableStateFlow("")
    /** Persona seleccionada en la fila de balances (null = todas). */
    val personFilter = MutableStateFlow<String?>(null)

    private val all: Flow<List<DebtWithPayments>> = vault.state
        .flatMapLatest { (it as? VaultState.Unlocked)?.repository?.debts ?: flowOf(emptyList()) }
        .catch { emit(emptyList()) }

    /** Lista visible: filtrada por pestaña, búsqueda y persona; ordenada. */
    val debts: StateFlow<List<DebtWithPayments>> = combine(all, tab, query, personFilter) { list, t, q, person ->
        val text = q.trim()
        list.filter { d ->
            val inTab = when (t) {
                DebtTab.ACTIVE -> !d.isSettled
                DebtTab.OWED_TO_ME -> !d.isSettled && d.debt.direction == DebtDirection.OWED_TO_ME
                DebtTab.I_OWE -> !d.isSettled && d.debt.direction == DebtDirection.I_OWE
                DebtTab.SETTLED -> d.isSettled
            }
            val matchesPerson = person == null || samePerson(d.debt.person, person)
            val matchesText = text.isEmpty() ||
                d.debt.person.contains(text, ignoreCase = true) ||
                d.debt.concept.contains(text, ignoreCase = true) ||
                d.debt.notes.contains(text, ignoreCase = true)
            inTab && matchesPerson && matchesText
        }.let { filtered ->
            if (t == DebtTab.SETTLED) {
                filtered.sortedByDescending { it.settledOn ?: it.debt.date }
            } else {
                // Primero las que tienen vencimiento (la más próxima arriba), luego el resto por fecha.
                filtered.sortedWith(
                    compareBy<DebtWithPayments> { it.debt.dueDate == null }
                        .thenBy { it.debt.dueDate ?: Long.MAX_VALUE }
                        .thenByDescending { it.debt.date }
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val summary: StateFlow<DebtSummary> = all.map { list ->
        val active = list.filter { !it.isSettled }
        val today = java.time.LocalDate.now().toEpochDay()
        fun totals(dir: DebtDirection) = active.filter { it.debt.direction == dir }
            .groupBy { it.debt.currency }
            .mapValues { (_, ds) -> ds.sumOf { it.remainingCents } }

        // Balance por persona: lo que me deben suma (+) y lo que debo resta (-).
        val people = active
            .groupBy { normalize(it.debt.person) to it.debt.currency }
            .map { (key, ds) ->
                val net = ds.sumOf { if (it.debt.direction == DebtDirection.OWED_TO_ME) it.remainingCents else -it.remainingCents }
                PersonBalance(person = ds.first().debt.person.trim(), currency = key.second, net = net)
            }
            .filter { it.net != 0L }
            .sortedByDescending { kotlin.math.abs(it.net) }

        DebtSummary(
            owedToMe = totals(DebtDirection.OWED_TO_ME),
            iOwe = totals(DebtDirection.I_OWE),
            people = people,
            overdueCount = active.count { (it.debt.dueDate ?: Long.MAX_VALUE) < today },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebtSummary(emptyMap(), emptyMap(), emptyList(), 0))

    /** Nombres ya usados, para sugerirlos al escribir (evita "Juan" y "juan " como dos personas). */
    val knownPeople: StateFlow<List<String>> = all.map { list ->
        list.map { it.debt.person.trim() }.filter { it.isNotEmpty() }.distinctBy { normalize(it) }.sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observeDebt(id: Long): Flow<DebtWithPayments?> =
        vault.state.flatMapLatest { (it as? VaultState.Unlocked)?.repository?.observeDebt(id) ?: flowOf(null) }
            .catch { emit(null) }

    suspend fun getDebt(id: Long): Debt? = repo?.getDebt(id)

    fun save(debt: Debt) = viewModelScope.launch { repo?.saveDebt(debt) }

    fun delete(debt: Debt) = viewModelScope.launch { repo?.deleteDebt(debt) }

    fun addPayment(debtId: Long, cents: Long, note: String, date: Long) = viewModelScope.launch {
        repo?.addPayment(DebtPayment(debtId = debtId, amountCents = cents, note = note.trim(), date = date))
    }

    fun deletePayment(p: DebtPayment) = viewModelScope.launch { repo?.deletePayment(p) }

    companion object {
        fun normalize(name: String) = name.trim().lowercase()
        fun samePerson(a: String, b: String) = normalize(a) == normalize(b)
    }
}
