package com.roletavision.studio.engine

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private val DICE_SUM_WAYS = mapOf(
    2 to 1,
    3 to 2,
    4 to 3,
    5 to 4,
    6 to 5,
    7 to 6,
    8 to 5,
    9 to 4,
    10 to 3,
    11 to 2,
    12 to 1
)

const val THEORETICAL_TOTAL_OUTCOMES = 1296
const val THEORETICAL_TIE_WAYS = 146
const val THEORETICAL_TIE_RATE_PCT = (THEORETICAL_TIE_WAYS.toDouble() / THEORETICAL_TOTAL_OUTCOMES) * 100.0 // 11.2654%
const val THEORETICAL_PLAYER_RATE_PCT = (575.0 / THEORETICAL_TOTAL_OUTCOMES) * 100.0 // 44.3673%
const val THEORETICAL_BANKER_RATE_PCT = (575.0 / THEORETICAL_TOTAL_OUTCOMES) * 100.0 // 44.3673%

fun analyzeTies(rounds: List<BacBoRoundRecord>): TieAnalysisReport {
    val totalRounds = rounds.size
    val tieIndices = mutableListOf<Int>()
    val totalCounts = mutableMapOf<Int, Int>().apply {
        for (t in 2..12) put(t, 0)
    }

    var totalTies = 0
    for (i in 0 until totalRounds) {
        val r = rounds[i]
        if (r.outcome == BacBoOutcome.T) {
            totalTies++
            tieIndices.add(i)
            val tSum = r.winningTotal
                ?: if (r.playerTotal != null && r.playerTotal == r.bankerTotal) r.playerTotal else null
            if (tSum != null && tSum in 2..12) {
                totalCounts[tSum] = (totalCounts[tSum] ?: 0) + 1
            }
        }
    }

    val roundsSinceLastTie = if (tieIndices.isEmpty()) {
        totalRounds
    } else {
        totalRounds - 1 - tieIndices.last()
    }

    val intervals = mutableListOf<Int>()
    for (k in 1 until tieIndices.size) {
        intervals.add(tieIndices[k] - tieIndices[k - 1] - 1)
    }

    val meanInterval: Double? = if (intervals.isNotEmpty()) intervals.average() else null

    var maxInterval = intervals.maxOrNull() ?: 0
    maxInterval = if (tieIndices.isNotEmpty()) {
        max(maxInterval, max(tieIndices.first(), roundsSinceLastTie))
    } else {
        totalRounds
    }

    fun calcWindowPct(w: Int): Double {
        if (totalRounds == 0) return 0.0
        val slice = rounds.subList(max(0, totalRounds - w), totalRounds)
        val count = slice.count { it.outcome == BacBoOutcome.T }
        return (count.toDouble() / slice.size) * 100.0
    }

    val observedTieRatePct = if (totalRounds > 0) (totalTies.toDouble() / totalRounds) * 100.0 else 0.0

    val byTotal = (2..12).map { s ->
        val count = totalCounts[s] ?: 0
        val ways = DICE_SUM_WAYS.getValue(s)
        val theoreticalPct = ((ways * ways).toDouble() / THEORETICAL_TOTAL_OUTCOMES) * 100.0
        TieTotalStat(
            total = s,
            count = count,
            observedPct = if (totalRounds > 0) (count.toDouble() / totalRounds) * 100.0 else 0.0,
            theoreticalPct = theoreticalPct
        )
    }

    val alerts = mutableListOf<TieAlert>()

    if (totalTies > 0 && roundsSinceLastTie <= 3) {
        alerts.add(
            TieAlert(
                code = TieAlertCode.RECENT_TIE,
                title = "EMPATE RECENTE",
                description = if (roundsSinceLastTie == 0) {
                    "Ocorreu um empate na rodada atual."
                } else {
                    "Ocorreu um empate há $roundsSinceLastTie rodada(s)."
                }
            )
        )
    }

    if (totalRounds > 20 && roundsSinceLastTie > 20) {
        alerts.add(
            TieAlert(
                code = TieAlertCode.DELAYED_20_PLUS,
                title = "EMPATE ATRASADO: mais de 20 rodadas sem ocorrência",
                description = "$roundsSinceLastTie rodadas consecutivas sem empate (referência teórica ≈ 1 em cada 8.9 rodadas)."
            )
        )
    } else if (meanInterval != null && roundsSinceLastTie > meanInterval && totalRounds >= 15) {
        alerts.add(
            TieAlert(
                code = TieAlertCode.ABOVE_AVG_INTERVAL,
                title = "EMPATE ACIMA DO INTERVALO MÉDIO",
                description = String.format(
                    Locale.US,
                    "Intervalo atual (%d) ultrapassou a média observada (%.1f rodadas).",
                    roundsSinceLastTie,
                    meanInterval
                )
            )
        )
    }

    val lastRecord = rounds.lastOrNull()
    val rareTieTotalHit =
        lastRecord?.outcome == BacBoOutcome.T &&
            lastRecord.winningTotal != null &&
            lastRecord.winningTotal in setOf(2, 3, 11, 12)
    val consecutiveTies =
        totalRounds >= 2 &&
            rounds[totalRounds - 1].outcome == BacBoOutcome.T &&
            rounds[totalRounds - 2].outcome == BacBoOutcome.T
    val strongDeviation =
        totalRounds >= 35 && abs(observedTieRatePct - THEORETICAL_TIE_RATE_PCT) >= 7.5

    if (rareTieTotalHit || consecutiveTies || strongDeviation) {
        val reasons = mutableListOf<String>()
        if (consecutiveTies) reasons.add("empates consecutivos (prob. ≈ 1.27%)")
        if (rareTieTotalHit && lastRecord?.winningTotal != null) {
            reasons.add("empate raro com total ${lastRecord.winningTotal}")
        }
        if (strongDeviation) {
            reasons.add(
                String.format(
                    Locale.US,
                    "frequência observada (%.1f%%) distante da base (%.1f%%)",
                    observedTieRatePct,
                    THEORETICAL_TIE_RATE_PCT
                )
            )
        }
        alerts.add(
            TieAlert(
                code = TieAlertCode.UNUSUAL_STAT,
                title = "EMPATE ESTATISTICAMENTE INCOMUM",
                description = reasons.joinToString(" · ")
            )
        )
    }

    return TieAnalysisReport(
        totalRounds = totalRounds,
        totalTies = totalTies,
        roundsSinceLastTie = roundsSinceLastTie,
        observedTieRatePct = observedTieRatePct,
        theoreticalTieRatePct = THEORETICAL_TIE_RATE_PCT,
        meanInterval = meanInterval,
        maxInterval = maxInterval,
        last50TiePct = calcWindowPct(50),
        last100TiePct = calcWindowPct(100),
        last500TiePct = calcWindowPct(500),
        byTotal = byTotal,
        alerts = alerts,
        independenceNote = "Nota estatística: um empate atrasado não aumenta a probabilidade do próximo lançamento. Cada rodada usa dados independentes (probabilidade teórica fixa de empate = 11.27%)."
    )
}
