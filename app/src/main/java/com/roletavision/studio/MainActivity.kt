package com.roletavision.studio

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.roletavision.studio.ui.MainViewModel
import com.roletavision.studio.ui.components.BankrollConfigDialog
import com.roletavision.studio.ui.components.CorrectLastRoundDialog
import com.roletavision.studio.ui.components.PreloadImportDialog
import com.roletavision.studio.ui.screens.IntegratedBrowserScreen
import com.roletavision.studio.ui.screens.LiveTableScreen
import com.roletavision.studio.ui.screens.PatternsScreen
import com.roletavision.studio.ui.screens.StrategiesLearningScreen
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianSurface
import com.roletavision.studio.ui.theme.PlayerBlueBg
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.RoletaVisionTheme
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object RouteMesa

@Serializable
data object RoutePadroes

@Serializable
data object RouteEstrategias

@Serializable
data object RouteNavegador

private data class NavDestinationItem(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val TopNavItems = listOf(
    NavDestinationItem(RouteMesa, "Mesa", Icons.Default.Casino, "nav_mesa"),
    NavDestinationItem(RoutePadroes, "Padrões", Icons.Default.Analytics, "nav_padroes"),
    NavDestinationItem(RouteEstrategias, "16 Estrat.", Icons.Default.Psychology, "nav_estrategias"),
    NavDestinationItem(RouteNavegador, "Navegador", Icons.Default.Language, "nav_navegador")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            RoletaVisionTheme {
                RoletaVisionApp()
            }
        }
    }
}

@Composable
fun RoletaVisionApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPreloadDialog by remember { mutableStateOf(false) }
    var showCorrectDialog by remember { mutableStateOf(false) }
    var showBankrollDialog by remember { mutableStateOf(false) }
    var pendingCropIsPlateOnly by remember { mutableStateOf(true) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.scanScreenshotFromUri(uri, pendingCropIsPlateOnly)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(viewModel.buildBackupJson().toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(
                    if (ok) "Backup JSON exportado com sucesso." else "Falha ao gravar backup JSON."
                )
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(viewModel.buildCsvExport().toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(
                    if (ok) "CSV exportado com sucesso." else "Falha ao gravar CSV."
                )
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    snackbarHostState.showSnackbar("Ficheiro vazio ou ilegível.")
                } else {
                    viewModel.restoreFromJson(raw) { _, msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                }
            }
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isOnBrowser = currentDest?.hasRoute<RouteNavegador>() == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && !isOnBrowser) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        contentColor = SlateText,
                        tonalElevation = 0.dp
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = when (item.route) {
                                RouteMesa -> currentDest?.hasRoute<RouteMesa>() == true
                                RoutePadroes -> currentDest?.hasRoute<RoutePadroes>() == true
                                RouteEstrategias -> currentDest?.hasRoute<RouteEstrategias>() == true
                                RouteNavegador -> currentDest?.hasRoute<RouteNavegador>() == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PlayerBlueBright,
                                    selectedTextColor = PlayerBlueBright,
                                    indicatorColor = PlayerBlueBg,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        contentColor = SlateText
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = when (item.route) {
                                RouteMesa -> currentDest?.hasRoute<RouteMesa>() == true
                                RoutePadroes -> currentDest?.hasRoute<RoutePadroes>() == true
                                RouteEstrategias -> currentDest?.hasRoute<RouteEstrategias>() == true
                                RouteNavegador -> currentDest?.hasRoute<RouteNavegador>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PlayerBlueBright,
                                    selectedTextColor = PlayerBlueBright,
                                    indicatorColor = PlayerBlueBg,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("${item.testTag}_rail")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteMesa,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    composable<RouteMesa> {
                        LiveTableScreen(
                            state = state,
                            onOpenBrowser = { navigateTo(RouteNavegador) },
                            onOpenPreload = { showPreloadDialog = true },
                            onOpenCorrectLast = { showCorrectDialog = true },
                            onOpenBankrollConfig = { showBankrollDialog = true },
                            onAddManualRound = { outcome, winNum, betPlaced, onErr ->
                                viewModel.addManualRound(
                                    outcome = outcome,
                                    winningTotal = winNum,
                                    countAsPlacedBet = betPlaced,
                                    onError = onErr
                                )
                            },
                            onSubmitQuickCommand = { cmd, winNum, betPlaced, onErr, onOk ->
                                viewModel.submitQuickCommand(
                                    rawCommand = cmd,
                                    selectedWinningNum = winNum,
                                    countAsPlacedBet = betPlaced,
                                    onError = onErr,
                                    onSuccess = onOk
                                )
                            },
                            onUndoLast = { viewModel.undoLastRound() },
                            onResetSession = { viewModel.resetSessionZeroPercent() },
                            onLoadSample = { viewModel.loadSampleSession() },
                            onToggleSound = { viewModel.setSoundAlertsEnabled(it) }
                        )
                    }

                    composable<RoutePadroes> {
                        PatternsScreen(state = state)
                    }

                    composable<RouteEstrategias> {
                        StrategiesLearningScreen(
                            state = state,
                            onRunSelfTests = { viewModel.runSelfTests() },
                            onExportJsonBackup = {
                                exportJsonLauncher.launch("roletavision-bacbo-backup.json")
                            },
                            onExportCsv = {
                                exportCsvLauncher.launch("roletavision-bacbo-historico.csv")
                            },
                            onImportJsonBackup = {
                                importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            onClearPersistentMemory = { viewModel.clearGlobalMemory() }
                        )
                    }

                    composable<RouteNavegador> {
                        IntegratedBrowserScreen(
                            state = state,
                            onAddManualRound = { outcome, winNum, betPlaced, onErr ->
                                viewModel.addManualRound(
                                    outcome = outcome,
                                    winningTotal = winNum,
                                    countAsPlacedBet = betPlaced,
                                    onError = onErr
                                )
                            },
                            onCaptureBrowserPrint = { bitmap ->
                                viewModel.scanScreenshotBitmap(bitmap, cropIsPlateOnly = false) {
                                    showPreloadDialog = true
                                }
                            },
                            onUndoLast = { viewModel.undoLastRound() },
                            onResetSession = { viewModel.resetSessionZeroPercent() },
                            onOpenPreload = { showPreloadDialog = true },
                            onSetBrowserUrl = { viewModel.setBrowserUrl(it) },
                            onReturnToDashboard = { navigateTo(RouteMesa) }
                        )
                    }
                }
            }
        }
    }

    if (showPreloadDialog) {
        PreloadImportDialog(
            stagedItems = state.stagedPreloadItems,
            stagedNote = state.stagedPreloadNote,
            isScanningScreenshot = state.isScanningScreenshot,
            onPickPhoto = { cropOnly ->
                pendingCropIsPlateOnly = cropOnly
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onUpdateStagedItem = { idx, out, tot -> viewModel.updateStagedItem(idx, out, tot) },
            onRemoveStagedItem = { idx -> viewModel.removeStagedItem(idx) },
            onClearStaged = { viewModel.clearStagedItems() },
            onCommitItems = { items, replace -> viewModel.importBatchItems(items, replace) },
            onDismiss = { showPreloadDialog = false }
        )
    }

    val lastRound = state.rounds.lastOrNull()
    if (showCorrectDialog && lastRound != null) {
        CorrectLastRoundDialog(
            lastRound = lastRound,
            onConfirm = { outcome, pTotal, bTotal, note ->
                viewModel.correctLastRound(
                    outcome = outcome,
                    playerTotal = pTotal,
                    bankerTotal = bTotal,
                    winningTotal = null,
                    note = note
                ) { ok, msg ->
                    if (ok) showCorrectDialog = false
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
            onDismiss = { showCorrectDialog = false }
        )
    }

    if (showBankrollDialog) {
        BankrollConfigDialog(
            current = state.prefs.bankrollConfig,
            onSave = { viewModel.updateBankrollConfig(it) },
            onDismiss = { showBankrollDialog = false }
        )
    }
}
