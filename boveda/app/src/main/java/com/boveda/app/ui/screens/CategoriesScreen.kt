package com.boveda.app.ui.screens

import com.boveda.app.ui.components.AppTopBar
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.AccentPill
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.CATEGORY_COLORS
import com.boveda.app.data.CATEGORY_EMOJIS
import com.boveda.app.data.Category
import com.boveda.app.ui.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(vm: VaultViewModel, onBack: () -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Category?>(null) }   // categoría que se edita
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text("Categorías") },
                navigationIcon = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", onBack) },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) { Icon(Icons.Default.Add, "Nueva categoría") }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories, key = { it.id }) { c ->
                val color = c.color.takeIf { it != 0 }?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                Card(
                    onClick = { editing = c },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).background(color.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text(c.emoji, fontSize = 22.sp) }
                        HGap(14)
                        Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Box(Modifier.size(12.dp).background(color, RoundedCornerShape(6.dp)))
                        IconButton(onClick = { editing = c }) { Icon(Icons.Default.Edit, "Editar") }
                        IconButton(onClick = { deleting = c }) { Icon(Icons.Default.Delete, "Borrar") }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        CategoryDialog(
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { name, emoji, color ->
                val e = editing
                if (e == null) vm.addCategory(name, emoji, color)
                else vm.updateCategory(e.copy(name = name, emoji = emoji, color = color))
                creating = false; editing = null
            },
        )
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Borrar «${c.name}»?") },
            text = { Text("Los elementos de esta categoría NO se borran: quedan como «Sin categoría».") },
            confirmButton = {
                TextButton(onClick = { vm.deleteCategory(c); deleting = null }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(initial: Category?, onDismiss: () -> Unit, onSave: (String, String, Int) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "📁") }
    var color by remember { mutableStateOf(initial?.color?.takeIf { it != 0 } ?: CATEGORY_COLORS.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva categoría" else "Editar categoría") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Vista previa
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).background(Color(color).copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text(emoji, fontSize = 24.sp) }
                    HGap(12)
                    OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true)
                }
                Gap(16)
                Text("Color", style = MaterialTheme.typography.labelLarge)
                Gap(8)
                ColorSwatches(CATEGORY_COLORS, color) { color = it }
                Gap(16)
                Text("Emoji", style = MaterialTheme.typography.labelLarge)
                Gap(8)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CATEGORY_EMOJIS.forEach { e ->
                        val selected = e == emoji
                        Box(
                            Modifier
                                .size(40.dp)
                                .background(
                                    if (selected) Color(color).copy(alpha = 0.3f) else Color.Transparent,
                                    RoundedCornerShape(10.dp),
                                )
                                .border(
                                    if (selected) 2.dp else 0.dp,
                                    if (selected) Color(color) else Color.Transparent,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 20.sp) }
                    }
                }
                Gap(12)
                OutlinedTextField(
                    emoji, { emoji = it.take(8) },
                    label = { Text("…o escribe cualquier emoji") },
                    singleLine = true, modifier = Modifier.width(220.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), emoji.ifBlank { "📁" }, color) }, enabled = name.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
