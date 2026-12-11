package com.roletavision.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.SurfStatus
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatternsScreen(
    state: MainUiState,
    modifier: Modifier = Modifier
) {
    val streaks = state.analysis.streaks
    val surf = streaks.surf
    val patterns = state.analysis.patterns
    val ties = state.analysis.ties
    val stats = state.analysis.statistics

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Surf & Regime Card
        item {
            val surfColor = when (surf.status) {
                SurfStatus.SURF_ATIVO, SurfStatus.INICIO_SURF -> EmeraldWin
                SurfStatus.BLOQUEADO_6_MAIS -> RoseLoss
                SurfStatus.RISCO_QUEBRA, SurfStatus.PAUSA_EMPATE -> TieGoldBright
                SurfStatus.SEM_SURF -> SlateMuted
            }
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, surfColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Detector de Surf & Regime", style = MaterialTheme.typography.titleMedium, color = SlateText)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(surfColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(surf.status.name, style = MaterialTheme.typography.labelSmall, color = surfColor)
                    }
                }
                Text(surf.summary, style = MaterialTheme.typography.bodySmall, color = SlateText)
                if (surf.side != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Lado: ${formatOutcomeShort(surf.side)} · ${surf.length}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (surf.side == BacBoOutcome.P) PlayerBlueBright else BankerRedBright
                        )
                        Text(
                            text = "Cont. ${surf.continuationProbPct.toInt()}% · Quebra ${surf.breakProbPct.toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (surf.continuationProbPct / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = surfColor,
                        trackColor = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
                Text(
                    text = "Regime Atual: ${state.analysis.strategies.marketRegimeLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TieGoldBright
                )
            }
        }

        // Streaks Summary Card
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Corridas Históricas (P / B / T)", style = MaterialTheme.typography.titleMedium, color = SlateText)
                listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T).forEach { side ->
                    val s = streaks.bySide[side] ?: return@forEach
                    val color = when (side) {
                        BacBoOutcome.P -> PlayerBlueBright
                        BacBoOutcome.B -> BankerRedBright
                        BacBoOutcome.T -> TieGoldBright
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurface)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.label, style = MaterialTheme.typography.titleSmall, color = color)
                            Text(
                                text = "Atual: ${s.currentStreak}x · Máx Hist.: ${s.maxHistoricalStreak}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.byLength.forEach { b ->
                                Text(
                                    text = "${b.label}: ${b.occurrences}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateText
                                )
                            }
                        }
                    }
                }

                if (streaks.recentRuns.isNotEmpty()) {
                    Text("Últimas corridas 2x+", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        streaks.recentRuns.forEach { run ->
                            val bg = when (run.outcome) {
                                BacBoOutcome.P -> PlayerBlue.copy(alpha = 0.25f)
                                BacBoOutcome.B -> BankerRed.copy(alpha = 0.25f)
                                BacBoOutcome.T -> TieGold.copy(alpha = 0.25f)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${run.length}x ${run.outcome.name} (#${run.endedAtRound})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ties & 2..12 Distribution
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Análise de Empates & Somas 2–12", style = MaterialTheme.typography.titleMedium, color = SlateText)
                    Text(
                        text = "${ties.totalTies} (${String.format(Locale.US, "%.1f%%", ties.observedTieRatePct)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = TieGoldBright
                    )
                }
                Text(
                    text = "Sem empate há ${ties.roundsSinceLastTie} jogadas · Ref. Teórica 2d6: ${String.format(Locale.US, "%.2f%%", ties.theoreticalTieRatePct)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )

                ties.alerts.forEach { alert ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TieGold.copy(alpha = 0.14f))
                            .border(1.dp, TieGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${alert.title}: ${alert.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TieGoldBright
                        )
                    }
                }

                // 2..12 distribution bars
                stats.totalsDistribution.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${row.total.toString().padStart(2, ' ')} (${row.tieMultiplier}x)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.tieMultiplier >= 25) TieGoldBright else SlateText,
                            modifier = Modifier.widthIn(min = 56.dp)
                        )
                        LinearProgressIndicator(
                            progress = { (row.observedPct / 25.0).toFloat().coerceIn(0f, 1f) },
                            color = if (row.ties > 0) TieGoldBright else PlayerBlueBright,
                            trackColor = ObsidianSurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = "${row.count}x (P:${row.winsP} B:${row.winsB} T:${row.ties})",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                    }
                }
            }
        }

        // Discovered Patterns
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
                Text("Padrões Estruturais & N-Grams", style = MaterialTheme.typography.titleMedium, color = SlateText)
                Text(patterns.activePatternSummary, style = MaterialTheme.typography.bodySmall, color = SlateMuted)

                patterns.totals.alerts.forEach { alert ->
                    Text("• $alert", style = MaterialTheme.typography.bodySmall, color = TieGoldBright)
                }

                if (patterns.discoveredPatterns.isEmpty()) {
                    Text(
                        text = "Nenhum padrão estrutural repetido com suporte suficiente ainda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                } else {
                    patterns.discoveredPatterns.take(10).forEach { pat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianSurface)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pat.name, style = MaterialTheme.typography.titleSmall, color = SlateText)
                                Text(
                                    text = "Seq: ${pat.sequence} · ${pat.occurrences}x · Próx: ${pat.mostFrequentNext?.let { formatOutcomeShort(it) } ?: "--"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }
                            Text(
                                text = "${pat.repeatRatePct.toInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldWin
                            )
                        }
                    }
                }
            }
        }
    }
}
