package com.boveda.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.CATEGORY_COLORS
import com.boveda.app.data.CATEGORY_EMOJIS
import com.boveda.app.data.GOAL_EMOJIS
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.data.Service
import com.boveda.app.data.ServiceCatalog
import com.boveda.app.data.ServiceKind
import com.boveda.app.security.ClipboardHelper
import com.boveda.app.security.PasswordGenerator
import com.boveda.app.ui.VaultViewModel
import com.boveda.app.ui.components.AccentPill
import com.boveda.app.ui.components.AppCard
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.FloatingTopBar
import com.boveda.app.ui.components.IconSpec
import com.boveda.app.ui.components.OutlinePill
import com.boveda.app.ui.components.SearchPill
import com.boveda.app.ui.components.SectionLabel
import com.boveda.app.ui.components.SegmentedTabs
import com.boveda.app.ui.components.ServiceIcon
import com.boveda.app.ui.components.loadIconFromUri

private val FieldShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditItemScreen(
    vm: VaultViewModel,
    itemId: Long,
    initialType: String,
    fromShare: Boolean,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val categories by vm.categories.collectAsStateWithLifecycle()

    // Estado del formulario. Usamos remember (no rememberSaveable) a propósito:
    // así las contraseñas nunca se guardan en el "estado guardado" del sistema.
    var original by remember { mutableStateOf<Item?>(null) }
    var loaded by remember { mutableStateOf(itemId == 0L && !fromShare) }
    var type by remember { mutableStateOf(runCatching { ItemType.valueOf(initialType) }.getOrDefault(ItemType.LINK)) }
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var recoveryCodes by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var favorite by remember { mutableStateOf(false) }
    // Ícono
    var serviceId by remember { mutableStateOf("") }
    var serviceKind by remember { mutableStateOf("") }
    var iconEmoji by remember { mutableStateOf("") }
    var iconColor by remember { mutableStateOf(0) }
    var iconImage by remember { mutableStateOf<ByteArray?>(null) }
    var iconTouched by remember { mutableStateOf(false) }

    var showGenerator by remember { mutableStateOf(false) }
    var showServices by remember { mutableStateOf(false) }
    var showEmojis by remember { mutableStateOf(false) }

    LaunchedEffect(itemId) {
        if (itemId != 0L) {
            vm.getItem(itemId)?.let {
                original = it
                type = it.type; title = it.title; url = it.url; username = it.username
                password = it.password; notes = it.notes; categoryId = it.categoryId; favorite = it.favorite
                recoveryCodes = it.recoveryCodes; serviceId = it.serviceId; serviceKind = it.serviceKind
                iconEmoji = it.iconEmoji; iconColor = it.iconColor; iconImage = it.iconImage
                iconTouched = it.serviceId.isNotEmpty() || it.iconEmoji.isNotEmpty() || it.iconImage != null
            }
        } else if (fromShare) {
            vm.consumeShare()?.let { title = it.title; url = it.url }
        }
        loaded = true
    }

    // Selector de fotos del sistema: no necesita permisos.
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        vm.setSuspendAutoLock(false)
        if (uri != null) {
            val bytes = loadIconFromUri(context, uri)
            if (bytes != null) { iconImage = bytes; iconEmoji = ""; iconTouched = true }
            else Toast.makeText(context, "No se pudo leer esa imagen", Toast.LENGTH_SHORT).show()
        }
    }

    fun applyService(s: Service) {
        serviceId = s.id; serviceKind = s.kind.name; iconEmoji = ""; iconImage = null; iconColor = 0; iconTouched = true
        if (title.isBlank()) title = s.name
        if (url.isBlank() && s.domains.first().contains('.')) url = "https://${s.domains.first()}"
    }

    val canSave = loaded && title.isNotBlank()
    fun save() {
        if (!canSave) { Toast.makeText(context, "Escribe un título", Toast.LENGTH_SHORT).show(); return }
        val base = original ?: Item(type = type, title = "")
        vm.save(
            base.copy(
                type = type, title = title.trim(), url = url.trim(), username = username.trim(),
                password = password, notes = notes, categoryId = categoryId, favorite = favorite,
                serviceId = serviceId, serviceKind = serviceKind, iconEmoji = iconEmoji, iconColor = iconColor,
                iconImage = iconImage, recoveryCodes = recoveryCodes.trim(),
            )
        )
        onDone()
    }

    // Sugerencia automática: "¿Es GitHub?"
    val detected = remember(url, title, serviceId) {
        if (serviceId.isNotEmpty() || type == ItemType.NOTE) null else ServiceCatalog.detect(url, title)
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FloatingTopBar(
            title = if (original == null) "Nuevo" else "Editar",
            leading = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onDone) },
            trailing = { AccentPill("Guardar", ::save, Icons.Outlined.Check) },
        )
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
            Gap(4)
            SegmentedTabs(
                ItemType.entries.map { "${it.emoji} ${it.label}" }, ItemType.entries.indexOf(type), { type = ItemType.entries[it] },
                Modifier.fillMaxWidth(),
            )

            // ---------------------------------------------------------- Ícono
            if (type != ItemType.NOTE) {
                SectionLabel("Ícono")
                AppCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ServiceIcon(
                            IconSpec(iconImage, serviceId, iconEmoji, iconColor, title, ServiceKind.entries.firstOrNull { it.name == serviceKind }, type),
                            size = 72.dp,
                        )
                        HGap(16)
                        Column(Modifier.weight(1f)) {
                            Text(
                                ServiceCatalog.byId(serviceId)?.name ?: when {
                                    iconImage != null -> "Imagen propia"
                                    iconEmoji.isNotEmpty() -> "Emoji"
                                    else -> "Inicial automática"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Elige un servicio, un emoji o una imagen de tu galería (por ejemplo, el logo de tu curso).",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (detected != null && !iconTouched) {
                        Gap(10)
                        OutlinePill("¿Es ${detected.name}? Usar su ícono", { applyService(detected) }, leading = {
                            ServiceIcon(IconSpec(serviceId = detected.id), size = 22.dp)
                        }, selected = true)
                    }
                    Gap(12)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinePill("Servicio", { showServices = true }, icon = Icons.Outlined.Apps)
                        OutlinePill("Emoji", { showEmojis = true }, icon = Icons.Outlined.EmojiEmotions)
                        OutlinePill("Imagen", {
                            vm.setSuspendAutoLock(true)
                            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }, icon = Icons.Outlined.Image)
                        if (serviceId.isNotEmpty() || iconEmoji.isNotEmpty() || iconImage != null) {
                            OutlinePill("Quitar", { serviceId = ""; iconEmoji = ""; iconImage = null; iconColor = 0 }, icon = Icons.Outlined.Delete)
                        }
                    }
                    if (iconImage == null && serviceId.isEmpty()) {
                        Gap(14)
                        Text("Color", style = MaterialTheme.typography.labelLarge)
                        Gap(6)
                        ColorSwatches(CATEGORY_COLORS, iconColor) { iconColor = it; iconTouched = true }
                    }
                }

                SectionLabel("Tipo de cuenta")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ServiceKind.entries.forEach { k ->
                        OutlinePill(k.label, { serviceKind = if (serviceKind == k.name) "" else k.name }, leading = { Text(k.emoji) }, selected = serviceKind == k.name)
                    }
                }
            }

            // ---------------------------------------------------------- Datos
            SectionLabel("Datos")
            AppCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                OutlinedTextField(
                    title, { title = it },
                    label = { Text(if (type == ItemType.PASSWORD) "Servicio, app o curso (ej. Platzi)" else "Título") },
                    singleLine = true, shape = FieldShape, modifier = Modifier.fillMaxWidth(),
                )
                Gap()
                CategoryPicker(categories.map { it.id to "${it.emoji} ${it.name}" }, categoryId) { categoryId = it }
                if (type == ItemType.LINK || type == ItemType.PASSWORD) {
                    Gap()
                    OutlinedTextField(
                        url, { url = it },
                        label = { Text(if (type == ItemType.LINK) "URL" else "Sitio web (opcional)") },
                        singleLine = true, shape = FieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                        trailingIcon = { if (url.isNotBlank()) TextButton(onClick = { openUrl(context, url) }) { Text("Abrir") } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (type == ItemType.PASSWORD) {
                    Gap()
                    OutlinedTextField(
                        username, { username = it },
                        label = { Text("Usuario o correo") },
                        singleLine = true, shape = FieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Gap()
                    PasswordField(
                        password, { password = it }, "Contraseña",
                        trailingExtra = {
                            if (password.isNotEmpty()) TextButton(onClick = {
                                ClipboardHelper.copy(context, "Contraseña", password, sensitive = true)
                                Toast.makeText(context, "Copiada (se borra en 30 s)", Toast.LENGTH_SHORT).show()
                            }) { Text("Copiar") }
                        },
                    )
                    StrengthBar(password)
                    if (original != null && original!!.password.isNotEmpty() && password != original!!.password) {
                        Text("🕘 La contraseña anterior se guardará en el historial.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Gap(8)
                    OutlinedButton(onClick = { showGenerator = true }, modifier = Modifier.fillMaxWidth()) { Text("🎲  Generar contraseña segura") }
                    Gap()
                    OutlinedTextField(
                        recoveryCodes, { recoveryCodes = it },
                        label = { Text("Códigos de respaldo 2FA (opcional)") },
                        minLines = 2, shape = FieldShape,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SectionLabel(if (type == ItemType.NOTE) "Nota" else "Notas")
            AppCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                OutlinedTextField(
                    notes, { notes = it },
                    label = { Text(if (type == ItemType.NOTE) "Escribe tu nota" else "Notas (opcional)") },
                    minLines = if (type == ItemType.NOTE) 8 else 3, shape = FieldShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = if (type == ItemType.NOTE) 200.dp else 0.dp),
                )
                Gap()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⭐ Favorito", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
            }
            Gap(60)
        }
    }

    if (showGenerator) GeneratorDialog(onDismiss = { showGenerator = false }, onUse = { password = it; showGenerator = false })
    if (showServices) ServicePicker(onDismiss = { showServices = false }) { applyService(it); showServices = false }
    if (showEmojis) EmojiPicker(iconEmoji, onDismiss = { showEmojis = false }) { iconEmoji = it; iconImage = null; serviceId = ""; iconTouched = true; showEmojis = false }
}

/** Catálogo de servicios a pantalla completa, con buscador y agrupado por tipo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServicePicker(onDismiss: () -> Unit, onPick: (Service) -> Unit) {
    var q by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
            FloatingTopBar(title = "Servicio", leading = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Cerrar", onDismiss) })
            SearchPill(q, { q = it }, "Buscar (Platzi, GitHub, YouTube…)", Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                ServiceKind.entries.forEach { kind ->
                    val list = ServiceCatalog.all.filter { it.kind == kind && (q.isBlank() || it.name.contains(q, true)) }
                    if (list.isNotEmpty()) {
                        SectionLabel(kind.label)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            list.forEach { s ->
                                Column(
                                    Modifier.width(76.dp).clickable { onPick(s) }.padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ServiceIcon(IconSpec(serviceId = s.id), size = 56.dp)
                                    Gap(4)
                                    Text(s.name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Gap(16)
                Text(
                    "Los íconos son réplicas simples (color de la marca + inicial), no los logos oficiales. " +
                        "Si quieres el logo real, usa «Imagen» y elige una captura de tu galería.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Gap(40)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmojiPicker(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var custom by remember { mutableStateOf(current) }
    val emojis = remember { (listOf("🎓", "📚", "🧑‍💻", "🛡️", "🔐", "🌐", "📱", "✉️", "🏦", "💳", "🎮", "🎬", "🎵", "📷", "💼", "🏫") + GOAL_EMOJIS + CATEGORY_EMOJIS).distinct() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emoji") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    emojis.forEach { e ->
                        Box(
                            Modifier.size(42.dp).background(
                                if (e == current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                RoundedCornerShape(12.dp),
                            ).clickable { onPick(e) },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 22.sp) }
                    }
                }
                Gap()
                OutlinedTextField(custom, { custom = it.take(8) }, label = { Text("…o escribe cualquier emoji") }, singleLine = true, shape = FieldShape)
            }
        },
        confirmButton = { TextButton(onClick = { if (custom.isNotBlank()) onPick(custom.trim()) }) { Text("Usar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPicker(options: List<Pair<Long, String>>, selected: Long?, onSelect: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = options.firstOrNull { it.first == selected }?.second ?: "Sin categoría"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = label, onValueChange = {}, readOnly = true,
            label = { Text("Categoría") },
            shape = FieldShape,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Sin categoría") }, onClick = { onSelect(null); expanded = false })
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
        }
    }
}

@Composable
private fun GeneratorDialog(onDismiss: () -> Unit, onUse: (String) -> Unit) {
    var length by remember { mutableFloatStateOf(20f) }
    var lower by remember { mutableStateOf(true) }
    var upper by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    var symbols by remember { mutableStateOf(true) }
    fun gen() = PasswordGenerator.generate(length.toInt(), lower, upper, digits, symbols)
    var generated by remember { mutableStateOf(gen()) }
    fun regenerate() { generated = gen() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generador") },
        text = {
            Column {
                Text(generated, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium)
                Gap()
                Text("Longitud: ${length.toInt()}")
                Slider(value = length, onValueChange = { length = it; regenerate() }, valueRange = 8f..64f)
                listOf(
                    Triple("Minúsculas (a-z)", lower) { v: Boolean -> lower = v },
                    Triple("Mayúsculas (A-Z)", upper) { v: Boolean -> upper = v },
                    Triple("Números (2-9)", digits) { v: Boolean -> digits = v },
                    Triple("Símbolos (!@#…)", symbols) { v: Boolean -> symbols = v },
                ).forEach { (label, checked, set) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked, onCheckedChange = { set(it); regenerate() })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onUse(generated) }) { Text("Usar") } },
        dismissButton = { TextButton(onClick = ::regenerate) { Text("🎲 Otra") } },
    )
}
