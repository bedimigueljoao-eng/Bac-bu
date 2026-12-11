package com.roletavision.studio.engine

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

private fun round1(v: Double): Double = round(v * 10.0) / 10.0
private fun round4(v: Double): Double = round(v * 10000.0) / 10000.0

private fun suggestionToBetFallback(sug: BacBoSuggestion): BacBoBetOption = when (sug) {
    BacBoSuggestion.P -> BacBoBetOption.P
    BacBoSuggestion.B -> BacBoBetOption.B
    BacBoSuggestion.T -> BacBoBetOption.T
    BacBoSuggestion.NONE -> BacBoBetOption.NONE
}

private data class EvalRangeResult(
    val suggestionsCount: Int,
    val hits: Int,
    val misses: Int,
    val hitRatePct: Double
)

private fun evaluateRange(
    rounds: List<BacBoRoundRecord>,
    startIdx: Int,
    endIdx: Int,
    roundEvaluations: List<ConsensusEvaluation?>?
): EvalRangeResult {
    var hits = 0
    var misses = 0
    for (i in max(8, startIdx) until endIdx) {
        val r = rounds[i]
        val pred = r.predictionBefore
        val bet: BacBoBetOption = when {
            pred != null -> if (pred.recommendedBet != BacBoBetOption.NONE) pred.recommendedBet else suggestionToBetFallback(pred.suggestion)
            roundEvaluations != null -> roundEvaluations.getOrNull(i)?.recommendedBet ?: BacBoBetOption.NONE
            else -> evaluateCurrentConsensus(rounds.subList(max(0, i - 90), i)).recommendedBet
        }
        if (bet == BacBoBetOption.NONE) continue
        if (didBetOptionHit(bet, r.outcome)) hits++ else misses++
    }
    val total = hits + misses
    return EvalRangeResult(
        suggestionsCount = total,
        hits = hits,
        misses = misses,
        hitRatePct = if (total > 0) (hits.toDouble() / total) * 100.0 else 0.0
    )
}

private fun classifyFailureCause(
    bet: BacBoBetOption,
    actual: BacBoOutcome,
    assignedProbPct: Double,
    surfStatus: SurfStatus?
): String {
    if (actual == BacBoOutcome.T && (bet == BacBoBetOption.P || bet == BacBoBetOption.B)) {
        return "Empate (Tie) inesperado em entrada seca sem proteção"
    }
    if (surfStatus == SurfStatus.SURF_ATIVO || surfStatus == SurfStatus.INICIO_SURF) {
        return "Quebra súbita de Surf / inversão de fluxo"
    }
    if (surfStatus == SurfStatus.RISCO_QUEBRA) {
        return "Continuação da sequência contra sinal de quebra"
    }
    if (assignedProbPct >= 62.0) {
        return "Sobreconfiança em padrão sem validação longa"
    }
    return "Variância aleatória independente dos dados (2d6)"
}

fun runLearningEngine(
    rounds: List<BacBoRoundRecord>,
    strategyReport: StrategyEngineReport,
    roundEvaluations: List<ConsensusEvaluation?>? = null,
    calibrationDampingFactor: Double = 1.0
): LearningReport {
    val n = rounds.size
    val fullEval = evaluateRange(rounds, 0, n, roundEvaluations)

    val validResults = mutableListOf<Boolean>()
    for (i in 8 until n) {
        val r = rounds[i]
        val pred = r.predictionBefore
        val bet = when {
            pred != null -> if (pred.recommendedBet != BacBoBetOption.NONE) pred.recommendedBet else suggestionToBetFallback(pred.suggestion)
            roundEvaluations != null -> roundEvaluations.getOrNull(i)?.recommendedBet ?: BacBoBetOption.NONE
            else -> evaluateCurrentConsensus(rounds.subList(max(0, i - 90), i)).recommendedBet
        }
        if (bet == BacBoBetOption.NONE) continue
        validResults.add(didBetOptionHit(bet, r.outcome))
    }
    val last50 = validResults.takeLast(50)
    val rolling50Hits = last50.count { it }
    val rolling50HitRatePct = if (last50.isNotEmpty()) (rolling50Hits.toDouble() / last50.size) * 100.0 else 0.0

    val auditEntries = mutableListOf<ErrorAuditEntry>()
    val failureCounts = LinkedHashMap<String, Int>()

    for (i in 0 until n) {
        val r = rounds[i]
        val pred = r.predictionBefore
        if (r.source == "import" || pred == null) continue
        val bet = if (pred.recommendedBet != BacBoBetOption.NONE) pred.recommendedBet else suggestionToBetFallback(pred.suggestion)
        if (bet == BacBoBetOption.NONE) continue

        val rawProb = if (pred.realisticProbPct > 0.0) pred.realisticProbPct else if (pred.confidencePct > 0) pred.confidencePct.toDouble() else 50.0
        val assignedProbPct = round1(rawProb)
        val hit = didBetOptionHit(bet, r.outcome)
        val p = max(0.01, min(0.99, assignedProbPct / 100.0))
        val brierError = round4((p - if (hit) 1.0 else 0.0).pow(2.0))
        val failureCause = if (hit) null else classifyFailureCause(bet, r.outcome, assignedProbPct, pred.surfStatus)

        if (failureCause != null) {
            failureCounts[failureCause] = (failureCounts[failureCause] ?: 0) + 1
        }

        auditEntries.add(
            ErrorAuditEntry(
                roundNumber = r.roundNumber,
                predictedBet = bet,
                predictedLabel = formatBetOptionShort(bet),
                assignedProbPct = assignedProbPct,
                actualOutcome = r.outcome,
                actualWinningTotal = r.winningTotal,
                hit = hit,
                brierError = brierError,
                failureCause = failureCause
            )
        )
    }

    val brierScore = if (auditEntries.isNotEmpty()) {
        round4(auditEntries.sumOf { it.brierError } / auditEntries.size)
    } else null

    data class BucketDef(val band: String, val min: Double, val max: Double)
    val bucketDefs = listOf(
        BucketDef("< 50%", 0.0, 49.999),
        BucketDef("50% - 59%", 50.0, 59.999),
        BucketDef("60% - 69%", 60.0, 69.999),
        BucketDef("70%+", 70.0, 100.0)
    )
    val calibrationBuckets = bucketDefs.map { b ->
        val items = auditEntries.filter { it.assignedProbPct in b.min..b.max }
        if (items.isEmpty()) {
            CalibrationBucket(b.band, 0, 0.0, 0.0, 0.0)
        } else {
            val predAvg = items.sumOf { it.assignedProbPct } / items.size
            val hitAvg = (items.count { it.hit }.toDouble() / items.size) * 100.0
            CalibrationBucket(
                band = b.band,
                samples = items.size,
                predictedAvgPct = round1(predAvg),
                actualHitRatePct = round1(hitAvg),
                calibrationGapPct = round1(hitAvg - predAvg)
            )
        }
    }

    val topFailureCauses = failureCounts.entries
        .map { FailureCauseCount(it.key, it.value) }
        .sortedByDescending { it.count }
        .take(4)

    val periods = listOf(100, 500, 1000).map { w ->
        val start = max(0, n - w)
        val res = evaluateRange(rounds, start, n, roundEvaluations)
        PeriodPerformance(
            label = "Últimas $w rodadas",
            roundsCount = min(n, w),
            suggestionsCount = res.suggestionsCount,
            hits = res.hits,
            misses = res.misses,
            hitRatePct = res.hitRatePct
        )
    }

    val splitIdx = (n * 0.7).toInt()
    val outOfSample = if (n >= 20) {
        evaluateRange(rounds, splitIdx, n, roundEvaluations)
    } else {
        EvalRangeResult(0, 0, 0, 0.0)
    }

    val degradingStrategies = strategyReport.strategies
        .filter { it.suggestionsCount >= 10 && it.last50Samples >= 6 && it.last50HitRatePct < it.hitRatePct - 8.0 }
        .map { it.name }

    val topValidatedStrategies = strategyReport.strategies
        .filter { it.suggestionsCount >= 6 && it.hitRatePct >= 46.0 }
        .sortedWith(compareByDescending<StrategyPerformance> { it.adaptiveWeight }.thenByDescending { it.hitRatePct })
        .take(3)
        .map { it.name }

    val dynamicModels = mutableListOf<DynamicModelCandidate>()
    if (n >= 24) {
        val trainRounds = rounds.subList(0, splitIdx)
        val valRounds = rounds.subList(splitIdx, n)
        val trainCounts = LinkedHashMap<String, MutableMap<BacBoOutcome, Int>>()

        for (i in 0..(trainRounds.size - 3)) {
            val key = "${trainRounds[i].outcome.name}-${trainRounds[i + 1].outcome.name}"
            val next = trainRounds[i + 2].outcome
            val entry = trainCounts.getOrPut(key) {
                mutableMapOf(BacBoOutcome.P to 0, BacBoOutcome.B to 0, BacBoOutcome.T to 0)
            }
            entry[next] = (entry[next] ?: 0) + 1
        }

        for ((pattern, counts) in trainCounts) {
            val pC = counts.getValue(BacBoOutcome.P)
            val bC = counts.getValue(BacBoOutcome.B)
            val tC = counts.getValue(BacBoOutcome.T)
            val totalTrain = pC + bC + tC
            if (totalTrain < 4) continue
            val bestNext = when {
                pC >= bC && pC >= tC -> BacBoOutcome.P
                bC >= tC -> BacBoOutcome.B
                else -> BacBoOutcome.T
            }
            val trainRate = (counts.getValue(bestNext).toDouble() / totalTrain) * 100.0

            var valSupport = 0
            var valHits = 0
            for (j in 0..(valRounds.size - 3)) {
                val key = "${valRounds[j].outcome.name}-${valRounds[j + 1].outcome.name}"
                if (key == pattern) {
                    valSupport++
                    if (valRounds[j + 2].outcome == bestNext) valHits++
                }
            }
            val valRate = if (valSupport > 0) (valHits.toDouble() / valSupport) * 100.0 else 0.0
            dynamicModels.add(
                DynamicModelCandidate(
                    id = "dyn_${pattern}_${bestNext.name}",
                    pattern = pattern,
                    predictedNext = bestNext,
                    trainSupport = totalTrain,
                    trainHitRatePct = trainRate,
                    validationSupport = valSupport,
                    validationHitRatePct = valRate,
                    beatsBaseline = valSupport >= 3 && valRate >= 48.0
                )
            )
        }
    }

    dynamicModels.sortWith(
        compareByDescending<DynamicModelCandidate> { it.validationHitRatePct }
            .thenByDescending { it.validationSupport }
    )

    val overfitWarning: String? = when {
        n < 20 -> "Amostra abaixo de 20 rodadas: validação fora da amostra ainda insuficiente."
        calibrationDampingFactor < 0.92 -> String.format(
            Locale.US,
            "Autocorreção ativa (fator %.2f): as probabilidades previstas foram ajustadas para baixo após erros reais recentes.",
            calibrationDampingFactor
        )
        outOfSample.suggestionsCount >= 5 && (fullEval.hitRatePct - outOfSample.hitRatePct) > 12.0 ->
            "Diferença elevada entre histórico de treino e validação recente; pesos adaptativos ajustados."
        else -> null
    }

    return LearningReport(
        rolling50HitRatePct = rolling50HitRatePct,
        rolling50Samples = last50.size,
        overallHitRatePct = fullEval.hitRatePct,
        overallSamples = fullEval.suggestionsCount,
        brierScore = brierScore,
        calibrationDampingFactor = calibrationDampingFactor,
        calibrationBuckets = calibrationBuckets,
        recentAuditLog = auditEntries.takeLast(12).reversed(),
        topFailureCauses = topFailureCauses,
        periods = periods,
        degradingStrategies = degradingStrategies,
        topValidatedStrategies = topValidatedStrategies,
        dynamicModels = dynamicModels.take(6),
        outOfSampleHitRatePct = outOfSample.hitRatePct,
        outOfSampleSamples = outOfSample.suggestionsCount,
        overfitWarning = overfitWarning
    )
}

fun computeCalibratedProbabilities(
    rounds: List<BacBoRoundRecord>,
    strategyReport: StrategyEngineReport,
    previousProbs: OutcomeProbabilities? = null
): ProbabilityBreakdown {
    val reference = OutcomeProbabilities(
        player = round1(THEORETICAL_PLAYER_RATE_PCT),
        tie = round1(THEORETICAL_TIE_RATE_PCT),
        banker = round1(THEORETICAL_BANKER_RATE_PCT)
    )

    val n = rounds.size
    if (n == 0) {
        return ProbabilityBreakdown(
            reference = reference,
            observed = OutcomeProbabilities(0.0, 0.0, 0.0),
            modelEstimate = OutcomeProbabilities(0.0, 0.0, 0.0),
            uncertaintyMarginPct = 24,
            statisticalConfidence = StatisticalConfidence.DADOS_INSUFICIENTES,
            sampleQualityNote = "Sessão zerada (0.0%). Carregue um print da mesa ou registe as jogadas."
        )
    }

    val pCount = rounds.count { it.outcome == BacBoOutcome.P }
    val tCount = rounds.count { it.outcome == BacBoOutcome.T }
    val bCount = rounds.count { it.outcome == BacBoOutcome.B }

    val observed = OutcomeProbabilities(
        player = round1((pCount.toDouble() / n) * 100.0),
        tie = round1((tCount.toDouble() / n) * 100.0),
        banker = round1((bCount.toDouble() / n) * 100.0)
    )

    val recent = rounds.takeLast(30)
    val rP = recent.count { it.outcome == BacBoOutcome.P }
    val rT = recent.count { it.outcome == BacBoOutcome.T }
    val rB = recent.count { it.outcome == BacBoOutcome.B }

    val priorStrength = 48.0
    val alphaP = (THEORETICAL_PLAYER_RATE_PCT / 100.0) * priorStrength
    val alphaT = (THEORETICAL_TIE_RATE_PCT / 100.0) * priorStrength
    val alphaB = (THEORETICAL_BANKER_RATE_PCT / 100.0) * priorStrength
    val denom = priorStrength + n * 0.45 + recent.size * 0.55

    var estP = ((alphaP + pCount * 0.45 + rP * 0.55) / denom) * 100.0
    var estT = ((alphaT + tCount * 0.45 + rT * 0.55) / denom) * 100.0
    var estB = ((alphaB + bCount * 0.45 + rB * 0.55) / denom) * 100.0

    if (n >= 12 && strategyReport.finalSuggestion != BacBoSuggestion.NONE && strategyReport.agreeingCount >= 1) {
        val boost = min(3.5, strategyReport.agreeingCount * 0.75)
        when (strategyReport.finalSuggestion) {
            BacBoSuggestion.P -> {
                estP += boost
                estB -= boost * 0.85
                estT -= boost * 0.15
            }
            BacBoSuggestion.B -> {
                estB += boost
                estP -= boost * 0.85
                estT -= boost * 0.15
            }
            BacBoSuggestion.T -> {
                estT += boost * 0.7
                estP -= boost * 0.35
                estB -= boost * 0.35
            }
            BacBoSuggestion.NONE -> Unit
        }
    }

    if (previousProbs != null && n >= 12) {
        val deltaMax = maxOf(
            abs(estP - previousProbs.player),
            abs(estB - previousProbs.banker),
            abs(estT - previousProbs.tie)
        )
        if (deltaMax <= 5.0) {
            estP = previousProbs.player * 0.65 + estP * 0.35
            estT = previousProbs.tie * 0.65 + estT * 0.35
            estB = previousProbs.banker * 0.65 + estB * 0.35
        }
    }

    val sum = estP + estT + estB
    val pRound = round1((estP / sum) * 100.0)
    val tRound = round1((estT / sum) * 100.0)
    val bRound = round1(100.0 - pRound - tRound)

    val uncertaintyMarginPct = max(
        3,
        min(24, round(1.96 * sqrt(0.25 / max(4, n).toDouble()) * 100.0).toInt())
    )

    var statisticalConfidence = StatisticalConfidence.DADOS_INSUFICIENTES
    var sampleQualityNote = "Amostra insuficiente ($n jogadas, margem ±$uncertaintyMarginPct%). Mínimo recomendado: 12–30 rodadas; os dados 2d6 são independentes."

    if (n in 12..29) {
        statisticalConfidence = StatisticalConfidence.BAIXA
        sampleQualityNote = "Amostra inicial ($n jogadas, margem ±$uncertaintyMarginPct%): estimativa ancorada na probabilidade teórica 2d6 (44.4% / 44.4% / 11.3%)."
    } else if (n in 30..79) {
        statisticalConfidence = StatisticalConfidence.MODERADA
        sampleQualityNote = "Amostra moderada ($n jogadas, margem ±$uncertaintyMarginPct%): combina distribuição observada, calibração Brier e validação OOS."
    } else if (n >= 80) {
        statisticalConfidence = StatisticalConfidence.ALTA
        sampleQualityNote = "Amostra robusta ($n jogadas, margem ±$uncertaintyMarginPct%): pesos calibrados continuamente, sem garantia de resultado futuro."
    }

    return ProbabilityBreakdown(
        reference = reference,
        observed = observed,
        modelEstimate = OutcomeProbabilities(player = pRound, tie = tRound, banker = bRound),
        uncertaintyMarginPct = uncertaintyMarginPct,
        statisticalConfidence = statisticalConfidence,
        sampleQualityNote = sampleQualityNote
    )
}
