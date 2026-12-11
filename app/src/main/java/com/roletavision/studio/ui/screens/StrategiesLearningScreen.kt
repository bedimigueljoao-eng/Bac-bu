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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.FilterChip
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
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoSuggestion
import com.roletavision.studio.engine.StrategyPerformance
import com.roletavision.studio.engine.filterRounds
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.ObsidianSurface
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.SlateMuted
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
            title = { Text(sp.name, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(sp.description, style = MaterialTheme.typography.bodySmall, color = SlateText)
                    Text("Condição: ${sp.activationConditions}", style = MaterialTheme.typography.bodySmall, color = TieGoldBright)
                    Text(
                        text = String.format(
                            Locale.US,
                            "Peso Adaptativo: %.2f · Geral: %.1f%% (%d) · Últ. 50: %.1f%% · Rec. 25: %.1f%%",
                            sp.adaptiveWeight, sp.hitRatePct, sp.suggestionsCount, sp.last50HitRatePct, sp.recent25HitRatePct
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                    if (sp.bestSequences.isNotEmpty()) {
                        Text("Melhores sequências: ${sp.bestSequences.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = EmeraldWin)
                    }
                    if (sp.worstSequences.isNotEmpty()) {
                        Text("Piores sequências: ${sp.worstSequences.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = RoseLoss)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedStrategy = null }) { Text("Fechar") }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            FlowRow(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SubSection.entries.forEach { s ->
                    FilterChip(
                        selected = section == s,
                        onClick = { section = s },
                        label = { Text(s.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("subtab_${s.name.lowercase()}")
                    )
                }
            }
        }

        when (section) {
            SubSection.STRATEGIES -> {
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
                        Text("Simulador de Corte Mínimo (58% / 64% / 70%)", style = MaterialTheme.typography.titleSmall, color = SlateText)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.analysis.statistics.cutSensitivity.forEach { c ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ObsidianSurface)
                                        .padding(8.dp)
                                ) {
                                    Text("Corte ${c.thresholdPct}%", style = MaterialTheme.typography.labelSmall, color = TieGoldBright)
                                    Text("${c.hits}/${c.entries} (${String.format(Locale.US, "%.1f%%", c.hitRatePct)})", style = MaterialTheme.typography.labelMedium, color = SlateText)
                                    Text("Seletiv. ${String.format(Locale.US, "%.0f%%", c.selectivityPct)}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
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
                            .widthIn(max = 680.dp)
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
                            Text(strat.name, style = MaterialTheme.typography.titleSmall, color = SlateText, modifier = Modifier.weight(1f))
                            Text(
                                text = if (sig.active) "ATIV: ${sig.suggestion.name}" else "INATIVA",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sig.active) sideColor else SlateMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(sig.reason, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        Text(
                            text = String.format(
                                Locale.US,
                                "Peso %.2f · Geral %.1f%% (%d) · 50: %.1f%% · 25: %.1f%%",
                                strat.adaptiveWeight, strat.hitRatePct, strat.suggestionsCount, strat.last50HitRatePct, strat.recent25HitRatePct
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateText
                        )
                    }
                }
            }

            SubSection.LEARNING -> {
                val learning = state.analysis.learning
                val mem = state.prefs.persistentMemory
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Aprendizagem Contínua & Auditoria Brier", style = MaterialTheme.typography.titleMedium, color = SlateText)
                        Text(
                            text = "Brier Score: ${learning.brierScore?.let { String.format(Locale.US, "%.4f", it) } ?: "--"} · Amortecimento: ${String.format(Locale.US, "%.2f", learning.calibrationDampingFactor)} · OOS: ${String.format(Locale.US, "%.1f%% (%d)", learning.outOfSampleHitRatePct, learning.outOfSampleSamples)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                        if (!learning.overfitWarning.isNullOrBlank()) {
                            Text(learning.overfitWarning, style = MaterialTheme.typography.bodySmall, color = TieGoldBright)
                        }
                        learning.calibrationBuckets.forEach { b ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianSurface)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Faixa ${b.band} (${b.samples})", style = MaterialTheme.typography.labelSmall, color = SlateText)
                                Text(
                                    text = String.format(Locale.US, "Prev %.1f%% vs Real %.1f%%", b.predictedAvgPct, b.actualHitRatePct),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (b.calibrationGapPct >= 0) EmeraldWin else RoseLoss
                                )
                            }
                        }
                        if (learning.topFailureCauses.isNotEmpty()) {
                            Text("Principais Causas de Erro", style = MaterialTheme.typography.titleSmall, color = RoseLoss)
                            learning.topFailureCauses.forEach { cause ->
                                Text("• ${cause.cause} (${cause.count}x)", style = MaterialTheme.typography.bodySmall, color = SlateText)
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, PlayerBlue.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Memória Global Entre Sessões", style = MaterialTheme.typography.titleMedium, color = PlayerBlueBright)
                                Text(
                                    text = "${mem.totalLearnedRounds} rodadas aprendidas em ${mem.sessionsCount} sessões (sobrevive ao Zerar 0%).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }
                            OutlinedButton(
                                onClick = onClearPersistentMemory,
                                modifier = Modifier.testTag("clear_persistent_memory_button")
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp), tint = RoseLoss)
                                Spacer(Modifier.width(4.dp))
                                Text("Limpar", color = RoseLoss)
                            }
                        }
                    }
                }
            }

            SubSection.HISTORY_TESTS -> {
                // Self-Tests Runner Card
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rep.failed == 0) EmeraldWin else RoseLoss
                                    )
                                }
                            }
                            Button(
                                onClick = onRunSelfTests,
                                enabled = !state.isRunningTests,
                                modifier = Modifier.testTag("run_self_tests_button")
                            ) {
                                if (state.isRunningTests) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Executar Testes")
                            }
                        }

                        state.testReport?.cases?.forEach { tc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianSurface)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (tc.passed) Icons.Default.CheckCircle else Icons.Default.Close,
                                    contentDescription = null,
                                    tint = if (tc.passed) EmeraldWin else RoseLoss,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(tc.name, style = MaterialTheme.typography.labelLarge, color = SlateText)
                                    Text(tc.details, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                            }
                        }
                    }
                }

                // Export / Restore + Filters
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Histórico Completo (${filteredHistory.size})", style = MaterialTheme.typography.titleMedium, color = SlateText)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = onExportJsonBackup, modifier = Modifier.testTag("export_json_button")) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Backup JSON")
                            }
                            OutlinedButton(onClick = onExportCsv, modifier = Modifier.testTag("export_csv_button")) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV")
                            }
                            OutlinedButton(onClick = onImportJsonBackup, modifier = Modifier.testTag("restore_json_button")) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restaurar JSON")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(null to "Todos", BacBoOutcome.P to "Azul", BacBoOutcome.B to "Vermelho", BacBoOutcome.T to "Empate").forEach { (out, lbl) ->
                                FilterChip(
                                    selected = outcomeFilter == out,
                                    onClick = { outcomeFilter = out },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Filtrar padrão ou sequência (ex: PBP, TOTAL 12)") },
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
                            .widthIn(max = 680.dp)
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
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = "#${round.roundNumber} · ${formatOutcomeShort(round.outcome)} · ${round.source.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SlateText
                                )
                                if (round.readingStatus == "corrected" && round.originalReading != null) {
                                    Text(
                                        text = "Corrigida (orig: ${round.originalReading.outcome.name} ${round.originalReading.winningTotal ?: ""})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TieGoldBright
                                    )
                                } else if (round.predictionBefore != null && round.predictionBefore.recommendedBet.name != "NONE") {
                                    Text(
                                        text = "Previsto: ${round.predictionBefore.recommendedBet.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMuted
                                    )
                                }
                            }
                        }
                        if (round.playerTotal != null && round.bankerTotal != null) {
                            Text(
                                text = "${round.playerTotal}×${round.bankerTotal}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SlateText
                            )
                        }
                    }
                }
            }
        }
    }
}
