package com.roletavision.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.engine.BacBoBankrollConfig
import com.roletavision.studio.engine.BacBoBetOption
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BreakdownStat
import com.roletavision.studio.engine.RoundCyclePhase
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.components.BankrollEquityPanelCard
import com.roletavision.studio.ui.components.LiveTableActionBarCard
import com.roletavision.studio.ui.components.LiveTableHeroCard
import com.roletavision.studio.ui.components.RoadScoreboardCard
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
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBg
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.PlayerBlueLight
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.RoseLossBg
import com.roletavision.studio.ui.theme.SlateDim
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateSecondary
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBright
import com.roletavision.studio.ui.theme.TieGoldLight
import java.util.Locale

@Composable
fun LiveTableScreen(
    state: MainUiState,
    onOpenPreload: () -> Unit,
    onOpenCorrectLast: () -> Unit,
    onOpenBankrollConfig: () -> Unit,
    onUpdateBankrollConfig: (BacBoBankrollConfig) -> Unit,
    onAddManualRound: (BacBoOutcome?, Int?, Int?, Int?, Boolean, (String) -> Unit) -> Unit,
    onSubmitQuickCommand: (String, Int?, Boolean, (String) -> Unit, (String) -> Unit) -> Unit,
    onUndoLast: () -> Unit,
    onResetSession: () -> Unit,
    onResetAllClearMemory: () -> Unit,
    onLoadSample: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTotal by remember { mutableStateOf<Int?>(null) }
    var countAsPlacedBet by remember { mutableStateOf(true) }
    var quickCmd by remember { mutableStateOf("") }
    var showTotalsForm by remember { mutableStateOf(false) }
    var pTotalInput by remember { mutableStateOf("") }
    var bTotalInput by remember { mutableStateOf("") }
    var inputFeedback by remember { mutableStateOf<String?>(null) }

    val stats = state.analysis.statistics
    val probs = state.analysis.probabilities
    val strat = state.analysis.strategies

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Action Bar & Counters (original BacBoDashboard top section)
        item {
            LiveTableActionBarCard(
                state = state,
                onOpenPreload = onOpenPreload,
                onToggleSound = onToggleSound,
                onLoadSample = onLoadSample,
                onUndoLast = onUndoLast,
                onOpenCorrectLast = onOpenCorrectLast,
                onResetSession = onResetSession,
                onResetAllClearMemory = onResetAllClearMemory,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        // Status feedback banner if active
        state.statusBannerMessage?.let { msg ->
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PlayerBlueBg.copy(alpha = 0.5f))
                        .border(1.dp, PlayerBlueBright.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(msg, fontSize = 12.sp, color = PlayerBlueLight)
                }
            }
        }

        // 2. Hero Recommended Bet + 3-Box Probabilities + Gates + Surf + Xadrez
        item {
            LiveTableHeroCard(
                state = state,
                onUpdateBankrollConfig = onUpdateBankrollConfig,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        // 3. Bankroll, Gale & Equity Curve Chart Panel
        item {
            BankrollEquityPanelCard(
                state = state,
                onUpdateBankrollConfig = onUpdateBankrollConfig,
                onOpenBankrollConfig = onOpenBankrollConfig,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        // 4. Last 5 Evaluations (CERTO / ERRADO)
        item {
            Last5EvaluationsSection(
                last5 = stats.last5Evaluations,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        // 5. Color Accuracy & Doubles Cards
        item {
            ColorAccuracySection(
                stats = stats,
                obsPlayer = probs.observed.player,
                obsBanker = probs.observed.banker,
                obsTie = probs.observed.tie,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        // 6. Quick Registration [2-12] -> [AZUL / AMARELO / VERMELHO] + Command + Optional Totals
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Registar Resultado [NÚMERO 2–12] → [COR]",
                            style = MaterialTheme.typography.titleMedium,
                            color = SlateText
                        )
                        Text(
                            text = "1º marque a soma (2 a 12) · 2º toque na cor para alimentar a grelha e a memória.",
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val cycleBg = when (state.cycleStatus.phase) {
                        RoundCyclePhase.BETTING_WINDOW -> EmeraldWin.copy(alpha = 0.16f)
                        RoundCyclePhase.ROLLING -> TieGold.copy(alpha = 0.16f)
                        else -> ObsidianBg
                    }
                    val cycleCol = when (state.cycleStatus.phase) {
                        RoundCyclePhase.BETTING_WINDOW -> EmeraldBright
                        RoundCyclePhase.ROLLING -> TieGoldBright
                        else -> SlateSecondary
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(cycleBg)
                            .border(1.dp, cycleCol.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.cycleStatus.label,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cycleCol
                        )
                    }
                }

                // Step 1: 2..12 Number Grid with Amber active pill (#FBBF24)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "1. Número da Rodada (2–12):",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                        if (selectedTotal != null) {
                            Text(
                                text = "Selecionado: $selectedTotal (limpar)",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = TieGoldBright,
                                modifier = Modifier.clickable { selectedTotal = null }
                            )
                        } else {
                            Text(
                                text = "Opcional — toque para incluir",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = SlateMuted
                            )
                        }
                    }

                    // 2 clean rows matching grid-cols-6 sm:grid-cols-11
                    listOf((2..7).toList(), (8..12).toList()).forEach { rowNums ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowNums.forEach { n ->
                                val isSel = selectedTotal == n
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSel) TieGoldBright else ObsidianBg)
                                        .border(
                                            1.dp,
                                            if (isSel) TieGoldBright else BorderSubtle,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { selectedTotal = if (isSel) null else n }
                                        .testTag("quick_num_$n"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = n.toString(),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) DarkInk else SlateText
                                    )
                                }
                            }
                            if (rowNums.size == 5) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Step 2: Color + Placed Bet Checkbox
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. Cor Vencedora:",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable(enabled = strat.recommendedBet != BacBoBetOption.NONE) {
                                countAsPlacedBet = !countAsPlacedBet
                            }
                        ) {
                            Checkbox(
                                checked = countAsPlacedBet && strat.recommendedBet != BacBoBetOption.NONE,
                                enabled = strat.recommendedBet != BacBoBetOption.NONE,
                                onCheckedChange = { countAsPlacedBet = it },
                                colors = CheckboxDefaults.colors(checkedColor = EmeraldWin, checkmarkColor = DarkInk),
                                modifier = Modifier.testTag("switch_count_bet")
                            )
                            Text(
                                text = if (strat.recommendedBet == BacBoBetOption.NONE) {
                                    "Sem entrada (só registo)"
                                } else {
                                    "Contar como aposta efetiva"
                                },
                                fontSize = 11.sp,
                                color = SlateSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                inputFeedback = null
                                onAddManualRound(BacBoOutcome.P, null, null, selectedTotal, countAsPlacedBet) {
                                    inputFeedback = it
                                }
                                selectedTotal = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("add_player_button")
                        ) {
                            Text(
                                text = if (selectedTotal != null) "+ AZUL ($selectedTotal)" else "+ AZUL",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                inputFeedback = null
                                onAddManualRound(BacBoOutcome.T, null, null, selectedTotal, countAsPlacedBet) {
                                    inputFeedback = it
                                }
                                selectedTotal = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TieGold),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("add_tie_button")
                        ) {
                            Text(
                                text = if (selectedTotal != null) "+ AMARELO ($selectedTotal)" else "+ AMARELO",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                inputFeedback = null
                                onAddManualRound(BacBoOutcome.B, null, null, selectedTotal, countAsPlacedBet) {
                                    inputFeedback = it
                                }
                                selectedTotal = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BankerRed),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("add_banker_button")
                        ) {
                            Text(
                                text = if (selectedTotal != null) "+ VERM. ($selectedTotal)" else "+ VERMELHO",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Quick Command Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickCmd,
                        onValueChange = { quickCmd = it },
                        placeholder = { Text("Comando rápido: \"8 AZUL\", \"10 VERMELHO\", \"7 EMPATE\"", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                onSubmitQuickCommand(
                                    quickCmd,
                                    selectedTotal,
                                    countAsPlacedBet,
                                    { inputFeedback = it },
                                    { ok ->
                                        inputFeedback = ok
                                        quickCmd = ""
                                        selectedTotal = null
                                    }
                                )
                            }
                        ),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_command_input")
                    )
                    OutlinedButton(
                        onClick = {
                            onSubmitQuickCommand(
                                quickCmd,
                                selectedTotal,
                                countAsPlacedBet,
                                { inputFeedback = it },
                                { ok ->
                                    inputFeedback = ok
                                    quickCmd = ""
                                    selectedTotal = null
                                }
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("send_quick_command_button")
                    ) {
                        Text("Registar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlateText)
                    }
                }

                if (!inputFeedback.isNullOrBlank()) {
                    Text(inputFeedback!!, fontSize = 11.sp, color = TieGoldBright)
                }

                // Expandable Totals Form
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianBg)
                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                        .clickable { showTotalsForm = !showTotalsForm }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Informar totais / valores dos dados (opcional)",
                        fontSize = 11.sp,
                        color = SlateSecondary
                    )
                    Icon(
                        imageVector = if (showTotalsForm) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                AnimatedVisibility(visible = showTotalsForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = pTotalInput,
                                onValueChange = { pTotalInput = it.filter { ch -> ch.isDigit() }.take(2) },
                                label = { Text("Total Azul (2–12)", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = bTotalInput,
                                onValueChange = { bTotalInput = it.filter { ch -> ch.isDigit() }.take(2) },
                                label = { Text("Total Vermelho (2–12)", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                val pt = pTotalInput.toIntOrNull()
                                val bt = bTotalInput.toIntOrNull()
                                if (pt == null || bt == null || pt !in 2..12 || bt !in 2..12) {
                                    inputFeedback = "Informe totais válidos entre 2 e 12 para Azul e Vermelho."
                                } else {
                                    inputFeedback = null
                                    onAddManualRound(null, pt, bt, null, countAsPlacedBet) {
                                        inputFeedback = it
                                    }
                                    pTotalInput = ""
                                    bTotalInput = ""
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Registar com Totais", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        // 7. Bead Plate (6L) + Big Road Scoreboard Card
        item {
            RoadScoreboardCard(
                beadPlate = state.analysis.beadPlate,
                derivedRoads = state.analysis.derivedRoads,
                rounds = state.rounds,
                hitsCount = stats.overall.hits,
                missesCount = stats.overall.misses,
                onOpenPreload = onOpenPreload,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }
    }
}

@Composable
private fun Last5EvaluationsSection(
    last5: List<com.roletavision.studio.engine.LastRoundEvaluation>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Últimas 5 Previsões — Certo / Errado",
                style = MaterialTheme.typography.titleSmall,
                color = SlateText
            )
            Text(
                text = "${last5.count { it.hit }}/${last5.size} certas",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = SlateMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (slot in 0 until 5) {
                val ev = last5.getOrNull(slot)
                if (ev == null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianBg)
                            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Part. ${slot + 1}", fontSize = 10.sp, color = SlateDim)
                        Text("—", fontSize = 10.sp, color = SlateDim)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (ev.hit) EmeraldWinBg.copy(alpha = 0.35f) else RoseLossBg.copy(alpha = 0.35f))
                            .border(
                                1.dp,
                                if (ev.hit) EmeraldWin.copy(alpha = 0.45f) else RoseLoss.copy(alpha = 0.45f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${ev.roundNumber}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = SlateMuted
                            )
                            Icon(
                                imageVector = if (ev.hit) Icons.Default.CheckCircle else Icons.Default.Close,
                                contentDescription = null,
                                tint = if (ev.hit) EmeraldBright else RoseLoss,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = if (ev.hit) "CERTO" else "ERRADO",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (ev.hit) EmeraldBright else RoseLoss
                        )
                        Text(
                            text = "${ev.predictedLabel}→${ev.actualLabel}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = SlateSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorAccuracySection(
    stats: com.roletavision.studio.engine.StatisticsReport,
    obsPlayer: Double,
    obsBanker: Double,
    obsTie: Double,
    modifier: Modifier = Modifier
) {
    val statP = stats.byOption[BacBoOutcome.P] ?: BreakdownStat("Azul")
    val statB = stats.byOption[BacBoOutcome.B] ?: BreakdownStat("Vermelho")
    val statT = stats.byOption[BacBoOutcome.T] ?: BreakdownStat("Empate")
    val statPT = stats.byBetOption[BacBoBetOption.PT] ?: BreakdownStat("Azul+Emp")
    val statBT = stats.byBetOption[BacBoBetOption.BT] ?: BreakdownStat("Verm+Emp")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Percentuais de Acerto e Erro por Cor", style = MaterialTheme.typography.titleSmall, color = SlateText)
            Text(
                text = String.format(
                    Locale.US,
                    "Mesa — Azul %.1f%% · Vermelho %.1f%% · Amarelo %.1f%%",
                    obsPlayer,
                    obsBanker,
                    obsTie
                ),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = SlateMuted
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionAccuracyTile("Azul (Jogador)", statP, PlayerBlue.copy(alpha = 0.4f), PlayerBlueBright, PlayerBlue, Modifier.weight(1f))
            OptionAccuracyTile("Vermelho (Banca)", statB, BankerRed.copy(alpha = 0.4f), BankerRedBright, BankerRed, Modifier.weight(1f))
            OptionAccuracyTile("Amarelo (Empate)", statT, TieGold.copy(alpha = 0.4f), TieGoldBright, TieGold, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionAccuracyTile("Dupla: Azul + Amarelo", statPT, PlayerBlueBright.copy(alpha = 0.3f), PlayerBlueLight, PlayerBlueBright, Modifier.weight(1f))
            OptionAccuracyTile("Dupla: Vermelho + Amarelo", statBT, BankerRedBright.copy(alpha = 0.3f), BankerRedLight, BankerRedBright, Modifier.weight(1f))
        }
    }
}

@Composable
private fun OptionAccuracyTile(
    title: String,
    stat: BreakdownStat,
    borderColor: Color,
    titleColor: Color,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = String.format(Locale.US, "%.0f%% OK", stat.hitRatePct),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = EmeraldBright
            )
            Text(
                text = String.format(Locale.US, "%.0f%% Err", stat.errorRatePct),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = RoseLoss
            )
        }
        LinearProgressIndicator(
            progress = { (stat.hitRatePct / 100.0).toFloat().coerceIn(0f, 1f) },
            color = barColor,
            trackColor = BorderSlate,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
        )
        Text(
            text = "${stat.hits}✓ · ${stat.misses}✕ (${stat.suggestions})",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = SlateMuted,
            maxLines = 1
        )
    }
}
