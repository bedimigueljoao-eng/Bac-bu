package com.roletavision.studio.engine

import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.max

const val BEAD_PLATE_ROWS = 6

enum class RoundCyclePhase {
    BETTING_WINDOW,
    ROLLING,
    WAITING_RESULT
}

data class BacBoRoundCycleStatus(
    val phase: RoundCyclePhase,
    val label: String,
    val countdownSec: Int,
    val detail: String
)

fun currentIsoTimestamp(): String = DateTimeFormatter.ISO_INSTANT.format(Instant.now())

fun isoTimestampFromMillis(millis: Long): String =
    DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(millis))

fun parseIsoMillis(iso: String): Long? = try {
    Instant.parse(iso).toEpochMilli()
} catch (_: Exception) {
    null
}

fun buildBeadPlate(rounds: List<BacBoRoundRecord>): List<BacBoBeadCell> =
    rounds.mapIndexed { idx, r ->
        BacBoBeadCell(
            roundNumber = r.roundNumber,
            outcome = r.outcome,
            winningTotal = r.winningTotal,
            row = idx % BEAD_PLATE_ROWS,
            col = idx / BEAD_PLATE_ROWS,
            recordId = r.id
        )
    }

fun getOutcomesSequence(rounds: List<BacBoRoundRecord>): List<BacBoOutcome> =
    rounds.map { it.outcome }

fun sliceRecentRounds(rounds: List<BacBoRoundRecord>, windowSize: Int): List<BacBoRoundRecord> =
    if (rounds.size <= windowSize) rounds else rounds.subList(rounds.size - windowSize, rounds.size)

fun formatOutcomeLabel(outcome: BacBoOutcome?): String = when (outcome) {
    BacBoOutcome.P -> "AZUL (Jogador)"
    BacBoOutcome.B -> "VERMELHO (Banca)"
    BacBoOutcome.T -> "AMARELO (Empate)"
    null -> "AGUARDAR"
}

fun formatOutcomeShort(outcome: BacBoOutcome?): String = when (outcome) {
    BacBoOutcome.P -> "Azul"
    BacBoOutcome.B -> "Vermelho"
    BacBoOutcome.T -> "Amarelo"
    null -> "Aguardar"
}

fun formatBetOptionLabel(bet: BacBoBetOption): String = when (bet) {
    BacBoBetOption.P -> "AZUL (JOGADOR)"
    BacBoBetOption.B -> "VERMELHO (BANCA)"
    BacBoBetOption.T -> "AMARELO (EMPATE)"
    BacBoBetOption.PT -> "DUPLA: AZUL + AMARELO"
    BacBoBetOption.BT -> "DUPLA: VERMELHO + AMARELO"
    BacBoBetOption.NONE -> "AGUARDAR"
}

fun formatBetOptionShort(bet: BacBoBetOption): String = when (bet) {
    BacBoBetOption.P -> "Azul"
    BacBoBetOption.B -> "Vermelho"
    BacBoBetOption.T -> "Amarelo"
    BacBoBetOption.PT -> "Azul + Amarelo"
    BacBoBetOption.BT -> "Vermelho + Amarelo"
    BacBoBetOption.NONE -> "Aguardar"
}

fun didBetOptionHit(bet: BacBoBetOption, actual: BacBoOutcome): Boolean = when (bet) {
    BacBoBetOption.NONE -> false
    BacBoBetOption.PT -> actual == BacBoOutcome.P || actual == BacBoOutcome.T
    BacBoBetOption.BT -> actual == BacBoOutcome.B || actual == BacBoOutcome.T
    BacBoBetOption.P -> actual == BacBoOutcome.P
    BacBoBetOption.B -> actual == BacBoOutcome.B
    BacBoBetOption.T -> actual == BacBoOutcome.T
}

/**
 * Ciclo real observado na Kwanzabet Bac Bo:
 * - 0s..9s após o resultado sair: janela para apostas (dados ainda parados).
 * - 9s..21s: dados a girar (~10–12s) até parar no próximo resultado.
 */
fun getBacBoRoundCycleStatus(
    lastLiveResultAtMs: Long?,
    nowMs: Long = System.currentTimeMillis()
): BacBoRoundCycleStatus {
    if (lastLiveResultAtMs == null) {
        return BacBoRoundCycleStatus(
            phase = RoundCyclePhase.WAITING_RESULT,
            label = "A aguardar resultado",
            countdownSec = 0,
            detail = "Ciclo sincroniza assim que registar ou ler o próximo resultado"
        )
    }
    val elapsedSec = max(0, floor((nowMs - lastLiveResultAtMs) / 1000.0).toInt())
    if (elapsedSec < 9) {
        val rem = 9 - elapsedSec
        return BacBoRoundCycleStatus(
            phase = RoundCyclePhase.BETTING_WINDOW,
            label = "Apostas: ${rem}s",
            countdownSec = rem,
            detail = "Resultado saiu · dados giram em ${rem}s"
        )
    }
    if (elapsedSec < 21) {
        val rem = 21 - elapsedSec
        return BacBoRoundCycleStatus(
            phase = RoundCyclePhase.ROLLING,
            label = "Dados a girar: ~${rem}s",
            countdownSec = rem,
            detail = "Dados a girar (~10–12s) · resultado em ~${rem}s"
        )
    }
    return BacBoRoundCycleStatus(
        phase = RoundCyclePhase.WAITING_RESULT,
        label = "A aguardar leitura...",
        countdownSec = 0,
        detail = "Pronto para registar o resultado desta jogada"
    )
}
