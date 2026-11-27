package com.boveda.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.boveda.app.security.PasswordGenerator

/** Campo de contraseña con botón Ver/Ocultar. */
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    isError: Boolean = false,
    trailingExtra: @Composable (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        trailingIcon = {
            Row {
                trailingExtra?.invoke()
                TextButton(onClick = { visible = !visible }) { Text(if (visible) "Ocultar" else "Ver") }
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

/** Barra de fuerza de la contraseña (0 a 4). */
@Composable
fun StrengthBar(password: String) {
    val score = PasswordGenerator.strength(password)
    val (label, color) = when (score) {
        0 -> "Muy débil" to Color(0xFFE5484D)
        1 -> "Débil" to Color(0xFFF76B15)
        2 -> "Aceptable" to Color(0xFFFFC53D)
        3 -> "Fuerte" to Color(0xFF46A758)
        else -> "Muy fuerte" to Color(0xFF2EC4B6)
    }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        LinearProgressIndicator(
            progress = { (score + 1) / 5f },
            color = color,
            modifier = Modifier.fillMaxWidth().height(6.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (password.isEmpty()) "Usa 12 o más caracteres, mezclando tipos" else label,
            style = MaterialTheme.typography.bodySmall,
            color = if (password.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else color,
        )
    }
}

@Composable
fun Gap(h: Int = 12) = Spacer(Modifier.height(h.dp))

@Composable
fun HGap(w: Int = 8) = Spacer(Modifier.width(w.dp))

/** Fila de círculos de color para elegir. El elegido lleva un borde. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ColorSwatches(colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        colors.forEach { argb ->
            val isSelected = argb == selected
            androidx.compose.foundation.layout.Box(
                Modifier
                    .size(if (isSelected) 40.dp else 36.dp)
                    .background(Color(argb), androidx.compose.foundation.shape.CircleShape)
                    .border(
                        width = if (isSelected) 3.dp else 0.dp,
                        color = MaterialTheme.colorScheme.onSurface,
                        shape = androidx.compose.foundation.shape.CircleShape,
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                if (isSelected) Text("✓", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
