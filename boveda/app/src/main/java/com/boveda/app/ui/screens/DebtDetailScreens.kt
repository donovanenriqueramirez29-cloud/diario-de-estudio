package com.boveda.app.ui.screens

import com.boveda.app.ui.components.AppTopBar
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.AccentPill
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.Debt
import com.boveda.app.data.DebtDirection
import com.boveda.app.data.DebtPayment
import com.boveda.app.data.DebtWithPayments
import com.boveda.app.data.Money
import com.boveda.app.ui.DebtsViewModel
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private const val DAY_MS = 86_400_000L

/** Selector de fecha. Trabaja con epochDay (días desde 1970). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerModal(initialEpochDay: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    // El DatePicker usa milisegundos en UTC a medianoche: epochDay * milisegundos por día.
    val state = rememberDatePickerState(initialSelectedDateMillis = initialEpochDay * DAY_MS)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Math.floorDiv(it, DAY_MS)) }
                onDismiss()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) { DatePicker(state = state) }
}

// =============================================================== Crear / editar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebtEditScreen(vm: DebtsViewModel, debtId: Long, initialDirection: String, onDone: () -> Unit) {
    val knownPeople by vm.knownPeople.collectAsStateWithLifecycle()
    val defaultCurrency by vm.settings.currency.collectAsStateWithLifecycle()

    var original by remember { mutableStateOf<Debt?>(null) }
    var paidCents by remember { mutableStateOf(0L) }
    var loaded by remember { mutableStateOf(debtId == 0L) }
    var direction by remember {
        mutableStateOf(runCatching { DebtDirection.valueOf(initialDirection) }.getOrDefault(DebtDirection.OWED_TO_ME))
    }
    var person by remember { mutableStateOf("") }
    var concept by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var date by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var notes by remember { mutableStateOf("") }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingDue by remember { mutableStateOf(false) }

    LaunchedEffect(debtId) {
        if (debtId != 0L) {
            vm.observeDebt(debtId).first()?.let { d ->
                original = d.debt; paidCents = d.paidCents
                direction = d.debt.direction; person = d.debt.person; concept = d.debt.concept
                amountText = Money.toInput(d.debt.amountCents); currency = d.debt.currency
                date = d.debt.date; dueDate = d.debt.dueDate; notes = d.debt.notes
            }
            loaded = true
        }
    }

    val cents = Money.parseToCents(amountText)
    val amountError = when {
        amountText.isBlank() -> null
        cents == null -> "Monto no válido"
        cents < paidCents -> "Ya hay ${Money.format(paidCents, currency)} abonado; el total no puede ser menor"
        else -> null
    }
    val canSave = loaded && person.isNotBlank() && cents != null && amountError == null

    fun save() {
        val base = original ?: Debt(direction = direction, person = "", concept = "", amountCents = 0, currency = currency)
        vm.save(
            base.copy(
                direction = direction, person = person.trim(), concept = concept.trim(),
                amountCents = cents!!, currency = currency, date = date, dueDate = dueDate, notes = notes,
            )
        )
        onDone()
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text(if (original == null) "Nueva deuda" else "Editar deuda") },
                navigationIcon = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onDone) },
                actions = { AccentPill("Guardar", { if (canSave) save() }, Icons.Outlined.Check) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                DebtDirection.entries.forEachIndexed { i, d ->
                    SegmentedButton(
                        selected = direction == d,
                        onClick = { direction = d },
                        shape = SegmentedButtonDefaults.itemShape(i, DebtDirection.entries.size),
                        label = { Text(if (d == DebtDirection.OWED_TO_ME) "🟢 Me deben" else "🔴 Yo debo") },
                    )
                }
            }
            Gap(16)

            OutlinedTextField(
                person, { person = it },
                label = { Text(if (direction == DebtDirection.OWED_TO_ME) "¿Quién te debe?" else "¿A quién le debes?") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            // Sugerencias: personas que ya registraste (así no escribes el nombre distinto cada vez).
            val suggestions = knownPeople.filter {
                it.contains(person.trim(), ignoreCase = true) && !it.equals(person.trim(), ignoreCase = true)
            }.take(6)
            if (suggestions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    suggestions.forEach { name ->
                        AssistChip(onClick = { person = name }, label = { Text(name) }, leadingIcon = { PersonAvatar(name, 20) })
                    }
                }
            }
            Gap()

            OutlinedTextField(
                concept, { concept = it },
                label = { Text("Concepto (ej. préstamo, almuerzo, cuota)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Gap()

            OutlinedTextField(
                amountText, { amountText = it },
                label = { Text("Monto total") },
                prefix = { Text("$currency ") },
                singleLine = true,
                isError = amountError != null,
                supportingText = amountError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Gap(4)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Money.CURRENCIES.forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) })
                }
            }
            Gap()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fecha", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { pickingDate = true }) { Text("📅 ${formatEpochDay(date)}") }
            }
            Gap(8)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fecha límite (opcional)", modifier = Modifier.weight(1f))
                if (dueDate == null) {
                    OutlinedButton(onClick = { pickingDue = true }) { Text("Agregar") }
                } else {
                    OutlinedButton(onClick = { pickingDue = true }) { Text("⏰ ${formatEpochDay(dueDate!!)}") }
                    IconButton(onClick = { dueDate = null }) { Icon(Icons.Default.Delete, "Quitar fecha límite") }
                }
            }
            Gap()

            OutlinedTextField(
                notes, { notes = it },
                label = { Text("Notas (opcional)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Gap(80)
        }
    }

    if (pickingDate) DatePickerModal(date, onPick = { date = it }, onDismiss = { pickingDate = false })
    if (pickingDue) DatePickerModal(dueDate ?: (LocalDate.now().toEpochDay() + 7), onPick = { dueDate = it }, onDismiss = { pickingDue = false })
}

// ===================================================================== Detalle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDetailScreen(vm: DebtsViewModel, debtId: Long, onEdit: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val flow = remember(debtId) { vm.observeDebt(debtId) }
    val loadedState by flow.collectAsState(initial = LOADING)
    val data = loadedState

    var paying by remember { mutableStateOf(false) }
    var confirmSettle by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deletingPayment by remember { mutableStateOf<DebtPayment?>(null) }

    // Si la deuda se borró, volvemos a la lista.
    LaunchedEffect(data) { if (data == null) onBack() }
    if (data == null || data === LOADING) return
    val debt = data.debt
    val color = debt.direction.color()

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text(debt.person) },
                navigationIcon = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onBack) },
                actions = {
                    CircleIconButton(Icons.Outlined.Edit, "Editar", onEdit)
                    CircleIconButton(Icons.Outlined.Delete, "Borrar", { confirmDelete = true })
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            // ---------- Tarjeta principal
            Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f), contentColor = MaterialTheme.colorScheme.onSurface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PersonAvatar(debt.person, 52)
                        HGap(14)
                        Column {
                            Text(
                                if (debt.direction == DebtDirection.OWED_TO_ME) "${debt.person} te debe" else "Le debes a ${debt.person}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (debt.concept.isNotBlank()) {
                                Text(debt.concept, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Gap(16)
                    if (data.isSettled) {
                        Text("✅ Saldada", color = OwedToMeColor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        data.settledOn?.let { Text("el ${formatEpochDay(it)}", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        Text("Pendiente", style = MaterialTheme.typography.labelLarge, color = color)
                        Text(
                            Money.format(data.remainingCents, debt.currency),
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color,
                        )
                    }
                    Gap(8)
                    LinearProgressIndicator(progress = { data.progress }, color = color, modifier = Modifier.fillMaxWidth().height(6.dp))
                    Gap(4)
                    Text(
                        "Abonado ${Money.format(data.paidCents, debt.currency)} de ${Money.format(debt.amountCents, debt.currency)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // ---------- Datos
            Gap(16)
            InfoRow("Fecha", formatEpochDay(debt.date))
            debt.dueDate?.let { due ->
                val label = dueLabel(due)
                InfoRow("Fecha límite", formatEpochDay(due) + if (!data.isSettled && label != null) "  ·  ${label.first}" else "")
            }
            if (debt.notes.isNotBlank()) InfoRow("Notas", debt.notes)

            // ---------- Acciones
            if (!data.isSettled) {
                Gap(16)
                Button(onClick = { paying = true }, modifier = Modifier.fillMaxWidth()) { Text("💵  Registrar abono") }
                Gap(8)
                OutlinedButton(onClick = { confirmSettle = true }, modifier = Modifier.fillMaxWidth()) { Text("✅  Marcar como saldada") }
                if (debt.direction == DebtDirection.OWED_TO_ME) {
                    Gap(8)
                    OutlinedButton(onClick = {
                        val msg = buildString {
                            append("Hola ${debt.person.trim()} 👋, te escribo para recordarte que tienes pendiente ")
                            append(Money.format(data.remainingCents, debt.currency))
                            if (debt.concept.isNotBlank()) append(" por «${debt.concept}»")
                            debt.dueDate?.let { append(" (fecha acordada: ${formatEpochDay(it)})") }
                            append(". ¡Gracias!")
                        }
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg)
                        context.startActivity(Intent.createChooser(send, "Enviar recordatorio"))
                    }, modifier = Modifier.fillMaxWidth()) { Text("📨  Enviar recordatorio") }
                }
            }

            // ---------- Historial de abonos
            Gap(24)
            Text("Historial de abonos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Gap(8)
            if (data.payments.isEmpty()) {
                Text("Todavía no hay abonos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                data.payments.sortedByDescending { it.date }.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Money.format(p.amountCents, debt.currency), fontWeight = FontWeight.SemiBold)
                            Text(
                                formatEpochDay(p.date) + if (p.note.isNotBlank()) "  ·  ${p.note}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { deletingPayment = p }) { Icon(Icons.Default.Delete, "Borrar abono") }
                    }
                    HorizontalDivider()
                }
            }
            Gap(40)
        }
    }

    if (paying) PaymentDialog(data, onDismiss = { paying = false }) { cents, note, date ->
        vm.addPayment(debt.id, cents, note, date); paying = false
    }

    if (confirmSettle) {
        AlertDialog(
            onDismissRequest = { confirmSettle = false },
            title = { Text("¿Marcar como saldada?") },
            text = { Text("Se registrará un abono final de ${Money.format(data.remainingCents, debt.currency)} con fecha de hoy.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.addPayment(debt.id, data.remainingCents, "Saldo final", LocalDate.now().toEpochDay())
                    confirmSettle = false
                }) { Text("Saldar") }
            },
            dismissButton = { TextButton(onClick = { confirmSettle = false }) { Text("Cancelar") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar esta deuda?") },
            text = { Text("También se borrarán sus ${data.payments.size} abonos. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = { vm.delete(debt); confirmDelete = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    deletingPayment?.let { p ->
        AlertDialog(
            onDismissRequest = { deletingPayment = null },
            title = { Text("¿Borrar este abono?") },
            text = { Text("${Money.format(p.amountCents, debt.currency)} del ${formatEpochDay(p.date)}. El saldo pendiente volverá a subir.") },
            confirmButton = {
                TextButton(
                    onClick = { vm.deletePayment(p); deletingPayment = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { deletingPayment = null }) { Text("Cancelar") } },
        )
    }
}

/** Marcador para "todavía cargando" (distinto de null = "no existe"). */
private val LOADING = DebtWithPayments(
    Debt(id = -1, direction = DebtDirection.OWED_TO_ME, person = "", concept = "", amountCents = 0, currency = ""),
    emptyList(),
)

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(value, modifier = Modifier.weight(0.6f))
    }
}

@Composable
private fun PaymentDialog(data: DebtWithPayments, onDismiss: () -> Unit, onConfirm: (Long, String, Long) -> Unit) {
    val currency = data.debt.currency
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    var pickingDate by remember { mutableStateOf(false) }

    val cents = Money.parseToCents(amountText)
    val error = when {
        amountText.isBlank() -> null
        cents == null -> "Monto no válido"
        cents > data.remainingCents -> "Es más de lo pendiente (${Money.format(data.remainingCents, currency)})"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar abono") },
        text = {
            Column {
                Text("Pendiente: ${Money.format(data.remainingCents, currency)}", style = MaterialTheme.typography.bodySmall)
                Gap(8)
                OutlinedTextField(
                    amountText, { amountText = it },
                    label = { Text("Monto del abono") },
                    prefix = { Text("$currency ") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                TextButton(onClick = { amountText = Money.toInput(data.remainingCents) }) { Text("Usar el total pendiente") }
                OutlinedTextField(note, { note = it }, label = { Text("Nota (opcional)") }, singleLine = true)
                Gap(8)
                OutlinedButton(onClick = { pickingDate = true }) { Text("📅 ${formatEpochDay(date)}") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(cents!!, note, date) }, enabled = cents != null && error == null) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )

    if (pickingDate) DatePickerModal(date, onPick = { date = it }, onDismiss = { pickingDate = false })
}
