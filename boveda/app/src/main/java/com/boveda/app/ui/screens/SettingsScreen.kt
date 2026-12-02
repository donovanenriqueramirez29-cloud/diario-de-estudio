package com.boveda.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boveda.app.ACCENT_COLORS
import com.boveda.app.GreetingWord
import com.boveda.app.SortOrder
import com.boveda.app.ThemeMode
import com.boveda.app.data.Money
import com.boveda.app.security.BiometricHelper
import com.boveda.app.ui.VaultViewModel
import com.boveda.app.ui.components.AppCard
import com.boveda.app.ui.components.CircleIconButton
import com.boveda.app.ui.components.FloatingTopBar
import com.boveda.app.ui.components.GroupCard
import com.boveda.app.ui.components.HighlightRow
import com.boveda.app.ui.components.InitialAvatar
import com.boveda.app.ui.components.SectionLabel
import com.boveda.app.ui.components.SegmentedTabs
import com.boveda.app.ui.components.SettingsRow
import com.boveda.app.ui.components.monogramColor
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Subpantallas de Ajustes. */
private enum class Page(val title: String) {
    PROFILE("Perfil"), APPEARANCE("Apariencia"), PREFERENCES("Preferencias"),
    SECURITY("Seguridad"), BACKUP("Respaldo"), ABOUT("Cómo te protege"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: VaultViewModel, onBack: () -> Unit, onCategories: () -> Unit = {}, onLock: () -> Unit = {}) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()

    var page by remember { mutableStateOf<Page?>(null) }
    BackHandler(enabled = page != null) { page = null }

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

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FloatingTopBar(
            title = page?.title ?: "Ajustes",
            leading = { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", { if (page != null) page = null else onBack() }) },
        )
        // En pantallas anchas (tablet, DeX) el contenido no se estira de lado a lado.
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
            when (page) {
                null -> {
                    // ---- Tarjeta de perfil
                    AppCard(Modifier.fillMaxWidth(), onClick = { page = Page.PROFILE }, padding = 20.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val name = userName.trim()
                            InitialAvatar(name.take(1).uppercase().ifEmpty { "🙂" }, monogramColor(name), 60.dp)
                            HGap(18)
                            Column {
                                Text(name.ifEmpty { "Tu nombre" }, style = MaterialTheme.typography.titleLarge)
                                Text("Editar perfil y bienvenida", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    SectionLabel("Ajustes")
                    GroupCard {
                        SettingsRow(Icons.Outlined.Palette, "Apariencia", { page = Page.APPEARANCE }, showDivider = true)
                        SettingsRow(Icons.Outlined.Tune, "Preferencias", { page = Page.PREFERENCES }, showDivider = true)
                        SettingsRow(Icons.Outlined.Fingerprint, "Seguridad", { page = Page.SECURITY }, showDivider = true)
                        SettingsRow(Icons.Outlined.Category, "Categorías", onCategories, showDivider = true)
                        SettingsRow(Icons.Outlined.Backup, "Respaldo", { page = Page.BACKUP })
                    }
                    Gap(16)
                    HighlightRow(Icons.Outlined.Shield, "Cómo te protege Bóveda", MaterialTheme.colorScheme.primary) { page = Page.ABOUT }

                    SectionLabel("Más")
                    GroupCard {
                        SettingsRow(Icons.Outlined.PlayCircle, "Ver animación de bienvenida", { previewWelcome = true }, showDivider = true)
                        SettingsRow(Icons.Outlined.Password, "Cambiar contraseña maestra", { changingPassword = true })
                    }
                    Gap(16)
                    GroupCard {
                        SettingsRow(Icons.AutoMirrored.Outlined.Logout, "Bloquear bóveda", onLock, trailing = {})
                    }
                    Gap(40)
                }

                Page.PROFILE -> SettingsPanel {
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { vm.settings.setUserName(it.take(30)) },
                        label = { Text("Tu nombre (bienvenida y saludo)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Gap(16)
                    Label("Saludo")
                    SegmentedTabs(GreetingWord.entries.map { it.text }, GreetingWord.entries.indexOf(greeting), { vm.settings.setGreeting(GreetingWord.entries[it]) })
                    Gap(16)
                    SwitchRow(Icons.Outlined.WavingHand, "Animación de bienvenida", "Se muestra al abrir la app", welcomeEnabled) { vm.settings.setWelcomeEnabled(it) }
                }

                Page.APPEARANCE -> SettingsPanel {
                    Label("Tema")
                    SegmentedTabs(ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(themeMode), { vm.settings.setThemeMode(ThemeMode.entries[it]) })
                    Gap(20)
                    Label("Color de acento")
                    ColorSwatches(ACCENT_COLORS, accent) { vm.settings.setAccent(it) }
                    Gap(20)
                    SwitchRow(null, "Vista compacta", "Muestra más elementos en pantalla", compact) { vm.settings.setCompact(it) }
                }

                Page.PREFERENCES -> SettingsPanel {
                    Label("Ordenar la bóveda por")
                    SegmentedTabs(SortOrder.entries.map { it.label }, SortOrder.entries.indexOf(sortOrder), { vm.settings.setSortOrder(SortOrder.entries[it]) })
                    Gap(20)
                    Label("Moneda predeterminada (deudas y ahorros)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Money.CURRENCIES.forEach { c -> FilterChip(selected = currency == c, onClick = { vm.settings.setCurrency(c) }, label = { Text(c) }) }
                    }
                }

                Page.SECURITY -> SettingsPanel {
                    SwitchRow(
                        Icons.Outlined.Fingerprint, "Desbloquear con huella",
                        when (biometricStatus) {
                            BiometricHelper.Status.READY -> "Usa la huella registrada en tu teléfono"
                            BiometricHelper.Status.NOT_ENROLLED -> "Primero registra una huella en los ajustes de Android"
                            BiometricHelper.Status.UNSUPPORTED -> "Tu teléfono no tiene lector de huella compatible"
                        },
                        biometric, enabled = biometricAvailable,
                    ) { on ->
                        if (on) {
                            BiometricHelper.prompt(
                                activity, "Activar huella", vm.biometricEnableCipher(),
                                onSuccess = { cipher -> vm.enableBiometric(cipher); biometric = true; toast("Huella activada ✅") },
                            )
                        } else {
                            vm.disableBiometric(); biometric = false
                        }
                    }
                    if (biometricStatus == BiometricHelper.Status.NOT_ENROLLED) {
                        TextButton(onClick = { BiometricHelper.openEnrollSettings(activity) }) { Text("👆 Registrar huella en Android") }
                    }
                    Gap(16)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(Icons.Outlined.Timer, null)
                        HGap(12)
                        Text("Bloquear al salir de la app", style = MaterialTheme.typography.bodyLarge)
                    }
                    listOf(0 to "Inmediatamente", 60 to "Después de 1 minuto", 300 to "Después de 5 minutos").forEach { (secs, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = autoLock == secs, onClick = { autoLock = secs; vm.autoLockSeconds = secs })
                            Text(label)
                        }
                    }
                }

                Page.BACKUP -> {
                    Text(
                        "Crea un archivo .boveda cifrado con tu contraseña maestra (incluye links, contraseñas con su historial, notas, deudas y ahorros). " +
                            "Guárdalo en Google Drive o en tu computadora: si pierdes o cambias de teléfono, lo importas y recuperas todo.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                    Gap(8)
                    GroupCard {
                        SettingsRow(Icons.Outlined.Backup, "Exportar respaldo", { askExportPassword = true }, showDivider = true)
                        SettingsRow(Icons.Outlined.Backup, "Importar respaldo", {
                            vm.setSuspendAutoLock(true)
                            openFile.launch(arrayOf("*/*"))
                        })
                    }
                }

                Page.ABOUT -> SettingsPanel {
                    listOf(
                        "🔐" to "Todo se guarda cifrado con AES-256 (SQLCipher).",
                        "🧠" to "Tu contraseña maestra no se guarda en ningún lado.",
                        "📵" to "La app no tiene permiso de internet: tus datos no salen del teléfono.",
                        "🚫" to "No se pueden tomar capturas de pantalla dentro de la app.",
                        "📋" to "Las contraseñas copiadas se borran del portapapeles a los 30 s.",
                        "🕘" to "Cuando cambias una contraseña, la anterior queda en su historial (también cifrada).",
                    ).forEach { (e, t) ->
                        Row(Modifier.padding(vertical = 8.dp)) {
                            Text(e); HGap(12)
                            Text(t, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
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
private fun SettingsPanel(content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth().padding(top = 8.dp), padding = 20.dp, content = content)
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun SwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { androidx.compose.material3.Icon(icon, null); HGap(12) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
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
