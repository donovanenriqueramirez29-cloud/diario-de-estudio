package com.boveda.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.boveda.app.security.BiometricHelper
import com.boveda.app.ui.LockViewModel
import com.boveda.app.ui.VaultViewModel

@Composable
private fun LockScaffold(greeting: String?, content: @Composable () -> Unit) {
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
            Text("🔐", fontSize = 56.sp)
            Gap(8)
            Text("Bóveda", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            if (!greeting.isNullOrBlank()) {
                Text(
                    "Hola, ${greeting.trim()} 👋",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Gap(28)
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

    LockScaffold(greeting = null) {
        Text(
            "Crea tu contraseña maestra. Es la única que tendrás que recordar: protege todo lo demás. " +
                "Después podrás desbloquear con tu huella.",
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
    val activity = LocalContext.current as FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val userName by vm.vault.settings.userName.collectAsStateWithLifecycle()

    val biometricReady = remember { vm.vault.keyVault.isBiometricEnabled && BiometricHelper.isAvailable(activity) }
    var password by remember { mutableStateOf("") }
    // Con huella activada, el campo de contraseña empieza escondido.
    var showPassword by remember { mutableStateOf(!biometricReady) }

    fun askFingerprint() {
        val cipher = vm.biometricCipher()
        if (cipher == null) {
            // La clave de la huella se invalidó (ej. registraste una huella nueva en el teléfono).
            showPassword = true
            Toast.makeText(activity, "Vuelve a activar la huella en Ajustes", Toast.LENGTH_LONG).show()
            return
        }
        BiometricHelper.prompt(
            activity, "Desbloquear Bóveda", cipher,
            onSuccess = vm::onBiometricSuccess,
            onError = { showPassword = true },  // si cancelas o tocas "Usar contraseña"
        )
    }

    // Pedimos la huella automáticamente, pero solo cuando la pantalla está
    // realmente visible (RESUMED). Si la pedimos con la app en segundo plano,
    // Android ignora el diálogo.
    LaunchedEffect(Unit) {
        if (!biometricReady) return@LaunchedEffect
        var asked = false
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!asked) { asked = true; askFingerprint() }
        }
    }

    LockScaffold(greeting = userName) {
        if (biometricReady) {
            FilledTonalIconButton(onClick = ::askFingerprint, modifier = Modifier.size(112.dp)) {
                Icon(Icons.Default.Fingerprint, contentDescription = "Desbloquear con huella", modifier = Modifier.size(64.dp))
            }
            Gap(12)
            Text("Toca para desbloquear con tu huella", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Gap(16)
            if (!showPassword) {
                TextButton(onClick = { showPassword = true }) { Text("Usar contraseña maestra") }
            }
        }

        AnimatedVisibility(visible = showPassword) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                Gap(16)
                Button(
                    onClick = { vm.unlock(password) },
                    enabled = password.isNotEmpty() && !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Desbloquear")
                }
            }
        }
    }
}

// ----------------------------------------------------- Ofrecer activar huella

/**
 * Se muestra UNA vez al entrar a la bóveda, si el teléfono tiene huella
 * registrada y todavía no la activaste en Bóveda.
 */
@Composable
fun BiometricOfferDialog(vm: VaultViewModel) {
    val activity = LocalContext.current as FragmentActivity
    var show by remember {
        mutableStateOf(!vm.isBiometricEnabled && !vm.settings.biometricOffered && BiometricHelper.isAvailable(activity))
    }
    if (!show) return

    fun close() { vm.settings.biometricOffered = true; show = false }

    AlertDialog(
        onDismissRequest = ::close,
        icon = { Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(40.dp)) },
        title = { Text("¿Desbloquear con tu huella?") },
        text = {
            Text(
                "Así no tendrás que escribir la contraseña maestra cada vez. " +
                    "Guárdala bien de todos modos: la necesitarás si cambias tus huellas o de teléfono."
            )
        },
        confirmButton = {
            TextButton(onClick = {
                BiometricHelper.prompt(
                    activity, "Activar huella", vm.biometricEnableCipher(),
                    onSuccess = { cipher ->
                        vm.enableBiometric(cipher)
                        Toast.makeText(activity, "Huella activada ✅", Toast.LENGTH_SHORT).show()
                    },
                )
                close()
            }) { Text("Activar") }
        },
        dismissButton = { TextButton(onClick = ::close) { Text("Ahora no") } },
    )
}
