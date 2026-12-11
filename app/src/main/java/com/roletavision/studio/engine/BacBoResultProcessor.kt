package com.roletavision.studio.engine

import kotlin.math.abs
import kotlin.random.Random

data class RawBacBoInput(
    val outcome: BacBoOutcome? = null,
    val playerTotal: Int? = null,
    val bankerTotal: Int? = null,
    val winningTotal: Int? = null,
    val playerDice: Pair<Int, Int>? = null,
    val bankerDice: Pair<Int, Int>? = null,
    val source: String, // "ocr" | "manual" | "import"
    val betPlaced: Boolean? = null,
    val timestamp: String? = null,
    val skipDuplicateWindow: Boolean = false,
    val bankrollSnapshotBefore: BacBoBankrollSnapshot? = null,
    val externalSource: String? = null,
    val readingStatus: String? = null,
    val originalReading: OriginalReading? = null
)

data class ValidationResult(
    val valid: Boolean,
    val reason: String? = null,
    val record: BacBoRoundRecord? = null
)

private fun isValidDie(v: Int): Boolean = v in 1..6
private fun isValidTotal(v: Int?): Boolean = v != null && v in 2..12

fun validateAndBuildBacBoRound(
    raw: RawBacBoInput,
    existingRounds: List<BacBoRoundRecord>,
    predictionBefore: BacBoPredictionSnapshot? = null
): ValidationResult {
    val pDice = raw.playerDice
    val bDice = raw.bankerDice
    var pTotal = raw.playerTotal
    var bTotal = raw.bankerTotal

    if (pDice != null) {
        if (!isValidDie(pDice.first) || !isValidDie(pDice.second)) {
            return ValidationResult(false, "Dados Player inválidos (devem ser 1..6).")
        }
        val sumP = pDice.first + pDice.second
        if (pTotal != null && pTotal != sumP) {
            return ValidationResult(false, "Soma dos dados Player não corresponde ao total.")
        }
        pTotal = sumP
    }

    if (bDice != null) {
        if (!isValidDie(bDice.first) || !isValidDie(bDice.second)) {
            return ValidationResult(false, "Dados Banker inválidos (devem ser 1..6).")
        }
        val sumB = bDice.first + bDice.second
        if (bTotal != null && bTotal != sumB) {
            return ValidationResult(false, "Soma dos dados Banker não corresponde ao total.")
        }
        bTotal = sumB
    }

    if (pTotal != null && !isValidTotal(pTotal)) {
        return ValidationResult(false, "Total Player fora do intervalo válido (2..12).")
    }
    if (bTotal != null && !isValidTotal(bTotal)) {
        return ValidationResult(false, "Total Banker fora do intervalo válido (2..12).")
    }

    var outcome = raw.outcome
    if (pTotal != null && bTotal != null) {
        val derived = when {
            pTotal > bTotal -> BacBoOutcome.P
            bTotal > pTotal -> BacBoOutcome.B
            else -> BacBoOutcome.T
        }
        if (outcome != null && outcome != derived) {
            return ValidationResult(
                false,
                "Inconsistência: totais ($pTotal vs $bTotal) indicam ${derived.name}, mas recebido ${outcome.name}."
            )
        }
        outcome = derived
    }

    if (outcome == null) {
        return ValidationResult(false, "Resultado incompleto (deve ser P, B ou T).")
    }

    var winningTotal = raw.winningTotal
    if (winningTotal != null && !isValidTotal(winningTotal)) {
        return ValidationResult(false, "Total vencedor inválido (deve ser 2..12).")
    }
    if (winningTotal == null && pTotal != null && bTotal != null) {
        winningTotal = when (outcome) {
            BacBoOutcome.P -> pTotal
            BacBoOutcome.B -> bTotal
            BacBoOutcome.T -> pTotal
        }
    }

    val nextRoundNumber = if (existingRounds.isNotEmpty()) {
        existingRounds.last().roundNumber + 1
    } else {
        1
    }
    val timestamp = raw.timestamp ?: currentIsoTimestamp()

    if (raw.source == "ocr" && !raw.skipDuplicateWindow && existingRounds.isNotEmpty()) {
        val prev = existingRounds.last()
        val t1 = parseIsoMillis(timestamp)
        val t2 = parseIsoMillis(prev.timestamp)
        if (t1 != null && t2 != null) {
            val dt = abs(t1 - t2)
            if (
                dt < 1200L &&
                prev.outcome == outcome &&
                prev.winningTotal == winningTotal &&
                prev.playerTotal == pTotal &&
                prev.bankerTotal == bTotal
            ) {
                return ValidationResult(false, "Leitura OCR duplicada ignorada.")
            }
        }
    }

    val isBetPlaced = when {
        raw.source == "import" -> false
        raw.betPlaced != null -> raw.betPlaced
        else -> predictionBefore != null &&
            (predictionBefore.recommendedBet != BacBoBetOption.NONE || predictionBefore.suggestion != BacBoSuggestion.NONE)
    }

    val randSuffix = Random.nextInt(1000, 9999)
    val record = BacBoRoundRecord(
        id = "bb_${nextRoundNumber}_${System.currentTimeMillis()}_$randSuffix",
        roundNumber = nextRoundNumber,
        timestamp = timestamp,
        outcome = outcome,
        playerTotal = pTotal,
        bankerTotal = bTotal,
        winningTotal = winningTotal,
        playerDice = pDice,
        bankerDice = bDice,
        source = raw.source,
        betPlaced = isBetPlaced,
        predictionBefore = predictionBefore,
        bankrollSnapshotBefore = raw.bankrollSnapshotBefore,
        externalSource = raw.externalSource,
        readingStatus = raw.readingStatus,
        originalReading = raw.originalReading
    )

    return ValidationResult(valid = true, record = record)
}

fun correctBacBoRound(
    existing: BacBoRoundRecord,
    outcome: BacBoOutcome? = existing.outcome,
    playerTotal: Int? = existing.playerTotal,
    bankerTotal: Int? = existing.bankerTotal,
    winningTotal: Int? = null,
    winningTotalProvided: Boolean = false,
    outcomeProvided: Boolean = false,
    note: String? = null
): ValidationResult {
    if (playerTotal != null && !isValidTotal(playerTotal)) {
        return ValidationResult(false, "Total Jogador corrigido fora do intervalo 2..12.")
    }
    if (bankerTotal != null && !isValidTotal(bankerTotal)) {
        return ValidationResult(false, "Total Banca corrigido fora do intervalo 2..12.")
    }

    var nextOutcome = outcome
    if (playerTotal != null && bankerTotal != null) {
        val derived = when {
            playerTotal > bankerTotal -> BacBoOutcome.P
            bankerTotal > playerTotal -> BacBoOutcome.B
            else -> BacBoOutcome.T
        }
        if (outcomeProvided && outcome != null && outcome != derived) {
            return ValidationResult(
                false,
                "Placar ${playerTotal}×${bankerTotal} indica ${derived.name}, mas foi enviado ${outcome.name}."
            )
        }
        nextOutcome = derived
    }

    if (nextOutcome == null) {
        return ValidationResult(false, "Vencedor corrigido inválido.")
    }

    var nextWinning = if (winningTotalProvided) winningTotal else null
    if (nextWinning != null && !isValidTotal(nextWinning)) {
        return ValidationResult(false, "Total vencedor corrigido inválido (2..12).")
    }
    if (nextWinning == null && playerTotal != null && bankerTotal != null) {
        nextWinning = when (nextOutcome) {
            BacBoOutcome.P -> playerTotal
            BacBoOutcome.B -> bankerTotal
            BacBoOutcome.T -> playerTotal
        }
    } else if (nextWinning == null && !outcomeProvided) {
        nextWinning = existing.winningTotal
    }

    val preservedOriginal = existing.originalReading ?: OriginalReading(
        outcome = existing.outcome,
        playerTotal = existing.playerTotal,
        bankerTotal = existing.bankerTotal,
        winningTotal = existing.winningTotal,
        reason = "Leitura original preservada antes da correção",
        recordedAt = existing.timestamp
    )

    val updated = existing.copy(
        outcome = nextOutcome,
        playerTotal = playerTotal,
        bankerTotal = bankerTotal,
        winningTotal = nextWinning,
        readingStatus = "corrected",
        originalReading = preservedOriginal,
        correctedAt = currentIsoTimestamp(),
        correctionNote = note ?: "Correção manual sem perda do registo original"
    )

    return ValidationResult(valid = true, record = updated)
}
