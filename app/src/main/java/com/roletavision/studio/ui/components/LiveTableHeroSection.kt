package com.roletavision.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.engine.BacBoBankrollConfig
import com.roletavision.studio.engine.BacBoBetOption
import com.roletavision.studio.engine.BankrollStatus
import com.roletavision.studio.engine.DerivedRoadMark
import com.roletavision.studio.engine.EntryDecision
import com.roletavision.studio.engine.SurfStatus
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBg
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
import com.roletavision.studio.ui.theme.OutfitFamily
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
import com.roletavision.studio.ui.theme.TieGoldBg
import com.roletavision.studio.ui.theme.TieGoldBright
import com.roletavision.studio.ui.theme.TieGoldLight
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTableActionBarCard(
    state: MainUiState,
    onOpenPreload: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onLoadSample: () -> Unit,
    onUndoLast: () -> Unit,
    onOpenCorrectLast: () -> Unit,
    onResetSession: () -> Unit,
    onResetAllClearMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmResetAll by remember { mutableStateOf(false) }
    val stats = state.analysis.statistics
    val strat = state.analysis.strategies
    val mem = state.prefs.persistentMemory
    val useRealStats = stats.placedBets.suggestions > 0
    val acertoPct = if (useRealStats) stats.placedBets.hitRatePct else stats.overall.hitRatePct
    val acertoHits = if (useRealStats) stats.placedBets.hits else stats.overall.hits
    val errosCount = if (useRealStats) stats.placedBets.misses else stats.overall.misses

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MonoStatChip("Histórico: ${stats.importedCount}", SlateSecondary)
            MonoStatChip("Apostas: ${stats.placedBets.suggestions}", SlateText)
            MonoStatChip(
                text = String.format(Locale.US, "Acerto: %.1f%% (%d)", acertoPct, acertoHits),
                color = EmeraldBright
            )
            MonoStatChip("Erros: $errosCount", RoseLoss)
            MonoStatChip("Memória: ${mem.totalLearnedRounds} (${mem.sessionsCount}s)", PlayerBlueLight)
            MonoStatChip(strat.marketRegimeLabel, SlateSecondary)
            MonoStatChip(String.format(Locale.US, "%.1fms", state.analysis.analysisDurationMs), SlateMuted)
        }

        Text(
            text = "Bac Bo Ao Vivo — Sniper, Grelha 2–12 & Proteção de Banca",
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 23.sp,
            color = SlateText
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenPreload,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin, contentColor = DarkInk),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("open_preload_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp), tint = DarkInk)
                Spacer(Modifier.width(6.dp))
                Text("Carregar Print (Resultados)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkInk)
            }

            ActionPillButton(
                label = if (state.prefs.soundAlertsEnabled) "Som ON" else "Som OFF",
                icon = if (state.prefs.soundAlertsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                borderColor = if (state.prefs.soundAlertsEnabled) EmeraldWin.copy(alpha = 0.5f) else BorderSubtle,
                bgColor = if (state.prefs.soundAlertsEnabled) EmeraldWin.copy(alpha = 0.14f) else ObsidianBg,
                textColor = if (state.prefs.soundAlertsEnabled) EmeraldBright else SlateSecondary,
                onClick = { onToggleSound(!state.prefs.soundAlertsEnabled) },
                testTag = "toggle_sound_button"
            )

            ActionPillButton(
                label = "Exemplo",
                borderColor = BorderSubtle,
                bgColor = ObsidianBg,
                textColor = SlateText,
                onClick = onLoadSample,
                testTag = "load_sample_button"
            )

            ActionPillButton(
                label = "Desfazer",
                icon = Icons.Default.Undo,
                enabled = state.rounds.isNotEmpty(),
                borderColor = BorderSubtle,
                bgColor = ObsidianBg,
                textColor = SlateText,
                onClick = onUndoLast,
                testTag = "undo_last_button"
            )

            ActionPillButton(
                label = "Corrigir",
                icon = Icons.Default.Edit,
                enabled = state.rounds.isNotEmpty(),
                borderColor = BorderSubtle,
                bgColor = ObsidianBg,
                textColor = SlateText,
                onClick = onOpenCorrectLast,
                testTag = "correct_last_button"
            )

            ActionPillButton(
                label = "Zerar Sessão (0%)",
                borderColor = TieGold.copy(alpha = 0.45f),
                bgColor = TieGold.copy(alpha = 0.12f),
                textColor = TieGoldLight,
                onClick = onResetSession,
                testTag = "reset_session_button"
            )

            if (!confirmResetAll) {
                ActionPillButton(
                    label = "Limpar Tudo",
                    icon = Icons.Default.RestartAlt,
                    borderColor = BorderSlate,
                    bgColor = ObsidianBg,
                    textColor = SlateMuted,
                    onClick = { confirmResetAll = true },
                    testTag = "clear_all_prompt_button"
                )
            } else {
                Button(
                    onClick = {
                        onResetAllClearMemory()
                        confirmResetAll = false
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BankerRed, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("confirm_clear_all_button")
                ) {
                    Text("Confirmar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                ActionPillButton(
                    label = "Cancelar",
                    borderColor = BorderSubtle,
                    bgColor = ObsidianBg,
                    textColor = SlateSecondary,
                    onClick = { confirmResetAll = false },
                    testTag = "cancel_clear_all_button"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTableHeroCard(
    state: MainUiState,
    onUpdateBankrollConfig: (BacBoBankrollConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val strat = state.analysis.strategies
    val probs = state.analysis.probabilities
    val derived = state.analysis.derivedRoads
    val surf = state.analysis.streaks.surf
    val ties = state.analysis.ties
    val plan = state.bankrollPlan
    val cfg = state.prefs.bankrollConfig

    val (panelBg, panelBorder, badgeBg, badgeBorder) = when (strat.recommendedBet) {
        BacBoBetOption.P, BacBoBetOption.PT -> listOf(
            PlayerBlueBg.copy(alpha = 0.35f),
            PlayerBlueBright.copy(alpha = 0.48f),
            PlayerBlue,
            PlayerBlueBright
        )
        BacBoBetOption.B, BacBoBetOption.BT -> listOf(
            BankerRedBg.copy(alpha = 0.38f),
            BankerRedBright.copy(alpha = 0.48f),
            BankerRed,
            BankerRedBright
        )
        BacBoBetOption.T -> listOf(
            TieGoldBg.copy(alpha = 0.40f),
            TieGoldBright.copy(alpha = 0.52f),
            TieGold,
            TieGoldBright
        )
        BacBoBetOption.NONE -> listOf(
            ObsidianCard,
            BorderSlate,
            ObsidianBg,
            BorderSubtle
        )
    }

    val animatedPanelBorder by animateColorAsState(targetValue = panelBorder, label = "hero_border")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(panelBg)
            .border(1.dp, animatedPanelBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stop Loss / Stop Green Alert Banner
        if (plan.status == BankrollStatus.STOP_LOSS || plan.status == BankrollStatus.STOP_GREEN_META) {
            val isLoss = plan.status == BankrollStatus.STOP_LOSS
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isLoss) RoseLossBg.copy(alpha = 0.7f) else EmeraldWinBg.copy(alpha = 0.7f))
                    .border(
                        1.dp,
                        if (isLoss) RoseLoss.copy(alpha = 0.6f) else EmeraldWin.copy(alpha = 0.6f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isLoss) BankerRedLight else EmeraldLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = if (isLoss) "STOP LOSS ATINGIDO — Proteção de Banca Ativa" else "META STOP GREEN ATINGIDA — Proteja o Lucro",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLoss) BankerRedLight else EmeraldLight
                        )
                        Text(
                            text = if (isLoss) {
                                String.format(Locale.US, "Banca atual (%.2f) atingiu o limite (%.2f).", cfg.bancaAtual, plan.limiteStopLossValor)
                            } else {
                                String.format(Locale.US, "Lucro de +%.1f%% atingiu a meta. Recomenda-se Modo Gordura (50%%).", plan.lucroSessaoPct)
                            },
                            fontSize = 11.sp,
                            color = SlateText
                        )
                    }
                }
                if (!isLoss && !cfg.operandoGordura) {
                    Button(
                        onClick = { onUpdateBankrollConfig(cfg.copy(operandoGordura = true)) },
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TieGoldBright, contentColor = DarkInk),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Ativar Gordura (50%)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DarkInk)
                    }
                }
            }
        }

        // Explicit Decision Strip: PODES APOSTAR vs NÃO APOSTAR
        val isStopLoss = plan.status == BankrollStatus.STOP_LOSS
        val isGo = !isStopLoss && strat.entryDecision == EntryDecision.PODES_APOSTAR
        val decBg = when {
            isStopLoss -> RoseLossBg.copy(alpha = 0.55f)
            isGo -> EmeraldWinBg.copy(alpha = 0.65f)
            else -> TieGoldBg.copy(alpha = 0.45f)
        }
        val decBorder = when {
            isStopLoss -> RoseLoss.copy(alpha = 0.55f)
            isGo -> EmeraldWin.copy(alpha = 0.6f)
            else -> TieGold.copy(alpha = 0.5f)
        }
        val decColor = when {
            isStopLoss -> BankerRedLight
            isGo -> EmeraldLight
            else -> TieGoldLight
        }
        val passedGates = strat.entryGateChecks.count { it.passed }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(decBg)
                .border(1.dp, decBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isGo) Icons.Default.CheckCircle else Icons.Default.Block,
                    contentDescription = null,
                    tint = if (isGo) EmeraldBright else if (isStopLoss) RoseLoss else TieGoldBright,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = when {
                            isStopLoss -> "PAUSA OBRIGATÓRIA — STOP LOSS"
                            isGo -> "PODES APOSTAR — Critérios Validados"
                            else -> "NÃO APOSTAR — AGUARDAR MELHOR CENÁRIO"
                        },
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = decColor
                    )
                    Text(
                        text = when {
                            isStopLoss -> "Disciplina acima de tudo: não force entradas abaixo do limite."
                            isGo -> "${strat.agreeingCount} estratégias convergentes + Estradas Derivadas + Xadrez."
                            else -> "O motor exige alinhamento multi-critério sólido antes de apostar."
                        },
                        fontSize = 11.sp,
                        color = decColor.copy(alpha = 0.85f),
                        maxLines = 2
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = if (plan.galeStep == 0) "Passo: G0 (1×)" else "Passo: G${plan.galeStep} (${plan.galeMultiplier}×)",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (plan.galeStep > 0) TieGoldBright else SlateSecondary
                )
                Text(
                    text = "$passedGates/${strat.entryGateChecks.size} critérios",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = decColor
                )
            }
        }

        // Aposta Recomendada + Badge + Stake Split
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "APOSTA RECOMENDADA",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TieGoldBright
                )
                Text("·", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = SlateMuted)
                Text(
                    text = strat.statusLabel.display,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isGo) EmeraldBright else TieGoldBright
                )
                Text("·", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = SlateMuted)
                Text(
                    text = "Estratégias: ${strat.agreeingCount}/${strat.totalStrategies}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = SlateMuted
                )
                Text("·", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = SlateMuted)
                Text(
                    text = "Corte ≥ ${strat.corteMinimoPct}%",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = SlateMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .border(1.dp, badgeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = strat.recommendedLabel,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (strat.recommendedBet == BacBoBetOption.NONE) SlateSecondary else Color.White
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Prob. Realista: %.1f%% ± %d%% · Conv: %d%%",
                            strat.realisticProbPct,
                            strat.uncertaintyPct,
                            strat.confidencePct
                        ),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldBright
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Stake (%s): %.2f · Emp (%d%%): %.2f · Total: %.2f",
                            if (plan.galeStep == 0) "G0" else "G${plan.galeStep}",
                            plan.stakeCor,
                            cfg.tieProtectionPct.toInt(),
                            plan.stakeEmpate,
                            plan.totalRisco
                        ),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = SlateText
                    )
                    if (!strat.sampleSufficient) {
                        Text(
                            text = "Dados insuficientes (<12): ancorado no teórico (44.4% / 11.3%).",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = TieGoldBright
                        )
                    }
                }
            }
        }

        // 3-Column Calibrated Probabilities Boxes (matching original AZUL / AMARELO / VERMELHO boxes)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProbBox(
                title = "AZUL (44.4%)",
                pct = probs.modelEstimate.player,
                borderColor = PlayerBlue.copy(alpha = 0.45f),
                titleColor = PlayerBlueLight,
                valueColor = PlayerBlueBright,
                modifier = Modifier.weight(1f)
            )
            ProbBox(
                title = "AMARELO (11.3%)",
                pct = probs.modelEstimate.tie,
                borderColor = TieGold.copy(alpha = 0.45f),
                titleColor = TieGoldLight,
                valueColor = TieGoldBright,
                modifier = Modifier.weight(1f)
            )
            ProbBox(
                title = "VERM. (44.4%)",
                pct = probs.modelEstimate.banker,
                borderColor = BankerRed.copy(alpha = 0.45f),
                titleColor = BankerRedLight,
                valueColor = BankerRedBright,
                modifier = Modifier.weight(1f)
            )
        }

        // Dual Bet Risk Panel
        strat.dualBetRisk?.let { dual ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg.copy(alpha = 0.9f))
                    .border(1.dp, TieGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Aposta Dupla (${dual.primaryLabel})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TieGoldBright
                    )
                    Text(
                        text = String.format(Locale.US, "Cobertura %.1f%% · EV %+.1f%%", dual.winProbPct, dual.expectedValuePct),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = if (dual.expectedValuePct >= 0) EmeraldBright else SlateMuted
                    )
                }
                Text(dual.riskSummary, fontSize = 11.sp, color = SlateMuted)
            }
        }

        // Sequential [Número, Cor] & Flip Hand alerts
        strat.numberColorSequenceInsight?.let { insight ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PlayerBlue.copy(alpha = 0.12f))
                    .border(1.dp, PlayerBlue.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text("Leitura [Número, Cor]: $insight", fontSize = 11.sp, color = PlayerBlueLight)
            }
        }
        strat.flipHandAlert?.let { alert ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TieGold.copy(alpha = 0.12f))
                    .border(1.dp, TieGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = TieGoldBright, modifier = Modifier.size(14.dp))
                Text(alert, fontSize = 11.sp, color = TieGoldLight)
            }
        }

        // 6 Entry Gates Checklist Grid (2 columns on phone)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            strat.entryGateChecks.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { gate ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (gate.passed) EmeraldWinBg.copy(alpha = 0.35f) else ObsidianBg)
                                .border(
                                    1.dp,
                                    if (gate.passed) EmeraldWin.copy(alpha = 0.38f) else BorderSlate,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (gate.passed) Icons.Default.CheckCircle else Icons.Default.Close,
                                contentDescription = null,
                                tint = if (gate.passed) EmeraldBright else RoseLoss,
                                modifier = Modifier.size(13.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = gate.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = gate.detail,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    color = SlateMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // Inline Derived Roads Strip
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Estradas Derivadas:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SlateSecondary)
            DerivedMarkLabel("Olho Grande", derived.lastBigEye)
            DerivedMarkLabel("Estrada Peq.", derived.lastSmallRoad)
            DerivedMarkLabel("Barata", derived.lastCockroach)
            Text(
                text = "Estab. ${derived.stabilityPct.toInt()}% · Caos ${(derived.choppyIndex * 100).toInt()}%",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = SlateMuted
            )
        }

        if (!strat.blockedReason.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(BankerRed.copy(alpha = 0.14f))
                    .border(1.dp, RoseLoss.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Block, contentDescription = null, tint = RoseLoss, modifier = Modifier.size(14.dp))
                Text("Filtro de Segurança: ${strat.blockedReason}", fontSize = 11.sp, color = BankerRedLight)
            }
        }

        // Surf Alert Strip
        val surfTitle = when (surf.status) {
            SurfStatus.BLOQUEADO_6_MAIS -> "SURF BLOQUEADO (6+):"
            SurfStatus.PAUSA_EMPATE -> "PAUSA OBRIGATÓRIA (EMPATE):"
            SurfStatus.SURF_ATIVO -> "SURF ATIVO:"
            SurfStatus.INICIO_SURF -> "POSSÍVEL INÍCIO DE SURF:"
            SurfStatus.RISCO_QUEBRA -> "RISCO DE QUEBRA DE SURF:"
            SurfStatus.SEM_SURF -> "MONITOR DE SURF:"
        }
        val surfColor = when (surf.status) {
            SurfStatus.BLOQUEADO_6_MAIS -> RoseLoss
            SurfStatus.SURF_ATIVO, SurfStatus.INICIO_SURF -> EmeraldBright
            SurfStatus.PAUSA_EMPATE, SurfStatus.RISCO_QUEBRA -> TieGoldBright
            SurfStatus.SEM_SURF -> SlateMuted
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg)
                .border(1.dp, surfColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = TieGoldBright, modifier = Modifier.size(15.dp))
            Text(
                text = "$surfTitle ${surf.summary}",
                fontSize = 11.sp,
                color = SlateText,
                modifier = Modifier.weight(1f)
            )
            if (surf.sampleCount > 0) {
                Text(
                    text = "Cont ${surf.continuationProbPct.toInt()}% · Queb ${surf.breakProbPct.toInt()}%",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = SlateSecondary
                )
            }
        }

        // Chess Multi-Scenario Grid
        if (strat.chessScenarios.isNotEmpty()) {
            HorizontalDivider(thickness = 1.dp, color = BorderSlate)
            Text(
                text = "Avaliação Multi-Cenário (Estilo Xadrez — Risco vs Retorno)",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateSecondary
            )
            strat.chessScenarios.take(6).chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { sc ->
                        val isChosen = sc.action == strat.recommendedBet && sc.action != BacBoBetOption.NONE
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isChosen) EmeraldWinBg.copy(alpha = 0.35f) else ObsidianBg)
                                .border(
                                    1.dp,
                                    if (isChosen) EmeraldWin.copy(alpha = 0.55f) else BorderSlate,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = sc.actionLabel,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isChosen) EmeraldBright else SlateText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(Locale.US, "Cob %.1f%% · EV %+.1f%%", sc.winCoverProbPct, sc.expectedValuePct),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = if (sc.expectedValuePct >= 0) EmeraldBright else SlateMuted
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // Reasons & Math Note
        HorizontalDivider(thickness = 1.dp, color = BorderSlate)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TieGoldBright, modifier = Modifier.size(14.dp))
            Text("Por que esta aposta foi escolhida", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlateSecondary)
        }
        strat.reasons.take(3).forEach { r ->
            Text("• $r", fontSize = 11.sp, color = SlateSecondary)
        }
        Text(
            text = "Padrão na cauda: ${state.analysis.patterns.activePatternSummary} · Último Empate: ${
                if (ties.totalTies > 0) "há ${ties.roundsSinceLastTie} jogadas" else "nenhum"
            }",
            fontSize = 10.sp,
            color = SlateMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BankrollEquityPanelCard(
    state: MainUiState,
    onUpdateBankrollConfig: (BacBoBankrollConfig) -> Unit,
    onOpenBankrollConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.prefs.bankrollConfig
    val plan = state.bankrollPlan

    val equityPoints = remember(state.rounds, cfg) {
        val pts = mutableListOf(cfg.bancaInicial)
        for (r in state.rounds) {
            val v = r.bankrollSnapshotBefore?.bancaAtual
            if (v != null && abs(pts.last() - v) > 0.01) {
                pts.add(v)
            }
        }
        if (abs(pts.last() - cfg.bancaAtual) > 0.01) {
            pts.add(cfg.bancaAtual)
        }
        pts
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(16.dp))
                Text("Banca & Proteção:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlateText)
            }
            MonoStatChip(String.format(Locale.US, "Atual: %.2f", cfg.bancaAtual), SlateText)
            MonoStatChip(
                text = String.format(Locale.US, "Sessão: %+.2f (%.1f%%)", plan.lucroSessao, plan.lucroSessaoPct),
                color = if (plan.lucroSessao >= 0) EmeraldBright else RoseLoss
            )
            MonoStatChip(
                text = "Gale: G${plan.galeStep} (${plan.galeMultiplier}×)",
                color = if (plan.galeStep > 0) TieGoldBright else SlateSecondary
            )
            MonoStatChip(
                text = String.format(Locale.US, "Stop Green: %.0f%% (%.0f)", cfg.stopGreenPct, plan.metaStopGreenValor),
                color = TieGoldBright
            )
            val estadoStr = when (plan.status) {
                BankrollStatus.STOP_GREEN_META -> "META BATIDA"
                BankrollStatus.MODO_GORDURA -> "MODO GORDURA (50%)"
                BankrollStatus.STOP_LOSS -> "STOP LOSS ATINGIDO"
                BankrollStatus.OPERANDO -> "OPERANDO"
            }
            MonoStatChip(
                text = "Estado: $estadoStr",
                color = when (plan.status) {
                    BankrollStatus.STOP_LOSS -> RoseLoss
                    BankrollStatus.MODO_GORDURA -> TieGoldBright
                    BankrollStatus.STOP_GREEN_META -> EmeraldBright
                    BankrollStatus.OPERANDO -> SlateSecondary
                }
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (plan.galeStep > 0) {
                ActionPillButton(
                    label = "Voltar p/ G0",
                    borderColor = TieGold.copy(alpha = 0.45f),
                    bgColor = TieGold.copy(alpha = 0.14f),
                    textColor = TieGoldLight,
                    onClick = { onUpdateBankrollConfig(cfg.copy(galeStep = 0)) },
                    testTag = "reset_gale_g0_button"
                )
            }
            ActionPillButton(
                label = if (cfg.operandoGordura) "Gordura ON (50%)" else "Modo Gordura",
                borderColor = if (cfg.operandoGordura) TieGoldBright.copy(alpha = 0.6f) else BorderSubtle,
                bgColor = if (cfg.operandoGordura) TieGold.copy(alpha = 0.2f) else ObsidianBg,
                textColor = if (cfg.operandoGordura) TieGoldLight else SlateSecondary,
                onClick = { onUpdateBankrollConfig(cfg.copy(operandoGordura = !cfg.operandoGordura)) },
                testTag = "toggle_gordura_button"
            )
            ActionPillButton(
                label = "Configurar Banca & Corte",
                icon = Icons.Default.Settings,
                borderColor = BorderSubtle,
                bgColor = ObsidianBg,
                textColor = SlateText,
                onClick = onOpenBankrollConfig,
                testTag = "open_bankroll_config_button"
            )
        }

        if (equityPoints.size >= 2) {
            HorizontalDivider(thickness = 1.dp, color = BorderSlate)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Curva da Banca (${equityPoints.size - 1} mov.)",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = SlateMuted
                )
                Text(
                    text = String.format(Locale.US, "Loss: %.0f · Green: %.0f", plan.limiteStopLossValor, plan.metaStopGreenValor),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = SlateMuted
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                    .padding(6.dp)
            ) {
                val allVals = equityPoints + listOf(plan.metaStopGreenValor, plan.limiteStopLossValor)
                val minVal = (allVals.minOrNull() ?: 0.0) * 0.995
                val maxVal = (allVals.maxOrNull() ?: 1.0) * 1.005
                val span = max(1.0, maxVal - minVal)
                fun toY(v: Double): Float =
                    size.height - (((v - minVal) / span).toFloat() * size.height).coerceIn(0f, size.height)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                val greenY = toY(plan.metaStopGreenValor)
                val lossY = toY(plan.limiteStopLossValor)
                drawLine(
                    color = EmeraldWin.copy(alpha = 0.7f),
                    start = Offset(0f, greenY),
                    end = Offset(size.width, greenY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = RoseLoss.copy(alpha = 0.7f),
                    start = Offset(0f, lossY),
                    end = Offset(size.width, lossY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = dashEffect
                )

                val linePath = Path()
                equityPoints.forEachIndexed { idx, v ->
                    val x = (idx.toFloat() / max(1, equityPoints.size - 1)) * size.width
                    val y = toY(v)
                    if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }
                drawPath(
                    path = linePath,
                    color = if (cfg.bancaAtual >= cfg.bancaInicial) EmeraldBright else RoseLoss,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun ProbBox(
    title: String,
    pct: Double,
    borderColor: Color,
    titleColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg.copy(alpha = 0.92f))
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = titleColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            text = String.format(Locale.US, "%.1f%%", pct),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun DerivedMarkLabel(name: String, mark: DerivedRoadMark?) {
    val (txt, col) = when (mark) {
        DerivedRoadMark.ESTAVEL -> "ESTÁVEL" to BankerRedLight
        DerivedRoadMark.CAOTICO -> "CAÓTICO" to PlayerBlueLight
        null -> "—" to SlateDim
    }
    Text(
        text = "$name: $txt",
        fontFamily = JetBrainsMonoFamily,
        fontSize = 10.sp,
        color = col
    )
}

@Composable
private fun MonoStatChip(text: String, color: Color) {
    Text(
        text = text,
        fontFamily = JetBrainsMonoFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = color
    )
}

@Composable
private fun ActionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
    borderColor: Color,
    bgColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (enabled) borderColor else BorderSlate),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bgColor,
            contentColor = textColor,
            disabledContainerColor = ObsidianBg.copy(alpha = 0.5f),
            disabledContentColor = SlateDim
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
        modifier = Modifier.testTag(testTag)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
