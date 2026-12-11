package com.roletavision.studio.engine

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

private fun round2(v: Double): Double = round(v * 100.0) / 100.0
private fun round1(v: Double): Double = round(v * 10.0) / 10.0

fun defaultBankrollConfig() = BacBoBankrollConfig()

fun createEmptyPersistentMemory() = BacBoPersistentMemory(
    version = 1,
    totalLearnedRounds = 0,
    sessionsCount = 1,
    outcomeCounts = mapOf(
        BacBoOutcome.P to 0,
        BacBoOutcome.B to 0,
        BacBoOutcome.T to 0
    ),
    numberColorCounts = emptyMap(),
    numberColorTransitions = emptyMap(),
    strategyHistory = emptyMap(),
    lastUpdatedAt = currentIsoTimestamp()
)

fun makeNumberColorKey(winningTotal: Int?, outcome: BacBoOutcome): String {
    val numPart = if (winningTotal != null && winningTotal in 2..12) winningTotal.toString() else "ANY"
    return "${numPart}_${outcome.name}"
}

fun updatePersistentMemoryWithRound(
    memory: BacBoPersistentMemory,
    newRound: BacBoRoundRecord,
    prevRound: BacBoRoundRecord? = null,
    activeSignalsBefore: List<StrategySignal>? = null
): BacBoPersistentMemory {
    val nextCounts = memory.outcomeCounts.toMutableMap()
    nextCounts[newRound.outcome] = (nextCounts[newRound.outcome] ?: 0) + 1

    val nextNcCounts = memory.numberColorCounts.toMutableMap()
    val ncKey = makeNumberColorKey(newRound.winningTotal, newRound.outcome)
    nextNcCounts[ncKey] = (nextNcCounts[ncKey] ?: 0) + 1

    val nextTransitions = memory.numberColorTransitions.mapValues { it.value.toMutableMap() }.toMutableMap()
    if (prevRound != null) {
        val prevKey = makeNumberColorKey(prevRound.winningTotal, prevRound.outcome)
        val trans = nextTransitions.getOrPut(prevKey) {
            mutableMapOf(BacBoOutcome.P to 0, BacBoOutcome.B to 0, BacBoOutcome.T to 0)
        }
        trans[newRound.outcome] = (trans[newRound.outcome] ?: 0) + 1
    }

    val nextStratHist = memory.strategyHistory.toMutableMap()
    if (!activeSignalsBefore.isNullOrEmpty()) {
        for (sig in activeSignalsBefore) {
            if (!sig.active || sig.suggestion == BacBoSuggestion.NONE) continue
            val cur = nextStratHist[sig.strategyId] ?: BacBoPersistentStrategyRecord()
            val isHit = sig.suggestion.toOutcomeOrNull() == newRound.outcome
            nextStratHist[sig.strategyId] = BacBoPersistentStrategyRecord(
                hits = cur.hits + if (isHit) 1 else 0,
                misses = cur.misses + if (isHit) 0 else 1
            )
        }
    }

    return memory.copy(
        totalLearnedRounds = memory.totalLearnedRounds + 1,
        outcomeCounts = nextCounts.toMap(),
        numberColorCounts = nextNcCounts.toMap(),
        numberColorTransitions = nextTransitions.mapValues { it.value.toMap() },
        strategyHistory = nextStratHist.toMap(),
        lastUpdatedAt = currentIsoTimestamp()
    )
}

fun learnBatchIntoPersistentMemory(
    memory: BacBoPersistentMemory,
    importedRounds: List<BacBoRoundRecord>
): BacBoPersistentMemory {
    var acc = memory
    for (i in importedRounds.indices) {
        val r = importedRounds[i]
        val prev = if (i > 0) importedRounds[i - 1] else null
        acc = updatePersistentMemoryWithRound(acc, r, prev, null)
    }
    return acc
}

fun incrementPersistentSessionCount(memory: BacBoPersistentMemory): BacBoPersistentMemory =
    memory.copy(
        sessionsCount = memory.sessionsCount + 1,
        lastUpdatedAt = currentIsoTimestamp()
    )

/**
 * Tabela oficial de multiplicadores do Empate no Bac Bo:
 * 6/7/8 -> 4x | 5/9 -> 6x | 4/10 -> 10x | 3/11 -> 25x | 2/12 -> 88x
 */
fun getTieMultiplier(sum: Int?): Int = when (sum) {
    2, 12 -> 88
    3, 11 -> 25
    4, 10 -> 10
    5, 9 -> 6
    else -> 4
}

fun computeBankrollPlan(
    cfg: BacBoBankrollConfig,
    @Suppress("UNUSED_PARAMETER") betOption: BacBoBetOption = BacBoBetOption.NONE
): BacBoBankrollPlan {
    val fator = if (cfg.operandoGordura) 0.5 else 1.0
    val activeGale = min(cfg.galeStep, cfg.maxGale).coerceIn(0, 2)
    val galeMultiplier = 2.0.pow(activeGale.toDouble())
    val stakeCor = round2(cfg.bancaAtual * (cfg.stakePct / 100.0) * fator * galeMultiplier)
    val stakeEmpate = round2(stakeCor * (cfg.tieProtectionPct / 100.0))
    val totalRisco = round2(stakeCor + stakeEmpate)
    val devolucaoCorEmpate = round2(stakeCor * 0.9)
    val retornoEmpate4x = round2(devolucaoCorEmpate + stakeEmpate * 4.0)
    val retornoEmpate88x = round2(devolucaoCorEmpate + stakeEmpate * 88.0)

    val metaStopGreenValor = round2(cfg.bancaInicial * (1.0 + cfg.stopGreenPct / 100.0))
    val limiteStopLossValor = round2(cfg.bancaInicial * (1.0 - cfg.stopLossPct / 100.0))
    val lucroSessao = round2(cfg.bancaAtual - cfg.bancaInicial)
    val lucroSessaoPct = if (cfg.bancaInicial > 0.0) {
        round2((lucroSessao / cfg.bancaInicial) * 100.0)
    } else {
        0.0
    }

    val status = when {
        cfg.bancaAtual <= limiteStopLossValor -> BankrollStatus.STOP_LOSS
        cfg.operandoGordura -> BankrollStatus.MODO_GORDURA
        cfg.bancaAtual >= metaStopGreenValor -> BankrollStatus.STOP_GREEN_META
        else -> BankrollStatus.OPERANDO
    }

    return BacBoBankrollPlan(
        stakeCor = stakeCor,
        stakeEmpate = stakeEmpate,
        totalRisco = totalRisco,
        galeStep = activeGale,
        galeMultiplier = galeMultiplier,
        devolucaoCorEmpate = devolucaoCorEmpate,
        retornoEmpate4x = retornoEmpate4x,
        retornoEmpate88x = retornoEmpate88x,
        metaStopGreenValor = metaStopGreenValor,
        limiteStopLossValor = limiteStopLossValor,
        lucroSessao = lucroSessao,
        lucroSessaoPct = lucroSessaoPct,
        status = status
    )
}

fun computeRoundBankrollDelta(
    cfg: BacBoBankrollConfig,
    betOption: BacBoBetOption,
    actualOutcome: BacBoOutcome,
    winningTotal: Int?
): Double {
    if (betOption == BacBoBetOption.NONE) return 0.0
    val plan = computeBankrollPlan(cfg, betOption)
    val stakeCor = plan.stakeCor
    val stakeEmp =
        if (betOption == BacBoBetOption.PT || betOption == BacBoBetOption.BT || cfg.tieProtectionPct > 0.0) {
            plan.stakeEmpate
        } else {
            0.0
        }

    if (betOption == BacBoBetOption.T) {
        return if (actualOutcome == BacBoOutcome.T) {
            round2(stakeCor * getTieMultiplier(winningTotal))
        } else {
            round2(-stakeCor)
        }
    }

    val targetColor = if (betOption == BacBoBetOption.P || betOption == BacBoBetOption.PT) {
        BacBoOutcome.P
    } else {
        BacBoOutcome.B
    }
    if (actualOutcome == targetColor) {
        return round2(stakeCor - stakeEmp)
    }
    if (actualOutcome == BacBoOutcome.T) {
        val mult = getTieMultiplier(winningTotal)
        val retornoLiquido = -stakeCor * 0.1 + stakeEmp * mult
        return round2(retornoLiquido)
    }
    return round2(-(stakeCor + stakeEmp))
}

data class AdvanceBankrollResult(
    val nextConfig: BacBoBankrollConfig,
    val snapshotBefore: BacBoBankrollSnapshot
)

fun advanceBankrollAfterRound(
    cfg: BacBoBankrollConfig,
    betOption: BacBoBetOption,
    actualOutcome: BacBoOutcome,
    winningTotal: Int?,
    betPlaced: Boolean
): AdvanceBankrollResult {
    val prevGale = min(cfg.galeStep, cfg.maxGale).coerceIn(0, 2)
    val snapshotBefore = BacBoBankrollSnapshot(
        bancaAtual = cfg.bancaAtual,
        operandoGordura = cfg.operandoGordura,
        galeStep = prevGale,
        deltaApplied = 0.0
    )

    if (!betPlaced || betOption == BacBoBetOption.NONE) {
        return AdvanceBankrollResult(cfg, snapshotBefore)
    }

    val delta = computeRoundBankrollDelta(cfg, betOption, actualOutcome, winningTotal)
    val nextBanca = max(0.0, round2(cfg.bancaAtual + delta))
    val plan = computeBankrollPlan(cfg, betOption)
    val hitGreen = cfg.autoGordura && nextBanca >= plan.metaStopGreenValor
    val isHit = didBetOptionHit(betOption, actualOutcome)

    val nextGale = if (!isHit && delta < 0.0 && cfg.maxGale > 0 && prevGale < cfg.maxGale) {
        (prevGale + 1).coerceIn(0, 2)
    } else {
        0
    }

    return AdvanceBankrollResult(
        nextConfig = cfg.copy(
            bancaAtual = nextBanca,
            operandoGordura = cfg.operandoGordura || hitGreen,
            galeStep = nextGale
        ),
        snapshotBefore = snapshotBefore.copy(deltaApplied = delta)
    )
}

// ---------- JSON & CSV Backup Helpers (org.json) ----------

fun BacBoPredictionSnapshot.toJson(): JSONObject = JSONObject().apply {
    put("entryDecision", entryDecision.name)
    put("suggestion", suggestion.name)
    put("recommendedBet", recommendedBet.name)
    put("tieHedgeRecommended", tieHedgeRecommended)
    put("stakeSplitLabel", stakeSplitLabel)
    put("confidencePct", confidencePct)
    put("realisticProbPct", realisticProbPct)
    put("uncertaintyPct", uncertaintyPct)
    put("sampleSufficient", sampleSufficient)
    put("surfStatus", surfStatus.name)
    put("surfSide", surfSide?.name ?: JSONObject.NULL)
    put("surfLength", surfLength)
    put("reasons", JSONArray(reasons))
    put("activeStrategies", JSONArray(activeStrategies))
    put("agreeingStrategies", JSONArray(agreeingStrategies))
    put("totalEvaluatedStrategies", totalEvaluatedStrategies)
    put("probabilities", JSONObject().apply {
        put("player", probabilities.player)
        put("tie", probabilities.tie)
        put("banker", probabilities.banker)
    })
    put("detectedPatterns", JSONArray(detectedPatterns))
    put("streakLabel", streakLabel)
    put("confidenceLabel", confidenceLabel)
    put("galeAdvice", galeAdvice ?: JSONObject.NULL)
    put("flipHandAlert", flipHandAlert ?: JSONObject.NULL)
    if (dualBetRisk != null) {
        put("dualBetRisk", JSONObject().apply {
            put("betOption", dualBetRisk.betOption.name)
            put("primaryLabel", dualBetRisk.primaryLabel)
            put("winProbPct", dualBetRisk.winProbPct)
            put("primaryColorProbPct", dualBetRisk.primaryColorProbPct)
            put("tieCoverProbPct", dualBetRisk.tieCoverProbPct)
            put("lossProbPct", dualBetRisk.lossProbPct)
            put("netOnColorWin", dualBetRisk.netOnColorWin)
            put("netOnTieCoverMin", dualBetRisk.netOnTieCoverMin)
            put("netOnTieCoverMax", dualBetRisk.netOnTieCoverMax)
            put("netOnLoss", dualBetRisk.netOnLoss)
            put("expectedValuePct", dualBetRisk.expectedValuePct)
            put("riskSummary", dualBetRisk.riskSummary)
        })
    }
}

fun predictionSnapshotFromJson(obj: JSONObject?): BacBoPredictionSnapshot? {
    if (obj == null) return null
    fun <T : Enum<T>> enumOr(name: String, values: Array<T>, fallback: T): T =
        values.firstOrNull { it.name == obj.optString(name) } ?: fallback
    fun stringList(key: String): List<String> {
        val arr = obj.optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { arr.optString(it) }
    }
    val probObj = obj.optJSONObject("probabilities")
    val dualObj = obj.optJSONObject("dualBetRisk")
    val dualBet = if (dualObj != null) {
        DualBetRiskSummary(
            betOption = BacBoBetOption.entries.firstOrNull { it.name == dualObj.optString("betOption") } ?: BacBoBetOption.PT,
            primaryLabel = dualObj.optString("primaryLabel"),
            winProbPct = dualObj.optDouble("winProbPct", 0.0),
            primaryColorProbPct = dualObj.optDouble("primaryColorProbPct", 0.0),
            tieCoverProbPct = dualObj.optDouble("tieCoverProbPct", 0.0),
            lossProbPct = dualObj.optDouble("lossProbPct", 0.0),
            netOnColorWin = dualObj.optDouble("netOnColorWin", 0.0),
            netOnTieCoverMin = dualObj.optDouble("netOnTieCoverMin", 0.0),
            netOnTieCoverMax = dualObj.optDouble("netOnTieCoverMax", 0.0),
            netOnLoss = dualObj.optDouble("netOnLoss", 0.0),
            expectedValuePct = dualObj.optDouble("expectedValuePct", 0.0),
            riskSummary = dualObj.optString("riskSummary")
        )
    } else null

    val surfSideStr = obj.optString("surfSide", "")
    return BacBoPredictionSnapshot(
        entryDecision = enumOr("entryDecision", EntryDecision.entries.toTypedArray(), EntryDecision.NAO_APOSTAR),
        suggestion = enumOr("suggestion", BacBoSuggestion.entries.toTypedArray(), BacBoSuggestion.NONE),
        recommendedBet = enumOr("recommendedBet", BacBoBetOption.entries.toTypedArray(), BacBoBetOption.NONE),
        tieHedgeRecommended = obj.optBoolean("tieHedgeRecommended", false),
        stakeSplitLabel = obj.optString("stakeSplitLabel", ""),
        confidencePct = obj.optInt("confidencePct", 0),
        realisticProbPct = obj.optDouble("realisticProbPct", 0.0),
        uncertaintyPct = obj.optInt("uncertaintyPct", 24),
        sampleSufficient = obj.optBoolean("sampleSufficient", false),
        surfStatus = enumOr("surfStatus", SurfStatus.entries.toTypedArray(), SurfStatus.SEM_SURF),
        surfSide = BacBoOutcome.entries.firstOrNull { it.name == surfSideStr },
        surfLength = obj.optInt("surfLength", 0),
        reasons = stringList("reasons"),
        activeStrategies = stringList("activeStrategies"),
        agreeingStrategies = stringList("agreeingStrategies"),
        totalEvaluatedStrategies = obj.optInt("totalEvaluatedStrategies", 16),
        probabilities = OutcomeProbabilities(
            player = probObj?.optDouble("player", 0.0) ?: 0.0,
            tie = probObj?.optDouble("tie", 0.0) ?: 0.0,
            banker = probObj?.optDouble("banker", 0.0) ?: 0.0
        ),
        detectedPatterns = stringList("detectedPatterns"),
        streakLabel = obj.optString("streakLabel", "Nenhuma"),
        confidenceLabel = obj.optString("confidenceLabel", "DADOS INSUFICIENTES"),
        galeAdvice = if (obj.isNull("galeAdvice")) null else obj.optString("galeAdvice"),
        flipHandAlert = if (obj.isNull("flipHandAlert")) null else obj.optString("flipHandAlert"),
        dualBetRisk = dualBet
    )
}

fun BacBoBankrollSnapshot.toJson(): JSONObject = JSONObject().apply {
    put("bancaAtual", bancaAtual)
    put("operandoGordura", operandoGordura)
    put("galeStep", galeStep)
    put("deltaApplied", deltaApplied)
}

fun bankrollSnapshotFromJson(obj: JSONObject?): BacBoBankrollSnapshot? {
    if (obj == null) return null
    return BacBoBankrollSnapshot(
        bancaAtual = obj.optDouble("bancaAtual", 1000.0),
        operandoGordura = obj.optBoolean("operandoGordura", false),
        galeStep = obj.optInt("galeStep", 0).coerceIn(0, 2),
        deltaApplied = obj.optDouble("deltaApplied", 0.0)
    )
}

fun OriginalReading.toJson(): JSONObject = JSONObject().apply {
    put("outcome", outcome.name)
    put("playerTotal", playerTotal ?: JSONObject.NULL)
    put("bankerTotal", bankerTotal ?: JSONObject.NULL)
    put("winningTotal", winningTotal ?: JSONObject.NULL)
    put("reason", reason ?: JSONObject.NULL)
    put("recordedAt", recordedAt)
}

fun originalReadingFromJson(obj: JSONObject?): OriginalReading? {
    if (obj == null) return null
    val out = BacBoOutcome.entries.firstOrNull { it.name == obj.optString("outcome") } ?: return null
    return OriginalReading(
        outcome = out,
        playerTotal = if (obj.isNull("playerTotal")) null else obj.optInt("playerTotal"),
        bankerTotal = if (obj.isNull("bankerTotal")) null else obj.optInt("bankerTotal"),
        winningTotal = if (obj.isNull("winningTotal")) null else obj.optInt("winningTotal"),
        reason = if (obj.isNull("reason")) null else obj.optString("reason"),
        recordedAt = obj.optString("recordedAt", "")
    )
}

fun BacBoRoundRecord.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("roundNumber", roundNumber)
    put("timestamp", timestamp)
    put("outcome", outcome.name)
    put("playerTotal", playerTotal ?: JSONObject.NULL)
    put("bankerTotal", bankerTotal ?: JSONObject.NULL)
    put("winningTotal", winningTotal ?: JSONObject.NULL)
    if (playerDice != null) put("playerDice", JSONArray(listOf(playerDice.first, playerDice.second))) else put("playerDice", JSONObject.NULL)
    if (bankerDice != null) put("bankerDice", JSONArray(listOf(bankerDice.first, bankerDice.second))) else put("bankerDice", JSONObject.NULL)
    put("source", source)
    put("betPlaced", betPlaced)
    put("predictionBefore", predictionBefore?.toJson() ?: JSONObject.NULL)
    put("bankrollSnapshotBefore", bankrollSnapshotBefore?.toJson() ?: JSONObject.NULL)
    put("externalSource", externalSource ?: JSONObject.NULL)
    put("readingStatus", readingStatus ?: JSONObject.NULL)
    put("originalReading", originalReading?.toJson() ?: JSONObject.NULL)
    put("correctedAt", correctedAt ?: JSONObject.NULL)
    put("correctionNote", correctionNote ?: JSONObject.NULL)
}

fun roundRecordFromJson(obj: JSONObject): BacBoRoundRecord? {
    val id = obj.optString("id", "")
    val roundNumber = obj.optInt("roundNumber", -1)
    val timestamp = obj.optString("timestamp", "")
    val out = BacBoOutcome.entries.firstOrNull { it.name == obj.optString("outcome") }
    if (id.isBlank() || roundNumber < 1 || timestamp.isBlank() || out == null) return null
    fun intOrNull(key: String): Int? = if (obj.isNull(key) || !obj.has(key)) null else obj.optInt(key)
    fun strOrNull(key: String): String? = if (obj.isNull(key) || !obj.has(key)) null else obj.optString(key)
    fun dicePair(key: String): Pair<Int, Int>? {
        val arr = obj.optJSONArray(key) ?: return null
        if (arr.length() < 2) return null
        return arr.optInt(0) to arr.optInt(1)
    }
    return BacBoRoundRecord(
        id = id,
        roundNumber = roundNumber,
        timestamp = timestamp,
        outcome = out,
        playerTotal = intOrNull("playerTotal"),
        bankerTotal = intOrNull("bankerTotal"),
        winningTotal = intOrNull("winningTotal"),
        playerDice = dicePair("playerDice"),
        bankerDice = dicePair("bankerDice"),
        source = obj.optString("source", "manual").ifBlank { "manual" },
        betPlaced = if (obj.has("betPlaced")) obj.optBoolean("betPlaced", true) else true,
        predictionBefore = predictionSnapshotFromJson(obj.optJSONObject("predictionBefore")),
        bankrollSnapshotBefore = bankrollSnapshotFromJson(obj.optJSONObject("bankrollSnapshotBefore")),
        externalSource = strOrNull("externalSource"),
        readingStatus = strOrNull("readingStatus"),
        originalReading = originalReadingFromJson(obj.optJSONObject("originalReading")),
        correctedAt = strOrNull("correctedAt"),
        correctionNote = strOrNull("correctionNote")
    )
}

fun BacBoPersistentMemory.toJson(): JSONObject = JSONObject().apply {
    put("version", version)
    put("totalLearnedRounds", totalLearnedRounds)
    put("sessionsCount", sessionsCount)
    put("outcomeCounts", JSONObject().apply {
        put("P", outcomeCounts[BacBoOutcome.P] ?: 0)
        put("B", outcomeCounts[BacBoOutcome.B] ?: 0)
        put("T", outcomeCounts[BacBoOutcome.T] ?: 0)
    })
    put("numberColorCounts", JSONObject().apply {
        for ((k, v) in numberColorCounts) put(k, v)
    })
    put("numberColorTransitions", JSONObject().apply {
        for ((k, v) in numberColorTransitions) {
            put(k, JSONObject().apply {
                put("P", v[BacBoOutcome.P] ?: 0)
                put("B", v[BacBoOutcome.B] ?: 0)
                put("T", v[BacBoOutcome.T] ?: 0)
            })
        }
    })
    put("strategyHistory", JSONObject().apply {
        for ((k, v) in strategyHistory) {
            put(k, JSONObject().apply {
                put("hits", v.hits)
                put("misses", v.misses)
            })
        }
    })
    put("lastUpdatedAt", lastUpdatedAt)
}

fun persistentMemoryFromJson(raw: String): BacBoPersistentMemory {
    return try {
        val obj = JSONObject(raw)
        val oc = obj.optJSONObject("outcomeCounts")
        val ncCounts = mutableMapOf<String, Int>()
        obj.optJSONObject("numberColorCounts")?.let { ncObj ->
            for (k in ncObj.keys()) ncCounts[k] = ncObj.optInt(k, 0)
        }
        val ncTrans = mutableMapOf<String, Map<BacBoOutcome, Int>>()
        obj.optJSONObject("numberColorTransitions")?.let { trObj ->
            for (k in trObj.keys()) {
                val sub = trObj.optJSONObject(k) ?: continue
                ncTrans[k] = mapOf(
                    BacBoOutcome.P to sub.optInt("P", 0),
                    BacBoOutcome.B to sub.optInt("B", 0),
                    BacBoOutcome.T to sub.optInt("T", 0)
                )
            }
        }
        val stratHist = mutableMapOf<String, BacBoPersistentStrategyRecord>()
        obj.optJSONObject("strategyHistory")?.let { stObj ->
            for (k in stObj.keys()) {
                val sub = stObj.optJSONObject(k) ?: continue
                stratHist[k] = BacBoPersistentStrategyRecord(
                    hits = sub.optInt("hits", 0),
                    misses = sub.optInt("misses", 0)
                )
            }
        }
        BacBoPersistentMemory(
            version = 1,
            totalLearnedRounds = obj.optInt("totalLearnedRounds", 0),
            sessionsCount = obj.optInt("sessionsCount", 1),
            outcomeCounts = mapOf(
                BacBoOutcome.P to (oc?.optInt("P", 0) ?: 0),
                BacBoOutcome.B to (oc?.optInt("B", 0) ?: 0),
                BacBoOutcome.T to (oc?.optInt("T", 0) ?: 0)
            ),
            numberColorCounts = ncCounts,
            numberColorTransitions = ncTrans,
            strategyHistory = stratHist,
            lastUpdatedAt = obj.optString("lastUpdatedAt", currentIsoTimestamp())
        )
    } catch (_: Exception) {
        createEmptyPersistentMemory()
    }
}

fun createBackupPayloadJson(
    rounds: List<BacBoRoundRecord>,
    persistentMemory: BacBoPersistentMemory? = null
): String {
    val root = JSONObject()
    root.put("version", 1)
    root.put("exportedAt", currentIsoTimestamp())
    val arr = JSONArray()
    rounds.sortedBy { it.roundNumber }.forEach { arr.put(it.toJson()) }
    root.put("rounds", arr)
    if (persistentMemory != null) {
        root.put("persistentMemory", persistentMemory.toJson())
    }
    return root.toString(2)
}

fun parseBackupPayloadJson(jsonText: String): List<BacBoRoundRecord> {
    val trimmed = jsonText.trim()
    val arr = if (trimmed.startsWith("[")) {
        JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        obj.optJSONArray("rounds")
            ?: throw IllegalArgumentException("Formato de cópia de segurança inválido.")
    }
    val valid = mutableListOf<BacBoRoundRecord>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        roundRecordFromJson(item)?.let { valid.add(it) }
    }
    return valid.sortedBy { it.roundNumber }.mapIndexed { idx, r ->
        r.copy(roundNumber = idx + 1)
    }
}

fun exportRoundsToCsv(rounds: List<BacBoRoundRecord>): String {
    val header = listOf(
        "Rodada", "DataHora", "Resultado", "TotalPlayer", "TotalBanker",
        "TotalVencedor", "DadosPlayer", "DadosBanker", "SugestaoAnterior",
        "Acerto", "Origem"
    ).joinToString(",")

    val rows = rounds.map { r ->
        val sug = r.predictionBefore?.suggestion ?: BacBoSuggestion.NONE
        val hit = when {
            sug == BacBoSuggestion.NONE -> "N/A"
            sug.toOutcomeOrNull() == r.outcome -> "ACERTO"
            else -> "ERRO"
        }
        val pDice = r.playerDice?.let { "${it.first}+${it.second}" } ?: ""
        val bDice = r.bankerDice?.let { "${it.first}+${it.second}" } ?: ""
        listOf(
            r.roundNumber.toString(),
            r.timestamp,
            r.outcome.name,
            r.playerTotal?.toString() ?: "",
            r.bankerTotal?.toString() ?: "",
            r.winningTotal?.toString() ?: "",
            pDice,
            bDice,
            sug.name,
            hit,
            r.source
        ).joinToString(",")
    }

    return (listOf(header) + rows).joinToString("\n")
}

fun filterRounds(
    rounds: List<BacBoRoundRecord>,
    dateFrom: String? = null,
    dateTo: String? = null,
    outcomeFilter: BacBoOutcome? = null,
    patternQuery: String? = null
): List<BacBoRoundRecord> {
    val q = (patternQuery ?: "").trim().uppercase(Locale.ROOT)
    val fromMs = if (!dateFrom.isNullOrBlank()) parseIsoMillis("${dateFrom}T00:00:00Z") else null
    val toMs = if (!dateTo.isNullOrBlank()) parseIsoMillis("${dateTo}T23:59:59.999Z") else null

    var filtered = rounds.filter { r ->
        if (outcomeFilter != null && r.outcome != outcomeFilter) return@filter false
        val ts = parseIsoMillis(r.timestamp)
        if (fromMs != null && ts != null && ts < fromMs) return@filter false
        if (toMs != null && ts != null && ts > toMs) return@filter false
        true
    }

    if (q.isNotEmpty()) {
        val normalizedSeq = q.replace(Regex("[^PBT]"), "")
        if (normalizedSeq.length >= 2 && Regex("^[PBT-]+$").matches(q.replace(Regex("\\s+"), ""))) {
            val seqStr = rounds.joinToString("") { it.outcome.name }
            val matchedIds = HashSet<String>()
            var idx = seqStr.indexOf(normalizedSeq)
            while (idx != -1) {
                for (k in idx until (idx + normalizedSeq.length)) {
                    rounds.getOrNull(k)?.let { matchedIds.add(it.id) }
                }
                idx = seqStr.indexOf(normalizedSeq, idx + 1)
            }
            filtered = filtered.filter { matchedIds.contains(it.id) }
        } else {
            filtered = filtered.filter { r ->
                val patterns = r.predictionBefore?.detectedPatterns?.joinToString(" ")?.uppercase(Locale.ROOT) ?: ""
                val totalStr = if (r.winningTotal != null) "TOTAL ${r.winningTotal}" else ""
                patterns.contains(q) || totalStr.contains(q) || r.outcome.name.contains(q)
            }
        }
    }

    return filtered
}
