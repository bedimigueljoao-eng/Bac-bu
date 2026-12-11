package com.roletavision.studio.engine

import kotlin.math.max
import kotlin.math.round

private val SUM_2D6_WAYS = mapOf(
    2 to 1, 3 to 2, 4 to 3, 5 to 4, 6 to 5,
    7 to 6, 8 to 5, 9 to 4, 10 to 3, 11 to 2, 12 to 1
)

private fun round1(v: Double): Double = round(v * 10.0) / 10.0

private fun addOutcome(stat: BreakdownStat, hit: Boolean) {
    stat.suggestions++
    if (hit) stat.hits++ else stat.misses++
    stat.hitRatePct = if (stat.suggestions > 0) (stat.hits.toDouble() / stat.suggestions) * 100.0 else 0.0
    stat.errorRatePct = if (stat.suggestions > 0) (stat.misses.toDouble() / stat.suggestions) * 100.0 else 0.0
}

private fun suggestionToBetFallback(sug: BacBoSuggestion): BacBoBetOption = when (sug) {
    BacBoSuggestion.P -> BacBoBetOption.P
    BacBoSuggestion.B -> BacBoBetOption.B
    BacBoSuggestion.T -> BacBoBetOption.T
    BacBoSuggestion.NONE -> BacBoBetOption.NONE
}

fun computeBacBoStatistics(
    rounds: List<BacBoRoundRecord>,
    strategiesPerf: List<StrategyPerformance>,
    roundEvaluations: List<ConsensusEvaluation?>? = null
): StatisticsReport {
    val overall = BreakdownStat("Previsões Ao Vivo")
    val placedBets = BreakdownStat("Apostas Efetivamente Realizadas")
    val livePredictions = BreakdownStat("Previsões Ao Vivo")
    val historicalBacktest = BreakdownStat("Backtest Histórico (Simulação)")
    val last50 = BreakdownStat("Últimas 50 Previsões Ao Vivo")
    val last100 = BreakdownStat("Últimas 100 Previsões Ao Vivo")

    val byOption = mapOf(
        BacBoOutcome.P to BreakdownStat("Azul (Jogador)"),
        BacBoOutcome.B to BreakdownStat("Vermelho (Banca)"),
        BacBoOutcome.T to BreakdownStat("Amarelo (Empate)")
    )

    val byBetOption = mapOf(
        BacBoBetOption.P to BreakdownStat("Azul (Jogador)"),
        BacBoBetOption.B to BreakdownStat("Vermelho (Banca)"),
        BacBoBetOption.T to BreakdownStat("Amarelo (Empate)"),
        BacBoBetOption.PT to BreakdownStat("Dupla: Azul + Amarelo"),
        BacBoBetOption.BT to BreakdownStat("Dupla: Vermelho + Amarelo"),
        BacBoBetOption.NONE to BreakdownStat("Aguardar")
    )

    val duringBankerRun = BreakdownStat("Durante Corridas Vermelho")
    val duringPlayerRun = BreakdownStat("Durante Corridas Azul")

    val len2 = BreakdownStat("Corridas 2x")
    val len3 = BreakdownStat("Corridas 3x")
    val len4 = BreakdownStat("Corridas 4x")
    val len5Plus = BreakdownStat("Corridas 5x+")

    val patternCategories = listOf(
        "Sniper 2x2x2", "Escadinha 3-2-1", "Surf", "Quebra de Surf",
        "Estradas Derivadas", "Espelho Big Road", "Números Iguais",
        "Números Opostos", "Sequências 2–12", "Xadrez", "Ping-Pong",
        "Padrão 2-1", "Repetição", "Alternância", "Aprendizagem", "Empates"
    )
    val byPatternMap = LinkedHashMap<String, BreakdownStat>().apply {
        for (cat in patternCategories) put(cat, BreakdownStat(cat))
    }

    val evaluatedLiveHits = mutableListOf<Boolean>()
    val evalHistory = mutableListOf<LastRoundEvaluation>()

    var importedCount = 0
    var liveCount = 0

    for (i in rounds.indices) {
        val r = rounds[i]
        val isImported = r.source == "import"
        if (isImported) importedCount++ else liveCount++

        if (isImported) {
            if (i >= 8) {
                val evalPrev = roundEvaluations?.getOrNull(i) ?: if (roundEvaluations == null) {
                    evaluateCurrentConsensus(rounds.subList(max(0, i - 90), i))
                } else null
                if (evalPrev != null && evalPrev.recommendedBet != BacBoBetOption.NONE) {
                    val isHistHit = didBetOptionHit(evalPrev.recommendedBet, r.outcome)
                    addOutcome(historicalBacktest, isHistHit)
                }
            }
            continue
        }

        val pred = r.predictionBefore ?: continue
        val betOption = if (pred.recommendedBet != BacBoBetOption.NONE) pred.recommendedBet else suggestionToBetFallback(pred.suggestion)
        if (betOption == BacBoBetOption.NONE) continue

        val patternTags = pred.detectedPatterns
        val surfStatus = pred.surfStatus
        val rawProb = if (pred.realisticProbPct > 0.0) pred.realisticProbPct else if (pred.confidencePct > 0) pred.confidencePct.toDouble() else 50.0
        val assignedProbPct = round1(rawProb)
        val isHit = didBetOptionHit(betOption, r.outcome)
        val wasBetPlaced = r.betPlaced

        addOutcome(overall, isHit)
        addOutcome(livePredictions, isHit)
        if (wasBetPlaced) addOutcome(placedBets, isHit)

        addOutcome(byBetOption.getValue(betOption), isHit)

        when (betOption) {
            BacBoBetOption.P -> addOutcome(byOption.getValue(BacBoOutcome.P), r.outcome == BacBoOutcome.P)
            BacBoBetOption.B -> addOutcome(byOption.getValue(BacBoOutcome.B), r.outcome == BacBoOutcome.B)
            BacBoBetOption.T -> addOutcome(byOption.getValue(BacBoOutcome.T), r.outcome == BacBoOutcome.T)
            BacBoBetOption.PT -> {
                addOutcome(byOption.getValue(BacBoOutcome.P), r.outcome == BacBoOutcome.P || r.outcome == BacBoOutcome.T)
                addOutcome(byOption.getValue(BacBoOutcome.T), r.outcome == BacBoOutcome.T)
            }
            BacBoBetOption.BT -> {
                addOutcome(byOption.getValue(BacBoOutcome.B), r.outcome == BacBoOutcome.B || r.outcome == BacBoOutcome.T)
                addOutcome(byOption.getValue(BacBoOutcome.T), r.outcome == BacBoOutcome.T)
            }
            BacBoBetOption.NONE -> Unit
        }

        evaluatedLiveHits.add(isHit)
        evalHistory.add(
            LastRoundEvaluation(
                roundNumber = r.roundNumber,
                predictedBet = betOption,
                predictedLabel = formatBetOptionShort(betOption),
                assignedProbPct = assignedProbPct,
                actualOutcome = r.outcome,
                actualWinningTotal = r.winningTotal,
                actualLabel = formatOutcomeShort(r.outcome),
                hit = isHit,
                tieCovered = (betOption == BacBoBetOption.PT || betOption == BacBoBetOption.BT) && r.outcome == BacBoOutcome.T,
                betPlaced = wasBetPlaced,
                surfStatus = surfStatus
            )
        )

        if (i > 0) {
            val prevOutcome = rounds[i - 1].outcome
            var runLen = 0
            for (k in i - 1 downTo 0) {
                if (rounds[k].outcome == prevOutcome) runLen++ else break
            }
            if (runLen >= 2) {
                if (prevOutcome == BacBoOutcome.B) addOutcome(duringBankerRun, isHit)
                if (prevOutcome == BacBoOutcome.P) addOutcome(duringPlayerRun, isHit)
                when {
                    runLen == 2 -> addOutcome(len2, isHit)
                    runLen == 3 -> addOutcome(len3, isHit)
                    runLen == 4 -> addOutcome(len4, isHit)
                    runLen >= 5 -> addOutcome(len5Plus, isHit)
                }
            }
        }

        for (tag in patternTags.toSet()) {
            byPatternMap[tag]?.let { addOutcome(it, isHit) }
        }
    }

    for (hit in evaluatedLiveHits.takeLast(50)) addOutcome(last50, hit)
    for (hit in evaluatedLiveHits.takeLast(100)) addOutcome(last100, hit)

    val byStrategy = strategiesPerf.map { s ->
        BreakdownStat(
            label = s.name,
            suggestions = s.suggestionsCount,
            hits = s.hits,
            misses = s.misses,
            hitRatePct = s.hitRatePct,
            errorRatePct = if (s.suggestionsCount > 0) (s.misses.toDouble() / s.suggestionsCount) * 100.0 else 0.0
        )
    }

    data class TotalBucket(var count: Int = 0, var winsP: Int = 0, var winsB: Int = 0, var ties: Int = 0)
    val totalBuckets = (2..12).associateWith { TotalBucket() }
    var validTotalsCount = 0
    for (r in rounds) {
        val wt = r.winningTotal
        if (wt != null && wt in 2..12) {
            validTotalsCount++
            val bucket = totalBuckets.getValue(wt)
            bucket.count++
            when (r.outcome) {
                BacBoOutcome.P -> bucket.winsP++
                BacBoOutcome.B -> bucket.winsB++
                BacBoOutcome.T -> bucket.ties++
            }
        }
    }
    val totalsDistribution = (2..12).map { n ->
        val entry = totalBuckets.getValue(n)
        val theoreticalPct = round1(((SUM_2D6_WAYS.getValue(n).toDouble()) / 36.0) * 100.0)
        TotalDistributionStat(
            total = n,
            count = entry.count,
            observedPct = if (validTotalsCount > 0) round1((entry.count.toDouble() / validTotalsCount) * 100.0) else 0.0,
            theoreticalPct = theoreticalPct,
            tieMultiplier = getTieMultiplier(n),
            winsP = entry.winsP,
            winsB = entry.winsB,
            ties = entry.ties
        )
    }

    val cutThresholds = listOf(58, 64, 70)
    val cutEvaluatedDenominator = rounds.indices.count { idx -> roundEvaluations?.getOrNull(idx) != null }
    val cutSensitivity = cutThresholds.map { th ->
        var entries = 0
        var hits = 0
        var misses = 0
        for (idx in rounds.indices) {
            val ev = roundEvaluations?.getOrNull(idx) ?: continue
            val candBet = ev.candidateBet ?: ev.recommendedBet
            val rawConf = ev.rawConvergencePct ?: ev.confidencePct
            if (candBet == BacBoBetOption.NONE) continue
            val nonCutFailed = ev.entryGateChecks.any { it.id != "corte_confianca" && !it.passed }
            if (!nonCutFailed && rawConf >= th) {
                entries++
                if (didBetOptionHit(candBet, rounds[idx].outcome)) hits++ else misses++
            }
        }
        val denom = max(1, cutEvaluatedDenominator)
        CutSensitivityStat(
            thresholdPct = th,
            entries = entries,
            hits = hits,
            misses = misses,
            hitRatePct = if (entries > 0) round1((hits.toDouble() / entries) * 100.0) else 0.0,
            selectivityPct = if (cutEvaluatedDenominator > 0) round1((entries.toDouble() / denom) * 100.0) else 0.0
        )
    }

    return StatisticsReport(
        overall = overall,
        placedBets = placedBets,
        livePredictions = livePredictions,
        historicalBacktest = historicalBacktest,
        importedCount = importedCount,
        liveCount = liveCount,
        last50 = last50,
        last100 = last100,
        byOption = byOption,
        byBetOption = byBetOption,
        last5Evaluations = evalHistory.takeLast(5),
        byStrategy = byStrategy,
        byStreakSide = ByStreakSideStats(duringBankerRun = duringBankerRun, duringPlayerRun = duringPlayerRun),
        byStreakLength = ByStreakLengthStats(len2 = len2, len3 = len3, len4 = len4, len5Plus = len5Plus),
        byPattern = byPatternMap.values.toList(),
        totalsDistribution = totalsDistribution,
        cutSensitivity = cutSensitivity
    )
}
