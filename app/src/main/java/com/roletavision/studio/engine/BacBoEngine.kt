package com.roletavision.studio.engine

import kotlin.math.max
import kotlin.math.round

data class BacBoAnalysisOptions(
    val corteMinimoPct: Int = 64,
    val maxGale: Int = 1,
    val tieProtectionPct: Double = 10.0,
    val persistentMemory: BacBoPersistentMemory? = null
)

fun analyzeBacBoEngine(
    rounds: List<BacBoRoundRecord>,
    previousProbs: OutcomeProbabilities? = null,
    options: BacBoAnalysisOptions = BacBoAnalysisOptions()
): BacBoEngineAnalysis {
    val t0Ns = System.nanoTime()

    val beadPlate = buildBeadPlate(rounds)
    val derivedRoads = analyzeDerivedRoads(rounds)
    val streaks = analyzeStreaks(rounds)
    val patterns = analyzePatterns(rounds)
    val ties = analyzeTies(rounds)
    val detailedStrategies = runStrategyEngineDetailed(
        rounds,
        ConsensusOptions(
            corteMinimoPct = options.corteMinimoPct,
            maxGale = options.maxGale,
            tieProtectionPct = options.tieProtectionPct,
            persistentMemory = options.persistentMemory
        )
    )
    val strategies = detailedStrategies.report
    val learning = runLearningEngine(
        rounds = rounds,
        strategyReport = strategies,
        roundEvaluations = detailedStrategies.roundEvaluations,
        calibrationDampingFactor = detailedStrategies.calibrationDampingFactor
    )
    val statistics = computeBacBoStatistics(
        rounds = rounds,
        strategiesPerf = strategies.strategies,
        roundEvaluations = detailedStrategies.roundEvaluations
    )
    val probabilities = computeCalibratedProbabilities(rounds, strategies, previousProbs)

    val streakLabel = when (streaks.currentSide) {
        BacBoOutcome.P -> "${streaks.currentLength}x Azul"
        BacBoOutcome.B -> "${streaks.currentLength}x Vermelho"
        BacBoOutcome.T -> "${streaks.currentLength}x Amarelo"
        null -> "Nenhuma"
    }

    val currentSnapshot = BacBoPredictionSnapshot(
        entryDecision = strategies.entryDecision,
        suggestion = strategies.finalSuggestion,
        recommendedBet = strategies.recommendedBet,
        tieHedgeRecommended = strategies.tieHedgeActive,
        stakeSplitLabel = strategies.stakeSplitLabel,
        confidencePct = strategies.confidencePct,
        realisticProbPct = strategies.realisticProbPct,
        uncertaintyPct = strategies.uncertaintyPct,
        sampleSufficient = strategies.sampleSufficient,
        surfStatus = streaks.surf.status,
        surfSide = streaks.surf.side,
        surfLength = streaks.surf.length,
        reasons = strategies.reasons,
        activeStrategies = strategies.strategies.filter { it.currentSignal.active }.map { it.name },
        agreeingStrategies = strategies.agreeingNames,
        totalEvaluatedStrategies = strategies.totalStrategies,
        probabilities = OutcomeProbabilities(
            player = probabilities.modelEstimate.player,
            tie = probabilities.modelEstimate.tie,
            banker = probabilities.modelEstimate.banker
        ),
        detectedPatterns = strategies.strategies
            .filter { it.currentSignal.active }
            .map { it.currentSignal.patternTag },
        streakLabel = streakLabel,
        confidenceLabel = probabilities.statisticalConfidence.display,
        galeAdvice = strategies.galeAdvice,
        flipHandAlert = strategies.flipHandAlert,
        dualBetRisk = strategies.dualBetRisk
    )

    val elapsedMs = max(0.01, (System.nanoTime() - t0Ns) / 1_000_000.0)
    val analysisDurationMs = round(elapsedMs * 100.0) / 100.0

    return BacBoEngineAnalysis(
        totalRounds = rounds.size,
        lastOutcome = rounds.lastOrNull()?.outcome,
        beadPlate = beadPlate,
        derivedRoads = derivedRoads,
        streaks = streaks,
        patterns = patterns,
        ties = ties,
        strategies = strategies,
        learning = learning,
        statistics = statistics,
        probabilities = probabilities,
        currentSnapshot = currentSnapshot,
        analysisDurationMs = analysisDurationMs
    )
}
