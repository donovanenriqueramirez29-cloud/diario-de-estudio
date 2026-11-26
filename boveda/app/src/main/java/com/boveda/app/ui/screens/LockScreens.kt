package com.boveda.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.security.BiometricHelper
import com.boveda.app.ui.LockViewModel

@Composable
private fun LockScaffold(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("🔐", fontSize = 64.sp)
            Gap(8)
            Text("Bóveda", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Gap(24)
            content()
        }
    }
}

// ------------------------------------------------------------------ Crear

@Composable
fun SetupScreen(vm: LockViewModel) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var understood by remember { mutableStateOf(false) }
    val busy by vm.busy.collectAsStateWithLifecycle()

    val mismatch = confirm.isNotEmpty() && confirm != password
    val canCreate = password.length >= 8 && password == confirm && understood && !busy

    LockScaffold {
        Text(
            "Crea tu contraseña maestra. Es la única que tendrás que recordar: protege todo lo demás.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Gap(20)
        PasswordField(password, { password = it }, "Contraseña maestra", imeAction = ImeAction.Next)
        StrengthBar(password)
        Gap()
        PasswordField(
            confirm, { confirm = it }, "Repite la contraseña",
            isError = mismatch,
            onImeAction = { if (canCreate) vm.setUp(password) },
        )
        if (mismatch) {
            Text("No coinciden", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Gap(16)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = understood, onCheckedChange = { understood = it })
                Text(
                    "⚠️ Entiendo que si olvido esta contraseña NO hay forma de recuperar mis datos.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Gap(20)
        Button(onClick = { vm.setUp(password) }, enabled = canCreate, modifier = Modifier.fillMaxWidth()) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Crear bóveda")
        }
    }
}

// --------------------------------------------------------------- Desbloquear

@Composable
fun UnlockScreen(vm: LockViewModel) {
    var password by remember { mutableStateOf("") }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val activity = LocalContext.current as FragmentActivity
    val biometricReady = remember { vm.vault.keyVault.isBiometricEnabled && BiometricHelper.isAvailable(activity) }

    fun askFingerprint() {
        val cipher = vm.biometricCipher() ?: return
        BiometricHelper.prompt(activity, "Desbloquear", cipher, onSuccess = vm::onBiometricSuccess)
    }

    // Al abrir la app, si la huella está activada, la pedimos de inmediato.
    LaunchedEffect(Unit) { if (biometricReady) askFingerprint() }

    LockScaffold {
        PasswordField(
            value = password,
            onValueChange = { password = it; vm.clearError() },
            label = "Contraseña maestra",
            isError = error != null,
            onImeAction = { if (password.isNotEmpty() && !busy) vm.unlock(password) },
        )
        error?.let {
            Gap(4)
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Gap(20)
        Button(
            onClick = { vm.unlock(password) },
            enabled = password.isNotEmpty() && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Desbloquear")
        }
        if (biometricReady) {
            Gap()
            OutlinedButton(onClick = { askFingerprint() }, modifier = Modifier.fillMaxWidth()) {
                Text("👆  Usar huella")
            }
        }
    }
}
