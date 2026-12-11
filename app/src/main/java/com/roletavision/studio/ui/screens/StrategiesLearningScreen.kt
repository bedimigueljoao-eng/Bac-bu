package com.roletavision.studio.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoSuggestion
import com.roletavision.studio.engine.StrategyPerformance
import com.roletavision.studio.engine.filterRounds
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.BorderSubtle
import com.roletavision.studio.ui.theme.DarkInk
import com.roletavision.studio.ui.theme.EmeraldBright
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.JetBrainsMonoFamily
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.PlayerBlueLight
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateSecondary
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBright
import java.util.Locale

private enum class SubSection(val label: String) {
    STRATEGIES("16 Estratégias"),
    LEARNING("Aprendizagem & Brier"),
    HISTORY_TESTS("Histórico & Testes")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrategiesLearningScreen(
    state: MainUiState,
    onRunSelfTests: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onClearPersistentMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var section by remember { mutableStateOf(SubSection.STRATEGIES) }
    var selectedStrategy by remember { mutableStateOf<StrategyPerformance?>(null) }
    var outcomeFilter by remember { mutableStateOf<BacBoOutcome?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredHistory = remember(state.rounds, outcomeFilter, searchQuery) {
        filterRounds(
            rounds = state.rounds,
            outcomeFilter = outcomeFilter,
            patternQuery = searchQuery
        ).reversed()
    }

    selectedStrategy?.let { sp ->
        AlertDialog(
            onDismissRequest = { selectedStrategy = null },
            containerColor = ObsidianCard,
            title = { Text(sp.name, style = MaterialTheme.typography.titleMedium, color = SlateText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(sp.description, fontSize = 12.sp, color = SlateSecondary)
                    Text("Condição: ${sp.activationConditions}", fontSize = 12.sp, color = TieGoldBright)
                    Text(
                        text = String.format(
                            Locale.US,
                            "Peso Adaptativo: %.2f · Geral: %.1f%% (%d) · Últ. 50: %.1f%% · Rec. 25: %.1f%%",
                            sp.adaptiveWeight, sp.hitRatePct, sp.suggestionsCount, sp.last50HitRatePct, sp.recent25HitRatePct
                        ),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                    if (sp.bestSequences.isNotEmpty()) {
                        Text("Melhores sequências: ${sp.bestSequences.joinToString(" · ")}", fontSize = 11.sp, color = EmeraldBright)
                    }
                    if (sp.worstSequences.isNotEmpty()) {
                        Text("Piores sequências: ${sp.worstSequences.joinToString(" · ")}", fontSize = 11.sp, color = RoseLoss)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedStrategy = null }) { Text("Fechar", color = TieGoldBright) }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Memória Contínua Global card (exact blue-bordered card from original IA tab)
        item {
            val mem = state.prefs.persistentMemory
            val learning = state.analysis.learning
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianCard)
                    .border(1.dp, PlayerBlue.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Memória Contínua Global", style = MaterialTheme.typography.titleMedium, color = PlayerBlueLight)
                        Text(
                            text = "${mem.totalLearnedRounds} rodadas aprendidas em ${mem.sessionsCount} sessões (preservada ao Zerar 0%).",
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                    }
                    OutlinedButton(
                        onClick = onClearPersistentMemory,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoseLoss.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("clear_persistent_memory_button")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(14.dp), tint = RoseLoss)
                        Spacer(Modifier.width(4.dp))
                        Text("Limpar", fontSize = 11.sp, color = RoseLoss)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoMetricCell("Rodadas Mem.", "${mem.totalLearnedRounds}", PlayerBlueBright, Modifier.weight(1f))
                    InfoMetricCell("Sessões", "${mem.sessionsCount}", SlateText, Modifier.weight(1f))
                    InfoMetricCell("Trans. [N,C]", "${mem.numberColorTransitions.size}", TieGoldBright, Modifier.weight(1f))
                    InfoMetricCell(
                        "OOS Hit",
                        String.format(Locale.US, "%.1f%%", learning.outOfSampleHitRatePct),
                        EmeraldBright,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // Segmented Pill Sub-Tab Switcher (matching bg-[#0B0F17] + bg-blue-600 active pill)
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SubSection.entries.forEach { s ->
                    val selected = section == s
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) PlayerBlue else ObsidianBg)
                            .clickable { section = s }
                            .padding(vertical = 9.dp)
                            .testTag("subtab_${s.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = s.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else SlateMuted
                        )
                    }
                }
            }
        }

        when (section) {
            SubSection.STRATEGIES -> {
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Simulador de Corte Mínimo (58% / 64% / 70%)", style = MaterialTheme.typography.titleSmall, color = SlateText)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.analysis.statistics.cutSensitivity.forEach { c ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ObsidianBg)
                                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                        .padding(8.dp)
                                ) {
                                    Text("Corte ${c.thresholdPct}%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TieGoldBright)
                                    Text("${c.hits}/${c.entries} (${String.format(Locale.US, "%.1f%%", c.hitRatePct)})", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SlateText)
                                    Text("Seletiv. ${String.format(Locale.US, "%.0f%%", c.selectivityPct)}", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = SlateMuted)
                                }
                            }
                        }
                    }
                }

                items(state.analysis.strategies.strategies, key = { it.id }) { strat ->
                    val sig = strat.currentSignal
                    val sideColor = when (sig.suggestion) {
                        BacBoSuggestion.P -> PlayerBlueBright
                        BacBoSuggestion.B -> BankerRedBright
                        BacBoSuggestion.T -> TieGoldBright
                        BacBoSuggestion.NONE -> SlateMuted
                    }
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianCard)
                            .border(
                                1.dp,
                                if (sig.active) sideColor.copy(alpha = 0.5f) else BorderSlate,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedStrategy = strat }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strat.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlateText, modifier = Modifier.weight(1f))
                            Text(
                                text = if (sig.active) "ATIV: ${sig.suggestion.name}" else "INATIVA",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = if (sig.active) sideColor else SlateMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(sig.reason, fontSize = 11.sp, color = SlateMuted)
                        Text(
                            text = String.format(
                                Locale.US,
                                "Peso %.2f · Geral %.1f%% (%d) · 50: %.1f%% · 25: %.1f%%",
                                strat.adaptiveWeight, strat.hitRatePct, strat.suggestionsCount, strat.last50HitRatePct, strat.recent25HitRatePct
                            ),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = SlateSecondary
                        )
                    }
                }
            }

            SubSection.LEARNING -> {
                val learning = state.analysis.learning
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Auditoria de Erros, Calibração Brier & OOS", style = MaterialTheme.typography.titleMedium, color = SlateText)
                        Text(
                            text = "Brier: ${learning.brierScore?.let { String.format(Locale.US, "%.4f", it) } ?: "--"} · Amortecimento: ${String.format(Locale.US, "%.2f", learning.calibrationDampingFactor)} · OOS: ${String.format(Locale.US, "%.1f%% (%d)", learning.outOfSampleHitRatePct, learning.outOfSampleSamples)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                        if (!learning.overfitWarning.isNullOrBlank()) {
                            Text(learning.overfitWarning, fontSize = 11.sp, color = TieGoldBright)
                        }
                        learning.calibrationBuckets.forEach { b ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianBg)
                                    .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                    .padding(9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Faixa ${b.band} (${b.samples})", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = SlateText)
                                Text(
                                    text = String.format(Locale.US, "Prev %.1f%% vs Real %.1f%%", b.predictedAvgPct, b.actualHitRatePct),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = if (b.calibrationGapPct >= 0) EmeraldBright else RoseLoss
                                )
                            }
                        }
                        if (learning.topFailureCauses.isNotEmpty()) {
                            Text("Principais Causas de Erro", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RoseLoss)
                            learning.topFailureCauses.forEach { cause ->
                                Text("• ${cause.cause} (${cause.count}x)", fontSize = 11.sp, color = SlateSecondary)
                            }
                        }
                    }
                }
            }

            SubSection.HISTORY_TESTS -> {
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Testes do Motor (31 Casos)", style = MaterialTheme.typography.titleMedium, color = SlateText)
                                state.testReport?.let { rep ->
                                    Text(
                                        text = "${rep.passed}/${rep.total} aprovados às ${rep.executedAt}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = if (rep.failed == 0) EmeraldBright else RoseLoss
                                    )
                                }
                            }
                            Button(
                                onClick = onRunSelfTests,
                                enabled = !state.isRunningTests,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin, contentColor = DarkInk),
                                modifier = Modifier.testTag("run_self_tests_button")
                            ) {
                                if (state.isRunningTests) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = DarkInk)
                                } else {
                                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(15.dp), tint = DarkInk)
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Executar Testes", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkInk)
                            }
                        }

                        state.testReport?.cases?.forEach { tc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianBg)
                                    .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (tc.passed) Icons.Default.CheckCircle else Icons.Default.Close,
                                    contentDescription = null,
                                    tint = if (tc.passed) EmeraldBright else RoseLoss,
                                    modifier = Modifier.size(15.dp)
                                )
                                Column {
                                    Text(tc.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlateText)
                                    Text(tc.details, fontSize = 11.sp, color = SlateMuted)
                                }
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Histórico Completo (${filteredHistory.size})", style = MaterialTheme.typography.titleMedium, color = SlateText)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportJsonBackup,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.testTag("export_json_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Backup JSON", fontSize = 11.sp, color = SlateText)
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.testTag("export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV", fontSize = 11.sp, color = SlateText)
                            }
                            OutlinedButton(
                                onClick = onImportJsonBackup,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.testTag("restore_json_button")
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restaurar JSON", fontSize = 11.sp, color = SlateText)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(null to "Todos", BacBoOutcome.P to "Azul", BacBoOutcome.B to "Vermelho", BacBoOutcome.T to "Empate").forEach { (out, lbl) ->
                                val active = outcomeFilter == out
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) TieGoldBright else ObsidianBg)
                                        .border(1.dp, if (active) TieGoldBright else BorderSubtle, RoundedCornerShape(8.dp))
                                        .clickable { outcomeFilter = out }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) DarkInk else SlateSecondary
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Filtrar padrão ou sequência (ex: PBP, TOTAL 12)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                items(filteredHistory.take(80), key = { it.id }) { round ->
                    val badgeColor = when (round.outcome) {
                        BacBoOutcome.P -> PlayerBlue
                        BacBoOutcome.B -> BankerRed
                        BacBoOutcome.T -> TieGold
                    }
                    Row(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(badgeColor)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = round.winningTotal?.toString() ?: round.outcome.name,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = "#${round.roundNumber} · ${formatOutcomeShort(round.outcome)} · ${round.source.uppercase()}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateText
                                )
                                if (round.readingStatus == "corrected" && round.originalReading != null) {
                                    Text(
                                        text = "Corrigida (orig: ${round.originalReading.outcome.name} ${round.originalReading.winningTotal ?: ""})",
                                        fontSize = 10.sp,
                                        color = TieGoldBright
                                    )
                                } else if (round.predictionBefore != null && round.predictionBefore.recommendedBet.name != "NONE") {
                                    Text(
                                        text = "Previsto: ${round.predictionBefore.recommendedBet.name}",
                                        fontSize = 10.sp,
                                        color = SlateMuted
                                    )
                                }
                            }
                        }
                        if (round.playerTotal != null && round.bankerTotal != null) {
                            Text(
                                text = "${round.playerTotal}×${round.bankerTotal}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = SlateText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, fontSize = 10.sp, color = SlateMuted)
        Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
