package com.boveda.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.EventBusy
import com.boveda.app.ui.components.AppCard
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.FloatingTopBar
import com.boveda.app.ui.components.LargeTitle
import com.boveda.app.ui.components.OutlinePill
import com.boveda.app.ui.components.PillRow
import com.boveda.app.ui.components.SearchPill
import com.boveda.app.ui.components.StatBox
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.CATEGORY_COLORS
import com.boveda.app.data.DebtDirection
import com.boveda.app.data.DebtWithPayments
import com.boveda.app.data.Money
import com.boveda.app.ui.DebtSummary
import com.boveda.app.ui.DebtTab
import com.boveda.app.ui.DebtsViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- Utilidades

/** Verde = te deben (entra dinero). Rojo = debes (sale dinero). */
val OwedToMeColor = Color(0xFF46C46E)
val IOweColor = Color(0xFFFF6B6B)

fun DebtDirection.color(): Color = if (this == DebtDirection.OWED_TO_ME) OwedToMeColor else IOweColor

private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es"))

fun formatEpochDay(day: Long): String = LocalDate.ofEpochDay(day).format(dateFormatter)

/** "Vence hoy", "Vence en 3 días", "Vencida hace 2 días"... y si está vencida. */
fun dueLabel(dueDate: Long?): Pair<String, Boolean>? {
    if (dueDate == null) return null
    val diff = dueDate - LocalDate.now().toEpochDay()
    return when {
        diff < 0 -> (if (diff == -1L) "Venció ayer" else "Vencida hace ${-diff} días") to true
        diff == 0L -> "Vence hoy" to true
        diff == 1L -> "Vence mañana" to false
        diff <= 30 -> "Vence en $diff días" to false
        else -> "Vence el ${formatEpochDay(dueDate)}" to false
    }
}

/** Círculo con la inicial de la persona; el color sale del nombre (siempre el mismo para la misma persona). */
@Composable
fun PersonAvatar(name: String, size: Int = 44) {
    val color = Color(CATEGORY_COLORS[Math.floorMod(name.trim().lowercase().hashCode(), CATEGORY_COLORS.size)])
    Box(
        Modifier.size(size.dp).background(color.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            color = color, fontWeight = FontWeight.Bold, fontSize = (size * 0.42f).sp,
        )
    }
}

// ------------------------------------------------------------------ Pantalla

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(
    vm: DebtsViewModel,
    onOpenDebt: (Long) -> Unit,
    onAdd: (DebtDirection) -> Unit,
    onLock: () -> Unit,
) {
    val debts by vm.debts.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val personFilter by vm.personFilter.collectAsStateWithLifecycle()
    var addMenu by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(bottom = BottomBarSpace),
    ) {
            item {
                Gap(16)
                LargeTitle("Deudas", "Quién te debe y a quién le debes")
            }
            item { SummaryCards(summary) }

            if (summary.people.isNotEmpty()) {
                item {
                    Text(
                        "BALANCE POR PERSONA",
                        style = com.boveda.app.ui.theme.SectionLabelStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 28.dp, top = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(summary.people) { p ->
                            val selected = personFilter != null && DebtsViewModel.samePerson(personFilter!!, p.person)
                            val positive = p.net > 0
                            OutlinePill(
                                "${p.person}  ${if (positive) "+" else "−"}${Money.format(kotlin.math.abs(p.net), p.currency)}",
                                { vm.personFilter.value = if (selected) null else p.person },
                                leading = { PersonAvatar(p.person, size = 24) },
                                selected = selected,
                                tint = if (positive) OwedToMeColor else IOweColor,
                            )
                        }
                    }
                }
            }

            item {
                SearchPill(query, { vm.query.value = it }, "Buscar persona o concepto…", Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                PillRow(DebtTab.entries, { it == tab }, { vm.tab.value = it }, { it.label })
                if (personFilter != null) {
                    Text(
                        "Mostrando solo: $personFilter  (toca su nombre arriba para quitar el filtro)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }

            if (debts.isEmpty()) {
                item { DebtsEmptyState(tab) }
            } else {
                items(debts, key = { it.debt.id }) { d ->
                    DebtCard(d, onClick = { onOpenDebt(d.debt.id) })
                }
            }
    }
}

@Composable
internal fun SummaryCards(summary: DebtSummary) {
    fun main(m: Map<String, Long>) = m.entries.maxByOrNull { it.value }
    fun others(m: Map<String, Long>) = m.entries.sortedByDescending { it.value }.drop(1).joinToString(" · ") { Money.format(it.value, it.key) }
    AppCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AccountBalanceWallet, null, modifier = Modifier.size(26.dp))
            HGap(12)
            Text("Resumen", style = MaterialTheme.typography.titleLarge)
        }
        Gap(14)
        val owed = main(summary.owedToMe)
        StatBox(
            Icons.Outlined.ArrowDownward, "Me deben",
            owed?.let { Money.format(it.value, it.key) } ?: "C$ 0",
            others(summary.owedToMe).ifEmpty { "Pendiente de cobrar" },
            Modifier.fillMaxWidth(), valueColor = OwedToMeColor,
        )
        Gap(10)
        val owe = main(summary.iOwe)
        StatBox(
            Icons.Outlined.ArrowUpward, "Debo",
            owe?.let { Money.format(it.value, it.key) } ?: "C$ 0",
            others(summary.iOwe).ifEmpty { "Pendiente de pagar" },
            Modifier.fillMaxWidth(), valueColor = IOweColor,
        )
        if (summary.overdueCount > 0) {
            Gap(10)
            StatBox(
                Icons.Outlined.EventBusy, "Vencidas", summary.overdueCount.toString(),
                if (summary.overdueCount == 1) "deuda pasó su fecha límite" else "deudas pasaron su fecha límite",
                Modifier.fillMaxWidth(), valueColor = IOweColor,
            )
        }
    }
}

@Composable
fun DebtCard(d: DebtWithPayments, onClick: () -> Unit) {
    val color = d.debt.direction.color()
    AppCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), onClick = onClick, padding = 16.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(d.debt.person)
                HGap(12)
                Column(Modifier.weight(1f)) {
                    Text(d.debt.person, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        d.debt.concept.ifBlank { d.debt.direction.label },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (d.isSettled) {
                        Text("✅ Saldada", color = OwedToMeColor, fontWeight = FontWeight.SemiBold)
                        Text(Money.format(d.debt.amountCents, d.debt.currency), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(
                            Money.format(d.remainingCents, d.debt.currency),
                            color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (d.debt.direction == DebtDirection.OWED_TO_ME) "te debe" else "le debes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!d.isSettled && d.paidCents > 0) {
                Gap(8)
                LinearProgressIndicator(
                    progress = { d.progress },
                    color = color,
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                )
                Text(
                    "Abonado ${Money.format(d.paidCents, d.debt.currency)} de ${Money.format(d.debt.amountCents, d.debt.currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (!d.isSettled) {
                dueLabel(d.debt.dueDate)?.let { (label, urgent) ->
                    Gap(6)
                    Text(
                        "📅 $label",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (urgent) IOweColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (urgent) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun DebtsEmptyState(tab: DebtTab) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (tab == DebtTab.SETTLED) "📜" else "🤝", fontSize = 48.sp)
        Gap()
        Text(
            when (tab) {
                DebtTab.SETTLED -> "Aún no hay deudas saldadas"
                DebtTab.OWED_TO_ME -> "Nadie te debe nada"
                DebtTab.I_OWE -> "No debes nada 🎉"
                DebtTab.ACTIVE -> "Sin deudas pendientes"
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Gap(4)
        Text(
            "Toca «Nueva» para registrar quién te debe o a quién le debes.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
