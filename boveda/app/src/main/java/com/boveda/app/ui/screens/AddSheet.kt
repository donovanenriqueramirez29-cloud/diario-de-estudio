package com.boveda.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.boveda.app.data.DebtDirection
import com.boveda.app.data.ItemType
import com.boveda.app.ui.components.GroupCard
import com.boveda.app.ui.components.SettingsRow

/** Hoja inferior del botón "+": qué quieres agregar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(debts: Boolean, onDismiss: () -> Unit, onItem: (ItemType) -> Unit, onDebt: (DebtDirection) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(if (debts) "Nueva deuda" else "Agregar a tu bóveda", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
            GroupCard {
                if (debts) {
                    SettingsRow(Icons.Outlined.ArrowDownward, "Alguien me debe", { onDebt(DebtDirection.OWED_TO_ME) }, subtitle = "Préstamos que te deben devolver", showDivider = true)
                    SettingsRow(Icons.Outlined.ArrowUpward, "Yo le debo a alguien", { onDebt(DebtDirection.I_OWE) }, subtitle = "Lo que tú tienes que pagar")
                } else {
                    SettingsRow(Icons.Outlined.Key, "Contraseña", { onItem(ItemType.PASSWORD) }, subtitle = "App, sitio web, curso, correo…", showDivider = true)
                    SettingsRow(Icons.Outlined.Link, "Link", { onItem(ItemType.LINK) }, subtitle = "Trabajo, universidad, canal…", showDivider = true)
                    SettingsRow(Icons.AutoMirrored.Outlined.Notes, "Nota", { onItem(ItemType.NOTE) }, subtitle = "Apuntes e ideas")
                }
            }
        }
    }
}
