package com.boveda.app.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.SavingsReminder
import com.boveda.app.data.GOAL_TEMPLATES
import com.boveda.app.data.GoalWithMovements
import com.boveda.app.data.Money
import com.boveda.app.data.SavingsMath
import com.boveda.app.ui.GoalTab
import com.boveda.app.ui.SavingsSummary
import com.boveda.app.ui.SavingsViewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

// ------------------------------------------------------------------ Utilidades

private val es = Locale("es")

/** Color de una meta (o el acento si no tiene). */
@Composable
fun goalColor(argb: Int): Color = if (argb != 0) Color(argb) else MaterialTheme.colorScheme.primary

// Colores de estado: siempre van con emoji + texto, nunca solos.
val StatusGood = Color(0xFF46C46E)
val StatusWarn = Color(0xFFFF9F43)
val StatusBad = Color(0xFFFF6B6B)

/** Línea de estado de una meta: texto + color. */
@Composable
fun goalStatusLine(g: GoalWithMovements): Pair<String, Color> {
    val today = LocalDate.now().toEpochDay()
    val c = g.goal.currency
    val weekly = SavingsMath.requiredPer(g.remainingCents, today, g.goal.deadline, SavingsMath.Period.WEEK)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return when (SavingsMath.status(g, today)) {
        SavingsMath.Status.REACHED -> "🎉 ¡Meta cumplida!" to StatusGood
        SavingsMath.Status.ON_TRACK -> "✅ Vas a tiempo · ${Money.format(weekly ?: 0, c)}/semana" to StatusGood
        SavingsMath.Status.BEHIND -> "⚠️ Vas atrasado · necesitas ${Money.format(weekly ?: 0, c)}/semana" to StatusWarn
        SavingsMath.Status.OVERDUE -> "⏰ La fecha límite ya pasó" to StatusBad
        SavingsMath.Status.NOT_STARTED -> "🚀 Empieza: ${Money.format(weekly ?: 0, c)}/semana" to muted
        SavingsMath.Status.NO_DEADLINE -> {
            if (!g.hasTarget) "🐷 Alcancía" to muted
            else {
                val date = SavingsMath.projectedDate(g.remainingCents, SavingsMath.dailyPace(g.movements, today), today)
                (if (date != null) "📈 A tu ritmo: lista el ${formatEpochDay(date)}" else "Sin fecha límite") to muted
            }
        }
    }
}

/** Consejos que rotan cada día. */
private val TIPS = listOf(
    "Págate primero: separa tu ahorro apenas recibas dinero, no con lo que sobre al final.",
    "Regla 50/30/20: 50 % necesidades, 30 % gustos, 20 % ahorro. Ajústala a tu realidad de estudiante.",
    "Antes de comprar tecnología, revisa si un equipo reacondicionado o de la generación anterior te sirve igual.",
    "Un fondo de emergencia evita que una urgencia se convierta en deuda.",
    "Si tu negocio deja ganancias, separa un porcentaje fijo para reinvertir antes de gastarlas.",
    "Un monto pequeño cada semana le gana a uno grande de vez en cuando: la constancia es la clave.",
    "Muchas certificaciones y cursos tienen descuento para estudiantes: pregunta antes de pagar.",
    "Antes de una compra grande, espera 48 horas. Si aún la quieres, adelante.",
)

// ------------------------------------------------------------------ Pantalla

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsScreen(
    vm: SavingsViewModel,
    onOpenGoal: (Long) -> Unit,
    onAdd: (templateIndex: Int) -> Unit,
    onLock: () -> Unit,
) {
    val goals by vm.goals.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val userName by vm.settings.userName.collectAsStateWithLifecycle()
    val firstName = userName.trim().substringBefore(' ')
    var showReminder by remember { mutableStateOf(false) }
    var depositFor by remember { mutableStateOf<GoalWithMovements?>(null) }
    var reminderOn by remember { mutableStateOf(vm.settings.reminderEnabled) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("🐷 Ahorros", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showReminder = true }) {
                        Icon(if (reminderOn) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone, "Recordatorio")
                    }
                    IconButton(onClick = onLock) { Icon(Icons.Default.Lock, "Bloquear") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAdd(-1) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Nueva meta") },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item { SavingsHeader(summary, firstName) }
            if (summary.monthly.any { it.second > 0 }) {
                item { MonthlyChartCard(summary) }
            }
            item { TipCard() }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(GoalTab.entries) { t ->
                        val count = when (t) {
                            GoalTab.ACTIVE -> summary.activeGoals
                            GoalTab.COMPLETED -> summary.completedGoals
                            GoalTab.ARCHIVED -> null
                        }
                        FilterChip(
                            selected = tab == t, onClick = { vm.tab.value = t },
                            label = { Text(if (count != null && count > 0) "${t.label} ($count)" else t.label) },
                        )
                    }
                }
            }
            if (goals.isEmpty()) {
                item { SavingsEmptyState(tab, firstName, onTemplate = onAdd) }
            } else {
                items(goals, key = { it.goal.id }) { g ->
                    GoalCard(g, onClick = { onOpenGoal(g.goal.id) }, onQuickAdd = { depositFor = g })
                }
            }
        }
    }

    depositFor?.let { g ->
        MovementDialog(g, deposit = true, onDismiss = { depositFor = null }) { cents, note, date ->
            vm.addMovement(g, cents, note, date); depositFor = null
        }
    }
    if (showReminder) ReminderDialog(vm, onDismiss = { showReminder = false; reminderOn = vm.settings.reminderEnabled })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SavingsHeader(summary: SavingsSummary, firstName: String) {
    val accent = MaterialTheme.colorScheme.primary
    Card(
        colors = CardDefaults.cardColors(
            containerColor = accent.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (firstName.isNotEmpty()) "$firstName, llevas ahorrado" else "Llevas ahorrado",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.totals.isEmpty()) {
                Text("C$ 0", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            } else {
                summary.totals.entries.sortedByDescending { it.value }.forEachIndexed { i, (cur, cents) ->
                    Text(
                        Money.format(cents, cur),
                        style = if (i == 0) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Gap(10)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderPill("🎯 ${summary.activeGoals} en progreso")
                if (summary.completedGoals > 0) HeaderPill("🏆 ${summary.completedGoals} cumplidas")
                HeaderPill(
                    if (summary.streakWeeks > 0) "🔥 ${summary.streakWeeks} ${if (summary.streakWeeks == 1) "semana" else "semanas"}"
                    else "🔥 Sin racha"
                )
            }
        }
    }
}

@Composable
private fun HeaderPill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/**
 * Gráfica de barras: cuánto depositaste cada mes (una sola serie, así que no
 * lleva leyenda: el título la nombra). Barras delgadas con la punta redondeada
 * y la base recta sobre el eje. Toca una barra para ver su valor; por defecto
 * se muestra el mes actual.
 */
@Composable
internal fun MonthlyChartCard(summary: SavingsSummary) {
    val data = summary.monthly
    var selected by remember(data) { mutableIntStateOf(data.lastIndex) }
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val baseline = MaterialTheme.colorScheme.outline
    val max = (data.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Depositado por mes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val (month, cents) = data[selected]
            Text(
                "${month.month.getDisplayName(TextStyle.FULL, es).replaceFirstChar { it.uppercase() }} ${month.year}: " +
                    Money.format(cents, summary.monthlyCurrency),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
            Gap(12)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .pointerInput(data) {
                        detectTapGestures { pos ->
                            // Toda la columna del mes es zona táctil (más grande que la barra).
                            val slot = size.width / data.size
                            selected = (pos.x / slot).toInt().coerceIn(0, data.lastIndex)
                        }
                    },
            ) {
                val slot = size.width / data.size
                val barW = slot * 0.5f
                val r = 4.dp.toPx()
                data.forEachIndexed { i, (_, v) ->
                    if (v <= 0) return@forEachIndexed
                    val h = (v.toFloat() / max) * (size.height - r)
                    val left = i * slot + (slot - barW) / 2
                    val top = size.height - h
                    val color = if (i == selected) accent else accent.copy(alpha = 0.45f)
                    // Punta redondeada arriba, base recta abajo.
                    val path = Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = left, top = top, right = left + barW, bottom = size.height,
                                topLeftCornerRadius = CornerRadius(r), topRightCornerRadius = CornerRadius(r),
                                bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero,
                            )
                        )
                    }
                    drawPath(path, color)
                }
                drawLine(baseline, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            Gap(6)
            Row(Modifier.fillMaxWidth()) {
                data.forEachIndexed { i, (m, _) ->
                    Text(
                        m.month.getDisplayName(TextStyle.SHORT, es).removeSuffix("."),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (i == selected) MaterialTheme.colorScheme.onSurface else muted,
                        fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TipCard() {
    val tip = TIPS[(LocalDate.now().dayOfYear) % TIPS.size]
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text("💡", fontSize = 18.sp)
        HGap(10)
        Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun GoalCard(g: GoalWithMovements, onClick: () -> Unit, onQuickAdd: () -> Unit) {
    val color = goalColor(g.goal.color)
    val (status, statusColor) = goalStatusLine(g)
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).background(color.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(g.goal.emoji, fontSize = 22.sp) }
                HGap(12)
                Column(Modifier.weight(1f)) {
                    Text(g.goal.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (g.hasTarget) "${Money.format(g.balanceCents, g.goal.currency)} de ${Money.format(g.goal.targetCents!!, g.goal.currency)}"
                        else Money.format(g.balanceCents, g.goal.currency),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (g.hasTarget) {
                    Text("${(g.progress * 100).toInt()}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    HGap(8)
                }
                if (!g.isReached && !g.goal.archived) {
                    FilledTonalIconButton(onClick = onQuickAdd, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Add, "Depositar", modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (g.hasTarget) {
                Gap(10)
                LinearProgressIndicator(
                    progress = { g.progress },
                    color = color,
                    trackColor = color.copy(alpha = 0.18f),
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
            Gap(8)
            Text(status, style = MaterialTheme.typography.labelMedium, color = statusColor)
            g.goal.deadline?.let { d ->
                if (!g.isReached) {
                    val days = d - LocalDate.now().toEpochDay()
                    if (days >= 0) {
                        Text(
                            "📅 ${formatEpochDay(d)} · ${if (days == 0L) "hoy" else "faltan $days días"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavingsEmptyState(tab: GoalTab, firstName: String, onTemplate: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        when (tab) {
            GoalTab.ACTIVE -> {
                Text("🎯", fontSize = 48.sp)
                Gap()
                Text(
                    if (firstName.isNotEmpty()) "$firstName, ¿para qué quieres ahorrar?" else "¿Para qué quieres ahorrar?",
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                )
                Gap(4)
                Text(
                    "Ideas pensadas para ti. Toca una para empezar:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Gap(12)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GOAL_TEMPLATES.forEachIndexed { i, t ->
                        androidx.compose.material3.AssistChip(onClick = { onTemplate(i) }, label = { Text("${t.emoji} ${t.name}") })
                    }
                }
            }
            GoalTab.COMPLETED -> {
                Text("🏆", fontSize = 48.sp); Gap()
                Text("Aquí aparecerán tus metas cumplidas", style = MaterialTheme.typography.titleMedium)
            }
            GoalTab.ARCHIVED -> {
                Text("🗄️", fontSize = 48.sp); Gap()
                Text("No hay metas archivadas", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ------------------------------------------------------------- Recordatorio

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderDialog(vm: SavingsViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(vm.settings.reminderEnabled) }
    var day by remember { mutableIntStateOf(vm.settings.reminderDay) }

    fun apply(on: Boolean, d: Int) {
        vm.settings.reminderEnabled = on
        vm.settings.reminderDay = d
        if (on) SavingsReminder.schedule(context, d) else SavingsReminder.cancel(context)
    }

    // Android 13+ pide permiso para mostrar notificaciones.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { enabled = true; apply(true, day) }
        else Toast.makeText(context, "Sin permiso de notificaciones no se puede recordar", Toast.LENGTH_LONG).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🔔", fontSize = 28.sp) },
        title = { Text("Recordatorio semanal") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Avisarme cada semana", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { on ->
                        if (on && !SavingsReminder.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            enabled = on; apply(on, day)
                        }
                    })
                }
                Gap()
                Text("Día (a las 7:00 p. m.)", style = MaterialTheme.typography.labelLarge)
                Gap(6)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SavingsReminder.DAY_LABELS.forEachIndexed { i, label ->
                        FilterChip(
                            selected = day == i + 1,
                            enabled = enabled,
                            onClick = { day = i + 1; apply(enabled, day) },
                            label = { Text(label) },
                        )
                    }
                }
                Gap()
                Text(
                    "La notificación no muestra montos ni nombres de metas, por privacidad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo") } },
    )
}
