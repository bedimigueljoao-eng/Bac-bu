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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.DarkInk
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.OutfitFamily
import com.roletavision.studio.ui.theme.RoletaVisionTheme
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBright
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

private data class TopTabItem(
    val route: Any,
    val wideLabel: String,
    val compactLabel: String,
    val testTag: String
)

private val TopTabs = listOf(
    TopTabItem(RouteMesa, "Mesa ao Vivo", "Mesa", "nav_mesa"),
    TopTabItem(RoutePadroes, "Padrões & Surf", "Surf & Padrões", "nav_padroes"),
    TopTabItem(RouteEstrategias, "Estratégias & IA", "IA", "nav_estrategias"),
    TopTabItem(RouteNavegador, "Navegador", "Navegador", "nav_navegador")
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
        val isWide = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isOnBrowser) {
                    RoletaVisionTopHeader(
                        currentDestRoute = when {
                            currentDest?.hasRoute<RoutePadroes>() == true -> RoutePadroes
                            currentDest?.hasRoute<RouteEstrategias>() == true -> RouteEstrategias
                            currentDest?.hasRoute<RouteNavegador>() == true -> RouteNavegador
                            else -> RouteMesa
                        },
                        isWide = isWide,
                        onSelectTab = { navigateTo(it) },
                        onOpenBrowser = { navigateTo(RouteNavegador) }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = RouteMesa,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable<RouteMesa> {
                    LiveTableScreen(
                        state = state,
                        onOpenPreload = { showPreloadDialog = true },
                        onOpenCorrectLast = { showCorrectDialog = true },
                        onOpenBankrollConfig = { showBankrollDialog = true },
                        onUpdateBankrollConfig = { viewModel.updateBankrollConfig(it) },
                        onAddManualRound = { outcome, pTotal, bTotal, winNum, betPlaced, onErr ->
                            viewModel.addManualRound(
                                outcome = outcome,
                                playerTotal = pTotal,
                                bankerTotal = bTotal,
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
                        onResetAllClearMemory = { viewModel.resetAllClearMemory() },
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

@Composable
private fun RoletaVisionTopHeader(
    currentDestRoute: Any,
    isWide: Boolean,
    onSelectTab: (Any) -> Unit,
    onOpenBrowser: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBg.copy(alpha = 0.97f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectTab(RouteMesa) }
                    .padding(end = 6.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_art_1797000395767),
                    contentDescription = "RoletaVision",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.dp, TieGold.copy(alpha = 0.55f), CircleShape)
                )
                Text(
                    text = "RoletaVision",
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = SlateText
                )
            }

            if (isWide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TopTabs.forEach { tab ->
                        val selected = currentDestRoute == tab.route
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onSelectTab(tab.route) }
                                .padding(horizontal = 6.dp)
                                .testTag(tab.testTag),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = tab.wideLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) SlateText else SlateMuted
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(2.dp)
                                    .background(if (selected) TieGoldBright else Color.Transparent)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onOpenBrowser,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldWin,
                    contentColor = DarkInk
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("top_open_browser_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = DarkInk
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isWide) "Abrir Navegador" else "Navegador",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkInk
                )
            }
        }

        if (!isWide) {
            HorizontalDivider(thickness = 1.dp, color = BorderSlate)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                TopTabs.forEach { tab ->
                    val selected = currentDestRoute == tab.route
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable { onSelectTab(tab.route) }
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.compactLabel,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) SlateText else SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (selected) TieGoldBright else Color.Transparent)
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = BorderSlate)
    }
}
