package com.roletavision.studio.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.R
import com.roletavision.studio.engine.BacBoBetOption
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BankrollStatus
import com.roletavision.studio.engine.EntryDecision
import com.roletavision.studio.engine.RoundCyclePhase
import com.roletavision.studio.engine.formatBetOptionShort
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.components.RoadScoreboardCard
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBg
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.ObsidianElevated
import com.roletavision.studio.ui.theme.ObsidianSurface
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBg
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBg
import com.roletavision.studio.ui.theme.TieGoldBright
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTableScreen(
    state: MainUiState,
    onOpenBrowser: () -> Unit,
    onOpenPreload: () -> Unit,
    onOpenCorrectLast: () -> Unit,
    onOpenBankrollConfig: () -> Unit,
    onAddManualRound: (BacBoOutcome, Int?, Boolean, (String) -> Unit) -> Unit,
    onSubmitQuickCommand: (String, Int?, Boolean, (String) -> Unit, (String) -> Unit) -> Unit,
    onUndoLast: () -> Unit,
    onResetSession: () -> Unit,
    onLoadSample: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTotal by remember { mutableStateOf<Int?>(null) }
    var countAsPlacedBet by remember { mutableStateOf(true) }
    var quickCmd by remember { mutableStateOf("") }
    var inputFeedback by remember { mutableStateOf<String?>(null) }

    val strat = state.analysis.strategies
    val stats = state.analysis.statistics
    val probs = state.analysis.probabilities
    val plan = state.bankrollPlan

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_bacbo_banner_1797000396071),
                    contentDescription = "Mesa Bac Bo Ao Vivo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBg.copy(alpha = 0.92f),
                                    ObsidianBg.copy(alpha = 0.72f),
                                    ObsidianBg.copy(alpha = 0.48f)
                                )
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BAC BO AO VIVO · KWANZABET",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TieGoldBright
                                )
                                Text(
                                    text = "RoletaVision Studio",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SlateText
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onToggleSound(!state.prefs.soundAlertsEnabled) },
                                    modifier = Modifier.testTag("toggle_sound_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.prefs.soundAlertsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                        contentDescription = if (state.prefs.soundAlertsEnabled) "Silenciar alerta" else "Ativar alerta sonoro",
                                        tint = if (state.prefs.soundAlertsEnabled) EmeraldWin else SlateMuted
                                    )
                                }
                                Button(
                                    onClick = onOpenBrowser,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                                    modifier = Modifier.testTag("open_browser_banner_button")
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Abrir Mesa", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.cycleStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.cycleStatus.phase == RoundCyclePhase.BETTING_WINDOW) EmeraldWin else TieGoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Sessão #${state.prefs.persistentMemory.sessionsCount} · ${state.rounds.size} jogadas",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateText
                            )
                        }
                    }
                }
            }
        }

        // Status Feedback Banner
        state.statusBannerMessage?.let { msg ->
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlayerBlueBg)
                        .border(1.dp, PlayerBlueBright.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = SlateText)
                }
            }
        }

        // Decision & Consensus Card
        item {
            val isGo = strat.entryDecision == EntryDecision.PODES_APOSTAR
            val borderColor by animateColorAsState(
                targetValue = when {
                    isGo -> EmeraldWin
                    strat.statusLabel.name.contains("BLOQUEADO") -> RoseLoss
                    else -> BorderSlate
                },
                label = "decision_border"
            )
            val badgeBg = when (strat.recommendedBet) {
                BacBoBetOption.P -> PlayerBlue
                BacBoBetOption.B -> BankerRed
                BacBoBetOption.T -> TieGold
                BacBoBetOption.PT -> PlayerBlue
                BacBoBetOption.BT -> BankerRed
                BacBoBetOption.NONE -> ObsidianElevated
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCard)
                    .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGo) "PODES APOSTAR" else strat.statusLabel.display,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isGo) EmeraldWin else TieGoldBright
                        )
                        Text(
                            text = "${strat.marketRegimeLabel} · ${strat.agreeingCount}/${strat.totalStrategies} estratégias",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(badgeBg)
                            .border(
                                1.dp,
                                if (strat.tieHedgeActive) TieGoldBright else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatBetOptionShort(strat.recommendedBet),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1f%% (±%d%%)",
                                    strat.realisticProbPct,
                                    strat.uncertaintyPct
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                // 6 Entry Gates Chips
                val passedGates = strat.entryGateChecks.count { it.passed }
                Text(
                    text = "Portões de Entrada ($passedGates/${strat.entryGateChecks.size}):",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    strat.entryGateChecks.forEach { gate ->
                        val chipBg = if (gate.passed) EmeraldWin.copy(alpha = 0.14f) else RoseLoss.copy(alpha = 0.14f)
                        val chipBorder = if (gate.passed) EmeraldWin.copy(alpha = 0.4f) else RoseLoss.copy(alpha = 0.4f)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (gate.passed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (gate.passed) EmeraldWin else RoseLoss,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = gate.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (gate.passed) EmeraldWin else RoseLoss
                            )
                        }
                    }
                }

                if (!strat.blockedReason.isNullOrBlank()) {
                    Text(
                        text = "Bloqueio: ${strat.blockedReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TieGoldBright
                    )
                }
                if (!strat.flipHandAlert.isNullOrBlank()) {
                    Text(
                        text = strat.flipHandAlert,
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseLoss
                    )
                }
                Text(
                    text = "${strat.galeAdvice} · ${state.analysis.streaks.surf.summary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                strat.reasons.take(2).forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateText
                    )
                }
            }
        }

        // Dual Bet / Chess EV Card (when present)
        strat.dualBetRisk?.let { dual ->
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCard)
                        .border(1.dp, TieGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Xadrez & Cobertura Dupla (${dual.primaryLabel})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TieGoldBright
                        )
                        Text(
                            text = String.format(Locale.US, "EV %+.1f%%", dual.expectedValuePct),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dual.expectedValuePct >= 0) EmeraldWin else SlateMuted
                        )
                    }
                    Text(
                        text = dual.riskSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateText
                    )
                }
            }
        }

        // Quick Input Panel
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Registo Rápido da Mesa", style = MaterialTheme.typography.titleMedium, color = SlateText)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (countAsPlacedBet) "Apostar" else "Observar",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (countAsPlacedBet) EmeraldWin else SlateMuted
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = countAsPlacedBet,
                            onCheckedChange = { countAsPlacedBet = it },
                            modifier = Modifier.testTag("switch_count_bet")
                        )
                    }
                }

                // 2..12 quick number selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (2..12).forEach { n ->
                        val isSel = selectedTotal == n
                        val bg = when {
                            isSel -> PlayerBlue
                            n == 2 || n == 12 -> TieGoldBg
                            else -> ObsidianSurface
                        }
                        val brd = when {
                            isSel -> PlayerBlueBright
                            n == 2 || n == 12 -> TieGold
                            else -> BorderSlate
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .border(1.dp, brd, RoundedCornerShape(8.dp))
                                .clickable { selectedTotal = if (isSel) null else n }
                                .testTag("quick_num_$n"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = n.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSel) Color.White else SlateText
                            )
                        }
                    }
                }

                // P / T / B Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            inputFeedback = null
                            onAddManualRound(BacBoOutcome.P, selectedTotal, countAsPlacedBet) { err ->
                                inputFeedback = err
                            }
                            selectedTotal = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_player_button")
                    ) {
                        Text("+ AZUL", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            inputFeedback = null
                            onAddManualRound(BacBoOutcome.T, selectedTotal, countAsPlacedBet) { err ->
                                inputFeedback = err
                            }
                            selectedTotal = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TieGold),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(50.dp)
                            .testTag("add_tie_button")
                    ) {
                        Text("+ AMAR.", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            inputFeedback = null
                            onAddManualRound(BacBoOutcome.B, selectedTotal, countAsPlacedBet) { err ->
                                inputFeedback = err
                            }
                            selectedTotal = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BankerRed),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_banker_button")
                    ) {
                        Text("+ VERM.", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                // Quick command input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickCmd,
                        onValueChange = { quickCmd = it },
                        placeholder = { Text("Ex: 8 AZUL ou P8 B10 T7") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                onSubmitQuickCommand(
                                    quickCmd,
                                    selectedTotal,
                                    countAsPlacedBet,
                                    { err -> inputFeedback = err },
                                    { ok ->
                                        inputFeedback = ok
                                        quickCmd = ""
                                        selectedTotal = null
                                    }
                                )
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_command_input")
                    )
                    Button(
                        onClick = {
                            onSubmitQuickCommand(
                                quickCmd,
                                selectedTotal,
                                countAsPlacedBet,
                                { err -> inputFeedback = err },
                                { ok ->
                                    inputFeedback = ok
                                    quickCmd = ""
                                    selectedTotal = null
                                }
                            )
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("send_quick_command_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Enviar comando")
                    }
                }

                if (!inputFeedback.isNullOrBlank()) {
                    Text(inputFeedback!!, style = MaterialTheme.typography.bodySmall, color = TieGoldBright)
                }

                // Secondary Toolbar
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPreload,
                        modifier = Modifier.testTag("open_preload_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print / Lote")
                    }
                    OutlinedButton(
                        onClick = onUndoLast,
                        enabled = state.rounds.isNotEmpty(),
                        modifier = Modifier.testTag("undo_last_button")
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Desfazer")
                    }
                    OutlinedButton(
                        onClick = onOpenCorrectLast,
                        enabled = state.rounds.isNotEmpty(),
                        modifier = Modifier.testTag("correct_last_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Corrigir")
                    }
                    OutlinedButton(
                        onClick = onLoadSample,
                        modifier = Modifier.testTag("load_sample_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Demo 32×")
                    }
                    OutlinedButton(
                        onClick = onResetSession,
                        modifier = Modifier.testTag("reset_session_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Zerar 0%")
                    }
                }
            }
        }

        // Last 5 Evaluations & Real Hit Rate Metrics
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Placar Real (Últimas 5 Entradas)", style = MaterialTheme.typography.titleSmall, color = SlateText)
                    Text(
                        text = "${stats.livePredictions.hits}/${stats.livePredictions.suggestions} (${String.format(Locale.US, "%.1f", stats.livePredictions.hitRatePct)}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldWin
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (slot in 0 until 5) {
                        val ev = stats.last5Evaluations.getOrNull(slot)
                        val slotBg = when {
                            ev == null -> ObsidianSurface
                            ev.hit -> EmeraldWin.copy(alpha = 0.16f)
                            else -> RoseLoss.copy(alpha = 0.16f)
                        }
                        val slotBorder = when {
                            ev == null -> BorderSlate
                            ev.hit -> EmeraldWin.copy(alpha = 0.5f)
                            else -> RoseLoss.copy(alpha = 0.5f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(slotBg)
                                .border(1.dp, slotBorder, RoundedCornerShape(8.dp))
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (ev == null) {
                                Text("--", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (ev.hit) (if (ev.tieCovered) "EMPATE ✓" else "CERTO") else "ERRADO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ev.hit) EmeraldWin else RoseLoss,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${ev.predictedLabel} → ${ev.actualLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = SlateMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBox(
                        label = "Ao Vivo",
                        value = "${stats.livePredictions.hits}/${stats.livePredictions.suggestions}",
                        sub = "${String.format(Locale.US, "%.1f", stats.livePredictions.hitRatePct)}%",
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "Apostas Reais",
                        value = "${stats.placedBets.hits}/${stats.placedBets.suggestions}",
                        sub = "${String.format(Locale.US, "%.1f", stats.placedBets.hitRatePct)}%",
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "Backtest (${stats.importedCount})",
                        value = "${stats.historicalBacktest.hits}/${stats.historicalBacktest.suggestions}",
                        sub = "${String.format(Locale.US, "%.1f", stats.historicalBacktest.hitRatePct)}%",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Probabilities Breakdown Card
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Probabilidades Calibradas (2d6)", style = MaterialTheme.typography.titleSmall, color = SlateText)
                    Text(probs.statisticalConfidence.display, style = MaterialTheme.typography.labelSmall, color = TieGoldBright)
                }
                ProbabilityBarRow("Azul (Jogador)", probs.modelEstimate.player, probs.observed.player, 44.4, PlayerBlueBright)
                ProbabilityBarRow("Vermelho (Banca)", probs.modelEstimate.banker, probs.observed.banker, 44.4, BankerRedBright)
                ProbabilityBarRow("Amarelo (Empate)", probs.modelEstimate.tie, probs.observed.tie, 11.3, TieGoldBright)
                Text(probs.sampleQualityNote, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
        }

        // Bankroll & Gale Panel
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = EmeraldWin, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Gestão de Banca & Gale", style = MaterialTheme.typography.titleSmall, color = SlateText)
                            Text(
                                text = when (plan.status) {
                                    BankrollStatus.OPERANDO -> "Operando Normal"
                                    BankrollStatus.STOP_GREEN_META -> "Stop Green Atingido!"
                                    BankrollStatus.MODO_GORDURA -> "Modo Gordura (50% Stake)"
                                    BankrollStatus.STOP_LOSS -> "Stop Loss Atingido"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (plan.status == BankrollStatus.STOP_LOSS) RoseLoss else EmeraldWin
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenBankrollConfig,
                        modifier = Modifier.testTag("open_bankroll_config_button")
                    ) {
                        Text("Configurar")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBox(
                        label = "Banca Atual",
                        value = "${plan.lucroSessao.let { String.format(Locale.US, "%.0f Kz", state.prefs.bankrollConfig.bancaAtual) }}",
                        sub = String.format(Locale.US, "%+.1f%%", plan.lucroSessaoPct),
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "Entrada (G${plan.galeStep})",
                        value = String.format(Locale.US, "%.0f Kz", plan.stakeCor),
                        sub = String.format(Locale.US, "Tie: %.0f Kz", plan.stakeEmpate),
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "Retorno Empate",
                        value = String.format(Locale.US, "4x: %.0f", plan.retornoEmpate4x),
                        sub = String.format(Locale.US, "88x: %.0f", plan.retornoEmpate88x),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Bead Plate & Big Road / Derived Roads
        item {
            RoadScoreboardCard(
                beadPlate = state.analysis.beadPlate,
                derivedRoads = state.analysis.derivedRoads,
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianSurface)
            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleSmall, color = SlateText, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = SlateMuted, maxLines = 1)
    }
}

@Composable
private fun ProbabilityBarRow(
    label: String,
    modelPct: Double,
    obsPct: Double,
    theoPct: Double,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = SlateText)
            Text(
                text = String.format(Locale.US, "Mod %.1f%% · Obs %.1f%% · Teo %.1f%%", modelPct, obsPct, theoPct),
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { (modelPct / 100.0).toFloat().coerceIn(0f, 1f) },
            color = color,
            trackColor = ObsidianSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )
    }
}
