package com.boveda.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.SortOrder
import com.boveda.app.data.Category
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.data.PasswordHealth
import com.boveda.app.data.ServiceCatalog
import com.boveda.app.security.ClipboardHelper
import com.boveda.app.ui.Filter
import com.boveda.app.ui.SecurityIssue
import com.boveda.app.ui.VaultViewModel
import com.boveda.app.ui.components.AppCard
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.FloatingTopBar
import com.boveda.app.ui.components.LargeTitle
import com.boveda.app.ui.components.OutlinePill
import com.boveda.app.ui.components.SearchPill
import com.boveda.app.ui.components.ServiceIcon
import com.boveda.app.ui.components.TagChip
import com.boveda.app.ui.components.iconSpec

/** Espacio que deja libre la barra inferior flotante. */
val BottomBarSpace = 120.dp

@Composable
fun HomeScreen(
    vm: VaultViewModel,
    onOpenItem: (Item) -> Unit,
    onAdd: (ItemType) -> Unit,
    onCategories: () -> Unit,
    onSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onLock: () -> Unit = {},
) {
    val items by vm.items.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val userName by vm.settings.userName.collectAsStateWithLifecycle()
    val compact by vm.settings.compact.collectAsStateWithLifecycle()
    val sort by vm.settings.sortOrder.collectAsStateWithLifecycle()
    val health by vm.health.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var sortMenu by remember { mutableStateOf(false) }
    val showingPasswords = filter == Filter.ByType(ItemType.PASSWORD) || filter is Filter.Security

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(bottom = BottomBarSpace),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            // ---- Fila superior: categorías, orden y ajustes
            FloatingTopBar(
                leading = {
                    CircleIconButton(Icons.Outlined.Sell, "Categorías", onCategories)
                    Box {
                        OutlinePill(sort.label, { sortMenu = true }, trailingChevron = true)
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortOrder.entries.forEach { o ->
                                DropdownMenuItem(text = { Text(o.label) }, onClick = { vm.settings.setSortOrder(o); sortMenu = false })
                            }
                        }
                    }
                },
                trailing = { CircleIconButton(Icons.Outlined.Settings, "Ajustes", onSettings) },
            )
        }
        item {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                LargeTitle("Bóveda", userName.trim().takeIf { it.isNotEmpty() }?.let { "Hola, $it 👋" })
                SearchPill(query, { vm.query.value = it }, "Buscar cuentas, links, notas…", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
        }
        item { FilterPills(filter, categories) { vm.filter.value = it } }

        // ---- Revisión de seguridad (en la vista de contraseñas)
        if (showingPasswords) {
            item { SecurityCard(health, filter) { vm.filter.value = it } }
        } else if (filter == Filter.All && health.total > 0) {
            item {
                Box(Modifier.widthIn(max = 720.dp).padding(horizontal = 20.dp, vertical = 6.dp)) {
                    com.boveda.app.ui.components.HighlightRow(
                        Icons.Outlined.Shield,
                        "${health.total} ${if (health.total == 1) "contraseña necesita" else "contraseñas necesitan"} atención",
                        Color(0xFFFF7A45),
                    ) { vm.filter.value = Filter.ByType(ItemType.PASSWORD) }
                }
            }
        }

        if (items.isEmpty()) {
            item { EmptyState(hasFilter = query.isNotEmpty() || filter != Filter.All) }
        } else {
            items(items, key = { it.id }) { item ->
                Box(Modifier.widthIn(max = 720.dp).padding(horizontal = 20.dp, vertical = 6.dp)) {
                    ItemCard(
                        item = item,
                        category = item.categoryId?.let { categoryById[it] },
                        compact = compact,
                        onClick = { onOpenItem(item) },
                        onToggleFavorite = { vm.toggleFavorite(item) },
                        context = context,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FilterPills(selected: Filter, categories: List<Category>, onSelect: (Filter) -> Unit) {
    data class Opt(val f: Filter, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector?, val emoji: String? = null)
    val opts = listOf(
        Opt(Filter.All, "Todo", Icons.Outlined.Apps),
        Opt(Filter.ByType(ItemType.PASSWORD), "Contraseñas", Icons.Outlined.Key),
        Opt(Filter.ByType(ItemType.LINK), "Links", Icons.Outlined.Link),
        Opt(Filter.ByType(ItemType.NOTE), "Notas", Icons.AutoMirrored.Outlined.Notes),
        Opt(Filter.Favorites, "Favoritos", Icons.Outlined.StarOutline),
    ) + categories.map { Opt(Filter.ByCategory(it.id), it.name, null, it.emoji) }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
    ) {
        items(opts) { o ->
            val isSel = o.f == selected || (o.f == Filter.ByType(ItemType.PASSWORD) && selected is Filter.Security)
            OutlinePill(
                o.label, { onSelect(if (o.f == selected && o.f != Filter.All) Filter.All else o.f) },
                icon = o.icon, selected = isSel,
                leading = o.emoji?.let { e -> { Text(e) } },
            )
        }
    }
}

/** Tarjeta de revisión de seguridad con tres estadísticas. */
@Composable
internal fun SecurityCard(health: PasswordHealth.Report, filter: Filter, onSelect: (Filter) -> Unit) {
    AppCard(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Shield, null, modifier = Modifier.size(26.dp))
            HGap(12)
            Text("Revisión de seguridad", style = MaterialTheme.typography.titleLarge)
        }
        Gap(14)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            data class S(val issue: SecurityIssue, val n: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)
            listOf(
                S(SecurityIssue.WEAK, health.weak.size, Icons.Outlined.Warning),
                S(SecurityIssue.REUSED, health.reused.size, Icons.Outlined.Repeat),
                S(SecurityIssue.OLD, health.old.size, Icons.Outlined.History),
            ).forEach { s ->
                val sel = filter == Filter.Security(s.issue)
                com.boveda.app.ui.components.MiniStat(
                    s.icon, s.issue.label, s.n.toString(),
                    modifier = Modifier.weight(1f),
                    valueColor = if (s.n > 0) Color(0xFFFF7A45) else MaterialTheme.colorScheme.onSurface,
                    selected = sel,
                    onClick = { onSelect(if (sel) Filter.ByType(ItemType.PASSWORD) else Filter.Security(s.issue)) },
                )
            }
        }
        Gap(8)
        Text(
            "Débiles: fáciles de adivinar · Repetidas: en varias cuentas · Antiguas: más de 1 año sin cambiar",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (filter is Filter.Security) {
            Gap(8)
            Text("Mostrando: ${filter.issue.label.lowercase()} · toca de nuevo para quitar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        } else if (health.total == 0) {
            Gap(8)
            Text("✅ Todo en orden", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF34A853))
        }
    }
}

/** Tarjeta de un elemento: ícono del servicio, título grande, dominio y etiqueta. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemCard(
    item: Item,
    category: Category?,
    compact: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    context: Context,
) {
    AppCard(Modifier.fillMaxWidth(), onClick = onClick, padding = if (compact) 12.dp else 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ServiceIcon(item.iconSpec(), size = if (compact) 40.dp else 52.dp)
            HGap(14)
            Column(Modifier.weight(1f)) {
                Text(
                    item.title.ifBlank { "(sin título)" },
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                val subtitle = when (item.type) {
                    ItemType.LINK -> ServiceCatalog.domainOf(item.url)
                    ItemType.PASSWORD -> item.username.ifBlank { ServiceCatalog.domainOf(item.url) }
                    ItemType.NOTE -> item.notes.replace('\n', ' ')
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (item.favorite) Icons.Outlined.Star else Icons.Outlined.StarOutline, "Favorito",
                    tint = if (item.favorite) Color(0xFFFFB800) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!compact && (category != null || item.type != ItemType.NOTE)) {
            Gap(12)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (category != null) TagChip(category.name, leading = category.emoji)
                }
                // Acción rápida según el tipo
                when (item.type) {
                    ItemType.LINK -> if (item.url.isNotBlank()) CircleIconButton(Icons.Outlined.OpenInNew, "Abrir", { openUrl(context, item.url) }, size = 40.dp)
                    ItemType.PASSWORD -> if (item.password.isNotEmpty()) CircleIconButton(Icons.Outlined.ContentCopy, "Copiar contraseña", {
                        ClipboardHelper.copy(context, "Contraseña", item.password, sensitive = true)
                        Toast.makeText(context, "Contraseña copiada (se borra en 30 s)", Toast.LENGTH_SHORT).show()
                    }, size = 40.dp)
                    ItemType.NOTE -> {}
                }
            }
        }
    }
}

@Composable
private fun EmptyState(hasFilter: Boolean) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (hasFilter) "🔍" else "📭", fontSize = 48.sp)
        Gap()
        Text(if (hasFilter) "No hay resultados" else "Tu bóveda está vacía", style = MaterialTheme.typography.titleLarge)
        Gap(4)
        Text(
            if (hasFilter) "Prueba con otra búsqueda o filtro."
            else "Toca «+» abajo, o comparte un link desde Chrome o YouTube hacia Bóveda.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.size(1.dp))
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
