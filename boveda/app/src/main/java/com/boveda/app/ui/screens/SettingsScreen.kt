package com.boveda.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.boveda.app.ACCENT_COLORS
import com.boveda.app.GreetingWord
import com.boveda.app.SortOrder
import com.boveda.app.ThemeMode
import com.boveda.app.security.BiometricHelper
import com.boveda.app.ui.VaultViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: VaultViewModel, onBack: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()

    var biometric by remember { mutableStateOf(vm.isBiometricEnabled) }
    // Se vuelve a revisar al regresar (por si fuiste a registrar una huella en Android).
    var biometricStatus by remember { mutableStateOf(BiometricHelper.status(activity)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { biometricStatus = BiometricHelper.status(activity) }
    val biometricAvailable = biometricStatus == BiometricHelper.Status.READY
    var autoLock by remember { mutableIntStateOf(vm.autoLockSeconds) }

    val themeMode by vm.settings.themeMode.collectAsStateWithLifecycle()
    val accent by vm.settings.accent.collectAsStateWithLifecycle()
    val sortOrder by vm.settings.sortOrder.collectAsStateWithLifecycle()
    val compact by vm.settings.compact.collectAsStateWithLifecycle()
    val userName by vm.settings.userName.collectAsStateWithLifecycle()
    val currency by vm.settings.currency.collectAsStateWithLifecycle()
    val greeting by vm.settings.greeting.collectAsStateWithLifecycle()
    val welcomeEnabled by vm.settings.welcomeEnabled.collectAsStateWithLifecycle()
    var previewWelcome by remember { mutableStateOf(false) }

    // Diálogos
    var askExportPassword by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var changingPassword by remember { mutableStateOf(false) }

    // Selector de archivo para GUARDAR el respaldo (Storage Access Framework).
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        vm.setSuspendAutoLock(false)
        val pw = exportPassword
        exportPassword = null
        if (uri != null && pw != null) scope.launch { toast(vm.export(uri, pw)) }
    }
    // Selector de archivo para ABRIR un respaldo.
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.setSuspendAutoLock(false)
        if (uri != null) importUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {

            SectionTitle("Personalización")
            OutlinedTextField(
                value = userName,
                onValueChange = { vm.settings.setUserName(it.take(30)) },
                label = { Text("Tu nombre (bienvenida y saludo)") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Gap(12)
            Text("Saludo")
            Gap(6)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                GreetingWord.entries.forEachIndexed { i, g ->
                    SegmentedButton(
                        selected = greeting == g,
                        onClick = { vm.settings.setGreeting(g) },
                        shape = SegmentedButtonDefaults.itemShape(i, GreetingWord.entries.size),
                        label = { Text(g.text) },
                    )
                }
            }
            Gap(8)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Animación de bienvenida")
                    Text(
                        "Se muestra al abrir la app",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = welcomeEnabled, onCheckedChange = { vm.settings.setWelcomeEnabled(it) })
            }
            OutlinedButton(onClick = { previewWelcome = true }, modifier = Modifier.fillMaxWidth()) {
                Text("▶  Ver animación")
            }
            Gap(16)
            Text("Tema")
            Gap(6)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = themeMode == m,
                        onClick = { vm.settings.setThemeMode(m) },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                        label = { Text(m.label) },
                    )
                }
            }
            Gap(16)
            Text("Color de acento")
            Gap(8)
            ColorSwatches(ACCENT_COLORS, accent) { vm.settings.setAccent(it) }
            Gap(16)
            Text("Ordenar lista por")
            Gap(6)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SortOrder.entries.forEachIndexed { i, o ->
                    SegmentedButton(
                        selected = sortOrder == o,
                        onClick = { vm.settings.setSortOrder(o) },
                        shape = SegmentedButtonDefaults.itemShape(i, SortOrder.entries.size),
                        label = { Text(o.label) },
                    )
                }
            }
            Gap(16)
            Text("Moneda predeterminada (deudas y ahorros)")
            Gap(6)
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                com.boveda.app.data.Money.CURRENCIES.forEach { c ->
                    androidx.compose.material3.FilterChip(
                        selected = currency == c,
                        onClick = { vm.settings.setCurrency(c) },
                        label = { Text(c) },
                    )
                }
            }
            Gap(12)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Vista compacta")
                    Text(
                        "Muestra más elementos en pantalla",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = compact, onCheckedChange = { vm.settings.setCompact(it) })
            }

            Gap(24); HorizontalDivider(); Gap(16)
            SectionTitle("Seguridad")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Desbloquear con huella")
                    Text(
                        when (biometricStatus) {
                            BiometricHelper.Status.READY -> "Usa la huella registrada en tu teléfono"
                            BiometricHelper.Status.NOT_ENROLLED -> "Primero registra una huella en los ajustes de Android"
                            BiometricHelper.Status.UNSUPPORTED -> "Tu teléfono no tiene lector de huella compatible"
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = biometric,
                    enabled = biometricAvailable,
                    onCheckedChange = { on ->
                        if (on) {
                            BiometricHelper.prompt(
                                activity, "Activar huella", vm.biometricEnableCipher(),
                                onSuccess = { cipher -> vm.enableBiometric(cipher); biometric = true; toast("Huella activada ✅") },
                            )
                        } else {
                            vm.disableBiometric(); biometric = false
                        }
                    },
                )
            }
            if (biometricStatus == BiometricHelper.Status.NOT_ENROLLED) {
                Gap(8)
                OutlinedButton(onClick = { BiometricHelper.openEnrollSettings(activity) }, modifier = Modifier.fillMaxWidth()) {
                    Text("👆  Registrar huella en Android")
                }
            }
            Gap()
            Text("Bloquear automáticamente al salir de la app:")
            listOf(0 to "Inmediatamente", 60 to "Después de 1 minuto", 300 to "Después de 5 minutos").forEach { (secs, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = autoLock == secs, onClick = { autoLock = secs; vm.autoLockSeconds = secs })
                    Text(label)
                }
            }
            Gap(8)
            OutlinedButton(onClick = { changingPassword = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Cambiar contraseña maestra")
            }

            Gap(24); HorizontalDivider(); Gap(16)
            SectionTitle("Respaldo")
            Text(
                "Crea un archivo .boveda cifrado con tu contraseña maestra (incluye links, contraseñas, notas, deudas y ahorros). Guárdalo en Google Drive o en tu computadora: " +
                    "si pierdes o cambias de teléfono, lo importas y recuperas todo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Gap()
            OutlinedButton(onClick = { askExportPassword = true }, modifier = Modifier.fillMaxWidth()) { Text("⬆️  Exportar respaldo") }
            Gap(8)
            OutlinedButton(onClick = {
                vm.setSuspendAutoLock(true)
                openFile.launch(arrayOf("*/*"))
            }, modifier = Modifier.fillMaxWidth()) { Text("⬇️  Importar respaldo") }

            Gap(24); HorizontalDivider(); Gap(16)
            SectionTitle("Cómo te protege Bóveda")
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Text(
                    "• Todo se guarda cifrado con AES-256 (SQLCipher).\n" +
                        "• Tu contraseña maestra no se guarda en ningún lado.\n" +
                        "• La app no tiene permiso de internet: tus datos no salen del teléfono.\n" +
                        "• No se pueden tomar capturas de pantalla dentro de la app.\n" +
                        "• Las contraseñas copiadas se borran del portapapeles a los 30 s.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Gap(40)
        }
    }

    if (askExportPassword) {
        PasswordPromptDialog(
            title = "Confirma tu contraseña maestra",
            message = "El respaldo quedará cifrado con ella.",
            onDismiss = { askExportPassword = false },
            onConfirm = { pw ->
                scope.launch {
                    if (vm.verifyPassword(pw)) {
                        askExportPassword = false
                        exportPassword = pw
                        vm.setSuspendAutoLock(true)
                        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        createFile.launch("boveda-respaldo-$date.boveda")
                    } else {
                        toast("Contraseña incorrecta")
                    }
                }
            },
        )
    }

    importUri?.let { uri ->
        PasswordPromptDialog(
            title = "Contraseña del respaldo",
            message = "Escribe la contraseña maestra que tenías cuando creaste ese respaldo. Sus elementos se AGREGAN a los actuales.",
            onDismiss = { importUri = null },
            onConfirm = { pw ->
                importUri = null
                scope.launch { toast(vm.import(uri, pw)) }
            },
        )
    }

    // Vista previa de la bienvenida a pantalla completa.
    if (previewWelcome) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { previewWelcome = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            WelcomeScreen(name = userName, greeting = greeting.text, onFinished = { previewWelcome = false })
        }
    }

    if (changingPassword) ChangePasswordDialog(vm, onDismiss = { changingPassword = false }, toast = ::toast)
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Gap(8)
}

@Composable
private fun PasswordPromptDialog(title: String, message: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(message, style = MaterialTheme.typography.bodySmall)
                Gap()
                PasswordField(pw, { pw = it }, "Contraseña")
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(pw) }, enabled = pw.isNotEmpty()) { Text("Continuar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ChangePasswordDialog(vm: VaultViewModel, onDismiss: () -> Unit, toast: (String) -> Unit) {
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val valid = old.isNotEmpty() && new.length >= 8 && new == confirm && !busy

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambiar contraseña maestra") },
        text = {
            Column {
                PasswordField(old, { old = it }, "Contraseña actual")
                Gap(8)
                PasswordField(new, { new = it }, "Nueva contraseña")
                StrengthBar(new)
                Gap(8)
                PasswordField(confirm, { confirm = it }, "Repite la nueva", isError = confirm.isNotEmpty() && confirm != new)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                busy = true
                scope.launch {
                    val ok = vm.changePassword(old, new)
                    busy = false
                    if (ok) { toast("Contraseña cambiada ✅"); onDismiss() } else toast("La contraseña actual es incorrecta")
                }
            }) { Text(if (busy) "Cambiando…" else "Cambiar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
