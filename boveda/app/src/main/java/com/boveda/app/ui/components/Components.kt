package com.boveda.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boveda.app.ui.theme.Radius
import com.boveda.app.ui.theme.SectionLabelStyle

/*
 * COMPONENTES REUTILIZABLES
 * Piezas pequeñas que todas las pantallas comparten. Así, si mañana quieres
 * esquinas más redondas o bordes más finos, lo cambias aquí una sola vez.
 */

/** Sombra suave + fondo de tarjeta + borde fino. La base de todo el estilo. */
fun Modifier.softSurface(color: Color, border: Color, shape: Shape, elevation: Dp = 2.dp): Modifier =
    this
        .shadow(elevation, shape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.08f))
        .background(color, shape)
        .border(1.dp, border, shape)

// ------------------------------------------------------------------ Tarjetas

/** Tarjeta blanca muy redondeada (24 dp) con borde fino y sombra suave. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Radius.L)
    Column(
        modifier
            .softSurface(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.outlineVariant, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Caja gris clara dentro de una tarjeta (como las de estadísticas). */
@Composable
fun InnerBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(Radius.L))
            .padding(20.dp),
        content = content,
    )
}

/** Estadística: ícono + etiqueta, número enorme y una nota debajo. */
@Composable
fun StatBox(
    icon: ImageVector,
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    InnerBox(modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(value, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(caption, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

/** Estadística compacta para poner varias en una fila: ícono, número y etiqueta. */
@Composable
fun MiniStat(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(Radius.L)
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = valueColor)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Título de sección en mayúsculas gris ("AJUSTES"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = SectionLabelStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Grupo de filas dentro de una tarjeta (como la lista de ajustes). */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier.fillMaxWidth(), padding = 0.dp, content = content)
}

/** Fila de ajustes: ícono + texto + chevron. [highlight] la tiñe con un color. */
@Composable
fun SettingsRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    showDivider: Boolean = false,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (trailing != null) trailing()
            else Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        }
        if (showDivider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Fila destacada con fondo de color (como "Ayuda"). */
@Composable
fun HighlightRow(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Radius.L)
    Row(
        Modifier.fillMaxWidth()
            .background(color.copy(alpha = 0.10f), shape)
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = color)
    }
}

// ------------------------------------------------------------------ Botones

/** Botón circular blanco con borde fino (los de arriba: volver, ajustes...). */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    selected: Boolean = false,
    translucent: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val bg = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        translucent -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val border = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier.size(size).softSurface(bg, border, CircleShape, elevation = if (translucent) 0.dp else 2.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (selected) MaterialTheme.colorScheme.primary else tint, modifier = Modifier.size(size * 0.46f))
    }
}

/** Píldora rellena de color de acento (acción principal, como "Copiar"). */
@Composable
fun AccentPill(text: String, onClick: () -> Unit, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.background(MaterialTheme.colorScheme.primary, CircleShape).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
    }
}

/** Píldora con contorno (filtros: "Links", "Favoritos"...). */
@Composable
fun OutlinePill(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    trailingChevron: Boolean = false,
    tint: Color? = null,
) {
    val accent = tint ?: MaterialTheme.colorScheme.primary
    val shape = CircleShape
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .background(if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(1.dp, if (selected) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
        if (icon != null) {
            Icon(icon, null, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        if (trailingChevron) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.KeyboardArrowDown, null, modifier = Modifier.size(18.dp))
        }
    }
}

/** Fila horizontal desplazable de píldoras de filtro. */
@Composable
fun <T> PillRow(options: List<T>, isSelected: (T) -> Boolean, onSelect: (T) -> Unit, label: (T) -> String, icon: (T) -> ImageVector? = { null }) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 6.dp),
    ) {
        itemsIndexed(options) { _, o -> OutlinePill(label(o), { onSelect(o) }, icon = icon(o), selected = isSelected(o)) }
    }
}

// ------------------------------------------------------------------ Pestañas

/** Control segmentado: pista gris y opción activa en blanco. */
@Composable
fun SegmentedTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(Radius.M)).padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val active = i == selected
            Box(
                Modifier
                    .then(if (active) Modifier.softSurface(MaterialTheme.colorScheme.surfaceContainer, Color.Transparent, RoundedCornerShape(Radius.S), 1.dp) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Pestañas con subrayado en la activa (Datos · Notas · Seguridad...). */
@Composable
fun UnderlineTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            options.forEachIndexed { i, label ->
                val active = i == selected
                Column(
                    Modifier.clickable { onSelect(i) }.padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    Box(
                        Modifier.height(3.dp).width(if (active) 28.dp else 0.dp)
                            .background(MaterialTheme.colorScheme.onSurface, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

// ------------------------------------------------------------------ Chips

/** Etiqueta gris con borde fino y, opcionalmente, una × para quitarla. */
@Composable
fun TagChip(text: String, onRemove: (() -> Unit)? = null, leading: String? = null, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 12.dp, end = if (onRemove != null) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Text(leading); Spacer(Modifier.width(6.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        if (onRemove != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Outlined.Close, "Quitar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable(onClick = onRemove).padding(3.dp),
            )
        }
    }
}

/** Botón circular "+" pequeño para agregar una etiqueta. */
@Composable
fun AddChipButton(onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Outlined.Add, "Agregar", modifier = Modifier.size(18.dp)) }
}


// ------------------------------------------------------------- Colapsable

/** Tarjeta gris clara con título y flecha ⌄ para mostrar u ocultar su contenido. */
@Composable
fun CollapsibleCard(
    title: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = true,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val rotation by animateFloatAsState(if (expanded) 0f else -90f, label = "chevron")
    Column(
        modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(Radius.L))
            .animateContentSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.KeyboardArrowDown, null, modifier = Modifier.size(22.dp).rotate(rotation))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            action?.invoke()
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 12.dp), content = content)
        }
    }
}

// ------------------------------------------------------------- Encabezados

/**
 * Barra superior sin fondo: botones circulares flotantes a los lados y un
 * título opcional centrado (como "Perfil").
 */
@Composable
fun FloatingTopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = leading)
        if (title != null) {
            Text(
                title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).widthIn(max = 220.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

/** Título grande de pantalla con subtítulo opcional. */
@Composable
fun LargeTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** Buscador en forma de píldora. */
@Composable
fun SearchPill(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 50.dp)
            .softSurface(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.outlineVariant, CircleShape, 1.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                value = value, onValueChange = onValueChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions.Default,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(Icons.Outlined.Close, "Borrar", modifier = Modifier.size(22.dp).clickable { onValueChange("") })
        }
    }
}

// ---------------------------------------------------------- Barra inferior

data class NavItem(val route: String, val icon: ImageVector, val label: String)

/**
 * Barra inferior flotante: una píldora con las secciones (la activa lleva
 * un aro), un botón circular "+" y un botón circular de acento.
 */
@Composable
fun FloatingNavBar(
    items: List<NavItem>,
    selected: String?,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    accentIcon: ImageVector,
    accentDescription: String,
    onAccent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.softSurface(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.outlineVariant, CircleShape, 6.dp)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { item ->
                val active = item.route == selected
                Box(
                    Modifier.size(52.dp)
                        .border(if (active) 2.dp else 0.dp, if (active) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                        .clip(CircleShape)
                        .clickable { onSelect(item.route) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        item.icon, item.label,
                        tint = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        CircleIconButton(Icons.Outlined.Add, "Agregar", onAdd, size = 60.dp)
        Spacer(Modifier.width(12.dp))
        Surface(
            onClick = onAccent, shape = CircleShape, color = MaterialTheme.colorScheme.primary,
            shadowElevation = 6.dp, modifier = Modifier.size(60.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(accentIcon, accentDescription, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
            }
        }
    }
}

/** Avatar circular con la inicial (o un emoji) sobre un color suave. */
@Composable
fun InitialAvatar(text: String, color: Color, size: Dp = 56.dp) {
    Box(Modifier.size(size).background(color.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
    }
}

/** Espaciador horizontal de relleno para empujar contenido a la derecha. */
@Composable
fun RowScope.Fill() = Spacer(Modifier.weight(1f))

/**
 * Barra superior para pantallas secundarias: botón circular de volver,
 * título y acciones (botones circulares o píldora), sin fondo.
 */
@Composable
fun AppTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigationIcon()
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f)) {
            androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) { title() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}
