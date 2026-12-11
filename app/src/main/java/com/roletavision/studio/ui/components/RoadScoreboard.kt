package com.roletavision.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roletavision.studio.engine.BEAD_PLATE_ROWS
import com.roletavision.studio.engine.BacBoBeadCell
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BigRoadGridCell
import com.roletavision.studio.engine.DerivedRoadGridCell
import com.roletavision.studio.engine.DerivedRoadMark
import com.roletavision.studio.engine.DerivedRoadsReport
import com.roletavision.studio.engine.buildBigRoadGridCells
import com.roletavision.studio.engine.buildDerivedRoadGridCells
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BankerRedBright
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.ObsidianSurface
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.PlayerBlueBright
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold
import com.roletavision.studio.ui.theme.TieGoldBright
import kotlin.math.max

@Composable
fun RoadScoreboardCard(
    beadPlate: List<BacBoBeadCell>,
    derivedRoads: DerivedRoadsReport,
    modifier: Modifier = Modifier
) {
    var showRoadsTab by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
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
            Column {
                Text(
                    text = "Quadro da Mesa",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateText
                )
                Text(
                    text = "${beadPlate.size} jogadas · Estab. ${derivedRoads.stabilityPct.toInt()}% · Caos ${(derivedRoads.choppyIndex * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !showRoadsTab,
                    onClick = { showRoadsTab = false },
                    label = { Text("Bead Plate", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PlayerBlue.copy(alpha = 0.25f),
                        selectedLabelColor = PlayerBlueBright
                    ),
                    modifier = Modifier.testTag("tab_bead_plate")
                )
                FilterChip(
                    selected = showRoadsTab,
                    onClick = { showRoadsTab = true },
                    label = { Text("Big Road", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BankerRed.copy(alpha = 0.25f),
                        selectedLabelColor = BankerRedBright
                    ),
                    modifier = Modifier.testTag("tab_big_road")
                )
            }
        }

        if (!showRoadsTab) {
            BeadPlateGrid(beadPlate = beadPlate)
        } else {
            BigRoadAndDerivedView(derivedRoads = derivedRoads)
        }

        if (derivedRoads.mirrorInsight != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TieGold.copy(alpha = 0.14f))
                    .border(1.dp, TieGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Espelho: ${derivedRoads.mirrorInsight}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TieGoldBright
                )
            }
        }
    }
}

@Composable
private fun BeadPlateGrid(beadPlate: List<BacBoBeadCell>) {
    if (beadPlate.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Registe jogadas ou carregue print/lote para preencher o Bead Plate (6 linhas).",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        return
    }

    val maxCol = max(11, (beadPlate.maxOfOrNull { it.col } ?: 0) + 1)
    val cellMap = remember(beadPlate) {
        beadPlate.associateBy { it.col to it.row }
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
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (col in 0 until maxCol) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until BEAD_PLATE_ROWS) {
                    val cell = cellMap[col to row]
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(ObsidianSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (cell != null) {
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
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(bgColor)
                                    .border(1.dp, borderColor.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell.winningTotal?.toString() ?: cell.outcome.name,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigRoadAndDerivedView(derivedRoads: DerivedRoadsReport) {
    val bigGrid = remember(derivedRoads.bigRoadColumns) {
        buildBigRoadGridCells(derivedRoads.bigRoadColumns, BEAD_PLATE_ROWS)
    }
    val visibleCols = max(16, bigGrid.totalCols)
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Big Road (Anéis Az/Vm · Traço Amarelo = Empate)",
            style = MaterialTheme.typography.labelSmall,
            color = SlateMuted
        )

        val scrollState = rememberScrollState()
        LaunchedEffect(derivedRoads.bigRoadColumns.size) {
            scrollState.scrollTo(scrollState.maxValue)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (col in 0 until visibleCols) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (row in 0 until BEAD_PLATE_ROWS) {
                        val cell = bigMap[col to row]
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(ObsidianSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cell != null) {
                                val ringColor = if (cell.side == BacBoOutcome.P) PlayerBlueBright else BankerRedBright
                                Canvas(modifier = Modifier.size(16.dp)) {
                                    drawCircle(
                                        color = ringColor,
                                        radius = size.minDimension / 2f - 1.5f,
                                        style = Stroke(width = 2.4.dp.toPx())
                                    )
                                    if (cell.tieCount > 0) {
                                        drawLine(
                                            color = TieGoldBright,
                                            start = Offset(2f, size.height - 2f),
                                            end = Offset(size.width - 2f, 2f),
                                            strokeWidth = 2.2.dp.toPx()
                                        )
                                    }
                                }
                                if (cell.tieCount > 1) {
                                    Text(
                                        text = cell.tieCount.toString(),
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
                variant = DerivedVariant.HOLLOW
            )
            MiniDerivedRoadRow(
                title = "Estrada Pequena (k=2)",
                marks = derivedRoads.smallRoad,
                variant = DerivedVariant.SOLID
            )
            MiniDerivedRoadRow(
                title = "Barata (k=3)",
                marks = derivedRoads.cockroachPig,
                variant = DerivedVariant.SLASH
            )
        }
    }
}

private enum class DerivedVariant { HOLLOW, SOLID, SLASH }

@Composable
private fun MiniDerivedRoadRow(
    title: String,
    marks: List<DerivedRoadMark>,
    variant: DerivedVariant
) {
    val grid = remember(marks) { buildDerivedRoadGridCells(marks, BEAD_PLATE_ROWS) }
    val visibleCols = max(14, grid.totalCols)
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
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = SlateText)
            val statusStr = if (lastMark == null) {
                "Aguardando"
            } else {
                "${if (lastMark == DerivedRoadMark.ESTAVEL) "Estável" else "Caótico"} · E:$estCount C:$caoCount"
            }
            Text(
                text = statusStr,
                style = MaterialTheme.typography.labelSmall,
                color = when (lastMark) {
                    DerivedRoadMark.ESTAVEL -> BankerRedBright
                    DerivedRoadMark.CAOTICO -> PlayerBlueBright
                    null -> SlateMuted
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            for (col in 0 until visibleCols) {
                Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    for (row in 0 until BEAD_PLATE_ROWS) {
                        val mark = cellMap[col to row]?.mark
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .background(ObsidianSurface),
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
