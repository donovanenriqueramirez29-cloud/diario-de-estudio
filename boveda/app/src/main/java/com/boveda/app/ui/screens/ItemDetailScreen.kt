package com.boveda.app.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.data.PasswordHealth
import com.boveda.app.data.ServiceCatalog
import com.boveda.app.data.ServiceKind
import com.boveda.app.security.ClipboardHelper
import com.boveda.app.security.PasswordGenerator
import com.boveda.app.ui.VaultViewModel
import com.boveda.app.ui.components.AccentPill
import com.boveda.app.ui.components.AddChipButton
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.CollapsibleCard
import com.boveda.app.ui.components.Fill
import com.boveda.app.ui.components.ServiceIcon
import com.boveda.app.ui.components.TagChip
import com.boveda.app.ui.components.UnderlineTabs
import com.boveda.app.ui.components.iconSpec
import com.boveda.app.ui.components.monogramColor
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private fun millisToDay(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** Color principal de un elemento: el elegido, el de la marca o el del monograma. */
@Composable
private fun itemColor(item: Item): Color =
    item.iconColor.takeIf { it != 0 }?.let { Color(it) }
        ?: ServiceCatalog.byId(item.serviceId)?.let { Color(it.color) }
        ?: if (item.type == ItemType.NOTE) MaterialTheme.colorScheme.primary else monogramColor(item.title)

@Composable
fun ItemDetailScreen(vm: VaultViewModel, itemId: Long, onEdit: () -> Unit, onBack: () -> Unit) {
    val flow = remember(itemId) { vm.observeItem(itemId) }
    val loaded by flow.collectAsState(initial = LOADING_ITEM)
    val categories by vm.categories.collectAsStateWithLifecycle()
    val everything by vm.everything.collectAsStateWithLifecycle()
    val historyFlow = remember(itemId) { vm.passwordHistory(itemId) }
    val history by historyFlow.collectAsState(initial = emptyList())

    LaunchedEffect(loaded) { if (loaded == null) onBack() }
    val item = loaded
    if (item == null || item === LOADING_ITEM) return
    ItemDetailContent(
        item = item, categories = categories, everything = everything, history = history,
        onBack = onBack, onEdit = onEdit,
        onToggleFavorite = { vm.toggleFavorite(item) },
        onSave = { vm.save(it) },
        onDelete = { vm.delete(item); onBack() },
    )
}

/**
 * Dibujo del detalle. No conoce al ViewModel: recibe los datos y avisa con
 * funciones (onSave, onDelete...). Así se puede previsualizar y probar solo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailContent(
    item: Item,
    categories: List<com.boveda.app.data.Category>,
    everything: List<Item>,
    history: List<com.boveda.app.data.PasswordHistory>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSave: (Item) -> Unit,
    onDelete: () -> Unit,
    initialTab: Int = 0,
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(initialTab) }
    var textScale by remember { mutableFloatStateOf(1f) }
    var menu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val color = itemColor(item)
    val category = categories.firstOrNull { it.id == item.categoryId }
    val kind = ServiceKind.entries.firstOrNull { it.name == item.serviceKind }

    fun copy(label: String, value: String, sensitive: Boolean) {
        ClipboardHelper.copy(context, label, value, sensitive)
        Toast.makeText(context, if (sensitive) "$label copiada (se borra en 30 s)" else "$label copiado", Toast.LENGTH_SHORT).show()
    }

    val tabs = when (item.type) {
        ItemType.PASSWORD -> listOf("Datos", "Notas", "Seguridad", "Historial")
        ItemType.LINK -> listOf("Datos", "Notas")
        ItemType.NOTE -> emptyList()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
        // ================================================================ Header
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            val bg = MaterialTheme.colorScheme.background
            val image = remember(item.iconImage) {
                item.iconImage?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
            }
            if (image != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Tu imagen, difuminada, como fondo.
                Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().blur(28.dp))
            } else {
                Box(Modifier.matchParentSize().background(color.copy(alpha = 0.55f)))
            }
            // Desvanecido hacia el fondo de la pantalla.
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, bg.copy(alpha = 0.6f), bg))))

            Row(
                Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onBack, translucent = true)
                Fill()
                CircleIconButton(Icons.Outlined.TextFields, "Tamaño de texto", {
                    textScale = when (textScale) { 1f -> 1.2f; 1.2f -> 1.4f; else -> 1f }
                }, translucent = true)
                Box {
                    CircleIconButton(Icons.Outlined.MoreHoriz, "Más opciones", { menu = true }, translucent = true)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Editar") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(
                            text = { Text(if (item.favorite) "Quitar de favoritos" else "Marcar favorito") },
                            leadingIcon = { Icon(Icons.Outlined.Star, null) },
                            onClick = { menu = false; onToggleFavorite() },
                        )
                        DropdownMenuItem(text = { Text("Borrar") }, leadingIcon = { Icon(Icons.Outlined.Delete, null) }, onClick = { menu = false; confirmDelete = true })
                    }
                }
                // Acción principal en forma de píldora
                when (item.type) {
                    ItemType.PASSWORD -> AccentPill("Copiar", { copy("Contraseña", item.password, true) }, Icons.Outlined.ContentCopy)
                    ItemType.LINK -> AccentPill("Abrir", { openUrl(context, item.url) }, Icons.Outlined.OpenInNew)
                    ItemType.NOTE -> AccentPill("Compartir", {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${item.title}\n\n${item.notes}")
                        context.startActivity(Intent.createChooser(send, "Compartir nota"))
                    }, Icons.Outlined.Share)
                }
            }
            Box(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 4.dp)) {
                ServiceIcon(item.iconSpec(), size = 76.dp)
            }
        }

        Column(Modifier.widthIn(max = 720.dp).padding(horizontal = 24.dp)) {
            Gap(12)
            // ---- Título grande
            Text(item.title.ifBlank { "(sin título)" }, style = MaterialTheme.typography.headlineMedium, maxLines = 3)
            // ---- Fuente: ícono + dominio
            val source = when (item.type) {
                ItemType.NOTE -> "Nota · ${formatEpochDay(millisToDay(item.updatedAt))}"
                else -> ServiceCatalog.domainOf(item.url).ifBlank { ServiceCatalog.byId(item.serviceId)?.name ?: kind?.label ?: item.type.label }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                ServiceIcon(item.iconSpec(), size = 20.dp)
                HGap(8)
                Text(source, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            // ---- Etiquetas
            Gap(14)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kind != null) TagChip(kind.label, leading = kind.emoji)
                if (category != null) TagChip(category.name, leading = category.emoji, onRemove = { onSave(item.copy(categoryId = null)) })
                if (item.favorite) TagChip("Favorito", leading = "⭐", onRemove = { onToggleFavorite() })
                Box {
                    AddChipButton { addMenu = true }
                    DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                        if (!item.favorite) DropdownMenuItem(text = { Text("⭐  Favorito") }, onClick = { addMenu = false; onToggleFavorite() })
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text("${c.emoji}  ${c.name}") }, onClick = { addMenu = false; onSave(item.copy(categoryId = c.id)) })
                        }
                    }
                }
            }
            Gap(12)
        }

        // ---- Pestañas
        if (tabs.isNotEmpty()) UnderlineTabs(tabs, tab, { tab = it })

        Column(Modifier.widthIn(max = 720.dp).padding(horizontal = 20.dp, vertical = 16.dp)) {
            val body = MaterialTheme.typography.bodyLarge.let { it.copy(fontSize = it.fontSize * textScale, lineHeight = it.lineHeight * textScale) }
            when (if (item.type == ItemType.NOTE) "Notas" else tabs.getOrElse(tab) { "Datos" }) {
                "Datos" -> CollapsibleCard(if (item.type == ItemType.PASSWORD) "Credenciales" else "Enlace") {
                    if (item.type == ItemType.PASSWORD) {
                        if (item.username.isNotBlank()) DataRow("Usuario o correo", item.username, body, onCopy = { copy("Usuario", item.username, false) })
                        if (item.password.isNotEmpty()) DataRow("Contraseña", item.password, body, secret = true, onCopy = { copy("Contraseña", item.password, true) })
                    }
                    if (item.url.isNotBlank()) DataRow("Sitio", item.url, body, onCopy = { copy("Link", item.url, false) }, onOpen = { openUrl(context, item.url) })
                    if (item.recoveryCodes.isNotBlank()) DataRow("Códigos de respaldo (2FA)", item.recoveryCodes, body, secret = true, mono = true, onCopy = { copy("Códigos", item.recoveryCodes, true) })
                    if (item.type == ItemType.PASSWORD && item.username.isBlank() && item.password.isEmpty() && item.url.isBlank()) {
                        Text("Sin datos todavía.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                "Notas" -> NotesCard(item.notes, body, onEdit)
                "Seguridad" -> SecurityTab(item, everything, onEdit)
                "Historial" -> HistoryTab(history, item, body) { copy("Contraseña", it, true) }
            }
            Gap(40)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar «${item.title}»?") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

private val LOADING_ITEM = Item(id = -1, type = ItemType.NOTE, title = "")

/** Una fila de dato con copiar, abrir y (si es secreto) mostrar/ocultar. */
@Composable
private fun DataRow(
    label: String,
    value: String,
    style: androidx.compose.ui.text.TextStyle,
    secret: Boolean = false,
    mono: Boolean = false,
    onCopy: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(!secret) }
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (visible) value else "•".repeat(value.length.coerceIn(8, 16)),
                style = style.copy(fontFamily = if (mono || (secret && visible)) FontFamily.Monospace else style.fontFamily),
                modifier = Modifier.weight(1f),
            )
            if (secret) IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (visible) "Ocultar" else "Mostrar")
            }
            if (onOpen != null) IconButton(onClick = onOpen) { Icon(Icons.Outlined.OpenInNew, "Abrir") }
            IconButton(onClick = onCopy) { Icon(Icons.Outlined.ContentCopy, "Copiar") }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Notas con botón de "escuchar" (lectura en voz alta, sin internet, con el motor de voz de Android). */
@Composable
private fun NotesCard(notes: String, style: androidx.compose.ui.text.TextStyle, onEdit: () -> Unit) {
    val context = LocalContext.current
    var speaking by remember { mutableStateOf(false) }
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) engine?.language = Locale("es") }
        // Cuando termina de leer, el botón vuelve a "escuchar".
        engine.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { speaking = false }
            @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) { speaking = false }
        })
        tts.value = engine
        onDispose { engine.stop(); engine.shutdown() }
    }
    CollapsibleCard(
        "Notas",
        action = {
            if (notes.isNotBlank()) CircleIconButton(
                if (speaking) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                if (speaking) "Detener" else "Escuchar",
                {
                    val t = tts.value ?: return@CircleIconButton
                    if (speaking) { t.stop(); speaking = false }
                    else { t.speak(notes, TextToSpeech.QUEUE_FLUSH, null, "nota"); speaking = true }
                },
                size = 40.dp,
            )
        },
    ) {
        if (notes.isBlank()) {
            Text("Sin notas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onEdit) { Text("Agregar notas") }
        } else {
            // Cada línea como viñeta, con buen interlineado.
            notes.lines().filter { it.isNotBlank() }.forEach { line ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    Text("•", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HGap(10)
                    Text(line.trim().removePrefix("-").removePrefix("•").trim(), style = style)
                }
            }
        }
    }
}

@Composable
private fun SecurityTab(item: Item, everything: List<Item>, onEdit: () -> Unit) {
    val now = System.currentTimeMillis()
    val age = PasswordHealth.ageDays(item, now)
    val shared = PasswordHealth.sharedWith(item, everything)
    val strength = PasswordGenerator.strength(item.password)
    val warn = Color(0xFFFF7A45)
    val good = Color(0xFF34A853)

    CollapsibleCard("Fuerza") {
        StrengthBar(item.password)
        Gap(6)
        Text(
            if (strength <= 1) "⚠️ Es fácil de adivinar. Usa 14+ caracteres mezclando letras, números y símbolos."
            else if (strength == 2) "Aceptable, pero podría ser más larga."
            else "✅ Buena contraseña.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (strength <= 1) warn else MaterialTheme.colorScheme.onSurface,
        )
    }
    Gap(12)
    CollapsibleCard("Reutilización") {
        if (shared.isEmpty()) Text("✅ No la usas en ninguna otra cuenta.", color = good)
        else {
            Text("⚠️ También la usas en:", color = warn, style = MaterialTheme.typography.bodyMedium)
            shared.forEach { Text("• ${it.title}", style = MaterialTheme.typography.bodyLarge) }
            Gap(4)
            Text("Si una de esas cuentas se filtra, las demás quedan expuestas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Gap(12)
    CollapsibleCard("Antigüedad") {
        Text(
            (if (item.passwordChangedAt != null) "Cambiada hace " else "Guardada hace ") + "$age ${if (age == 1L) "día" else "días"}",
            style = MaterialTheme.typography.bodyLarge,
        )
        if (age > PasswordHealth.OLD_DAYS) Text("⚠️ Tiene más de un año: considera cambiarla.", color = warn)
    }
    Gap(16)
    OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text("🎲  Cambiar o generar una nueva") }
}

@Composable
private fun HistoryTab(history: List<com.boveda.app.data.PasswordHistory>, item: Item, style: androidx.compose.ui.text.TextStyle, onCopy: (String) -> Unit) {
    CollapsibleCard("Contraseñas anteriores") {
        if (history.isEmpty()) {
            Text("Todavía no la has cambiado. Cuando lo hagas, la anterior quedará guardada aquí.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            history.forEach { h ->
                var visible by remember(h.id) { mutableStateOf(false) }
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (visible) h.password else "••••••••••", style = style.copy(fontFamily = FontFamily.Monospace))
                        Text(
                            "Usada hasta el ${formatEpochDay(millisToDay(h.changedAt))}",
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { visible = !visible }) { Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, null) }
                    IconButton(onClick = { onCopy(h.password) }) { Icon(Icons.Outlined.ContentCopy, "Copiar") }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
    Gap(12)
    CollapsibleCard("Fechas", initiallyExpanded = false) {
        Text("Creada: ${formatEpochDay(millisToDay(item.createdAt))}", style = MaterialTheme.typography.bodyMedium)
        Text("Última edición: ${formatEpochDay(millisToDay(item.updatedAt))}", style = MaterialTheme.typography.bodyMedium)
        item.passwordChangedAt?.let { Text("Contraseña cambiada: ${formatEpochDay(millisToDay(it))}", style = MaterialTheme.typography.bodyMedium) }
    }
}
