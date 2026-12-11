package com.roletavision.studio.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

private class MutableStreakLengthStats(
    val length: Int,
    val label: String,
    var occurrences: Int = 0,
    var endedCount: Int = 0,
    val followedBy: MutableMap<BacBoOutcome, Int> = mutableMapOf(
        BacBoOutcome.P to 0,
        BacBoOutcome.B to 0,
        BacBoOutcome.T to 0
    )
) {
    fun toImmutable(): StreakLengthStats = StreakLengthStats(
        length = length,
        label = label,
        occurrences = occurrences,
        endedCount = endedCount,
        followedBy = followedBy.toMap()
    )
}

private class MutableSideStreakSummary(
    val outcome: BacBoOutcome,
    val label: String,
    var currentStreak: Int = 0,
    var maxHistoricalStreak: Int = 0,
    val byLength: List<MutableStreakLengthStats> = listOf(
        MutableStreakLengthStats(2, "2x"),
        MutableStreakLengthStats(3, "3x"),
        MutableStreakLengthStats(4, "4x"),
        MutableStreakLengthStats(5, "5x+")
    )
) {
    fun toImmutable(): SideStreakSummary = SideStreakSummary(
        outcome = outcome,
        label = label,
        currentStreak = currentStreak,
        maxHistoricalStreak = maxHistoricalStreak,
        byLength = byLength.map { it.toImmutable() }
    )
}

private fun getBucket(byLength: List<MutableStreakLengthStats>, len: Int): MutableStreakLengthStats? = when {
    len < 2 -> null
    len == 2 -> byLength[0]
    len == 3 -> byLength[1]
    len == 4 -> byLength[2]
    else -> byLength[3]
}

private fun round1(v: Double): Double = round(v * 10.0) / 10.0

fun analyzeSurf(
    rounds: List<BacBoRoundRecord>,
    bySide: Map<BacBoOutcome, SideStreakSummary>
): SurfAnalysis {
    if (rounds.size < 2) {
        return SurfAnalysis(
            status = SurfStatus.SEM_SURF,
            side = null,
            length = 0,
            tieBridged = false,
            tiePaused = false,
            blockedBySixRule = false,
            continuationProbPct = 0.0,
            breakProbPct = 0.0,
            sampleCount = 0,
            recommendation = SurfRecommendation.NEUTRO,
            summary = "Aguardando mais rodadas para leitura de Surf (sequência da mesma cor)."
        )
    }

    var idx = rounds.size - 1
    var tieBridged = false
    var tiePaused = false
    var side: BacBoOutcome? = null
    var effectiveLen = 0

    if (rounds[idx].outcome == BacBoOutcome.T) {
        var k = idx - 1
        if (k >= 0 && rounds[k].outcome != BacBoOutcome.T) {
            val candidate = rounds[k].outcome
            var runBeforeTie = 0
            while (k >= 0 && rounds[k].outcome == candidate) {
                runBeforeTie++
                k--
            }
            if (runBeforeTie >= 2) {
                side = candidate
                effectiveLen = runBeforeTie
                tieBridged = true
                tiePaused = true
            }
        }
    } else {
        side = rounds[idx].outcome
        while (idx >= 0) {
            val out = rounds[idx].outcome
            if (out == side) {
                effectiveLen++
                idx--
            } else if (
                out == BacBoOutcome.T &&
                !tieBridged &&
                idx - 1 >= 0 &&
                rounds[idx - 1].outcome == side
            ) {
                tieBridged = true
                idx--
            } else {
                break
            }
        }
    }

    if (side == null || effectiveLen < 2) {
        return SurfAnalysis(
            status = SurfStatus.SEM_SURF,
            side = null,
            length = effectiveLen,
            tieBridged = false,
            tiePaused = false,
            blockedBySixRule = false,
            continuationProbPct = 0.0,
            breakProbPct = 0.0,
            sampleCount = 0,
            recommendation = SurfRecommendation.NEUTRO,
            summary = "Sem Surf ativo no momento (mesa sem corrida 2x+ na mesma cor)."
        )
    }

    val opp = if (side == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
    val sideName = if (side == BacBoOutcome.P) "Azul (Jogador)" else "Vermelho (Banca)"

    if (tiePaused) {
        return SurfAnalysis(
            status = SurfStatus.PAUSA_EMPATE,
            side = side,
            length = effectiveLen,
            tieBridged = true,
            tiePaused = true,
            blockedBySixRule = false,
            continuationProbPct = 50.0,
            breakProbPct = 50.0,
            sampleCount = 0,
            recommendation = SurfRecommendation.PAUSAR_EMPATE,
            summary = "Empate saiu após ${effectiveLen}x $sideName. Pausar 1 jogada para confirmar se o Surf continua."
        )
    }

    if (effectiveLen >= 6) {
        return SurfAnalysis(
            status = SurfStatus.BLOQUEADO_6_MAIS,
            side = side,
            length = effectiveLen,
            tieBridged = tieBridged,
            tiePaused = false,
            blockedBySixRule = true,
            continuationProbPct = 50.0,
            breakProbPct = 50.0,
            sampleCount = 0,
            recommendation = SurfRecommendation.BLOQUEADO,
            summary = "BLOQUEADO (${effectiveLen}ª casa seguida de $sideName): a partir da 6ª casa fica proibido apostar a favor ou contra."
        )
    }

    val checkLen = min(effectiveLen, 4)
    var continued = 0
    var broke = 0
    var run = 0
    for (i in 0 until rounds.size - 1) {
        val out = rounds[i].outcome
        if (out == side) {
            run++
        } else if (out != BacBoOutcome.T) {
            run = 0
        }
        if (run >= checkLen && rounds[i].outcome == side) {
            val next = rounds[i + 1].outcome
            if (next == side) continued++
            else if (next == opp) broke++
        }
    }

    val totalSamples = continued + broke
    val sideStats = bySide.getValue(side)
    val maxHist = max(2, sideStats.maxHistoricalStreak)
    val continuationProbPct = when {
        totalSamples > 0 -> round1((continued.toDouble() / totalSamples) * 100.0)
        effectiveLen >= 3 -> 62.0
        else -> 50.0
    }
    val breakProbPct = if (totalSamples > 0) {
        round1((broke.toDouble() / totalSamples) * 100.0)
    } else {
        100.0 - continuationProbPct
    }

    val twoBucket = sideStats.byLength[0]
    val twoToThreeCount =
        sideStats.byLength[1].occurrences +
            sideStats.byLength[2].occurrences +
            sideStats.byLength[3].occurrences
    val twoEndedAtTwo = twoBucket.endedCount
    val surfBirthRate = if (twoToThreeCount + twoEndedAtTwo > 0) {
        twoToThreeCount.toDouble() / (twoToThreeCount + twoEndedAtTwo)
    } else {
        0.48
    }

    if (effectiveLen >= 3) {
        val atExhaustion =
            effectiveLen == 5 ||
                (totalSamples >= 3 && breakProbPct >= 62.0) ||
                (effectiveLen >= max(5, maxHist) && totalSamples >= 2 && broke > continued)

        if (atExhaustion) {
            return SurfAnalysis(
                status = SurfStatus.RISCO_QUEBRA,
                side = side,
                length = effectiveLen,
                tieBridged = tieBridged,
                tiePaused = false,
                blockedBySixRule = false,
                continuationProbPct = continuationProbPct,
                breakProbPct = breakProbPct,
                sampleCount = totalSamples,
                recommendation = SurfRecommendation.QUEBRAR,
                summary = "Alerta de Quebra (${effectiveLen}ª casa $sideName): zona de exaustão antes do bloqueio da 6ª casa (${breakProbPct.toInt()}% quebras)."
            )
        }

        return SurfAnalysis(
            status = SurfStatus.SURF_ATIVO,
            side = side,
            length = effectiveLen,
            tieBridged = tieBridged,
            tiePaused = false,
            blockedBySixRule = false,
            continuationProbPct = continuationProbPct,
            breakProbPct = breakProbPct,
            sampleCount = totalSamples,
            recommendation = SurfRecommendation.SURFAR,
            summary = "Surf ideal de $sideName na ${effectiveLen}ª casa${if (tieBridged) " (pós-ponte Empate)" else ""} · continuação ${continuationProbPct.toInt()}%."
        )
    }

    if (surfBirthRate >= 0.45 || (totalSamples >= 2 && continued >= broke)) {
        val contPct = max(continuationProbPct, round1(surfBirthRate * 100.0))
        return SurfAnalysis(
            status = SurfStatus.INICIO_SURF,
            side = side,
            length = effectiveLen,
            tieBridged = tieBridged,
            tiePaused = false,
            blockedBySixRule = false,
            continuationProbPct = contPct,
            breakProbPct = 100.0 - contPct,
            sampleCount = totalSamples,
            recommendation = SurfRecommendation.SURFAR,
            summary = "Início de Surf em $sideName (2x seguidas · histórico virou 3x+ em ${(surfBirthRate * 100).toInt()}%)."
        )
    }

    return SurfAnalysis(
        status = SurfStatus.SEM_SURF,
        side = side,
        length = effectiveLen,
        tieBridged = tieBridged,
        tiePaused = false,
        blockedBySixRule = false,
        continuationProbPct = continuationProbPct,
        breakProbPct = breakProbPct,
        sampleCount = totalSamples,
        recommendation = SurfRecommendation.QUEBRAR,
        summary = "$sideName 2x tende a quebrar nesta mesa (virou 3x+ apenas ${(surfBirthRate * 100).toInt()}%)."
    )
}

fun analyzeStreaks(rounds: List<BacBoRoundRecord>): StreakReport {
    val mutableBySide = mutableMapOf(
        BacBoOutcome.P to MutableSideStreakSummary(BacBoOutcome.P, "Azul (Jogador)"),
        BacBoOutcome.B to MutableSideStreakSummary(BacBoOutcome.B, "Vermelho (Banca)"),
        BacBoOutcome.T to MutableSideStreakSummary(BacBoOutcome.T, "Amarelo (Empate)")
    )

    if (rounds.isEmpty()) {
        val imm = mutableBySide.mapValues { it.value.toImmutable() }
        return StreakReport(
            currentSide = null,
            currentLength = 0,
            bySide = imm,
            recentRuns = emptyList(),
            surf = analyzeSurf(emptyList(), imm)
        )
    }

    data class InternalRun(
        val outcome: BacBoOutcome,
        val length: Int,
        val endedAtRound: Int,
        val nextOutcome: BacBoOutcome?
    )

    val runs = mutableListOf<InternalRun>()
    var runOutcome = rounds[0].outcome
    var runLen = 1

    for (i in 1 until rounds.size) {
        val cur = rounds[i].outcome
        if (cur == runOutcome) {
            runLen++
        } else {
            runs.add(
                InternalRun(
                    outcome = runOutcome,
                    length = runLen,
                    endedAtRound = rounds[i - 1].roundNumber,
                    nextOutcome = cur
                )
            )
            runOutcome = cur
            runLen = 1
        }
    }
    runs.add(
        InternalRun(
            outcome = runOutcome,
            length = runLen,
            endedAtRound = rounds.last().roundNumber,
            nextOutcome = null
        )
    )

    for (r in runs) {
        val side = mutableBySide.getValue(r.outcome)
        if (r.length > side.maxHistoricalStreak) {
            side.maxHistoricalStreak = r.length
        }
        if (r.length >= 2) {
            val bucket = getBucket(side.byLength, r.length)
            if (bucket != null) {
                bucket.occurrences++
                if (r.nextOutcome != null) {
                    bucket.endedCount++
                    bucket.followedBy[r.nextOutcome] = (bucket.followedBy[r.nextOutcome] ?: 0) + 1
                }
            }
        }
    }

    val lastRun = runs.last()
    mutableBySide.getValue(lastRun.outcome).currentStreak = lastRun.length

    val immBySide = mutableBySide.mapValues { it.value.toImmutable() }

    return StreakReport(
        currentSide = lastRun.outcome,
        currentLength = lastRun.length,
        bySide = immBySide,
        recentRuns = runs.filter { it.length >= 2 }.takeLast(8).reversed().map {
            RecentRunInfo(
                outcome = it.outcome,
                length = it.length,
                endedAtRound = it.endedAtRound
            )
        },
        surf = analyzeSurf(rounds, immBySide)
    )
}
