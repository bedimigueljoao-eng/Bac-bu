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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.SurfStatus
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.ui.MainUiState
import com.roletavision.studio.ui.components.BigRoadAndDerivedView
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BankerRedLight
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.EmeraldBright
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
import com.roletavision.studio.ui.theme.TieGoldLight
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Big Road & Derived Roads (Olho Grande, Estrada Pequena, Barata & Espelho)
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
                Text(
                    text = "Big Road & Estradas Derivadas (Olho Grande, Estrada Pequena, Barata & Espelho)",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateText
                )
                BigRoadAndDerivedView(
                    derivedRoads = state.analysis.derivedRoads,
                    compact = false
                )
            }
        }

        // 2. Distribuição Numérica 2-12 & Multiplicadores Empate (4x..88x)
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
                Text(
                    text = "Distribuição Numérica 2–12 & Multiplicadores Empate (4×..88×)",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateText
                )
                stats.totalsDistribution.chunked(4).forEach { rowChunk ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowChunk.forEach { d ->
                            val isRare = d.tieMultiplier >= 25
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianBg)
                                    .border(
                                        1.dp,
                                        if (isRare) TieGold.copy(alpha = 0.45f) else BorderSlate,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${d.total}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateText
                                    )
                                    Text(
                                        text = "${d.tieMultiplier}×",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRare) TieGoldBright else SlateMuted
                                    )
                                }
                                Text(
                                    text = "${d.count}x (${String.format(Locale.US, "%.1f%%", d.observedPct)})",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = SlateSecondary
                                )
                                Text(
                                    text = "P:${d.winsP} B:${d.winsB} T:${d.ties}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    color = SlateMuted
                                )
                            }
                        }
                        repeat(4 - rowChunk.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. Surf e Corridas Históricas
        item {
            val surfColor = when (surf.status) {
                SurfStatus.SURF_ATIVO, SurfStatus.INICIO_SURF -> EmeraldBright
                SurfStatus.BLOQUEADO_6_MAIS -> RoseLoss
                SurfStatus.RISCO_QUEBRA, SurfStatus.PAUSA_EMPATE -> TieGoldBright
                SurfStatus.SEM_SURF -> SlateMuted
            }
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
                    Text("Surf e Corridas (Azul / Vermelho / Empate)", style = MaterialTheme.typography.titleMedium, color = SlateText)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(surfColor.copy(alpha = 0.14f))
                            .border(1.dp, surfColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(surf.status.name, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = surfColor)
                    }
                }
                Text(surf.summary, fontSize = 12.sp, color = SlateSecondary)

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
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianBg)
                            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
                            Text(
                                text = "Atual: ${s.currentStreak}x · Máx Hist.: ${s.maxHistoricalStreak}x",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = SlateMuted
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            s.byLength.forEach { b ->
                                Text(
                                    text = "${b.label}: ${b.occurrences}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = SlateText
                                )
                            }
                        }
                    }
                }

                if (streaks.recentRuns.isNotEmpty()) {
                    Text("Últimas corridas 2x+", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = SlateMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        streaks.recentRuns.forEach { run ->
                            val bg = when (run.outcome) {
                                BacBoOutcome.P -> PlayerBlue.copy(alpha = 0.22f)
                                BacBoOutcome.B -> BankerRed.copy(alpha = 0.22f)
                                BacBoOutcome.T -> TieGold.copy(alpha = 0.22f)
                            }
                            val txtCol = when (run.outcome) {
                                BacBoOutcome.P -> PlayerBlueLight
                                BacBoOutcome.B -> BankerRedLight
                                BacBoOutcome.T -> TieGoldLight
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${run.length}x ${run.outcome.name} (#${run.endedAtRound})",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = txtCol
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Padrões de Repetição & Blocos Descobertos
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
                Text("Padrões de Repetição & Blocos Descobertos", style = MaterialTheme.typography.titleMedium, color = SlateText)
                Text(patterns.activePatternSummary, fontSize = 12.sp, color = SlateMuted)
                patterns.totals.alerts.forEach { alert ->
                    Text("• $alert", fontSize = 11.sp, color = TieGoldBright)
                }
                if (patterns.discoveredPatterns.isEmpty()) {
                    Text(
                        text = "Nenhum padrão estrutural repetido com suporte suficiente ainda.",
                        fontSize = 11.sp,
                        color = SlateMuted
                    )
                } else {
                    patterns.discoveredPatterns.take(10).forEach { pat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianBg)
                                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pat.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlateText)
                                Text(
                                    text = "Seq: ${pat.sequence} · ${pat.occurrences}x · Próx: ${pat.mostFrequentNext?.let { formatOutcomeShort(it) } ?: "--"}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = SlateMuted
                                )
                            }
                            Text(
                                text = "${pat.repeatRatePct.toInt()}%",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldBright
                            )
                        }
                    }
                }
            }
        }

        // 5. Módulo de Empates (Amarelo)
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
                Text("Módulo de Empates (Amarelo)", style = MaterialTheme.typography.titleMedium, color = SlateText)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TieStatTile("Total Empates", "${ties.totalTies}", TieGoldBright, Modifier.weight(1f))
                    TieStatTile("Sem Empate", "${ties.roundsSinceLastTie} rod.", SlateText, Modifier.weight(1f))
                    TieStatTile("Taxa Obs.", String.format(Locale.US, "%.1f%%", ties.observedTieRatePct), TieGoldBright, Modifier.weight(1f))
                    TieStatTile("Teórico 2d6", String.format(Locale.US, "%.2f%%", ties.theoreticalTieRatePct), SlateSecondary, Modifier.weight(1f))
                }
                ties.alerts.forEach { alert ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TieGold.copy(alpha = 0.14f))
                            .border(1.dp, TieGold.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text("${alert.title}: ${alert.description}", fontSize = 11.sp, color = TieGoldLight)
                    }
                }
            }
        }
    }
}

@Composable
private fun TieStatTile(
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
