package com.roletavision.studio.engine

enum class BacBoOutcome {
    P, B, T
}

enum class BacBoSuggestion {
    P, B, T, NONE;

    fun toOutcomeOrNull(): BacBoOutcome? = when (this) {
        P -> BacBoOutcome.P
        B -> BacBoOutcome.B
        T -> BacBoOutcome.T
        NONE -> null
    }
}

enum class BacBoBetOption {
    P, B, T, PT, BT, NONE
}

enum class DerivedRoadMark {
    ESTAVEL, CAOTICO
}

enum class EntryDecision {
    PODES_APOSTAR, NAO_APOSTAR
}

enum class RoadAlignment {
    TODOS_ESTAVEIS, TODOS_CAOTICOS, DIVIDIDO, INCOMPLETO
}

enum class SurfStatus {
    SURF_ATIVO,
    INICIO_SURF,
    PAUSA_EMPATE,
    BLOQUEADO_6_MAIS,
    RISCO_QUEBRA,
    SEM_SURF
}

enum class SurfRecommendation {
    SURFAR, QUEBRAR, PAUSAR_EMPATE, BLOQUEADO, NEUTRO
}

enum class MarketRegime {
    SURF_TENDENCIA,
    ALTERNANCIA,
    BLOCOS_REPETICAO,
    EQUILIBRADO
}

enum class BankrollStatus {
    OPERANDO, STOP_GREEN_META, MODO_GORDURA, STOP_LOSS
}

enum class StrategyStatusLabel(val display: String) {
    PODES_APOSTAR("PODES APOSTAR"),
    PADRAO_IDENTIFICADO("PADRÃO IDENTIFICADO"),
    NAO_APOSTAR_AGUARDAR("NÃO APOSTAR (AGUARDAR)"),
    SINAIS_CONTRADITORIOS("SINAIS CONTRADITÓRIOS"),
    CORTE_ABAIXO_DO_MINIMO("CORTE ABAIXO DO MÍNIMO"),
    BLOQUEADO_SURF_6_MAIS("BLOQUEADO (SURF 6+)"),
    DADOS_INSUFICIENTES("DADOS INSUFICIENTES")
}

enum class ConfidenceLevel(val display: String) {
    INSUFICIENTE("INSUFICIENTE"),
    BAIXA("BAIXA"),
    MODERADA("MODERADA"),
    CONSISTENTE("CONSISTENTE")
}

enum class StatisticalConfidence(val display: String) {
    DADOS_INSUFICIENTES("DADOS INSUFICIENTES"),
    BAIXA("BAIXA"),
    MODERADA("MODERADA"),
    ALTA("ALTA")
}

enum class PatternCategory {
    ALTERNATION, TWO_ONE, BLOCK, ROW_COL, TOTALS, IRREGULAR
}

enum class TieAlertCode {
    RECENT_TIE, ABOVE_AVG_INTERVAL, UNUSUAL_STAT, DELAYED_20_PLUS
}

enum class MirrorAction {
    CONTINUE, FLIP
}

data class BigRoadColumn(
    val side: BacBoOutcome, // P or B
    var length: Int,
    var tieCount: Int,
    val startRoundIndex: Int,
    var endRoundIndex: Int
)

data class BigRoadGridCell(
    val col: Int,
    val row: Int,
    val side: BacBoOutcome,
    val tieCount: Int,
    val colIndex: Int,
    val stepInCol: Int
)

data class DerivedRoadGridCell(
    val col: Int,
    val row: Int,
    val mark: DerivedRoadMark
)

data class DerivedRoadsReport(
    val bigRoadColumns: List<BigRoadColumn>,
    val bigEyeBoy: List<DerivedRoadMark>,
    val smallRoad: List<DerivedRoadMark>,
    val cockroachPig: List<DerivedRoadMark>,
    val lastBigEye: DerivedRoadMark?,
    val lastSmallRoad: DerivedRoadMark?,
    val lastCockroach: DerivedRoadMark?,
    val alignment: RoadAlignment,
    val stabilityPct: Double,
    val choppyIndex: Double,
    val justBrokeLongStreak: Boolean,
    val avgWinMargin: Double?,
    val mirrorInsight: String?,
    val mirrorAction: MirrorAction?,
    val mirrorSuggestedSide: BacBoOutcome?,
    val summary: String
)

data class EntryGateCheck(
    val id: String,
    val label: String,
    val passed: Boolean,
    val detail: String
)

data class BacBoBankrollConfig(
    val bancaInicial: Double = 1000.0,
    val bancaAtual: Double = 1000.0,
    val stakePct: Double = 3.0,
    val tieProtectionPct: Double = 10.0,
    val corteMinimoPct: Int = 64,
    val stopGreenPct: Double = 5.0,
    val stopLossPct: Double = 15.0,
    val maxGale: Int = 1, // 0, 1, 2
    val galeStep: Int = 0, // 0, 1, 2
    val operandoGordura: Boolean = false,
    val autoGordura: Boolean = true
)

data class BacBoBankrollSnapshot(
    val bancaAtual: Double,
    val operandoGordura: Boolean,
    val galeStep: Int,
    val deltaApplied: Double
)

data class BacBoBankrollPlan(
    val stakeCor: Double,
    val stakeEmpate: Double,
    val totalRisco: Double,
    val galeStep: Int,
    val galeMultiplier: Double,
    val devolucaoCorEmpate: Double,
    val retornoEmpate4x: Double,
    val retornoEmpate88x: Double,
    val metaStopGreenValor: Double,
    val limiteStopLossValor: Double,
    val lucroSessao: Double,
    val lucroSessaoPct: Double,
    val status: BankrollStatus
)

data class BacBoPersistentStrategyRecord(
    val hits: Int = 0,
    val misses: Int = 0
)

data class BacBoPersistentMemory(
    val version: Int = 1,
    val totalLearnedRounds: Int = 0,
    val sessionsCount: Int = 1,
    val outcomeCounts: Map<BacBoOutcome, Int> = mapOf(
        BacBoOutcome.P to 0,
        BacBoOutcome.B to 0,
        BacBoOutcome.T to 0
    ),
    val numberColorCounts: Map<String, Int> = emptyMap(),
    val numberColorTransitions: Map<String, Map<BacBoOutcome, Int>> = emptyMap(),
    val strategyHistory: Map<String, BacBoPersistentStrategyRecord> = emptyMap(),
    val lastUpdatedAt: String = ""
)

data class DualBetRiskSummary(
    val betOption: BacBoBetOption, // PT or BT
    val primaryLabel: String,
    val winProbPct: Double,
    val primaryColorProbPct: Double,
    val tieCoverProbPct: Double,
    val lossProbPct: Double,
    val netOnColorWin: Double,
    val netOnTieCoverMin: Double,
    val netOnTieCoverMax: Double,
    val netOnLoss: Double,
    val expectedValuePct: Double,
    val riskSummary: String
)

data class ChessScenarioBranch(
    val action: BacBoBetOption,
    val actionLabel: String,
    val winCoverProbPct: Double,
    val expectedValuePct: Double,
    val worstCaseImpactPct: Double,
    val lookaheadScore: Double,
    val note: String
)

data class OutcomeProbabilities(
    val player: Double,
    val tie: Double,
    val banker: Double
)

data class BacBoPredictionSnapshot(
    val entryDecision: EntryDecision = EntryDecision.NAO_APOSTAR,
    val suggestion: BacBoSuggestion = BacBoSuggestion.NONE,
    val recommendedBet: BacBoBetOption = BacBoBetOption.NONE,
    val tieHedgeRecommended: Boolean = false,
    val stakeSplitLabel: String = "",
    val confidencePct: Int = 0,
    val realisticProbPct: Double = 0.0,
    val uncertaintyPct: Int = 24,
    val sampleSufficient: Boolean = false,
    val surfStatus: SurfStatus = SurfStatus.SEM_SURF,
    val surfSide: BacBoOutcome? = null,
    val surfLength: Int = 0,
    val reasons: List<String> = emptyList(),
    val activeStrategies: List<String> = emptyList(),
    val agreeingStrategies: List<String> = emptyList(),
    val totalEvaluatedStrategies: Int = 16,
    val probabilities: OutcomeProbabilities = OutcomeProbabilities(0.0, 0.0, 0.0),
    val detectedPatterns: List<String> = emptyList(),
    val streakLabel: String = "Nenhuma",
    val confidenceLabel: String = "DADOS INSUFICIENTES",
    val galeAdvice: String? = null,
    val flipHandAlert: String? = null,
    val dualBetRisk: DualBetRiskSummary? = null
)

data class OriginalReading(
    val outcome: BacBoOutcome,
    val playerTotal: Int? = null,
    val bankerTotal: Int? = null,
    val winningTotal: Int? = null,
    val reason: String? = null,
    val recordedAt: String
)

data class BacBoRoundRecord(
    val id: String,
    val roundNumber: Int,
    val timestamp: String,
    val outcome: BacBoOutcome,
    val playerTotal: Int? = null,
    val bankerTotal: Int? = null,
    val winningTotal: Int? = null,
    val playerDice: Pair<Int, Int>? = null,
    val bankerDice: Pair<Int, Int>? = null,
    val source: String, // "ocr" | "manual" | "import"
    val betPlaced: Boolean = true,
    val predictionBefore: BacBoPredictionSnapshot? = null,
    val bankrollSnapshotBefore: BacBoBankrollSnapshot? = null,
    val externalSource: String? = null, // "manual-panel" | "android-ocr" | "web"
    val readingStatus: String? = null, // "confirmed" | "dubious" | "corrected"
    val originalReading: OriginalReading? = null,
    val correctedAt: String? = null,
    val correctionNote: String? = null
)

data class BacBoBeadCell(
    val roundNumber: Int,
    val outcome: BacBoOutcome,
    val winningTotal: Int?,
    val row: Int,
    val col: Int,
    val recordId: String
)

data class StreakLengthStats(
    val length: Int,
    val label: String,
    val occurrences: Int,
    val endedCount: Int,
    val followedBy: Map<BacBoOutcome, Int>
)

data class SideStreakSummary(
    val outcome: BacBoOutcome,
    val label: String,
    val currentStreak: Int,
    val maxHistoricalStreak: Int,
    val byLength: List<StreakLengthStats>
)

data class SurfAnalysis(
    val status: SurfStatus,
    val side: BacBoOutcome?,
    val length: Int,
    val tieBridged: Boolean,
    val tiePaused: Boolean,
    val blockedBySixRule: Boolean,
    val continuationProbPct: Double,
    val breakProbPct: Double,
    val sampleCount: Int,
    val recommendation: SurfRecommendation,
    val summary: String
)

data class RecentRunInfo(
    val outcome: BacBoOutcome,
    val length: Int,
    val endedAtRound: Int
)

data class StreakReport(
    val currentSide: BacBoOutcome?,
    val currentLength: Int,
    val bySide: Map<BacBoOutcome, SideStreakSummary>,
    val recentRuns: List<RecentRunInfo>,
    val surf: SurfAnalysis
)

data class DiscoveredPattern(
    val id: String,
    val name: String,
    val category: PatternCategory,
    val sequence: String,
    val occurrences: Int,
    val repeatRatePct: Double,
    val lastOccurrenceRound: Int?,
    val nextCounts: Map<BacBoOutcome, Int>,
    val mostFrequentNext: BacBoOutcome?,
    val sampleSufficient: Boolean,
    val confidenceLabel: ConfidenceLevel
)

data class RowColInsight(
    val rowOrCol: String,
    val sampleCount: Int,
    val playerCount: Int,
    val bankerCount: Int,
    val tieCount: Int,
    val description: String
)

data class TotalCountEntry(
    val total: Int,
    val count: Int
)

data class TotalsAnalysis(
    val validTotalsCount: Int,
    val total2Count: Int,
    val total12Count: Int,
    val consecutiveEqualTotals: Int,
    val mostFrequentTotals: List<TotalCountEntry>,
    val leastFrequentTotals: List<TotalCountEntry>,
    val avgAbsDiff: Double?,
    val outcomeFrequency: Map<BacBoOutcome, Int>,
    val alerts: List<String>
)

data class PatternReport(
    val discoveredPatterns: List<DiscoveredPattern>,
    val rowPatterns: List<RowColInsight>,
    val colPatterns: List<RowColInsight>,
    val totals: TotalsAnalysis,
    val activePatternSummary: String
)

data class TieTotalStat(
    val total: Int,
    val count: Int,
    val observedPct: Double,
    val theoreticalPct: Double
)

data class TieAlert(
    val code: TieAlertCode,
    val title: String,
    val description: String
)

data class TieAnalysisReport(
    val totalRounds: Int,
    val totalTies: Int,
    val roundsSinceLastTie: Int,
    val observedTieRatePct: Double,
    val theoreticalTieRatePct: Double,
    val meanInterval: Double?,
    val maxInterval: Int,
    val last50TiePct: Double,
    val last100TiePct: Double,
    val last500TiePct: Double,
    val byTotal: List<TieTotalStat>,
    val alerts: List<TieAlert>,
    val independenceNote: String
)

data class StrategySignal(
    val strategyId: String,
    val strategyName: String,
    val active: Boolean,
    val suggestion: BacBoSuggestion,
    val reason: String,
    val patternTag: String,
    val confidenceScore: Double
)

data class StrategyPerformance(
    val id: String,
    val name: String,
    val description: String,
    val activationConditions: String,
    val suggestionsCount: Int,
    val hits: Int,
    val misses: Int,
    val hitRatePct: Double,
    val last50HitRatePct: Double,
    val last50Samples: Int,
    val recent25HitRatePct: Double,
    val recent25Samples: Int,
    val adaptiveWeight: Double,
    val bestSequences: List<String>,
    val worstSequences: List<String>,
    val currentSignal: StrategySignal
)

data class StrategyEngineReport(
    val strategies: List<StrategyPerformance>,
    val entryDecision: EntryDecision,
    val entryGateChecks: List<EntryGateCheck>,
    val finalSuggestion: BacBoSuggestion,
    val recommendedBet: BacBoBetOption,
    val recommendedLabel: String,
    val tieHedgeActive: Boolean,
    val stakeSplitLabel: String,
    val confidencePct: Int,
    val realisticProbPct: Double,
    val uncertaintyPct: Int,
    val sampleSufficient: Boolean,
    val corteMinimoPct: Int,
    val blockedReason: String?,
    val flipHandAlert: String?,
    val galeAdvice: String,
    val dualBetRisk: DualBetRiskSummary?,
    val chessScenarios: List<ChessScenarioBranch>,
    val numberColorSequenceInsight: String?,
    val marketRegime: MarketRegime,
    val marketRegimeLabel: String,
    val reasons: List<String>,
    val activeCount: Int,
    val agreeingCount: Int,
    val totalStrategies: Int,
    val agreeingNames: List<String>,
    val bestStrategyName: String?,
    val statusLabel: StrategyStatusLabel
)

data class PeriodPerformance(
    val label: String,
    val roundsCount: Int,
    val suggestionsCount: Int,
    val hits: Int,
    val misses: Int,
    val hitRatePct: Double
)

data class DynamicModelCandidate(
    val id: String,
    val pattern: String,
    val predictedNext: BacBoOutcome,
    val trainSupport: Int,
    val trainHitRatePct: Double,
    val validationSupport: Int,
    val validationHitRatePct: Double,
    val beatsBaseline: Boolean
)

data class CalibrationBucket(
    val band: String,
    val samples: Int,
    val predictedAvgPct: Double,
    val actualHitRatePct: Double,
    val calibrationGapPct: Double
)

data class ErrorAuditEntry(
    val roundNumber: Int,
    val predictedBet: BacBoBetOption,
    val predictedLabel: String,
    val assignedProbPct: Double,
    val actualOutcome: BacBoOutcome,
    val actualWinningTotal: Int?,
    val hit: Boolean,
    val brierError: Double,
    val failureCause: String?
)

data class FailureCauseCount(
    val cause: String,
    val count: Int
)

data class LearningReport(
    val rolling50HitRatePct: Double,
    val rolling50Samples: Int,
    val overallHitRatePct: Double,
    val overallSamples: Int,
    val brierScore: Double?,
    val calibrationDampingFactor: Double,
    val calibrationBuckets: List<CalibrationBucket>,
    val recentAuditLog: List<ErrorAuditEntry>,
    val topFailureCauses: List<FailureCauseCount>,
    val periods: List<PeriodPerformance>,
    val degradingStrategies: List<String>,
    val topValidatedStrategies: List<String>,
    val dynamicModels: List<DynamicModelCandidate>,
    val outOfSampleHitRatePct: Double,
    val outOfSampleSamples: Int,
    val overfitWarning: String?
)

data class BreakdownStat(
    val label: String,
    var suggestions: Int = 0,
    var hits: Int = 0,
    var misses: Int = 0,
    var hitRatePct: Double = 0.0,
    var errorRatePct: Double = 0.0
)

data class LastRoundEvaluation(
    val roundNumber: Int,
    val predictedBet: BacBoBetOption,
    val predictedLabel: String,
    val assignedProbPct: Double,
    val actualOutcome: BacBoOutcome,
    val actualWinningTotal: Int?,
    val actualLabel: String,
    val hit: Boolean,
    val tieCovered: Boolean,
    val betPlaced: Boolean,
    val surfStatus: SurfStatus
)

data class TotalDistributionStat(
    val total: Int,
    val count: Int,
    val observedPct: Double,
    val theoreticalPct: Double,
    val tieMultiplier: Int,
    val winsP: Int,
    val winsB: Int,
    val ties: Int
)

data class CutSensitivityStat(
    val thresholdPct: Int,
    val entries: Int,
    val hits: Int,
    val misses: Int,
    val hitRatePct: Double,
    val selectivityPct: Double
)

data class ByStreakSideStats(
    val duringBankerRun: BreakdownStat,
    val duringPlayerRun: BreakdownStat
)

data class ByStreakLengthStats(
    val len2: BreakdownStat,
    val len3: BreakdownStat,
    val len4: BreakdownStat,
    val len5Plus: BreakdownStat
)

data class StatisticsReport(
    val overall: BreakdownStat,
    val placedBets: BreakdownStat,
    val livePredictions: BreakdownStat,
    val historicalBacktest: BreakdownStat,
    val importedCount: Int,
    val liveCount: Int,
    val last50: BreakdownStat,
    val last100: BreakdownStat,
    val byOption: Map<BacBoOutcome, BreakdownStat>,
    val byBetOption: Map<BacBoBetOption, BreakdownStat>,
    val last5Evaluations: List<LastRoundEvaluation>,
    val byStrategy: List<BreakdownStat>,
    val byStreakSide: ByStreakSideStats,
    val byStreakLength: ByStreakLengthStats,
    val byPattern: List<BreakdownStat>,
    val totalsDistribution: List<TotalDistributionStat>,
    val cutSensitivity: List<CutSensitivityStat>
)

data class ProbabilityBreakdown(
    val reference: OutcomeProbabilities,
    val observed: OutcomeProbabilities,
    val modelEstimate: OutcomeProbabilities,
    val uncertaintyMarginPct: Int,
    val statisticalConfidence: StatisticalConfidence,
    val sampleQualityNote: String
)

data class BacBoEngineAnalysis(
    val totalRounds: Int,
    val lastOutcome: BacBoOutcome?,
    val beadPlate: List<BacBoBeadCell>,
    val derivedRoads: DerivedRoadsReport,
    val streaks: StreakReport,
    val patterns: PatternReport,
    val ties: TieAnalysisReport,
    val strategies: StrategyEngineReport,
    val learning: LearningReport,
    val statistics: StatisticsReport,
    val probabilities: ProbabilityBreakdown,
    val currentSnapshot: BacBoPredictionSnapshot,
    val analysisDurationMs: Double
)

data class BacBoTestCaseResult(
    val name: String,
    val passed: Boolean,
    val details: String
)

data class BacBoTestReport(
    val executedAt: String,
    val total: Int,
    val passed: Int,
    val failed: Int,
    val cases: List<BacBoTestCaseResult>
)
