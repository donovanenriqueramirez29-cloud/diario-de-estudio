package com.boveda.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.data.Category
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.security.ClipboardHelper
import com.boveda.app.ui.Filter
import com.boveda.app.ui.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: VaultViewModel,
    onOpenItem: (Item) -> Unit,
    onAdd: (ItemType) -> Unit,
    onCategories: () -> Unit,
    onSettings: () -> Unit,
    onLock: () -> Unit,
) {
    val items by vm.items.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val userName by vm.settings.userName.collectAsStateWithLifecycle()
    val compact by vm.settings.compact.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var menuOpen by remember { mutableStateOf(false) }
    var addMenuOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("🔐 Bóveda", fontWeight = FontWeight.Bold)
                        if (userName.isNotBlank()) {
                            Text(
                                "Hola, ${userName.trim()} 👋", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onLock) { Icon(Icons.Default.Lock, "Bloquear") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Más") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("📂  Categorías") }, onClick = { menuOpen = false; onCategories() })
                            DropdownMenuItem(text = { Text("⚙️  Ajustes y respaldo") }, onClick = { menuOpen = false; onSettings() })
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            Box {
                ExtendedFloatingActionButton(
                    onClick = { addMenuOpen = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Agregar") },
                )
                DropdownMenu(expanded = addMenuOpen, onDismissRequest = { addMenuOpen = false }) {
                    ItemType.entries.forEach { type ->
                        DropdownMenuItem(
                            text = { Text("${type.emoji}  ${type.label}") },
                            onClick = { addMenuOpen = false; onAdd(type) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("Buscar títulos, links, usuarios…") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Default.Clear, "Borrar") }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )

            FilterRow(filter, categories) { vm.filter.value = it }

            if (items.isEmpty()) {
                EmptyState(hasFilter = query.isNotEmpty() || filter != Filter.All)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        ItemCard(
                            item = item,
                            category = item.categoryId?.let { categoryById[it] },
                            onClick = { onOpenItem(item) },
                            onToggleFavorite = { vm.toggleFavorite(item) },
                            context = context,
                            compact = compact,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(selected: Filter, categories: List<Category>, onSelect: (Filter) -> Unit) {
    val fixed = listOf(
        Filter.All to "Todo",
        Filter.Favorites to "⭐ Favoritos",
        Filter.ByType(ItemType.LINK) to "🔗 Links",
        Filter.ByType(ItemType.PASSWORD) to "🔑 Contraseñas",
        Filter.ByType(ItemType.NOTE) to "📝 Notas",
    )
    val all = fixed + categories.map { Filter.ByCategory(it.id) to "${it.emoji} ${it.name}" }
    val colorOf = categories.associate { it.id to it.color }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(all) { (f, label) ->
            // Las categorías con color pintan su chip con ese color al seleccionarlas.
            val catColor = (f as? Filter.ByCategory)?.let { colorOf[it.categoryId] }?.takeIf { it != 0 }?.let { Color(it) }
            FilterChip(
                selected = f == selected,
                onClick = { onSelect(if (f == selected) Filter.All else f) },
                label = { Text(label) },
                colors = if (catColor != null) FilterChipDefaults.filterChipColors(
                    selectedContainerColor = catColor.copy(alpha = 0.3f),
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                ) else FilterChipDefaults.filterChipColors(),
            )
        }
    }
}

@Composable
private fun ItemCard(
    item: Item,
    category: Category?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    context: Context,
    compact: Boolean,
) {
    // Color de la categoría (o el acento de la app si no tiene).
    val tint = category?.color?.takeIf { it != 0 }?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(if (compact) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val boxSize = if (compact) 34.dp else 44.dp
            Box(
                Modifier.size(boxSize).background(tint.copy(alpha = 0.22f), RoundedCornerShape(if (compact) 9.dp else 12.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(item.type.emoji, fontSize = if (compact) 16.sp else 20.sp) }
            HGap(12)
            Column(Modifier.weight(1f)) {
                Text(item.title.ifBlank { "(sin título)" }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val subtitle = when (item.type) {
                    ItemType.LINK -> item.url
                    ItemType.PASSWORD -> item.username.ifBlank { item.url }
                    ItemType.NOTE -> item.notes.replace('\n', ' ')
                }
                if (subtitle.isNotBlank() && !compact) {
                    Text(
                        subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (category != null) {
                    Text(
                        "${category.emoji} ${category.name}", style = MaterialTheme.typography.labelSmall,
                        color = tint,
                    )
                }
            }
            // Acción rápida según el tipo
            when (item.type) {
                ItemType.LINK -> if (item.url.isNotBlank()) TextButton(onClick = { openUrl(context, item.url) }) { Text("Abrir") }
                ItemType.PASSWORD -> if (item.password.isNotEmpty()) TextButton(onClick = {
                    ClipboardHelper.copy(context, "Contraseña", item.password, sensitive = true)
                    Toast.makeText(context, "Contraseña copiada (se borra en 30 s)", Toast.LENGTH_SHORT).show()
                }) { Text("Copiar") }
                ItemType.NOTE -> {}
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    Icons.Default.Star, "Favorito",
                    tint = if (item.favorite) Color(0xFFFFC53D) else MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(hasFilter: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(if (hasFilter) "🔍" else "📭", fontSize = 48.sp)
        Gap()
        Text(
            if (hasFilter) "No hay resultados" else "Tu bóveda está vacía",
            style = MaterialTheme.typography.titleMedium,
        )
        Gap(4)
        Text(
            if (hasFilter) "Prueba con otra búsqueda o filtro."
            else "Toca «Agregar», o comparte un link desde Chrome o YouTube hacia Bóveda.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Abre un link en el navegador (la app NO tiene permiso de internet: delega al navegador). */
fun openUrl(context: Context, raw: String) {
    val url = if (raw.contains("://")) raw.trim() else "https://${raw.trim()}"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo abrir el link", Toast.LENGTH_SHORT).show()
    }
}

