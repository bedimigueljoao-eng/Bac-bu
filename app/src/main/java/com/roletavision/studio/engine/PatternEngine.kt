package com.roletavision.studio.engine

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

private fun emptyOutcomeCounts(): MutableMap<BacBoOutcome, Int> = mutableMapOf(
    BacBoOutcome.P to 0,
    BacBoOutcome.B to 0,
    BacBoOutcome.T to 0
)

private fun getMostFrequentOutcome(counts: Map<BacBoOutcome, Int>): BacBoOutcome? {
    val entries = listOf(
        BacBoOutcome.P to (counts[BacBoOutcome.P] ?: 0),
        BacBoOutcome.B to (counts[BacBoOutcome.B] ?: 0),
        BacBoOutcome.T to (counts[BacBoOutcome.T] ?: 0)
    ).sortedByDescending { it.second }
    if (entries[0].second == 0) return null
    if (entries[0].second == entries[1].second) return null
    return entries[0].first
}

private fun classifyConfidence(
    occurrences: Int,
    nextCounts: Map<BacBoOutcome, Int>
): Pair<Boolean, ConfidenceLevel> {
    val totalFollow = (nextCounts[BacBoOutcome.P] ?: 0) +
        (nextCounts[BacBoOutcome.B] ?: 0) +
        (nextCounts[BacBoOutcome.T] ?: 0)
    if (occurrences < 4 || totalFollow < 4) {
        return false to ConfidenceLevel.INSUFICIENTE
    }
    val top = maxOf(
        nextCounts[BacBoOutcome.P] ?: 0,
        nextCounts[BacBoOutcome.B] ?: 0,
        nextCounts[BacBoOutcome.T] ?: 0
    )
    val dominance = top.toDouble() / totalFollow
    return when {
        occurrences >= 10 && dominance >= 0.6 -> true to ConfidenceLevel.CONSISTENTE
        occurrences >= 6 && dominance >= 0.52 -> true to ConfidenceLevel.MODERADA
        else -> true to ConfidenceLevel.BAIXA
    }
}

private fun scanSequenceOccurrences(
    seq: List<BacBoOutcome>,
    target: List<BacBoOutcome>,
    rounds: List<BacBoRoundRecord>,
    id: String,
    name: String,
    category: PatternCategory
): DiscoveredPattern? {
    if (seq.size < target.size) return null
    var occurrences = 0
    var lastOccurrenceRound: Int? = null
    val nextCounts = emptyOutcomeCounts()

    for (i in 0..(seq.size - target.size)) {
        var match = true
        for (j in target.indices) {
            if (seq[i + j] != target[j]) {
                match = false
                break
            }
        }
        if (match) {
            occurrences++
            lastOccurrenceRound = rounds[i + target.size - 1].roundNumber
            if (i + target.size < seq.size) {
                val nxt = seq[i + target.size]
                nextCounts[nxt] = (nextCounts[nxt] ?: 0) + 1
            }
        }
    }

    if (occurrences == 0) return null
    val possibleWindows = max(1, seq.size - target.size + 1)
    val repeatRatePct = (occurrences.toDouble() / possibleWindows) * 100.0
    val (sampleSufficient, label) = classifyConfidence(occurrences, nextCounts)

    return DiscoveredPattern(
        id = id,
        name = name,
        category = category,
        sequence = target.joinToString("-") { it.name },
        occurrences = occurrences,
        repeatRatePct = repeatRatePct,
        lastOccurrenceRound = lastOccurrenceRound,
        nextCounts = nextCounts.toMap(),
        mostFrequentNext = if (sampleSufficient) getMostFrequentOutcome(nextCounts) else null,
        sampleSufficient = sampleSufficient,
        confidenceLabel = label
    )
}

fun analyzeTotals(rounds: List<BacBoRoundRecord>): TotalsAnalysis {
    val counts = mutableMapOf<Int, Int>().apply {
        for (t in 2..12) put(t, 0)
    }

    var validTotalsCount = 0
    var total2Count = 0
    var total12Count = 0
    var consecutiveEqualTotals = 0
    var maxConsecutiveEqual = 0
    var prevTotal: Int? = null
    var absDiffSum = 0.0
    var absDiffCount = 0
    val outcomeFrequency = emptyOutcomeCounts()

    for (r in rounds) {
        outcomeFrequency[r.outcome] = (outcomeFrequency[r.outcome] ?: 0) + 1
        val wt = r.winningTotal
        if (wt != null && wt in 2..12) {
            validTotalsCount++
            counts[wt] = (counts[wt] ?: 0) + 1
            if (wt == 2) total2Count++
            if (wt == 12) total12Count++

            if (prevTotal != null && prevTotal == wt) {
                consecutiveEqualTotals++
                if (consecutiveEqualTotals > maxConsecutiveEqual) {
                    maxConsecutiveEqual = consecutiveEqualTotals
                }
            } else {
                consecutiveEqualTotals = 1
            }
            prevTotal = wt
        } else {
            consecutiveEqualTotals = 0
            prevTotal = null
        }

        if (r.playerTotal != null && r.bankerTotal != null) {
            absDiffSum += abs(r.playerTotal - r.bankerTotal)
            absDiffCount++
        }
    }

    val list = counts.entries.map { TotalCountEntry(it.key, it.value) }
    val mostFrequentTotals = list.filter { it.count > 0 }.sortedByDescending { it.count }.take(4)
    val leastFrequentTotals = list.sortedBy { it.count }.take(4)

    val alerts = mutableListOf<String>()
    val recent20 = rounds.takeLast(20)
    val recent12Count = recent20.count { it.winningTotal == 12 }
    val recent2Count = recent20.count { it.winningTotal == 2 }
    if (recent12Count >= 2) {
        alerts.add("TOTAL 12 REPETIDO: $recent12Count ocorrências recentes.")
    }
    if (recent2Count >= 2) {
        val tailConsec2 =
            rounds.size >= 2 &&
                rounds[rounds.size - 1].winningTotal == 2 &&
                rounds[rounds.size - 2].winningTotal == 2
        alerts.add(
            if (tailConsec2) "TOTAL 2: 2 ocorrências consecutivas."
            else "TOTAL 2 REPETIDO: $recent2Count ocorrências recentes."
        )
    }
    if (
        rounds.size >= 2 &&
        rounds[rounds.size - 1].winningTotal != null &&
        rounds[rounds.size - 1].winningTotal == rounds[rounds.size - 2].winningTotal
    ) {
        alerts.add("TOTAIS CONSECUTIVOS IGUAIS: total ${rounds[rounds.size - 1].winningTotal} repetido na sequência.")
    }

    return TotalsAnalysis(
        validTotalsCount = validTotalsCount,
        total2Count = total2Count,
        total12Count = total12Count,
        consecutiveEqualTotals = maxConsecutiveEqual,
        mostFrequentTotals = mostFrequentTotals,
        leastFrequentTotals = leastFrequentTotals,
        avgAbsDiff = if (absDiffCount > 0) absDiffSum / absDiffCount else null,
        outcomeFrequency = outcomeFrequency.toMap(),
        alerts = alerts
    )
}

fun analyzePatterns(rounds: List<BacBoRoundRecord>): PatternReport {
    val seq = rounds.map { it.outcome }
    val totals = analyzeTotals(rounds)

    if (rounds.isEmpty()) {
        return PatternReport(
            discoveredPatterns = emptyList(),
            rowPatterns = emptyList(),
            colPatterns = emptyList(),
            totals = totals,
            activePatternSummary = "Sem dados suficientes"
        )
    }

    val candidates = mutableListOf<DiscoveredPattern>()

    data class TemplateSpec(
        val id: String,
        val name: String,
        val cat: PatternCategory,
        val target: List<BacBoOutcome>
    )

    val namedTemplates = listOf(
        TemplateSpec("pingpong_pb", "PING-PONG (P-B-P-B)", PatternCategory.ALTERNATION, listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B)),
        TemplateSpec("pingpong_bp", "PING-PONG (B-P-B-P)", PatternCategory.ALTERNATION, listOf(BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P)),
        TemplateSpec("2_1_bbp", "PADRÃO 2-1 (B-B-P-B-B-P)", PatternCategory.TWO_ONE, listOf(BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P)),
        TemplateSpec("2_1_ppb", "PADRÃO 2-1 (P-P-B-P-P-B)", PatternCategory.TWO_ONE, listOf(BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B)),
        TemplateSpec("2_1_short_bbp", "BLOCO 2-1 (B-B-P)", PatternCategory.TWO_ONE, listOf(BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P)),
        TemplateSpec("2_1_short_ppb", "BLOCO 2-1 (P-P-B)", PatternCategory.TWO_ONE, listOf(BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B))
    )

    for (tpl in namedTemplates) {
        val found = scanSequenceOccurrences(seq, tpl.target, rounds, tpl.id, tpl.name, tpl.cat)
        if (found != null) candidates.add(found)
    }

    data class NgramAcc(
        val len: Int,
        var occurrences: Int = 0,
        var lastRound: Int = 0,
        val nextCounts: MutableMap<BacBoOutcome, Int> = emptyOutcomeCounts()
    )

    val ngramMap = LinkedHashMap<String, NgramAcc>()
    for (blockLen in listOf(2, 3, 4, 5)) {
        if (seq.size < blockLen) continue
        for (i in 0..(seq.size - blockLen)) {
            val key = seq.subList(i, i + blockLen).joinToString("-") { it.name }
            val existing = ngramMap.getOrPut(key) {
                NgramAcc(len = blockLen, lastRound = rounds[i + blockLen - 1].roundNumber)
            }
            existing.occurrences++
            existing.lastRound = rounds[i + blockLen - 1].roundNumber
            if (i + blockLen < seq.size) {
                val nxt = seq[i + blockLen]
                existing.nextCounts[nxt] = (existing.nextCounts[nxt] ?: 0) + 1
            }
        }
    }

    val dynamicBlocks = mutableListOf<DiscoveredPattern>()
    for ((key, data) in ngramMap) {
        val minOcc = if (data.len == 2) 3 else 2
        if (data.occurrences < minOcc) continue
        val possible = max(1, seq.size - data.len + 1)
        val (sampleSufficient, label) = classifyConfidence(data.occurrences, data.nextCounts)
        dynamicBlocks.add(
            DiscoveredPattern(
                id = "ngram_${data.len}_$key",
                name = "BLOCO DESCOBERTO (${data.len})",
                category = PatternCategory.BLOCK,
                sequence = key,
                occurrences = data.occurrences,
                repeatRatePct = (data.occurrences.toDouble() / possible) * 100.0,
                lastOccurrenceRound = data.lastRound,
                nextCounts = data.nextCounts.toMap(),
                mostFrequentNext = if (sampleSufficient) getMostFrequentOutcome(data.nextCounts) else null,
                sampleSufficient = sampleSufficient,
                confidenceLabel = label
            )
        )
    }

    val existingSeqs = candidates.map { it.sequence }.toHashSet()
    dynamicBlocks
        .filter { !existingSeqs.contains(it.sequence) }
        .sortedWith(compareByDescending<DiscoveredPattern> { it.occurrences }.thenByDescending { it.sequence.length })
        .take(10)
        .forEach { candidates.add(it) }

    if (seq.size >= 6) {
        var switches = 0
        for (i in 1 until seq.size) {
            if (seq[i] != seq[i - 1]) switches++
        }
        val switchRate = (switches.toDouble() / (seq.size - 1)) * 100.0
        if (switchRate >= 58.0) {
            candidates.add(
                DiscoveredPattern(
                    id = "irregular_alt",
                    name = "ALTERNÂNCIA IRREGULAR",
                    category = PatternCategory.IRREGULAR,
                    sequence = seq.takeLast(6).joinToString("-") { it.name },
                    occurrences = switches,
                    repeatRatePct = switchRate,
                    lastOccurrenceRound = rounds.last().roundNumber,
                    nextCounts = emptyOutcomeCounts(),
                    mostFrequentNext = null,
                    sampleSufficient = seq.size >= 12,
                    confidenceLabel = if (seq.size >= 20) ConfidenceLevel.BAIXA else ConfidenceLevel.INSUFICIENTE
                )
            )
        }
    }

    val rowPatterns = mutableListOf<RowColInsight>()
    for (row in 0 until BEAD_PLATE_ROWS) {
        val rowItems = rounds.filterIndexed { idx, _ -> idx % BEAD_PLATE_ROWS == row }
        if (rowItems.isEmpty()) continue
        var p = 0
        var b = 0
        var t = 0
        for (item in rowItems) {
            when (item.outcome) {
                BacBoOutcome.P -> p++
                BacBoOutcome.B -> b++
                BacBoOutcome.T -> t++
            }
        }
        val desc = if (rowItems.size >= 3) {
            when {
                b > p + 1 -> "Predominância de Banker (${b}B vs ${p}P)"
                p > b + 1 -> "Predominância de Player (${p}P vs ${b}B)"
                else -> "Alternância equilibrada (${p}P / ${b}B / ${t}T)"
            }
        } else {
            "Distribuição equilibrada"
        }
        rowPatterns.add(
            RowColInsight(
                rowOrCol = "Linha ${row + 1}",
                sampleCount = rowItems.size,
                playerCount = p,
                bankerCount = b,
                tieCount = t,
                description = desc
            )
        )
    }

    val colPatterns = mutableListOf<RowColInsight>()
    val totalCols = ceil(rounds.size.toDouble() / BEAD_PLATE_ROWS).toInt()
    val startCol = max(0, totalCols - 6)
    for (col in startCol until totalCols) {
        val from = col * BEAD_PLATE_ROWS
        val to = minOf((col + 1) * BEAD_PLATE_ROWS, rounds.size)
        val colItems = rounds.subList(from, to)
        var p = 0
        var b = 0
        var t = 0
        var switches = 0
        for (i in colItems.indices) {
            when (colItems[i].outcome) {
                BacBoOutcome.P -> p++
                BacBoOutcome.B -> b++
                BacBoOutcome.T -> t++
            }
            if (i > 0 && colItems[i].outcome != colItems[i - 1].outcome) switches++
        }
        val desc = when {
            colItems.size >= 3 && switches >= colItems.size - 2 -> "Coluna alternada"
            b > p -> "Coluna Banker (${b}B / ${p}P)"
            p > b -> "Coluna Player (${p}P / ${b}B)"
            else -> "Coluna neutra"
        }
        colPatterns.add(
            RowColInsight(
                rowOrCol = "Coluna ${col + 1}",
                sampleCount = colItems.size,
                playerCount = p,
                bankerCount = b,
                tieCount = t,
                description = desc
            )
        )
    }

    var activePatternSummary = "Em observação"
    val tail4 = seq.takeLast(4).joinToString("-") { it.name }
    val tail6 = seq.takeLast(6).joinToString("-") { it.name }
    if (tail4 == "P-B-P-B" || tail4 == "B-P-B-P") {
        activePatternSummary = "Ping-Pong ($tail4)"
    } else if (tail6 == "B-B-P-B-B-P" || tail6 == "P-P-B-P-P-B") {
        activePatternSummary = "Padrão 2-1 ($tail6)"
    } else if (seq.size >= 3) {
        val last = seq.last()
        var run = 0
        for (i in seq.size - 1 downTo 0) {
            if (seq[i] == last) run++ else break
        }
        if (run >= 2) {
            val sideLbl = when (last) {
                BacBoOutcome.P -> "Player"
                BacBoOutcome.B -> "Banker"
                BacBoOutcome.T -> "Tie"
            }
            activePatternSummary = "Corrida ${run}x $sideLbl"
        } else {
            val counts3 = seq.takeLast(3)
            val b3 = counts3.count { it == BacBoOutcome.B }
            val p3 = counts3.count { it == BacBoOutcome.P }
            activePatternSummary = "$b3 Banker, $p3 Player (últimos 3)"
        }
    }

    candidates.sortByDescending { it.occurrences }

    return PatternReport(
        discoveredPatterns = candidates,
        rowPatterns = rowPatterns,
        colPatterns = colPatterns,
        totals = totals,
        activePatternSummary = activePatternSummary
    )
}
