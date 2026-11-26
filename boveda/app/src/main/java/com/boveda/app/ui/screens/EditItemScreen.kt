package com.boveda.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.security.ClipboardHelper
import com.boveda.app.security.PasswordGenerator
import com.boveda.app.ui.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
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
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var favorite by remember { mutableStateOf(false) }

    var showGenerator by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(itemId) {
        if (itemId != 0L) {
            vm.getItem(itemId)?.let { it ->
                original = it
                type = it.type; title = it.title; url = it.url; username = it.username
                password = it.password; notes = it.notes; categoryId = it.categoryId; favorite = it.favorite
            }
        } else if (fromShare) {
            vm.consumeShare()?.let { title = it.title; url = it.url }
        }
        loaded = true
    }

    val canSave = loaded && title.isNotBlank()
    fun save() {
        val base = original ?: Item(type = type, title = "")
        vm.save(
            base.copy(
                type = type, title = title.trim(), url = url.trim(), username = username.trim(),
                password = password, notes = notes, categoryId = categoryId, favorite = favorite,
            )
        )
        onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (original == null) "Nuevo" else "Editar") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    if (original != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Borrar") }
                    IconButton(onClick = ::save, enabled = canSave) { Icon(Icons.Default.Check, "Guardar") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ItemType.entries.forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = type == t,
                        onClick = { type = t },
                        shape = SegmentedButtonDefaults.itemShape(i, ItemType.entries.size),
                        label = { Text("${t.emoji} ${t.label}") },
                    )
                }
            }
            Gap(16)

            OutlinedTextField(
                title, { title = it },
                label = { Text(if (type == ItemType.PASSWORD) "Sitio o servicio (ej. GitHub)" else "Título") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Gap()
            CategoryPicker(categories.map { it.id to "${it.emoji} ${it.name}" }, categoryId) { categoryId = it }
            Gap()

            if (type == ItemType.LINK || type == ItemType.PASSWORD) {
                OutlinedTextField(
                    url, { url = it },
                    label = { Text(if (type == ItemType.LINK) "URL" else "URL del sitio (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    trailingIcon = {
                        if (url.isNotBlank()) TextButton(onClick = { openUrl(context, url) }) { Text("Abrir") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Gap()
            }

            if (type == ItemType.PASSWORD) {
                OutlinedTextField(
                    username, { username = it },
                    label = { Text("Usuario o correo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                    trailingIcon = {
                        if (username.isNotBlank()) TextButton(onClick = {
                            ClipboardHelper.copy(context, "Usuario", username, sensitive = false)
                            Toast.makeText(context, "Usuario copiado", Toast.LENGTH_SHORT).show()
                        }) { Text("Copiar") }
                    },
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
                Gap(8)
                OutlinedButton(onClick = { showGenerator = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("🎲  Generar contraseña segura")
                }
                Gap()
            }

            OutlinedTextField(
                notes, { notes = it },
                label = { Text(if (type == ItemType.NOTE) "Nota" else "Notas (opcional)") },
                minLines = if (type == ItemType.NOTE) 8 else 3,
                modifier = Modifier.fillMaxWidth().heightIn(min = if (type == ItemType.NOTE) 200.dp else 0.dp),
            )
            Gap()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⭐ Favorito", modifier = Modifier.weight(1f))
                Switch(checked = favorite, onCheckedChange = { favorite = it })
            }
            Gap(80)
        }
    }

    if (showGenerator) {
        GeneratorDialog(
            onDismiss = { showGenerator = false },
            onUse = { password = it; showGenerator = false },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar «${title}»?") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { original?.let { vm.delete(it) }; confirmDelete = false; onDone() }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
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
