package com.roletavision.studio.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.roletavision.studio.engine.BacBoBetOption
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BreakdownStat
import com.roletavision.studio.engine.EntryDecision
import com.roletavision.studio.engine.formatBetOptionShort
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BankerRedLight
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.BorderSubtle
import com.roletavision.studio.ui.theme.DarkInk
import com.roletavision.studio.ui.theme.EmeraldBright
import com.roletavision.studio.ui.theme.EmeraldLight
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.EmeraldWinBg
import com.roletavision.studio.ui.theme.JetBrainsMonoFamily
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.ObsidianSurface
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.PlayerBlueLight
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.RoseLossBg
import com.roletavision.studio.ui.theme.SlateDim
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateSecondary
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBg
import com.roletavision.studio.ui.theme.TieGoldBright
import com.roletavision.studio.ui.theme.TieGoldLight
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private const val DEFAULT_KWANZABET_URL = "https://www.kwanzabet.ao"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun normalizeUrlInput(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return DEFAULT_KWANZABET_URL
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return trimmed
    }
    return "https://$trimmed"
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntegratedBrowserScreen(
    state: MainUiState,
    onAddManualRound: (BacBoOutcome, Int?, Boolean, (String) -> Unit) -> Unit,
    onCaptureBrowserPrint: (Bitmap) -> Unit,
    onUndoLast: () -> Unit,
    onResetSession: () -> Unit,
    onOpenPreload: () -> Unit,
    onSetBrowserUrl: (String) -> Unit,
    onReturnToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val scope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var urlInput by remember(state.prefs.browserUrl) { mutableStateOf(state.prefs.browserUrl) }
    var loadProgress by remember { mutableIntStateOf(100) }
    var sslWarning by remember { mutableStateOf<String?>(null) }

    val splitPresets = remember { listOf(0.54f, 0.44f, 0.64f) }
    var splitPresetIdx by remember { mutableIntStateOf(0) }
    val currentSplitRatio = splitPresets[splitPresetIdx]

    var selectedNum by remember { mutableStateOf<Int?>(null) }
    var countAsBet by remember { mutableStateOf(true) }
    var quickStatusMsg by remember { mutableStateOf<String?>(null) }
    var webViewWindowRect by remember { mutableStateOf<Rect?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onReturnToDashboard()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Compact Browser Top Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBg)
                .border(1.dp, BorderSlate)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) wv.goBack() else onReturnToDashboard()
                    },
                    modifier = Modifier.testTag("browser_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    placeholder = { Text("https://www.kwanzabet.ao", fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val normalized = normalizeUrlInput(urlInput)
                            urlInput = normalized
                            sslWarning = null
                            onSetBrowserUrl(normalized)
                            webViewRef?.loadUrl(normalized)
                        }
                    ),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("browser_url_input")
                )

                IconButton(
                    onClick = { webViewRef?.reload() },
                    modifier = Modifier.testTag("browser_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Recarregar página")
                }

                IconButton(
                    onClick = {
                        val target = normalizeUrlInput(urlInput)
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                        }
                    },
                    modifier = Modifier.testTag("browser_open_external_button")
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir no Chrome")
                }
            }

            // Print-only action strip matching original split-screen controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val win = activity?.window
                        val rect = webViewWindowRect
                        if (win == null || rect == null || rect.width() < 40 || rect.height() < 40) {
                            onOpenPreload()
                        } else {
                            scope.launch {
                                val bmp = captureWindowRectBitmap(win, rect, mainHandler)
                                if (bmp != null) {
                                    onCaptureBrowserPrint(bmp)
                                } else {
                                    quickStatusMsg = "Use Print / Lote da galeria."
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin, contentColor = DarkInk),
                    modifier = Modifier.testTag("browser_capture_print_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp), tint = DarkInk)
                    Spacer(Modifier.width(4.dp))
                    Text("Ler Print", color = DarkInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenPreload,
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("browser_preload_top_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print / Lote", fontSize = 11.sp, color = SlateText)
                }

                OutlinedButton(
                    onClick = { splitPresetIdx = (splitPresetIdx + 1) % splitPresets.size },
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("browser_split_toggle")
                ) {
                    Icon(Icons.Default.Splitscreen, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tela ${(currentSplitRatio * 100).roundToInt()}%", fontSize = 11.sp, color = SlateText)
                }

                OutlinedButton(
                    onClick = {
                        urlInput = DEFAULT_KWANZABET_URL
                        sslWarning = null
                        onSetBrowserUrl(DEFAULT_KWANZABET_URL)
                        webViewRef?.loadUrl(DEFAULT_KWANZABET_URL)
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("browser_kwanzabet_preset")
                ) {
                    Text("Kwanzabet", fontSize = 11.sp, color = SlateText)
                }

                Button(
                    onClick = onReturnToDashboard,
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TieGoldBright, contentColor = DarkInk),
                    modifier = Modifier.testTag("browser_return_dashboard")
                ) {
                    Icon(Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(14.dp), tint = DarkInk)
                    Spacer(Modifier.width(4.dp))
                    Text("Painel", color = DarkInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = PlayerBlueBright,
                    trackColor = ObsidianSurface
                )
            }

            if (sslWarning != null) {
                Text(
                    text = sslWarning ?: "",
                    fontSize = 10.sp,
                    color = RoseLoss,
                    maxLines = 2
                )
            }
        }

        // 2. Top Split Pane: Live Casino WebView
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(currentSplitRatio)
                .heightIn(min = 180.dp)
                .background(Color.Black)
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    webViewWindowRect = Rect(
                        b.left.roundToInt(),
                        b.top.roundToInt(),
                        b.right.roundToInt(),
                        b.bottom.roundToInt()
                    )
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString = userAgentString.replace("; wv", "")
                        }
                        val webView = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(webView, true)
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString() ?: return false
                                return if (u.startsWith("http://") || u.startsWith("https://")) {
                                    false
                                } else {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                    }
                                    true
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) {
                                    urlInput = url
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?
                            ) {
                                handler?.cancel()
                                sslWarning = "Ligação SSL bloqueada por segurança (${error?.primaryError ?: -1})."
                            }
                        }
                        loadUrl(normalizeUrlInput(state.prefs.browserUrl))
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Bottom Split Pane matching exact original split-screen cockpit (App.tsx lines 1004-1200)
        val strat = state.analysis.strategies
        val stats = state.analysis.statistics
        val surf = state.analysis.streaks.surf
        val isEntry = strat.entryDecision == EntryDecision.PODES_APOSTAR
        val bannerBg by animateColorAsState(
            targetValue = if (isEntry) EmeraldWinBg.copy(alpha = 0.65f) else ObsidianCard,
            label = "browser_banner_bg"
        )
        val bannerBorder = if (isEntry) EmeraldWin.copy(alpha = 0.6f) else TieGold.copy(alpha = 0.45f)
        val passedCount = strat.entryGateChecks.count { it.passed }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f - currentSplitRatio)
                .background(ObsidianBg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Compact Decision Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(bannerBg)
                    .border(1.dp, bannerBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (isEntry) EmeraldWin else TieGold.copy(alpha = 0.22f))
                                .border(1.dp, if (isEntry) EmeraldBright else TieGold.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isEntry) "PODES APOSTAR" else "NÃO APOSTAR",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isEntry) DarkInk else TieGoldLight
                            )
                        }
                        Text(
                            text = formatBetOptionShort(strat.recommendedBet),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isEntry) {
                                String.format(Locale.US, "%.1f%% ±%d%%", strat.realisticProbPct, strat.uncertaintyPct)
                            } else {
                                "$passedCount/${strat.entryGateChecks.size} crit."
                            },
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateSecondary
                        )
                    }
                    Text(
                        text = surf.recommendation.name,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = TieGoldBright
                    )
                }
                Text(
                    text = if (isEntry) {
                        "${strat.stakeSplitLabel} · ${state.analysis.derivedRoads.summary}"
                    } else {
                        strat.blockedReason ?: state.analysis.derivedRoads.summary
                    },
                    fontSize = 10.sp,
                    color = SlateSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Compact Last 5 Cards
            val last5 = stats.last5Evaluations
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until 5) {
                    val ev = last5.getOrNull(i)
                    if (ev == null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianBg)
                                .border(1.dp, BorderSlate, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("—", fontSize = 10.sp, color = SlateDim)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (ev.hit) EmeraldWinBg.copy(alpha = 0.4f) else RoseLossBg.copy(alpha = 0.4f))
                                .border(
                                    1.dp,
                                    if (ev.hit) EmeraldWin.copy(alpha = 0.5f) else RoseLoss.copy(alpha = 0.5f),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(4.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("#${ev.roundNumber}", fontFamily = JetBrainsMonoFamily, fontSize = 8.sp, color = SlateSecondary)
                                Icon(
                                    imageVector = if (ev.hit) Icons.Default.CheckCircle else Icons.Default.Close,
                                    contentDescription = null,
                                    tint = if (ev.hit) EmeraldBright else RoseLoss,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                            Text(
                                text = "${formatBetOptionShort(ev.predictedBet)}→${formatOutcomeShort(ev.actualOutcome)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.sp,
                                color = SlateSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (ev.hit) "CERTO" else "ERRADO",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (ev.hit) EmeraldBright else RoseLoss
                            )
                        }
                    }
                }
            }

            // 4-Column Quick % by Color + Doubles
            val statP = stats.byOption[BacBoOutcome.P] ?: BreakdownStat("Azul")
            val statB = stats.byOption[BacBoOutcome.B] ?: BreakdownStat("Verm.")
            val statT = stats.byOption[BacBoOutcome.T] ?: BreakdownStat("Amar.")
            val statPT = stats.byBetOption[BacBoBetOption.PT] ?: BreakdownStat("PT")
            val statBT = stats.byBetOption[BacBoBetOption.BT] ?: BreakdownStat("BT")

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                QuickColorStatTile("AZUL", statP, PlayerBlue.copy(alpha = 0.35f), PlayerBlueBright, Modifier.weight(1f))
                QuickColorStatTile("VERM.", statB, BankerRed.copy(alpha = 0.35f), BankerRedBright, Modifier.weight(1f))
                QuickColorStatTile("AMAR.", statT, TieGold.copy(alpha = 0.35f), TieGoldBright, Modifier.weight(1f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianCard)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(6.dp))
                        .padding(5.dp)
                ) {
                    Text("DUPLAS", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = SlateText)
                    Text("A+E ${statPT.hitRatePct.toInt()}%", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = PlayerBlueLight)
                    Text("V+E ${statBT.hitRatePct.toInt()}%", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = BankerRedLight)
                }
            }

            // Single-row 2..12 Amber selector matching App.tsx
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (2..12).forEach { num ->
                    val selected = selectedNum == num
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (selected) TieGoldBright else ObsidianCard)
                            .border(1.dp, if (selected) TieGoldBright else BorderSubtle, RoundedCornerShape(5.dp))
                            .clickable { selectedNum = if (selected) null else num },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = num.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = if (selected) DarkInk else SlateSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(enabled = strat.recommendedBet != BacBoBetOption.NONE) {
                        countAsBet = !countAsBet
                    }
                ) {
                    Checkbox(
                        checked = countAsBet && strat.recommendedBet != BacBoBetOption.NONE,
                        enabled = strat.recommendedBet != BacBoBetOption.NONE,
                        onCheckedChange = { countAsBet = it },
                        colors = CheckboxDefaults.colors(checkedColor = EmeraldWin, checkmarkColor = DarkInk)
                    )
                    Text(
                        text = if (strat.recommendedBet == BacBoBetOption.NONE) "Sem entrada (só registo)" else "Contar como aposta efetiva",
                        fontSize = 10.sp,
                        color = SlateSecondary
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.1fms", state.analysis.analysisDurationMs),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = SlateMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = {
                        onAddManualRound(BacBoOutcome.P, selectedNum, countAsBet) { quickStatusMsg = it }
                        selectedNum = null
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("browser_add_player")
                ) {
                    Text(if (selectedNum != null) "+ AZUL ($selectedNum)" else "+ AZUL", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onAddManualRound(BacBoOutcome.T, selectedNum, countAsBet) { quickStatusMsg = it }
                        selectedNum = null
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TieGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("browser_add_tie")
                ) {
                    Text(if (selectedNum != null) "+ AMAR ($selectedNum)" else "+ AMAR.", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onAddManualRound(BacBoOutcome.B, selectedNum, countAsBet) { quickStatusMsg = it }
                        selectedNum = null
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BankerRed),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("browser_add_banker")
                ) {
                    Text(if (selectedNum != null) "+ VERM ($selectedNum)" else "+ VERM.", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (quickStatusMsg != null) {
                Text(
                    text = quickStatusMsg ?: "",
                    fontSize = 10.sp,
                    color = TieGoldBright
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPreload,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.testTag("browser_preload_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print / Lote", fontSize = 11.sp, color = SlateText)
                }
                OutlinedButton(
                    onClick = onUndoLast,
                    enabled = state.rounds.isNotEmpty(),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.testTag("browser_undo_button")
                ) {
                    Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Desfazer", fontSize = 11.sp, color = SlateText)
                }
                OutlinedButton(
                    onClick = onResetSession,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TieGold.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("browser_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp), tint = TieGoldLight)
                    Spacer(Modifier.width(4.dp))
                    Text("Zerar 0%", fontSize = 11.sp, color = TieGoldLight)
                }
            }
        }
    }
}

@Composable
private fun QuickColorStatTile(
    title: String,
    stat: BreakdownStat,
    borderColor: Color,
    titleColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianCard)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(5.dp)
    ) {
        Text(title, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = titleColor)
        Text("${stat.hitRatePct.toInt()}% OK", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = EmeraldBright)
        Text("${stat.errorRatePct.toInt()}% Err", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = RoseLoss)
    }
}

private suspend fun captureWindowRectBitmap(
    window: android.view.Window,
    rect: Rect,
    handler: Handler
): Bitmap? = suspendCancellableCoroutine { cont ->
    val w = rect.width().coerceAtLeast(1)
    val h = rect.height().coerceAtLeast(1)
    val bmp = runCatching { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }.getOrNull()
    if (bmp == null) {
        if (cont.isActive) cont.resume(null)
        return@suspendCancellableCoroutine
    }
    try {
        PixelCopy.request(
            window,
            rect,
            bmp,
            { copyResult ->
                if (copyResult == PixelCopy.SUCCESS) {
                    if (cont.isActive) cont.resume(bmp)
                } else {
                    if (!bmp.isRecycled) bmp.recycle()
                    if (cont.isActive) cont.resume(null)
                }
            },
            handler
        )
    } catch (_: Exception) {
        if (!bmp.isRecycled) bmp.recycle()
        if (cont.isActive) cont.resume(null)
    }
}
