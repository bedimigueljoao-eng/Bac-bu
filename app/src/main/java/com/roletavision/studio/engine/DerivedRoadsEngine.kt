package com.roletavision.studio.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

private fun roundTo(v: Double, decimals: Int): Double {
    var factor = 1.0
    repeat(decimals) { factor *= 10.0 }
    return round(v * factor) / factor
}

data class BigRoadBuildResult(
    val columns: List<BigRoadColumn>,
    val leadingTies: Int
)

data class BigRoadGridResult(
    val cells: List<BigRoadGridCell>,
    val totalCols: Int
)

data class DerivedRoadGridResult(
    val cells: List<DerivedRoadGridCell>,
    val totalCols: Int
)

private data class MirrorDetection(
    val active: Boolean,
    val action: MirrorAction?,
    val suggestedSide: BacBoOutcome?,
    val description: String?
)

/**
 * Constrói as colunas da Estrada Principal (Big Road) agrupando sequências de Azul (P) e Vermelho (B).
 * Empates (T) não quebram a coluna nem mudam o lado — ficam marcados na coluna ativa.
 */
fun buildBigRoad(rounds: List<BacBoRoundRecord>): BigRoadBuildResult {
    val columns = mutableListOf<BigRoadColumn>()
    var leadingTies = 0

    for (i in rounds.indices) {
        val r = rounds[i]
        if (r.outcome == BacBoOutcome.T) {
            if (columns.isEmpty()) {
                leadingTies++
            } else {
                val last = columns.last()
                last.tieCount++
                last.endRoundIndex = i
            }
            continue
        }

        val lastCol = columns.lastOrNull()
        if (lastCol == null || lastCol.side != r.outcome) {
            columns.add(
                BigRoadColumn(
                    side = r.outcome,
                    length = 1,
                    tieCount = 0,
                    startRoundIndex = i,
                    endRoundIndex = i
                )
            )
        } else {
            lastCol.length++
            lastCol.endRoundIndex = i
        }
    }

    return BigRoadBuildResult(columns = columns, leadingTies = leadingTies)
}

/**
 * Computa uma Estrada Derivada padrão de Bacará/Bac Bo (Big Eye Boy, Small Road ou Cockroach Pig)
 * usando lookback k = 1, 2 ou 3 colunas atrás na Big Road.
 */
private fun computeSingleDerivedRoad(
    columns: List<BigRoadColumn>,
    lookback: Int
): List<DerivedRoadMark> {
    val marks = mutableListOf<DerivedRoadMark>()
    if (columns.size <= lookback) return marks

    for (c in lookback until columns.size) {
        val colLen = columns[c].length
        for (r in 0 until colLen) {
            if (c == lookback && r == 0) continue

            if (r == 0) {
                if (c - 1 - lookback < 0) continue
                val lenA = columns[c - 1].length
                val lenB = columns[c - 1 - lookback].length
                marks.add(if (lenA == lenB) DerivedRoadMark.ESTAVEL else DerivedRoadMark.CAOTICO)
            } else {
                val refLen = columns[c - lookback].length
                if (refLen >= r + 1 || r >= refLen + 1) {
                    marks.add(DerivedRoadMark.ESTAVEL)
                } else {
                    marks.add(DerivedRoadMark.CAOTICO)
                }
            }
        }
    }

    return marks
}

private fun detectMirrorInsight(columns: List<BigRoadColumn>): MirrorDetection {
    if (columns.size < 3) {
        return MirrorDetection(false, null, null, null)
    }
    val n = columns.size
    val cur = columns[n - 1]
    val prev1 = columns[n - 2]
    val prev2 = columns[n - 3]

    if (n >= 5) {
        val prev3 = columns[n - 4]
        val prev4 = columns[n - 5]
        if (prev1.length == prev3.length && cur.length <= prev4.length) {
            if (cur.length < prev4.length && prev4.length >= 2) {
                return MirrorDetection(
                    active = true,
                    action = MirrorAction.CONTINUE,
                    suggestedSide = cur.side,
                    description = "Espelho simétrico 5 colunas (${prev4.length}-${prev3.length}-${prev2.length}-${prev1.length}-${cur.length}→${prev4.length}) aponta continuidade"
                )
            }
            if (cur.length == prev4.length && prev4.length >= 2 && cur.length <= 4) {
                val opp = if (cur.side == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
                return MirrorDetection(
                    active = true,
                    action = MirrorAction.FLIP,
                    suggestedSide = opp,
                    description = "Espelho simétrico completou profundidade ${cur.length} (${prev4.length}-${prev3.length}-${prev2.length}-${prev1.length}-${cur.length}) → troca de coluna"
                )
            }
        }
    }

    if (prev2.length >= 2 && prev1.length <= 2) {
        if (cur.length < prev2.length && cur.length >= 1 && prev2.length <= 4) {
            return MirrorDetection(
                active = true,
                action = MirrorAction.CONTINUE,
                suggestedSide = cur.side,
                description = "Espelho de colunas (${prev2.length}-${prev1.length}-${cur.length}) projeta igualar profundidade ${prev2.length}"
            )
        }
        if (cur.length == prev2.length && cur.length >= 2 && cur.length <= 4) {
            val opp = if (cur.side == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
            return MirrorDetection(
                active = true,
                action = MirrorAction.FLIP,
                suggestedSide = opp,
                description = "Espelho (${prev2.length}-${prev1.length}-${cur.length}) fechado → sinal de retorno para cor oposta"
            )
        }
    }

    return MirrorDetection(false, null, null, null)
}

fun analyzeDerivedRoads(rounds: List<BacBoRoundRecord>): DerivedRoadsReport {
    val columns = buildBigRoad(rounds).columns
    val bigEyeBoy = computeSingleDerivedRoad(columns, 1)
    val smallRoad = computeSingleDerivedRoad(columns, 2)
    val cockroachPig = computeSingleDerivedRoad(columns, 3)

    val lastBigEye = bigEyeBoy.lastOrNull()
    val lastSmallRoad = smallRoad.lastOrNull()
    val lastCockroach = cockroachPig.lastOrNull()

    val lastMarks = listOfNotNull(lastBigEye, lastSmallRoad, lastCockroach)

    val alignment: RoadAlignment = if (lastMarks.size >= 2) {
        val estCount = lastMarks.count { it == DerivedRoadMark.ESTAVEL }
        val caoCount = lastMarks.count { it == DerivedRoadMark.CAOTICO }
        when {
            estCount == lastMarks.size -> RoadAlignment.TODOS_ESTAVEIS
            caoCount == lastMarks.size -> RoadAlignment.TODOS_CAOTICOS
            else -> RoadAlignment.DIVIDIDO
        }
    } else {
        RoadAlignment.INCOMPLETO
    }

    val combinedRecent = buildList {
        addAll(bigEyeBoy.takeLast(6))
        addAll(smallRoad.takeLast(6))
        addAll(cockroachPig.takeLast(6))
    }
    val stabilityPct = if (combinedRecent.isNotEmpty()) {
        roundTo((combinedRecent.count { it == DerivedRoadMark.ESTAVEL }.toDouble() / combinedRecent.size) * 100.0, 1)
    } else {
        50.0
    }

    val recentCols = columns.takeLast(10)
    var choppyIndex = 0.5
    if (recentCols.size >= 4) {
        val lengths = recentCols.map { it.length }
        val meanLen = lengths.average()
        var transitions = 0
        var nonPeriodicTransitions = 0
        for (i in 1 until lengths.size) {
            if (lengths[i] != lengths[i - 1]) transitions++
            if (i >= 2 && lengths[i] != lengths[i - 1] && lengths[i] != lengths[i - 2]) {
                nonPeriodicTransitions++
            }
        }
        val irregularity = transitions.toDouble() / max(1, lengths.size - 1)
        val nonPeriodicIrregularity = if (lengths.size >= 3) {
            nonPeriodicTransitions.toDouble() / max(1, lengths.size - 2)
        } else {
            irregularity
        }
        val tail16Count = max(1, rounds.takeLast(16).size)
        val tieHeavy = recentCols.sumOf { it.tieCount }.toDouble() / tail16Count

        val cleanAlternation = lengths.count { it == 1 } >= lengths.size - 1
        val cleanSurf = meanLen >= 2.3 && irregularity <= 0.65
        val periodicRhythm =
            alignment == RoadAlignment.TODOS_ESTAVEIS && nonPeriodicIrregularity <= 0.25 && tieHeavy < 0.2

        choppyIndex = if (cleanAlternation || cleanSurf || periodicRhythm) {
            roundTo(
                min(0.38, tieHeavy * 1.2 + nonPeriodicIrregularity * 0.3 + (1.0 - stabilityPct / 100.0) * 0.25),
                2
            )
        } else {
            val instabilityPenalty = (1.0 - stabilityPct / 100.0) * 0.35
            val dividedPenalty = when (alignment) {
                RoadAlignment.DIVIDIDO -> 0.24
                RoadAlignment.TODOS_CAOTICOS -> 0.1
                else -> 0.04
            }
            roundTo(
                min(1.0, nonPeriodicIrregularity * 0.55 + dividedPenalty + instabilityPenalty + tieHeavy * 0.85),
                2
            )
        }
    }

    val justBrokeLongStreak =
        columns.size >= 2 &&
            columns[columns.size - 2].length >= 5 &&
            columns[columns.size - 1].length == 1

    val marginRounds = rounds.takeLast(8).filter { it.playerTotal != null && it.bankerTotal != null }
    val avgWinMargin = if (marginRounds.size >= 3) {
        val avg = marginRounds.sumOf { abs((it.playerTotal ?: 0) - (it.bankerTotal ?: 0)) }.toDouble() / marginRounds.size
        roundTo(avg, 2)
    } else {
        null
    }

    val mirror = detectMirrorInsight(columns)

    val summary = when (alignment) {
        RoadAlignment.TODOS_ESTAVEIS ->
            "Estradas Derivadas 100% Estáveis (${lastMarks.size}/${lastMarks.size}): padrão estrutural regular na Big Road."
        RoadAlignment.TODOS_CAOTICOS ->
            "Estradas Derivadas em Contra-Ritmo (${lastMarks.size}/${lastMarks.size} Azuis): favorece alternância limpa ou espelho."
        RoadAlignment.DIVIDIDO ->
            "Estradas Derivadas divididas (Big Eye/Small/Barata em conflito · caos ${round(choppyIndex * 100).toInt()}%) — risco de ruído."
        RoadAlignment.INCOMPLETO -> "Estradas derivadas ainda em formação."
    }

    return DerivedRoadsReport(
        bigRoadColumns = columns,
        bigEyeBoy = bigEyeBoy,
        smallRoad = smallRoad,
        cockroachPig = cockroachPig,
        lastBigEye = lastBigEye,
        lastSmallRoad = lastSmallRoad,
        lastCockroach = lastCockroach,
        alignment = alignment,
        stabilityPct = stabilityPct,
        choppyIndex = choppyIndex,
        justBrokeLongStreak = justBrokeLongStreak,
        avgWinMargin = avgWinMargin,
        mirrorInsight = mirror.description,
        mirrorAction = mirror.action,
        mirrorSuggestedSide = mirror.suggestedSide,
        summary = summary
    )
}

fun buildBigRoadGridCells(
    columns: List<BigRoadColumn>,
    maxRows: Int = 6
): BigRoadGridResult {
    val occupied = HashSet<String>()
    val cells = mutableListOf<BigRoadGridCell>()
    var maxColUsed = 0

    for (colIdx in columns.indices) {
        val colDef = columns[colIdx]
        var baseCol = colIdx
        while (occupied.contains("$baseCol,0")) {
            baseCol++
        }

        var curCol = baseCol
        var curRow = 0

        for (step in 0 until colDef.length) {
            if (step > 0) {
                val nextRow = curRow + 1
                if (nextRow < maxRows && !occupied.contains("$curCol,$nextRow")) {
                    curRow = nextRow
                } else {
                    curCol++
                }
            }
            occupied.add("$curCol,$curRow")
            if (curCol > maxColUsed) maxColUsed = curCol

            cells.add(
                BigRoadGridCell(
                    col = curCol,
                    row = curRow,
                    side = colDef.side,
                    tieCount = if (step == colDef.length - 1) colDef.tieCount else 0,
                    colIndex = colIdx,
                    stepInCol = step
                )
            )
        }
    }

    return BigRoadGridResult(
        cells = cells,
        totalCols = if (columns.isNotEmpty()) maxColUsed + 1 else 0
    )
}

fun buildDerivedRoadGridCells(
    marks: List<DerivedRoadMark>,
    maxRows: Int = 6
): DerivedRoadGridResult {
    if (marks.isEmpty()) return DerivedRoadGridResult(emptyList(), 0)

    data class DerivedRun(val mark: DerivedRoadMark, var length: Int)
    val runs = mutableListOf<DerivedRun>()
    for (m in marks) {
        val last = runs.lastOrNull()
        if (last == null || last.mark != m) {
            runs.add(DerivedRun(m, 1))
        } else {
            last.length++
        }
    }

    val occupied = HashSet<String>()
    val cells = mutableListOf<DerivedRoadGridCell>()
    var maxColUsed = 0

    for (i in runs.indices) {
        val run = runs[i]
        var baseCol = i
        while (occupied.contains("$baseCol,0")) {
            baseCol++
        }
        var curCol = baseCol
        var curRow = 0
        for (step in 0 until run.length) {
            if (step > 0) {
                val nextRow = curRow + 1
                if (nextRow < maxRows && !occupied.contains("$curCol,$nextRow")) {
                    curRow = nextRow
                } else {
                    curCol++
                }
            }
            occupied.add("$curCol,$curRow")
            if (curCol > maxColUsed) maxColUsed = curCol
            cells.add(DerivedRoadGridCell(col = curCol, row = curRow, mark = run.mark))
        }
    }

    return DerivedRoadGridResult(cells = cells, totalCols = maxColUsed + 1)
}
