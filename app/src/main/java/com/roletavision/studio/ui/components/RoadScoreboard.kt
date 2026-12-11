package com.roletavision.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.engine.BEAD_PLATE_ROWS
import com.roletavision.studio.engine.BacBoBeadCell
import com.roletavision.studio.engine.BacBoBetOption
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoRoundRecord
import com.roletavision.studio.engine.BigRoadGridCell
import com.roletavision.studio.engine.DerivedRoadGridCell
import com.roletavision.studio.engine.DerivedRoadMark
import com.roletavision.studio.engine.DerivedRoadsReport
import com.roletavision.studio.engine.buildBigRoadGridCells
import com.roletavision.studio.engine.buildDerivedRoadGridCells
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.DarkInk
import com.roletavision.studio.ui.theme.EmeraldBright
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.JetBrainsMonoFamily
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.SlateDim
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateSecondary
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBright
import kotlin.math.max

@Composable
fun RoadScoreboardCard(
    beadPlate: List<BacBoBeadCell>,
    derivedRoads: DerivedRoadsReport,
    rounds: List<BacBoRoundRecord>,
    hitsCount: Int,
    missesCount: Int,
    onOpenPreload: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRoadsTab by remember { mutableStateOf(false) }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Grelha da Mesa",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateText
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianBg)
                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (!showRoadsTab) PlayerBlue else Color.Transparent)
                            .clickable { showRoadsTab = false }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("tab_bead_plate")
                    ) {
                        Text(
                            text = "Bead Plate (6L)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!showRoadsTab) Color.White else SlateMuted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (showRoadsTab) PlayerBlue else Color.Transparent)
                            .clickable { showRoadsTab = true }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("tab_big_road")
                    ) {
                        Text(
                            text = "Big Road",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showRoadsTab) Color.White else SlateMuted
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✓ $hitsCount", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = EmeraldBright)
                Text("✕ $missesCount", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = RoseLoss)
                Text("(${rounds.size})", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = SlateMuted)
            }
        }

        if (rounds.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mesa vazia. Carregue o print dos resultados anteriores para iniciar com o histórico lido ou registe o primeiro resultado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onOpenPreload,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin, contentColor = DarkInk)
                ) {
                    Text(
                        text = "Carregar Print dos Resultados",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkInk
                    )
                }
            }
        } else if (!showRoadsTab) {
            BeadPlateGrid(beadPlate = beadPlate, rounds = rounds)
        } else {
            BigRoadAndDerivedView(derivedRoads = derivedRoads, compact = true)
        }

        HorizontalDivider(thickness = 1.dp, color = BorderSlate)

        val recentSummary = if (rounds.isEmpty()) {
            "Nenhum"
        } else {
            rounds.takeLast(10).reversed().joinToString(" · ") { r ->
                val tot = r.winningTotal?.let { "($it)" } ?: ""
                "${formatOutcomeShort(r.outcome)}$tot"
            }
        }
        Text(
            text = "Últimos: $recentSummary",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            color = SlateMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BeadPlateGrid(
    beadPlate: List<BacBoBeadCell>,
    rounds: List<BacBoRoundRecord>
) {
    val maxCol = max(11, (beadPlate.maxOfOrNull { it.col } ?: 0) + 1)
    val cellMap = remember(beadPlate) {
        beadPlate.associateBy { it.col to it.row }
    }
    val roundMap = remember(rounds) {
        rounds.associateBy { it.id }
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(beadPlate.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (col in 0 until maxCol) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (row in 0 until BEAD_PLATE_ROWS) {
                    val cell = cellMap[col to row]
                    if (cell == null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg)
                                .border(1.dp, BorderSlate.copy(alpha = 0.7f), CircleShape)
                        )
                    } else {
                        val bgColor = when (cell.outcome) {
                            BacBoOutcome.P -> PlayerBlue
                            BacBoOutcome.B -> BankerRed
                            BacBoOutcome.T -> TieGold
                        }
                        val borderColor = when (cell.outcome) {
                            BacBoOutcome.P -> PlayerBlueBright
                            BacBoOutcome.B -> BankerRedBright
                            BacBoOutcome.T -> TieGoldBright
                        }
                        val rec = roundMap[cell.recordId]
                        val predBet = rec?.predictionBefore?.recommendedBet ?: BacBoBetOption.NONE
                        val hitStatus: Boolean? = if (predBet == BacBoBetOption.NONE) {
                            null
                        } else {
                            when (predBet) {
                                BacBoBetOption.PT -> cell.outcome == BacBoOutcome.P || cell.outcome == BacBoOutcome.T
                                BacBoBetOption.BT -> cell.outcome == BacBoOutcome.B || cell.outcome == BacBoOutcome.T
                                BacBoBetOption.P -> cell.outcome == BacBoOutcome.P
                                BacBoBetOption.B -> cell.outcome == BacBoOutcome.B
                                BacBoBetOption.T -> cell.outcome == BacBoOutcome.T
                                BacBoBetOption.NONE -> false
                            }
                        }

                        Box(modifier = Modifier.size(28.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(bgColor)
                                    .border(1.dp, borderColor.copy(alpha = 0.75f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell.winningTotal?.toString() ?: cell.outcome.name,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (hitStatus != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(if (hitStatus) EmeraldBright else ObsidianBg)
                                        .border(
                                            1.dp,
                                            if (hitStatus) ObsidianCard else RoseLoss,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (hitStatus) "✓" else "✕",
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hitStatus) DarkInk else RoseLoss
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BigRoadAndDerivedView(
    derivedRoads: DerivedRoadsReport,
    compact: Boolean = false
) {
    val bigGrid = remember(derivedRoads.bigRoadColumns) {
        buildBigRoadGridCells(derivedRoads.bigRoadColumns, BEAD_PLATE_ROWS)
    }
    val visibleCols = max(if (compact) 16 else 22, bigGrid.totalCols)
    val offsetCol = max(0, bigGrid.totalCols - visibleCols)
    val bigMap: Map<Pair<Int, Int>, BigRoadGridCell> = remember(bigGrid.cells, offsetCol) {
        buildMap {
            for (c in bigGrid.cells) {
                if (c.col >= offsetCol) {
                    put((c.col - offsetCol) to c.row, c)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Big Road (Anéis Az/Vm · Traço Amarelo = Empate)",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = SlateMuted,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${derivedRoads.bigRoadColumns.size} col · Estab. ${derivedRoads.stabilityPct.toInt()}% · Caos ${(derivedRoads.choppyIndex * 100).toInt()}%",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = SlateSecondary
            )
        }

        val scrollState = rememberScrollState()
        LaunchedEffect(derivedRoads.bigRoadColumns.size) {
            scrollState.scrollTo(scrollState.maxValue)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            for (col in 0 until visibleCols) {
                Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    for (row in 0 until BEAD_PLATE_ROWS) {
                        val cell = bigMap[col to row]
                        Box(
                            modifier = Modifier
                                .size(if (compact) 20.dp else 24.dp)
                                .background(ObsidianBg)
                                .border(0.5.dp, BorderSlate.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cell != null) {
                                val ringColor = if (cell.side == BacBoOutcome.P) PlayerBlueBright else BankerRedBright
                                Canvas(modifier = Modifier.size(if (compact) 14.dp else 17.dp)) {
                                    drawCircle(
                                        color = ringColor,
                                        radius = size.minDimension / 2f - 1.5f,
                                        style = Stroke(width = (if (compact) 2.dp else 2.4.dp).toPx())
                                    )
                                    if (cell.tieCount > 0) {
                                        drawLine(
                                            color = TieGoldBright,
                                            start = Offset(2f, size.height - 2f),
                                            end = Offset(size.width - 2f, 2f),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }
                                }
                                if (cell.tieCount > 1) {
                                    Text(
                                        text = cell.tieCount.toString(),
                                        fontFamily = JetBrainsMonoFamily,
                                        color = TieGoldBright,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.align(Alignment.BottomEnd)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniDerivedRoadRow(
                title = "Olho Grande (k=1)",
                marks = derivedRoads.bigEyeBoy,
                variant = DerivedVariant.HOLLOW,
                compact = compact
            )
            MiniDerivedRoadRow(
                title = "Estrada Pequena (k=2)",
                marks = derivedRoads.smallRoad,
                variant = DerivedVariant.SOLID,
                compact = compact
            )
            MiniDerivedRoadRow(
                title = "Barata (k=3)",
                marks = derivedRoads.cockroachPig,
                variant = DerivedVariant.SLASH,
                compact = compact
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Vermelho = Estável (Simetria) · Azul = Caótico (Contra-ritmo)",
                fontSize = 10.sp,
                color = SlateMuted,
                modifier = Modifier.weight(1f)
            )
            if (!derivedRoads.mirrorInsight.isNullOrBlank()) {
                Text(
                    text = derivedRoads.mirrorInsight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TieGoldBright
                )
            }
        }
    }
}

private enum class DerivedVariant { HOLLOW, SOLID, SLASH }

@Composable
private fun MiniDerivedRoadRow(
    title: String,
    marks: List<DerivedRoadMark>,
    variant: DerivedVariant,
    compact: Boolean
) {
    val grid = remember(marks) { buildDerivedRoadGridCells(marks, BEAD_PLATE_ROWS) }
    val visibleCols = max(if (compact) 12 else 16, grid.totalCols)
    val offsetCol = max(0, grid.totalCols - visibleCols)
    val cellMap: Map<Pair<Int, Int>, DerivedRoadGridCell> = remember(grid.cells, offsetCol) {
        buildMap {
            for (c in grid.cells) {
                if (c.col >= offsetCol) {
                    put((c.col - offsetCol) to c.row, c)
                }
            }
        }
    }

    val estCount = marks.count { it == DerivedRoadMark.ESTAVEL }
    val caoCount = marks.size - estCount
    val lastMark = marks.lastOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SlateSecondary)
            val statusStr = if (lastMark == null) {
                "Aguardando"
            } else {
                "${if (lastMark == DerivedRoadMark.ESTAVEL) "Estável" else "Caótico"} · E:$estCount C:$caoCount"
            }
            Text(
                text = statusStr,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = when (lastMark) {
                    DerivedRoadMark.ESTAVEL -> BankerRedBright
                    DerivedRoadMark.CAOTICO -> PlayerBlueBright
                    null -> SlateDim
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            for (col in 0 until visibleCols) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    for (row in 0 until BEAD_PLATE_ROWS) {
                        val mark = cellMap[col to row]?.mark
                        Box(
                            modifier = Modifier
                                .size(if (compact) 13.dp else 15.dp)
                                .background(ObsidianBg)
                                .border(0.5.dp, BorderSlate.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (mark != null) {
                                val colr = if (mark == DerivedRoadMark.ESTAVEL) BankerRedBright else PlayerBlueBright
                                Canvas(modifier = Modifier.size(9.dp)) {
                                    when (variant) {
                                        DerivedVariant.HOLLOW -> drawCircle(
                                            color = colr,
                                            radius = size.minDimension / 2f - 1f,
                                            style = Stroke(width = 1.6.dp.toPx())
                                        )
                                        DerivedVariant.SOLID -> drawCircle(
                                            color = colr,
                                            radius = size.minDimension / 2.2f
                                        )
                                        DerivedVariant.SLASH -> drawLine(
                                            color = colr,
                                            start = Offset(1f, size.height - 1f),
                                            end = Offset(size.width - 1f, 1f),
                                            strokeWidth = 1.8.dp.toPx()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
