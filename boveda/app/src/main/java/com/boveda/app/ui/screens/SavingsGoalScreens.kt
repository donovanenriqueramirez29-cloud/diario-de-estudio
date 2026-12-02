package com.boveda.app.ui.screens

import com.boveda.app.ui.components.AppTopBar
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.AccentPill
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.CATEGORY_COLORS
import com.boveda.app.data.GOAL_EMOJIS
import com.boveda.app.data.GOAL_TEMPLATES
import com.boveda.app.data.GoalWithMovements
import com.boveda.app.data.Money
import com.boveda.app.data.SavingsGoal
import com.boveda.app.data.SavingsMath
import com.boveda.app.data.SavingsMovement
import com.boveda.app.ui.Celebration
import com.boveda.app.ui.SavingsViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

// ============================================================ Crear / editar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalEditScreen(vm: SavingsViewModel, goalId: Long, templateIndex: Int, onDone: () -> Unit) {
    val defaultCurrency by vm.settings.currency.collectAsStateWithLifecycle()
    val userName by vm.settings.userName.collectAsStateWithLifecycle()
    val firstName = userName.trim().substringBefore(' ')
    val template = GOAL_TEMPLATES.getOrNull(templateIndex)
    val today = LocalDate.now().toEpochDay()

    var original by remember { mutableStateOf<SavingsGoal?>(null) }
    var balance by remember { mutableStateOf(0L) }
    var loaded by remember { mutableStateOf(goalId == 0L) }
    var name by remember { mutableStateOf(template?.name ?: "") }
    var emoji by remember { mutableStateOf(template?.emoji ?: "🐷") }
    var color by remember { mutableStateOf(template?.color ?: CATEGORY_COLORS.first()) }
    // "Ahorro libre" es una alcancía: sin monto objetivo.
    var hasTarget by remember { mutableStateOf(template?.emoji != "🐷") }
    var targetText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var deadline by remember { mutableStateOf<Long?>(null) }
    var initialText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(template?.hint ?: "") }
    var pickingDate by remember { mutableStateOf(false) }

    LaunchedEffect(goalId) {
        if (goalId != 0L) {
            vm.observeGoal(goalId).first()?.let { g ->
                original = g.goal; balance = g.balanceCents
                name = g.goal.name; emoji = g.goal.emoji; color = g.goal.color.takeIf { it != 0 } ?: CATEGORY_COLORS.first()
                hasTarget = g.hasTarget; targetText = g.goal.targetCents?.let { Money.toInput(it) } ?: ""
                currency = g.goal.currency; deadline = g.goal.deadline; notes = g.goal.notes
            }
            loaded = true
        }
    }

    val target = Money.parseToCents(targetText)
    val initial = Money.parseToCents(initialText)
    val targetError = if (hasTarget && targetText.isNotBlank() && target == null) "Monto no válido" else null
    val canSave = loaded && name.isNotBlank() && (!hasTarget || target != null) &&
        (initialText.isBlank() || initial != null)

    fun save() {
        val base = original ?: SavingsGoal(name = "")
        vm.save(
            base.copy(
                name = name.trim(), emoji = emoji, color = color,
                targetCents = if (hasTarget) target else null,
                currency = currency, deadline = if (hasTarget) deadline else null, notes = notes.trim(),
            ),
            initialCents = if (original == null) initial ?: 0 else 0,
        )
        onDone()
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text(if (original == null) "Nueva meta" else "Editar meta") },
                navigationIcon = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onDone) },
                actions = { AccentPill("Guardar", { if (canSave) save() }, Icons.Outlined.Check) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            // Ideas personalizadas (solo al crear)
            if (goalId == 0L) {
                Text(
                    if (firstName.isNotEmpty()) "Ideas para ti, $firstName" else "Ideas para ti",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
                Gap(6)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(GOAL_TEMPLATES) { _, t ->
                        FilterChip(
                            selected = name == t.name,
                            onClick = {
                                name = t.name; emoji = t.emoji; color = t.color; notes = t.hint
                                hasTarget = t.emoji != "🐷"
                            },
                            label = { Text("${t.emoji} ${t.name}") },
                        )
                    }
                }
                Gap(16)
            }

            // Vista previa + nombre
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).background(Color(color).copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(emoji, fontSize = 28.sp) }
                HGap(12)
                OutlinedTextField(
                    name, { name = it }, label = { Text("¿Para qué ahorras?") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Gap(16)
            Text("Ícono", style = MaterialTheme.typography.labelLarge)
            Gap(6)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GOAL_EMOJIS.forEach { e ->
                    val sel = e == emoji
                    Box(
                        Modifier.size(40.dp)
                            .background(if (sel) Color(color).copy(alpha = 0.3f) else Color.Transparent, RoundedCornerShape(10.dp))
                            .border(if (sel) 2.dp else 0.dp, if (sel) Color(color) else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { emoji = e },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 20.sp) }
                }
            }
            Gap(16)
            Text("Color", style = MaterialTheme.typography.labelLarge)
            Gap(6)
            ColorSwatches(CATEGORY_COLORS, color) { color = it }
            Gap(20)

            // Monto objetivo
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tiene monto objetivo")
                    Text(
                        if (hasTarget) "Meta con monto y progreso" else "Alcancía: solo acumula, sin meta fija",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = hasTarget, onCheckedChange = { hasTarget = it })
            }
            Gap(8)
            if (hasTarget) {
                OutlinedTextField(
                    targetText, { targetText = it },
                    label = { Text("¿Cuánto necesitas?") },
                    prefix = { Text("$currency ") },
                    singleLine = true,
                    isError = targetError != null,
                    supportingText = targetError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Money.CURRENCIES.forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
            }

            // Fecha límite
            if (hasTarget) {
                Gap(16)
                Text("¿Para cuándo? (opcional)", style = MaterialTheme.typography.labelLarge)
                Gap(6)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1L to "1 mes", 3L to "3 meses", 6L to "6 meses", 12L to "1 año").forEach { (m, label) ->
                        val d = LocalDate.now().plusMonths(m).toEpochDay()
                        FilterChip(selected = deadline == d, onClick = { deadline = d }, label = { Text(label) })
                    }
                    AssistChip(onClick = { pickingDate = true }, label = { Text("📅 Elegir fecha") })
                }
                deadline?.let { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Fecha límite: ${formatEpochDay(d)}",
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { deadline = null }) { Text("Quitar") }
                    }
                    // Vista previa del plan mientras escribes
                    if (target != null) {
                        val weekly = SavingsMath.requiredPer((target - balance).coerceAtLeast(0), today, d, SavingsMath.Period.WEEK)
                        if (weekly != null) {
                            Text(
                                "➜ Necesitarás unos ${Money.format(weekly, currency)} por semana",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            if (original == null) {
                Gap(16)
                OutlinedTextField(
                    initialText, { initialText = it },
                    label = { Text("¿Ya tienes algo ahorrado para esto? (opcional)") },
                    prefix = { Text("$currency ") },
                    singleLine = true,
                    isError = initialText.isNotBlank() && initial == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Gap(12)
            OutlinedTextField(notes, { notes = it }, label = { Text("Notas / motivación (opcional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Gap(80)
        }
    }

    if (pickingDate) {
        DatePickerModal(deadline ?: LocalDate.now().plusMonths(3).toEpochDay(), onPick = { deadline = it }, onDismiss = { pickingDate = false })
    }
}

// ================================================================== Detalle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalDetailScreen(vm: SavingsViewModel, goalId: Long, onEdit: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val flow = remember(goalId) { vm.observeGoal(goalId) }
    val data by flow.collectAsState(initial = LOADING_GOAL)

    var movementDialog by remember { mutableStateOf<Boolean?>(null) } // true = depósito, false = retiro
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deletingMovement by remember { mutableStateOf<SavingsMovement?>(null) }

    LaunchedEffect(data) { if (data == null) onBack() }
    val g = data
    if (g == null || g === LOADING_GOAL) return
    val goal = g.goal
    val color = goalColor(goal.color)
    val today = LocalDate.now().toEpochDay()

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text(goal.name, maxLines = 1) },
                navigationIcon = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onBack) },
                actions = {
                    CircleIconButton(Icons.Outlined.Edit, "Editar", onEdit)
                    Box {
                        CircleIconButton(Icons.Outlined.MoreVert, "Más", { menu = true })
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (goal.archived) "📤  Desarchivar" else "🗄️  Archivar") },
                                onClick = { menu = false; vm.setArchived(goal, !goal.archived) },
                            )
                            DropdownMenuItem(text = { Text("🗑️  Borrar meta") }, onClick = { menu = false; confirmDelete = true })
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---------- Anillo de progreso
            ProgressRing(progress = if (g.hasTarget) g.progress else 1f, color = color, dimmed = !g.hasTarget) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(goal.emoji, fontSize = 40.sp)
                    if (g.hasTarget) Text("${(g.progress * 100).toInt()}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
            }
            Gap(12)
            Text(Money.format(g.balanceCents, goal.currency), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (g.hasTarget) {
                Text(
                    "de ${Money.format(goal.targetCents!!, goal.currency)}" +
                        if (!g.isReached) " · faltan ${Money.format(g.remainingCents, goal.currency)}" else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("Alcancía · sin monto objetivo", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val (status, statusColor) = goalStatusLine(g)
            Gap(4)
            Text(status, color = statusColor, style = MaterialTheme.typography.labelLarge)

            // ---------- Hitos
            if (g.hasTarget) {
                Gap(16)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(25, 50, 75, 100).forEach { pct ->
                        val reached = g.progress * 100 >= pct
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(44.dp)
                                    .background(if (reached) color.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                                    .border(2.dp, if (reached) color else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Text(if (pct == 100) "🏆" else if (reached) "⭐" else "·", fontSize = 18.sp) }
                            Text(
                                "$pct%", style = MaterialTheme.typography.labelSmall,
                                color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // ---------- Acciones
            if (!goal.archived) {
                Gap(16)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                    SavingsMath.quickAmounts(goal.currency).forEach { cents ->
                        AssistChip(
                            onClick = {
                                vm.addMovement(g, cents, "Depósito rápido")
                                Toast.makeText(context, "+${Money.format(cents, goal.currency)} 🐷", Toast.LENGTH_SHORT).show()
                            },
                            label = { Text("+${Money.format(cents, goal.currency)}") },
                        )
                    }
                }
                Gap(8)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { movementDialog = true }, modifier = Modifier.weight(1f)) { Text("💵 Depositar") }
                    OutlinedButton(onClick = { movementDialog = false }, enabled = g.balanceCents > 0, modifier = Modifier.weight(1f)) {
                        Text("Retirar")
                    }
                }
            }

            // ---------- Plan
            if (g.hasTarget && !g.isReached) {
                Gap(20)
                PlanCard(g, today)
            }

            if (goal.notes.isNotBlank()) {
                Gap(16)
                Text(
                    "📝 ${goal.notes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // ---------- Historial
            Gap(24)
            Text("Historial", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
            Gap(4)
            if (g.movements.isEmpty()) {
                Text("Aún no hay movimientos.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
            } else {
                g.movements.sortedWith(compareByDescending<SavingsMovement> { it.date }.thenByDescending { it.id }).forEach { m ->
                    val positive = m.amountCents > 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (positive) "⬆️" else "⬇️", fontSize = 18.sp)
                        HGap(10)
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (positive) "+" else "−") + Money.format(kotlin.math.abs(m.amountCents), goal.currency),
                                fontWeight = FontWeight.SemiBold,
                                color = if (positive) StatusGood else StatusBad,
                            )
                            Text(
                                formatEpochDay(m.date) + if (m.note.isNotBlank()) " · ${m.note}" else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { deletingMovement = m }) { Icon(Icons.Default.Delete, "Borrar movimiento") }
                    }
                    HorizontalDivider()
                }
            }
            Gap(40)
        }
    }

    movementDialog?.let { deposit ->
        MovementDialog(g, deposit, onDismiss = { movementDialog = null }) { cents, note, date ->
            vm.addMovement(g, if (deposit) cents else -cents, note, date); movementDialog = null
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar «${goal.name}»?") },
            text = { Text("Se borrarán también sus ${g.movements.size} movimientos. Si ya la cumpliste y quieres guardarla de recuerdo, mejor archívala.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(goal); confirmDelete = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
    deletingMovement?.let { m ->
        AlertDialog(
            onDismissRequest = { deletingMovement = null },
            title = { Text("¿Borrar este movimiento?") },
            text = { Text("${Money.format(m.amountCents, goal.currency)} del ${formatEpochDay(m.date)}.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteMovement(m); deletingMovement = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { deletingMovement = null }) { Text("Cancelar") } },
        )
    }
}

private val LOADING_GOAL = GoalWithMovements(SavingsGoal(id = -1, name = ""), emptyList())

/** Anillo de progreso dibujado con Canvas: una pista gris y un arco de color encima. */
@Composable
fun ProgressRing(progress: Float, color: Color, dimmed: Boolean = false, content: @Composable () -> Unit) {
    val animated = remember { Animatable(0f) }
    LaunchedEffect(progress) { animated.animateTo(progress, tween(900)) }
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(180.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                if (dimmed) color.copy(alpha = 0.35f) else color,
                -90f, 360f * animated.value, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/** Plan: cuánto ahorrar por período, ritmo actual, proyección y simulador. */
@Composable
internal fun PlanCard(g: GoalWithMovements, today: Long) {
    val c = g.goal.currency
    var period by remember { mutableStateOf(SavingsMath.Period.WEEK) }
    var simText by remember { mutableStateOf("") }
    val pace = SavingsMath.dailyPace(g.movements, today)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("📊 Tu plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Gap(10)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SavingsMath.Period.entries.forEachIndexed { i, p ->
                    SegmentedButton(
                        selected = period == p, onClick = { period = p },
                        shape = SegmentedButtonDefaults.itemShape(i, SavingsMath.Period.entries.size),
                        label = { Text("Por ${p.label}") },
                    )
                }
            }
            Gap(12)

            val deadline = g.goal.deadline
            val required = SavingsMath.requiredPer(g.remainingCents, today, deadline, period)
            when {
                deadline == null -> Text(
                    "Sin fecha límite. Agrega una (✏️ Editar) para saber cuánto ahorrar por ${period.label}.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                required == null -> Text("⏰ La fecha límite ya pasó. Puedes elegir una nueva en ✏️ Editar.", color = StatusBad)
                else -> {
                    Text("Para llegar el ${formatEpochDay(deadline)} (faltan ${deadline - today} días):", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${Money.format(required, c)} por ${period.label}",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Gap(12)
            HorizontalDivider()
            Gap(12)
            if (pace > 0) {
                val perPeriod = SavingsMath.roundUpToUnit((pace * period.days).toLong())
                val projected = SavingsMath.projectedDate(g.remainingCents, pace, today)
                Text("Tu ritmo actual: ~${Money.format(perPeriod, c)} por ${period.label}", style = MaterialTheme.typography.bodyMedium)
                projected?.let { Text("A este ritmo la cumples el ${formatEpochDay(it)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
            } else {
                Text("Haz tu primer depósito para calcular tu ritmo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Gap(12)
            HorizontalDivider()
            Gap(12)
            Text("🧮 Simulador", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                simText, { simText = it },
                label = { Text("Si ahorro cada ${period.label}…") },
                prefix = { Text("$c ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Money.parseToCents(simText)?.let { amount ->
                SavingsMath.dateIfSaving(g.remainingCents, amount, period, today)?.let { d ->
                    val n = kotlin.math.ceil(g.remainingCents.toDouble() / amount).toLong()
                    Gap(4)
                    Text(
                        "➜ La cumplirías el ${formatEpochDay(d)} ($n ${if (n == 1L) period.label else period.plural})",
                        fontWeight = FontWeight.SemiBold,
                    )
                    deadline?.let { dl ->
                        Text(
                            if (d <= dl) "✅ Llegas antes de tu fecha límite" else "⚠️ No alcanza para tu fecha límite",
                            color = if (d <= dl) StatusGood else StatusWarn,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

/** Diálogo para depositar o retirar. */
@Composable
fun MovementDialog(g: GoalWithMovements, deposit: Boolean, onDismiss: () -> Unit, onConfirm: (Long, String, Long) -> Unit) {
    val c = g.goal.currency
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    var pickingDate by remember { mutableStateOf(false) }
    val cents = Money.parseToCents(amountText)
    val error = when {
        amountText.isBlank() -> null
        cents == null -> "Monto no válido"
        !deposit && cents > g.balanceCents -> "Solo tienes ${Money.format(g.balanceCents, c)}"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text(if (deposit) g.goal.emoji else "💸", fontSize = 28.sp) },
        title = { Text(if (deposit) "Depositar en ${g.goal.name}" else "Retirar de ${g.goal.name}") },
        text = {
            Column {
                OutlinedTextField(
                    amountText, { amountText = it },
                    label = { Text("Monto") }, prefix = { Text("$c ") }, singleLine = true,
                    isError = error != null, supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (deposit && g.hasTarget && g.remainingCents > 0) {
                    TextButton(onClick = { amountText = Money.toInput(g.remainingCents) }) {
                        Text("Completar meta (${Money.format(g.remainingCents, c)})")
                    }
                }
                OutlinedTextField(
                    note, { note = it },
                    label = { Text(if (deposit) "Nota (ej. pago de la semana)" else "¿Para qué lo usaste?") },
                    singleLine = true,
                )
                Gap(8)
                OutlinedButton(onClick = { pickingDate = true }) { Text("📅 ${formatEpochDay(date)}") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(cents!!, note, date) }, enabled = cents != null && error == null) {
                Text(if (deposit) "Depositar" else "Retirar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (pickingDate) DatePickerModal(date, onPick = { date = it }, onDismiss = { pickingDate = false })
}

// ============================================================== Celebración

private data class Confetti(val x: Float, val delay: Float, val speed: Float, val drift: Float, val size: Float, val color: Color, val spin: Float)

/**
 * Pantalla de celebración con confeti al cruzar un hito.
 * El confeti son rectángulos que caen: cada uno tiene posición, velocidad,
 * deriva y giro aleatorios. Un solo valor animado (t de 0 a 1) los mueve a todos.
 */
@Composable
fun CelebrationOverlay(c: Celebration, userName: String, onDismiss: () -> Unit) {
    val t = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        coroutineScope {
            launch { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
            t.animateTo(1f, tween(3200, easing = LinearEasing))
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CelebrationContent(c, userName, t.value, pop.value, onDismiss)
    }
}

/** Dibujo de la celebración para un instante [t] (0..1) del confeti y [pop] (0..1) de la tarjeta. */
@Composable
internal fun CelebrationContent(c: Celebration, userName: String, t: Float, pop: Float, onDismiss: () -> Unit = {}) {
    val first = userName.trim().substringBefore(' ')
    val who = if (first.isNotEmpty()) ", $first" else ""
    val (title, message) = when (c.percent) {
        100 -> "¡Meta cumplida$who! 🎉" to "Lo lograste: «${c.goalName}» está completa. Disfrútala, te la ganaste."
        75 -> "¡Ya casi$who!" to "Llevas el 75 % de «${c.goalName}». Solo falta el último empujón."
        50 -> "¡Vas a la mitad$who!" to "50 % de «${c.goalName}». Lo más difícil ya pasó."
        else -> "¡Buen comienzo$who!" to "Ya tienes el 25 % de «${c.goalName}». Sigue así."
    }
    val palette = CATEGORY_COLORS.map { Color(it) }
    val pieces = remember {
        val r = Random(42)
        List(70) {
            Confetti(r.nextFloat(), r.nextFloat() * 0.35f, 0.6f + r.nextFloat() * 0.6f, (r.nextFloat() - 0.5f) * 0.25f,
                6f + r.nextFloat() * 8f, palette[r.nextInt(palette.size)], r.nextFloat() * 720f)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { onDismiss() }) {
        Canvas(Modifier.fillMaxSize()) {
            pieces.forEach { p ->
                val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
                if (local <= 0f) return@forEach
                val y = -40f + local * p.speed * (size.height + 80f)
                val x = (p.x + p.drift * local) * size.width
                val w = p.size.dp.toPx()
                rotate(p.spin * local, pivot = Offset(x, y)) {
                    drawRect(p.color.copy(alpha = 1f - local * 0.4f), topLeft = Offset(x, y), size = Size(w * 1.6f, w))
                }
            }
        }
        Card(
            modifier = Modifier.align(Alignment.Center).padding(32.dp).scale(pop),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (c.percent == 100) "🏆" else c.emoji, fontSize = 56.sp, modifier = Modifier.rotate((1f - pop) * -20f))
                Gap(8)
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Gap(8)
                Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Gap(16)
                Button(onClick = onDismiss) { Text("¡Genial!") }
            }
        }
    }
}
