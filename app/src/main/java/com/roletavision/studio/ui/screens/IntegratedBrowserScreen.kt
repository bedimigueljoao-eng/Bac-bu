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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.viewinterop.AndroidView
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.EntryDecision
import com.roletavision.studio.engine.formatBetOptionShort
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.EmeraldWinBg
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianElevated
import com.roletavision.studio.ui.theme.ObsidianSurface
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.RoseLossBg
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBright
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

    val splitPresets = remember { listOf(0.56f, 0.45f, 0.66f) }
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
                .background(ObsidianSurface)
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
                    placeholder = { Text("https://www.kwanzabet.ao") },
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
                    textStyle = MaterialTheme.typography.bodySmall,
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

            // Control strip (Print-only manual reader — zero automatic scanning or tokens)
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
                                    quickStatusMsg = "Não foi possível capturar a vista; use Print / Lote da galeria."
                                }
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin),
                    modifier = Modifier.testTag("browser_capture_print_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp), tint = ObsidianBg)
                    Spacer(Modifier.width(4.dp))
                    Text("Ler Print", color = ObsidianBg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenPreload,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("browser_preload_top_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print / Lote", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { splitPresetIdx = (splitPresetIdx + 1) % splitPresets.size },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("browser_split_toggle")
                ) {
                    Icon(Icons.Default.Splitscreen, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tela ${(currentSplitRatio * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = {
                        urlInput = DEFAULT_KWANZABET_URL
                        sslWarning = null
                        onSetBrowserUrl(DEFAULT_KWANZABET_URL)
                        webViewRef?.loadUrl(DEFAULT_KWANZABET_URL)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("browser_kwanzabet_preset")
                ) {
                    Text("Kwanzabet", style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = onReturnToDashboard,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                    modifier = Modifier.testTag("browser_return_dashboard")
                ) {
                    Icon(Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text("Painel", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = PlayerBlueBright,
                    trackColor = ObsidianBg
                )
            }

            if (sslWarning != null) {
                Text(
                    text = sslWarning ?: "",
                    style = MaterialTheme.typography.labelSmall,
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

        // 3. Bottom Split Pane: Compact Bac Bo Decision & Print/Manual Controls
        val strat = state.analysis.strategies
        val isEntry = strat.entryDecision == EntryDecision.PODES_APOSTAR
        val bannerBg by animateColorAsState(
            targetValue = if (isEntry) EmeraldWinBg else RoseLossBg,
            label = "browser_banner_bg"
        )
        val bannerBorder = if (isEntry) EmeraldWin else RoseLoss

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f - currentSplitRatio)
                .background(ObsidianBg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bannerBg)
                    .border(1.dp, bannerBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isEntry) "PODES APOSTAR" else "NÃO APOSTAR",
                        style = MaterialTheme.typography.titleMedium,
                        color = bannerBorder,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = strat.reasons.firstOrNull() ?: state.cycleStatus.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatBetOptionShort(strat.recommendedBet),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%%", strat.realisticProbPct),
                        style = MaterialTheme.typography.titleSmall,
                        color = bannerBorder
                    )
                }
            }

            val last5 = state.analysis.statistics.last5Evaluations
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Últ.5:", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    for (i in 0 until 5) {
                        val item = last5.getOrNull(i)
                        val color = when {
                            item == null -> BorderSlate
                            item.hit -> EmeraldWin
                            else -> RoseLoss
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                    Text(
                        text = "· ${state.rounds.size} jog.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (countAsBet) "Apostar" else "Obs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                    Switch(checked = countAsBet, onCheckedChange = { countAsBet = it })
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                (2..12).forEach { num ->
                    val selected = selectedNum == num
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) PlayerBlue else ObsidianElevated)
                            .border(1.dp, if (selected) PlayerBlueBright else BorderSlate, RoundedCornerShape(8.dp))
                            .clickable { selectedNum = if (selected) null else num }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = num.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else SlateText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("browser_add_player")
                ) {
                    Text("+ AZUL", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onAddManualRound(BacBoOutcome.T, selectedNum, countAsBet) { quickStatusMsg = it }
                        selectedNum = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TieGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("browser_add_tie")
                ) {
                    Text("+ AMAR.", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onAddManualRound(BacBoOutcome.B, selectedNum, countAsBet) { quickStatusMsg = it }
                        selectedNum = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerRed),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("browser_add_banker")
                ) {
                    Text("+ VERM.", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            if (quickStatusMsg != null) {
                Text(
                    text = quickStatusMsg ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = TieGoldBright
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPreload,
                    modifier = Modifier.testTag("browser_preload_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print / Lote")
                }
                OutlinedButton(
                    onClick = onUndoLast,
                    enabled = state.rounds.isNotEmpty(),
                    modifier = Modifier.testTag("browser_undo_button")
                ) {
                    Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Desfazer")
                }
                OutlinedButton(
                    onClick = onResetSession,
                    modifier = Modifier.testTag("browser_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Zerar 0%")
                }
            }
        }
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
