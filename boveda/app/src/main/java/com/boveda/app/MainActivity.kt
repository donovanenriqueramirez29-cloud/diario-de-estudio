package com.boveda.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.boveda.app.ui.DebtsViewModel
import com.boveda.app.ui.LockViewModel
import com.boveda.app.ui.SavingsViewModel
import com.boveda.app.ui.VaultViewModel
import com.boveda.app.ui.screens.CategoriesScreen
import com.boveda.app.ui.screens.CelebrationOverlay
import com.boveda.app.ui.screens.GoalDetailScreen
import com.boveda.app.ui.screens.GoalEditScreen
import com.boveda.app.ui.screens.SavingsScreen
import com.boveda.app.ui.screens.DebtDetailScreen
import com.boveda.app.ui.screens.DebtEditScreen
import com.boveda.app.ui.screens.DebtsScreen
import com.boveda.app.ui.screens.EditItemScreen
import com.boveda.app.ui.screens.HomeScreen
import com.boveda.app.ui.screens.SettingsScreen
import com.boveda.app.ui.screens.SetupScreen
import com.boveda.app.ui.screens.UnlockScreen
import com.boveda.app.ui.screens.WelcomeScreen
import com.boveda.app.ui.screens.BiometricOfferDialog
import com.boveda.app.ui.theme.BovedaTheme
import com.boveda.app.ui.theme.isDark

/**
 * Única Activity de la app. Es FragmentActivity (y no ComponentActivity)
 * porque el diálogo de huella (BiometricPrompt) lo necesita.
 */
class MainActivity : FragmentActivity() {

    private val lockVm: LockViewModel by viewModels()
    private val vaultVm: VaultViewModel by viewModels()
    private val debtsVm: DebtsViewModel by viewModels()
    private val savingsVm: SavingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bloquea capturas de pantalla y oculta el contenido en "apps recientes".
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShareIntent(intent)

        val settings = (application as BovedaApp).settings
        val firstLaunch = savedInstanceState == null
        setContent {
            val accent by settings.accent.collectAsStateWithLifecycle()
            val mode by settings.themeMode.collectAsStateWithLifecycle()
            val dark = isDark(mode)
            // Íconos de la barra de estado claros u oscuros según el tema elegido.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BovedaTheme(accentArgb = accent, mode = mode) {
                val state by lockVm.state.collectAsStateWithLifecycle()
                val userName by settings.userName.collectAsStateWithLifecycle()
                val greeting by settings.greeting.collectAsStateWithLifecycle()
                // La bienvenida se muestra al ABRIR la app (no al girar la pantalla ni al
                // volver de segundo plano). rememberSaveable recuerda que ya se mostró.
                var showWelcome by rememberSaveable { mutableStateOf(firstLaunch && settings.welcomeEnabled.value) }

                if (showWelcome) {
                    WelcomeScreen(name = userName, greeting = greeting.text, onFinished = { showWelcome = false })
                } else {
                    when (state) {
                        VaultState.NotSetUp -> SetupScreen(lockVm)
                        VaultState.Locked -> UnlockScreen(lockVm)
                        is VaultState.Unlocked -> UnlockedApp()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    /** Cuando compartes un link desde Chrome, YouTube, etc. */
    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            vaultVm.onShared(
                subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
                text = intent.getStringExtra(Intent.EXTRA_TEXT),
            )
        }
    }

    @androidx.compose.runtime.Composable
    private fun UnlockedApp() {
        val nav = rememberNavController()
        val pendingShare by vaultVm.pendingShare.collectAsStateWithLifecycle()

        // Si llegó un link compartido, abrimos directamente la pantalla para guardarlo.
        LaunchedEffect(pendingShare) {
            if (pendingShare != null) nav.navigate("edit?id=0&type=LINK&share=true")
        }

        // La primera vez que entras (si tu teléfono tiene huella), te ofrecemos activarla.
        BiometricOfferDialog(vaultVm)

        // Celebración al cruzar un hito de ahorro (desde cualquier pantalla).
        val celebration by savingsVm.celebration.collectAsStateWithLifecycle()
        val userName by savingsVm.settings.userName.collectAsStateWithLifecycle()
        celebration?.let { CelebrationOverlay(it, userName, onDismiss = savingsVm::dismissCelebration) }

        // Barra inferior con las dos secciones. Solo se ve en las pantallas principales.
        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route
        fun goTab(tab: String) = nav.navigate(tab) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (route == "home" || route == "debts" || route == "savings") {
                    NavigationBar {
                        NavigationBarItem(
                            selected = route == "home",
                            onClick = { goTab("home") },
                            icon = { Icon(Icons.Default.Lock, null) },
                            label = { Text("Bóveda") },
                        )
                        NavigationBarItem(
                            selected = route == "debts",
                            onClick = { goTab("debts") },
                            icon = { Icon(Icons.Default.AccountBalanceWallet, null) },
                            label = { Text("Deudas") },
                        )
                        NavigationBarItem(
                            selected = route == "savings",
                            onClick = { goTab("savings") },
                            icon = { Icon(Icons.Default.Savings, null) },
                            label = { Text("Ahorros") },
                        )
                    }
                }
            },
        ) { outer ->
        // consumeWindowInsets: la barra inferior ya ocupa el borde de abajo,
        // así las pantallas internas no le agregan un espacio extra.
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(outer).consumeWindowInsets(outer),
        ) {
            composable("home") {
                HomeScreen(
                    vm = vaultVm,
                    onOpenItem = { nav.navigate("edit?id=${it.id}&type=${it.type.name}&share=false") },
                    onAdd = { type -> nav.navigate("edit?id=0&type=${type.name}&share=false") },
                    onCategories = { nav.navigate("categories") },
                    onSettings = { nav.navigate("settings") },
                    onLock = { lockVm.lock() },
                )
            }
            composable(
                "edit?id={id}&type={type}&share={share}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("type") { type = NavType.StringType; defaultValue = "LINK" },
                    navArgument("share") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                val args = entry.arguments!!
                EditItemScreen(
                    vm = vaultVm,
                    itemId = args.getLong("id"),
                    initialType = args.getString("type") ?: "LINK",
                    fromShare = args.getBoolean("share"),
                    onDone = { nav.popBackStack() },
                )
            }
            composable("categories") { CategoriesScreen(vaultVm, onBack = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(vaultVm, onBack = { nav.popBackStack() }) }

            // ----------------------------------------------------------- Ahorros
            composable("savings") {
                SavingsScreen(
                    vm = savingsVm,
                    onOpenGoal = { id -> nav.navigate("goal/$id") },
                    onAdd = { tpl -> nav.navigate("goalEdit?id=0&tpl=$tpl") },
                    onLock = { lockVm.lock() },
                )
            }
            composable("goal/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments!!.getLong("id")
                GoalDetailScreen(
                    vm = savingsVm,
                    goalId = id,
                    onEdit = { nav.navigate("goalEdit?id=$id&tpl=-1") },
                    onBack = { nav.popBackStack("savings", inclusive = false) },
                )
            }
            composable(
                "goalEdit?id={id}&tpl={tpl}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("tpl") { type = NavType.IntType; defaultValue = -1 },
                ),
            ) { entry ->
                val args = entry.arguments!!
                GoalEditScreen(
                    vm = savingsVm,
                    goalId = args.getLong("id"),
                    templateIndex = args.getInt("tpl"),
                    onDone = { nav.popBackStack() },
                )
            }

            // ------------------------------------------------------------ Deudas
            composable("debts") {
                DebtsScreen(
                    vm = debtsVm,
                    onOpenDebt = { id -> nav.navigate("debt/$id") },
                    onAdd = { dir -> nav.navigate("debtEdit?id=0&dir=${dir.name}") },
                    onLock = { lockVm.lock() },
                )
            }
            composable("debt/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments!!.getLong("id")
                DebtDetailScreen(
                    vm = debtsVm,
                    debtId = id,
                    onEdit = { nav.navigate("debtEdit?id=$id&dir=OWED_TO_ME") },
                    onBack = { nav.popBackStack("debts", inclusive = false) },
                )
            }
            composable(
                "debtEdit?id={id}&dir={dir}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("dir") { type = NavType.StringType; defaultValue = "OWED_TO_ME" },
                ),
            ) { entry ->
                val args = entry.arguments!!
                DebtEditScreen(
                    vm = debtsVm,
                    debtId = args.getLong("id"),
                    initialDirection = args.getString("dir") ?: "OWED_TO_ME",
                    onDone = { nav.popBackStack() },
                )
            }
        }
        }
    }
}
