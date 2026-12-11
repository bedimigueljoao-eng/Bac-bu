package com.roletavision.studio.engine

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

data class StrategyEvaluationContext(
    val persistentMemory: BacBoPersistentMemory? = null,
    val derivedRoads: DerivedRoadsReport? = null
)

data class StrategyDefinition(
    val id: String,
    val name: String,
    val description: String,
    val activationConditions: String,
    val evaluate: (rounds: List<BacBoRoundRecord>, context: StrategyEvaluationContext?) -> StrategySignal
)

private fun makeInactive(
    id: String,
    name: String,
    reason: String,
    patternTag: String = "Geral"
): StrategySignal = StrategySignal(
    strategyId = id,
    strategyName = name,
    active = false,
    suggestion = BacBoSuggestion.NONE,
    reason = reason,
    patternTag = patternTag,
    confidenceScore = 0.0
)

private fun clamp(v: Double, minVal: Double, maxVal: Double): Double = max(minVal, min(maxVal, v))
private fun round1(v: Double): Double = round(v * 10.0) / 10.0
private fun round2(v: Double): Double = round(v * 100.0) / 100.0

private fun sideNamePt(side: BacBoOutcome): String = when (side) {
    BacBoOutcome.P -> "Azul"
    BacBoOutcome.B -> "Vermelho"
    BacBoOutcome.T -> "Amarelo"
}

private fun BacBoOutcome.toSuggestion(): BacBoSuggestion = when (this) {
    BacBoOutcome.P -> BacBoSuggestion.P
    BacBoOutcome.B -> BacBoSuggestion.B
    BacBoOutcome.T -> BacBoSuggestion.T
}

data class MarketRegimeInfo(
    val regime: MarketRegime,
    val label: String
)

fun detectMarketRegime(rounds: List<BacBoRoundRecord>): MarketRegimeInfo {
    if (rounds.size < 6) {
        return MarketRegimeInfo(MarketRegime.EQUILIBRADO, "Amostra inicial em recolha")
    }
    val recent = rounds.takeLast(16).map { it.outcome }
    val pbOnly = recent.filter { it != BacBoOutcome.T }
    if (pbOnly.size < 5) {
        return MarketRegimeInfo(MarketRegime.EQUILIBRADO, "Alta incidência de Empates recentes")
    }

    var switches = 0
    var maxRun = 1
    var curRun = 1
    var doubleRuns = 0
    for (i in 1 until pbOnly.size) {
        if (pbOnly[i] != pbOnly[i - 1]) {
            switches++
            if (curRun == 2) doubleRuns++
            curRun = 1
        } else {
            curRun++
            if (curRun > maxRun) maxRun = curRun
        }
    }
    if (curRun == 2) doubleRuns++

    val switchRate = switches.toDouble() / max(1, pbOnly.size - 1)
    if (maxRun >= 4 || (curRun >= 3 && switchRate <= 0.48)) {
        val tailLabel = if (curRun >= 3) "${curRun}x ativos" else "máx ${maxRun}x"
        return MarketRegimeInfo(MarketRegime.SURF_TENDENCIA, "Mesa em Surf / Tendência ($tailLabel)")
    }
    if (switchRate >= 0.72) {
        return MarketRegimeInfo(
            MarketRegime.ALTERNANCIA,
            "Mesa em Alternância / Ping-Pong (${round(switchRate * 100).toInt()}% trocas)"
        )
    }
    if (doubleRuns >= 3) {
        return MarketRegimeInfo(MarketRegime.BLOCOS_REPETICAO, "Mesa em Blocos 2x / Sniper")
    }
    return MarketRegimeInfo(MarketRegime.EQUILIBRADO, "Mesa Mista / Equilibrada")
}

private data class TieGeometryInfo(
    val active: Boolean,
    val reason: String? = null,
    val boost: Double = 0.0
)

private fun detectTieGeometry(rounds: List<BacBoRoundRecord>): TieGeometryInfo {
    val n = rounds.size
    if (n < 4) return TieGeometryInfo(false)

    val last = rounds[n - 1]
    val prev1 = rounds[n - 2]
    val prev2 = rounds[n - 3]

    if (prev2.outcome == BacBoOutcome.T && prev1.outcome != BacBoOutcome.T && last.outcome != BacBoOutcome.T) {
        if (n >= 5 && rounds[n - 5].outcome == BacBoOutcome.T) {
            return TieGeometryInfo(
                active = true,
                reason = "Arco de Empate simétrico detetado (saltando casas na grelha)",
                boost = 0.28
            )
        }
    }

    val nextIdx = n
    val colMatchIdx = nextIdx - BEAD_PLATE_ROWS
    val diagUpIdx = nextIdx - (BEAD_PLATE_ROWS - 1)
    val diagDownIdx = nextIdx - (BEAD_PLATE_ROWS + 1)

    val alignedHits = listOf(colMatchIdx, diagUpIdx, diagDownIdx)
        .count { idx -> idx >= 0 && rounds.getOrNull(idx)?.outcome == BacBoOutcome.T }

    if (alignedHits >= 2) {
        return TieGeometryInfo(
            active = true,
            reason = "Geometria de Empate Seco alinhada na grelha ($alignedHits pontos em linha/diagonal)",
            boost = 0.34
        )
    }

    if (
        last.winningTotal != null &&
        prev1.winningTotal != null &&
        last.winningTotal == prev1.winningTotal &&
        last.outcome != BacBoOutcome.T &&
        prev1.outcome != BacBoOutcome.T &&
        last.outcome != prev1.outcome
    ) {
        return TieGeometryInfo(
            active = true,
            reason = "Números iguais em cores opostas (${prev1.winningTotal} ${sideNamePt(prev1.outcome)} -> ${last.winningTotal} ${sideNamePt(last.outcome)}): alerta de Empate",
            boost = 0.28
        )
    }

    return TieGeometryInfo(false)
}

data class TiePressureInfo(
    val pressure: Double,
    val tiesLast10: Int,
    val tiesLast15: Int,
    val roundsSinceLastTie: Int,
    val reason: String?
)

fun computeTiePressure(rounds: List<BacBoRoundRecord>): TiePressureInfo {
    if (rounds.isEmpty()) {
        return TiePressureInfo(0.0, 0, 0, 0, null)
    }
    val n = rounds.size
    val tiesLast10 = rounds.takeLast(10).count { it.outcome == BacBoOutcome.T }
    val tiesLast15 = rounds.takeLast(15).count { it.outcome == BacBoOutcome.T }
    val totalTies = rounds.count { it.outcome == BacBoOutcome.T }
    val obsTieRate = totalTies.toDouble() / n

    var roundsSinceLastTie = n
    for (i in n - 1 downTo 0) {
        if (rounds[i].outcome == BacBoOutcome.T) {
            roundsSinceLastTie = n - 1 - i
            break
        }
    }

    var pressure = 0.0
    val reasons = mutableListOf<String>()

    if (tiesLast10 >= 2) {
        pressure += 0.42
        reasons.add("$tiesLast10 empates nas últimas 10 jogadas")
    } else if (tiesLast15 >= 3) {
        pressure += 0.3
        reasons.add("$tiesLast15 empates nas últimas 15 jogadas")
    }

    if (roundsSinceLastTie >= 16 && n >= 16) {
        pressure += 0.42
        reasons.add("$roundsSinceLastTie jogadas sem Amarelo (Empate)")
    } else if (roundsSinceLastTie >= 10 && n >= 12) {
        pressure += 0.28
        reasons.add("$roundsSinceLastTie jogadas desde o último Amarelo")
    }

    if (rounds[n - 1].outcome == BacBoOutcome.T && obsTieRate >= 0.11) {
        pressure += 0.18
        reasons.add("Empate acabou de sair (risco de transição)")
    }

    val geo = detectTieGeometry(rounds)
    if (geo.active && geo.reason != null) {
        pressure += geo.boost
        reasons.add(geo.reason)
    }

    if (n >= 20 && obsTieRate >= 0.14) {
        pressure += 0.14
    }

    return TiePressureInfo(
        pressure = clamp(pressure, 0.0, 1.0),
        tiesLast10 = tiesLast10,
        tiesLast15 = tiesLast15,
        roundsSinceLastTie = roundsSinceLastTie,
        reason = if (reasons.isNotEmpty()) reasons.joinToString(" · ") else null
    )
}

val BACBO_STRATEGIES: List<StrategyDefinition> = listOf(
    StrategyDefinition(
        id = "sniper_2x2x2",
        name = "Método Sniper (2x2x2)",
        description = "Deteta 3 casais consecutivos alternados (ex: 2 Vermelhos → 2 Azuis → 2 Vermelhos) para entrar em Tiro Seco (G0 / máx G1).",
        activationConditions = "Formação 2-2-1 ou 2-2-2 sem Empates na janela recente.",
        evaluate = { rounds, _ ->
            val id = "sniper_2x2x2"
            val name = "Método Sniper (2x2x2)"
            if (rounds.size < 5) {
                makeInactive(id, name, "Mínimo 5 rodadas para leitura Sniper 2x2x2", "Sniper 2x2x2")
            } else {
                val tail5 = rounds.takeLast(5).map { it.outcome }
                if (
                    !tail5.contains(BacBoOutcome.T) &&
                    tail5[0] == tail5[1] &&
                    tail5[2] == tail5[3] &&
                    tail5[0] != tail5[2] &&
                    tail5[4] == tail5[0]
                ) {
                    val target = tail5[4]
                    StrategySignal(
                        strategyId = id,
                        strategyName = name,
                        active = true,
                        suggestion = target.toSuggestion(),
                        reason = "Sniper 2x2x2 em formação (${tail5.joinToString("-") { it.name }}): entrar em ${sideNamePt(target)} para completar o 3º casal (G0 / máx G1)",
                        patternTag = "Sniper 2x2x2",
                        confidenceScore = 0.84
                    )
                } else if (rounds.size >= 6) {
                    val tail6 = rounds.takeLast(6).map { it.outcome }
                    if (
                        !tail6.contains(BacBoOutcome.T) &&
                        tail6[0] == tail6[1] &&
                        tail6[2] == tail6[3] &&
                        tail6[4] == tail6[5] &&
                        tail6[0] != tail6[2] &&
                        tail6[2] != tail6[4]
                    ) {
                        val lastSide = tail6[5]
                        StrategySignal(
                            strategyId = id,
                            strategyName = name,
                            active = true,
                            suggestion = lastSide.toSuggestion(),
                            reason = "Sniper 2x2x2 completo (${tail6.joinToString("-") { it.name }}): continuidade na 3ª casa de ${sideNamePt(lastSide)} (G0 / máx G1)",
                            patternTag = "Sniper 2x2x2",
                            confidenceScore = 0.78
                        )
                    } else {
                        makeInactive(id, name, "Sem formação 2x2x2 ativa", "Sniper 2x2x2")
                    }
                } else {
                    makeInactive(id, name, "Sem formação 2x2x2 ativa", "Sniper 2x2x2")
                }
            }
        }
    ),
    StrategyDefinition(
        id = "escadinha_3_2_1",
        name = "Padrão Escadinha (3-2-1)",
        description = "Sequência decrescente (3 de uma cor → 2 da oposta → 1 da inicial) indicando quebra imediata do menor degrau. Anulado se houver Empate.",
        activationConditions = "Sequência exata 3-2-1 sem Empates nas últimas 6 jogadas.",
        evaluate = { rounds, _ ->
            val id = "escadinha_3_2_1"
            val name = "Padrão Escadinha (3-2-1)"
            if (rounds.size < 6) {
                makeInactive(id, name, "Mínimo 6 rodadas para Escadinha 3-2-1", "Escadinha")
            } else {
                val tail6 = rounds.takeLast(6).map { it.outcome }
                if (tail6.contains(BacBoOutcome.T)) {
                    makeInactive(id, name, "Empate invalidou a formação da Escadinha", "Escadinha")
                } else {
                    val is321 =
                        tail6[0] == tail6[1] &&
                            tail6[1] == tail6[2] &&
                            tail6[3] == tail6[4] &&
                            tail6[2] != tail6[3] &&
                            tail6[5] == tail6[0]
                    val preCheck = if (rounds.size >= 7) rounds[rounds.size - 7].outcome != tail6[0] else true
                    if (is321 && preCheck) {
                        val opp = if (tail6[5] == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
                        StrategySignal(
                            strategyId = id,
                            strategyName = name,
                            active = true,
                            suggestion = opp.toSuggestion(),
                            reason = "Escadinha 3-2-1 (${tail6.joinToString("-") { it.name }}): quebra imediata do degrau 1 para ${sideNamePt(opp)}",
                            patternTag = "Escadinha 3-2-1",
                            confidenceScore = 0.78
                        )
                    } else {
                        makeInactive(id, name, "Sem formação decrescente 3-2-1", "Escadinha")
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "surf_mesma_cor",
        name = "Surf (3ª–4ª Casa + Regra Empate)",
        description = "Segue fluxo ativo da mesma cor na 3ª e 4ª casas apenas com estradas derivadas estáveis; pausa após Empate e bloqueia a partir da 6ª casa.",
        activationConditions = "Sequência ativa 3x–4x (ou 2x apenas com Estradas Derivadas 100% Estáveis).",
        evaluate = { rounds, context ->
            val id = "surf_mesma_cor"
            val name = "Surf (3ª–4ª Casa + Regra Empate)"
            if (rounds.size < 3) {
                makeInactive(id, name, "Mínimo 3 rodadas necessárias", "Surf")
            } else {
                val streaks = analyzeStreaks(rounds)
                val surf = streaks.surf
                val derived = context?.derivedRoads ?: analyzeDerivedRoads(rounds)
                when {
                    surf.blockedBySixRule || surf.tiePaused -> makeInactive(id, name, surf.summary, "Surf")
                    derived.justBrokeLongStreak || derived.choppyIndex >= 0.72 ->
                        makeInactive(id, name, "Surf suspenso: mesa com caos ${(derived.choppyIndex * 100).toInt()}% ou pós-disrupção", "Surf")
                    surf.side == null || (surf.status != SurfStatus.SURF_ATIVO && surf.status != SurfStatus.INICIO_SURF) ->
                        makeInactive(id, name, surf.summary, "Surf")
                    surf.status == SurfStatus.INICIO_SURF && (derived.alignment != RoadAlignment.TODOS_ESTAVEIS || surf.continuationProbPct < 52.0) ->
                        makeInactive(id, name, "2x seguidas aguardando confirmação (3ª casa ou Estradas Derivadas 100% estáveis)", "Surf")
                    else -> {
                        val sideLabel = sideNamePt(surf.side)
                        val conf = if (surf.status == SurfStatus.SURF_ATIVO) {
                            clamp(0.68 + (surf.continuationProbPct - 50.0) * 0.005, 0.66, 0.85)
                        } else {
                            clamp(0.62 + (surf.continuationProbPct - 52.0) * 0.004, 0.61, 0.72)
                        }
                        StrategySignal(
                            strategyId = id,
                            strategyName = name,
                            active = true,
                            suggestion = surf.side.toSuggestion(),
                            reason = if (surf.status == SurfStatus.SURF_ATIVO) {
                                "Surf de $sideLabel na ${surf.length}ª casa (janela 3ª–4ª · cont. ${surf.continuationProbPct.toInt()}%)"
                            } else {
                                "Início de Surf confirmado em $sideLabel (2x + Estradas Derivadas 100% Estáveis)"
                            },
                            patternTag = "Surf",
                            confidenceScore = conf
                        )
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "surf_breaker",
        name = "Quebra de Surf / Exaustão (5ª Casa)",
        description = "Sinaliza troca na 5ª casa antes do bloqueio da 6ª casa quando a mesa historicamente quebra nesse comprimento.",
        activationConditions = "Corrida na 5ª casa ou exaustão clara sem atingir bloqueio 6+.",
        evaluate = { rounds, _ ->
            val id = "surf_breaker"
            val name = "Quebra de Surf / Exaustão (5ª Casa)"
            if (rounds.size < 6) {
                makeInactive(id, name, "Mínimo 6 rodadas necessárias", "Quebra de Surf")
            } else {
                val surf = analyzeStreaks(rounds).surf
                when {
                    surf.blockedBySixRule || surf.tiePaused -> makeInactive(id, name, surf.summary, "Quebra de Surf")
                    surf.side == null || surf.recommendation != SurfRecommendation.QUEBRAR || (surf.sampleCount < 2 && surf.length < 5) ->
                        makeInactive(id, name, "Sem sinal empírico de quebra de sequência", "Quebra de Surf")
                    else -> {
                        val opp = if (surf.side == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
                        StrategySignal(
                            strategyId = id,
                            strategyName = name,
                            active = true,
                            suggestion = opp.toSuggestion(),
                            reason = "Sequência ${surf.length}x ${sideNamePt(surf.side)} em zona de exaustão (${surf.breakProbPct.toInt()}% quebras para ${sideNamePt(opp)})",
                            patternTag = "Quebra de Surf",
                            confidenceScore = clamp(max(0.6, surf.breakProbPct / 100.0), 0.58, 0.8)
                        )
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "vertical_equal_numbers",
        name = "Números Iguais na Vertical (Mesma Cor)",
        description = "Pontuação idêntica (2–12) alinhada na vertical ou coluna anterior na mesma cor → entrada no retorno dessa cor (G0 / G1).",
        activationConditions = "Última jogada com número (2–12) igual à célula acima ou coluna anterior da mesma cor.",
        evaluate = { rounds, _ ->
            val id = "vertical_equal_numbers"
            val name = "Números Iguais na Vertical (Mesma Cor)"
            if (rounds.size < 2) {
                makeInactive(id, name, "Mínimo 2 rodadas com número para comparar", "Números Verticais")
            } else {
                val last = rounds.last()
                if (last.winningTotal == null || last.outcome == BacBoOutcome.T) {
                    makeInactive(id, name, "Última jogada sem número 2–12 em Azul/Vermelho", "Números Verticais")
                } else {
                    val prevAbove = rounds[rounds.size - 2]
                    val prevRowCol = if (rounds.size >= 7) rounds[rounds.size - 7] else null
                    when {
                        prevAbove.winningTotal == last.winningTotal && prevAbove.outcome == last.outcome ->
                            StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = last.outcome.toSuggestion(),
                                reason = "Número ${last.winningTotal} ${sideNamePt(last.outcome)} repetido na vertical da coluna → retorno de ${sideNamePt(last.outcome)} (G0 / G1)",
                                patternTag = "Números Iguais",
                                confidenceScore = 0.8
                            )
                        prevRowCol != null && prevRowCol.winningTotal == last.winningTotal && prevRowCol.outcome == last.outcome ->
                            StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = last.outcome.toSuggestion(),
                                reason = "Número ${last.winningTotal} ${sideNamePt(last.outcome)} alinhado na mesma linha entre colunas → retorno de ${sideNamePt(last.outcome)}",
                                patternTag = "Números Iguais",
                                confidenceScore = 0.77
                            )
                        else -> makeInactive(id, name, "Sem números iguais alinhados na mesma cor", "Números Verticais")
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "opposite_color_equal_numbers",
        name = "Números Iguais (Cores Diferentes)",
        description = "Mesma soma (2–12) em cores opostas (ex: 9 Vermelho e 9 Azul) → retorno da 1ª cor + alerta de Empate.",
        activationConditions = "Número igual entre última jogada e célula anterior/adjacente de cor oposta.",
        evaluate = { rounds, _ ->
            val id = "opposite_color_equal_numbers"
            val name = "Números Iguais (Cores Diferentes)"
            if (rounds.size < 2) {
                makeInactive(id, name, "Mínimo 2 rodadas com número", "Números Opostos")
            } else {
                val last = rounds.last()
                if (last.winningTotal == null || last.outcome == BacBoOutcome.T) {
                    makeInactive(id, name, "Última jogada sem número válido em Azul/Vermelho", "Números Opostos")
                } else {
                    val candidates = listOfNotNull(
                        rounds[rounds.size - 2],
                        if (rounds.size >= 7) rounds[rounds.size - 7] else null
                    )
                    val matched = candidates.firstOrNull { prev ->
                        prev.winningTotal == last.winningTotal &&
                            prev.outcome != BacBoOutcome.T &&
                            prev.outcome != last.outcome
                    }
                    if (matched != null) {
                        StrategySignal(
                            strategyId = id,
                            strategyName = name,
                            active = true,
                            suggestion = matched.outcome.toSuggestion(),
                            reason = "Mesmo número ${last.winningTotal} em cores opostas (${sideNamePt(matched.outcome)} → ${sideNamePt(last.outcome)}): retorno para ${sideNamePt(matched.outcome)} + alerta de Empate",
                            patternTag = "Números Opostos",
                            confidenceScore = 0.72
                        )
                    } else {
                        makeInactive(id, name, "Sem números iguais entre cores opostas", "Números Opostos")
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "alternation_pingpong",
        name = "Alternância (Azul ↔ Vermelho)",
        description = "Troca frequente entre Azul e Vermelho sem sequências longas; ignora/pausa 1 rodada quando surge Empate.",
        activationConditions = "Alternância limpa de 3+ lados (ou retomada pós-pausa de 1 Empate).",
        evaluate = { rounds, _ ->
            val id = "alternation_pingpong"
            val name = "Alternância (Azul ↔ Vermelho)"
            if (rounds.size < 3) {
                makeInactive(id, name, "Mínimo 3 rodadas necessárias", "Ping-Pong")
            } else {
                val last = rounds.last().outcome
                if (last == BacBoOutcome.T) {
                    makeInactive(id, name, "Empate recente: aguardar 1 jogada para confirmar se alternância continua", "Ping-Pong")
                } else {
                    val tail3 = rounds.takeLast(3).map { it.outcome }
                    var isAlt = !tail3.contains(BacBoOutcome.T) && tail3[0] != tail3[1] && tail3[1] != tail3[2]

                    if (!isAlt && rounds.size >= 4 && rounds[rounds.size - 2].outcome == BacBoOutcome.T) {
                        val a = rounds[rounds.size - 4].outcome
                        val b = rounds[rounds.size - 3].outcome
                        val c = rounds[rounds.size - 1].outcome
                        if (a != BacBoOutcome.T && b != BacBoOutcome.T && a != b && b != c) {
                            isAlt = true
                        }
                    }

                    if (!isAlt) {
                        makeInactive(id, name, "Sem alternância ativa nas últimas rodadas", "Ping-Pong")
                    } else {
                        var altCont = 0
                        var altBreak = 0
                        for (i in 3 until rounds.size) {
                            val a = rounds[i - 3].outcome
                            val b = rounds[i - 2].outcome
                            val c = rounds[i - 1].outcome
                            val d = rounds[i].outcome
                            if (a != BacBoOutcome.T && b != BacBoOutcome.T && c != BacBoOutcome.T && a != b && b != c) {
                                val expected = if (c == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
                                if (d == expected) altCont++ else if (d == c) altBreak++
                            }
                        }
                        val expectedFlip = if (last == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
                        if (altCont + altBreak >= 4 && altBreak > altCont + 1) {
                            makeInactive(id, name, "Alternância tem quebrado nesta mesa ($altCont/${altCont + altBreak})", "Ping-Pong")
                        } else {
                            val conf = if (altCont + altBreak >= 3) {
                                clamp(altCont.toDouble() / (altCont + altBreak), 0.58, 0.79)
                            } else 0.64
                            StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = expectedFlip.toSuggestion(),
                                reason = "Alternância ativa aponta troca para ${sideNamePt(expectedFlip)}",
                                patternTag = "Ping-Pong",
                                confidenceScore = conf
                            )
                        }
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "xadrez_posicional",
        name = "Xadrez Posicional & Memória (Linha/Zona)",
        description = "Analisa posição/zona na grelha Bead Plate (Linha/Paridade com amostra sólida) e transições históricas (Número + Cor).",
        activationConditions = "Viés posicional forte (>=6 amostras na linha/zona) ou transição [Núm, Cor] >= 60%.",
        evaluate = { rounds, context ->
            val id = "xadrez_posicional"
            val name = "Xadrez Posicional & Memória (Linha/Zona)"
            if (rounds.size < 8) {
                makeInactive(id, name, "Mínimo 8 rodadas para leitura posicional Xadrez", "Xadrez")
            } else {
                val nextIdx = rounds.size
                val nextRow = nextIdx % BEAD_PLATE_ROWS
                val nextCol = nextIdx / BEAD_PLATE_ROWS
                val nextParity = (nextRow + nextCol) % 2
                val last = rounds.last()

                var result: StrategySignal? = null
                if (last.winningTotal != null) {
                    var pC = 0
                    var bC = 0
                    for (i in 0 until rounds.size - 1) {
                        if (rounds[i].winningTotal == last.winningTotal && rounds[i].outcome == last.outcome) {
                            if (rounds[i + 1].outcome == BacBoOutcome.P) pC++
                            else if (rounds[i + 1].outcome == BacBoOutcome.B) bC++
                        }
                    }
                    val memTrans = context?.persistentMemory?.numberColorTransitions
                        ?.get(makeNumberColorKey(last.winningTotal, last.outcome))
                    if (memTrans != null) {
                        pC += memTrans[BacBoOutcome.P] ?: 0
                        bC += memTrans[BacBoOutcome.B] ?: 0
                    }
                    val tot = pC + bC
                    if (tot >= 5 && abs(pC - bC) >= 2) {
                        val pB = (pC + 2.0) / (tot + 4.0)
                        val bB = (bC + 2.0) / (tot + 4.0)
                        val best = max(pB, bB)
                        if (best >= 0.6) {
                            val pick = if (pB > bB) BacBoOutcome.P else BacBoOutcome.B
                            result = StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = pick.toSuggestion(),
                                reason = "Memória [${last.winningTotal} ${sideNamePt(last.outcome)}] aponta ${sideNamePt(pick)} (${max(pC, bC)}/$tot · ${round(best * 100).toInt()}%)",
                                patternTag = "Xadrez",
                                confidenceScore = clamp(best, 0.6, 0.84)
                            )
                        }
                    }
                }

                if (result == null && rounds.size >= 14) {
                    val rowHistory = rounds.filterIndexed { idx, _ -> idx % BEAD_PLATE_ROWS == nextRow }
                    val rP = rowHistory.count { it.outcome == BacBoOutcome.P }
                    val rB = rowHistory.count { it.outcome == BacBoOutcome.B }
                    val rTot = rP + rB
                    if (rTot >= 6 && abs(rP - rB) >= 3) {
                        val pick = if (rP > rB) BacBoOutcome.P else BacBoOutcome.B
                        val score = (max(rP, rB) + 1.5) / (rTot + 3.0)
                        if (score >= 0.6) {
                            result = StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = pick.toSuggestion(),
                                reason = "Xadrez Linha ${nextRow + 1} favorece ${sideNamePt(pick)} (${max(rP, rB)}/$rTot)",
                                patternTag = "Xadrez",
                                confidenceScore = clamp(score, 0.6, 0.8)
                            )
                        }
                    }

                    if (result == null) {
                        val parityHist = rounds.filterIndexed { idx, _ ->
                            ((idx % BEAD_PLATE_ROWS) + (idx / BEAD_PLATE_ROWS)) % 2 == nextParity
                        }
                        val xP = parityHist.count { it.outcome == BacBoOutcome.P }
                        val xB = parityHist.count { it.outcome == BacBoOutcome.B }
                        val xTot = xP + xB
                        if (xTot >= 10 && abs(xP - xB) >= 4) {
                            val pick = if (xP > xB) BacBoOutcome.P else BacBoOutcome.B
                            val score = (max(xP, xB) + 2.0) / (xTot + 4.0)
                            if (score >= 0.6) {
                                result = StrategySignal(
                                    strategyId = id,
                                    strategyName = name,
                                    active = true,
                                    suggestion = pick.toSuggestion(),
                                    reason = "Casa diagonal Xadrez (${if (nextParity == 0) "Par" else "Ímpar"}) favorece ${sideNamePt(pick)} (${max(xP, xB)}/$xTot)",
                                    patternTag = "Xadrez",
                                    confidenceScore = clamp(score, 0.6, 0.78)
                                )
                            }
                        }
                    }
                }

                result ?: makeInactive(id, name, "Sem viés posicional Xadrez dominante", "Xadrez")
            }
        }
    ),
    StrategyDefinition(
        id = "number_color_sequences",
        name = "Sequências [Número, Cor] 2–12",
        description = "Analisa transições exatas como \"8 Azul → 7 Vermelho\", força numérica recente e faixas (Alta 9–12 / Baixa 2–5).",
        activationConditions = "Transição [Número, Cor] com suporte histórico >= 3 ou desvio numérico >= 56%.",
        evaluate = { rounds, context ->
            val id = "number_color_sequences"
            val name = "Sequências [Número, Cor] 2–12"
            if (rounds.size < 4) {
                makeInactive(id, name, "Mínimo 4 rodadas para sequências numéricas", "Sequências 2–12")
            } else {
                val last = rounds.last()
                if (last.winningTotal == null) {
                    makeInactive(id, name, "Última rodada sem número 2–12 registado", "Sequências 2–12")
                } else {
                    var pC = 0
                    var bC = 0
                    var tC = 0
                    for (i in 0 until rounds.size - 1) {
                        if (rounds[i].winningTotal == last.winningTotal && rounds[i].outcome == last.outcome) {
                            when (rounds[i + 1].outcome) {
                                BacBoOutcome.P -> pC++
                                BacBoOutcome.B -> bC++
                                BacBoOutcome.T -> tC++
                            }
                        }
                    }
                    val memTrans = context?.persistentMemory?.numberColorTransitions
                        ?.get(makeNumberColorKey(last.winningTotal, last.outcome))
                    if (memTrans != null) {
                        pC += memTrans[BacBoOutcome.P] ?: 0
                        bC += memTrans[BacBoOutcome.B] ?: 0
                        tC += memTrans[BacBoOutcome.T] ?: 0
                    }

                    val pbTot = pC + bC
                    var result: StrategySignal? = null
                    if (pbTot >= 3) {
                        val pRate = (pC + 2.0) / (pbTot + 4.0)
                        val bRate = (bC + 2.0) / (pbTot + 4.0)
                        val best = max(pRate, bRate)
                        if (best >= 0.56) {
                            val pick = if (pRate > bRate) BacBoOutcome.P else BacBoOutcome.B
                            result = StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = pick.toSuggestion(),
                                reason = "Sequência [${last.winningTotal} ${sideNamePt(last.outcome)}] seguiu ${sideNamePt(pick)} em ${max(pC, bC)}/$pbTot${if (tC > 0) " (+$tC empates)" else ""}",
                                patternTag = "Sequências 2–12",
                                confidenceScore = clamp(best, 0.56, 0.72)
                            )
                        }
                    }

                    if (result == null) {
                        val withNums = rounds.filter { it.winningTotal != null }.takeLast(6)
                        if (withNums.size >= 4 && last.outcome != BacBoOutcome.T) {
                            val prev = rounds[rounds.size - 2]
                            val prevTot = prev.winningTotal
                            if (prevTot != null && prev.outcome != BacBoOutcome.T && prev.outcome != last.outcome) {
                                val avgNum = withNums.sumOf { it.winningTotal ?: 7 }.toDouble() / withNums.size
                                if (last.winningTotal <= 5 && prevTot >= 8) {
                                    result = StrategySignal(
                                        strategyId = id,
                                        strategyName = name,
                                        active = true,
                                        suggestion = last.outcome.toSuggestion(),
                                        reason = String.format(
                                            Locale.US,
                                            "Queda numérica (%d %s → %d %s, média %.1f) favorece %s",
                                            prevTot, sideNamePt(prev.outcome),
                                            last.winningTotal, sideNamePt(last.outcome),
                                            avgNum, sideNamePt(last.outcome)
                                        ),
                                        patternTag = "Sequências 2–12",
                                        confidenceScore = 0.57
                                    )
                                }
                            }
                        }
                    }

                    result ?: makeInactive(id, name, "Sem transição [Número, Cor] dominante", "Sequências 2–12")
                }
            }
        }
    ),
    StrategyDefinition(
        id = "repetition_2_1",
        name = "Padrões de Repetição (2-1 e 2-2)",
        description = "Identifica ciclos completos de repetição 2-1 (P-P-B-P-P) e blocos duplos 2-2 (P-P-B-B-P-P).",
        activationConditions = "Formação estrutural completa de 4 ou 5 jogadas em ciclo 2-1 / 2-2.",
        evaluate = { rounds, _ ->
            val id = "repetition_2_1"
            val name = "Padrões de Repetição (2-1 e 2-2)"
            if (rounds.size < 4) {
                makeInactive(id, name, "Mínimo 4 rodadas necessárias para ciclo 2-1/2-2", "Padrão 2-1")
            } else {
                val tail5 = if (rounds.size >= 5) rounds.takeLast(5).joinToString("-") { it.outcome.name } else ""
                val tail4 = rounds.takeLast(4).joinToString("-") { it.outcome.name }
                when (tail5) {
                    "B-B-P-B-B" -> StrategySignal(id, name, true, BacBoSuggestion.P, "Ciclo 2-1 (B-B-P-B-B -> fecha com Azul)", "Padrão 2-1", 0.7)
                    "P-P-B-P-P" -> StrategySignal(id, name, true, BacBoSuggestion.B, "Ciclo 2-1 (P-P-B-P-P -> fecha com Vermelho)", "Padrão 2-1", 0.7)
                    "P-P-B-B-P" -> StrategySignal(id, name, true, BacBoSuggestion.P, "Ciclo duplo 2-2 (P-P-B-B-P -> fecha par Azul)", "Padrão 2-1", 0.68)
                    "B-B-P-P-B" -> StrategySignal(id, name, true, BacBoSuggestion.B, "Ciclo duplo 2-2 (B-B-P-P-B -> fecha par Vermelho)", "Padrão 2-1", 0.68)
                    else -> when (tail4) {
                        "P-P-B-B" -> StrategySignal(id, name, true, BacBoSuggestion.P, "Bloco 2-2 (P-P-B-B -> retorno para Azul)", "Padrão 2-1", 0.62)
                        "B-B-P-P" -> StrategySignal(id, name, true, BacBoSuggestion.B, "Bloco 2-2 (B-B-P-P -> retorno para Vermelho)", "Padrão 2-1", 0.62)
                        else -> makeInactive(id, name, "Sem ciclo estrutural 2-1 ou 2-2 completo na cauda", "Padrão 2-1")
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "blocks_ngram",
        name = "Blocos Históricos Repetidos",
        description = "Consulta blocos de 2 a 4 resultados já ocorridos na mesa atual e extrai a continuação dominante.",
        activationConditions = "Bloco da cauda repetido >= 3x no histórico com maioria >= 56%.",
        evaluate = { rounds, _ ->
            val id = "blocks_ngram"
            val name = "Blocos Históricos Repetidos"
            if (rounds.size < 10) {
                makeInactive(id, name, "Mínimo 10 rodadas para validar blocos históricos", "Blocos")
            } else {
                val seq = rounds.map { it.outcome }
                var found: StrategySignal? = null
                for (len in listOf(4, 3, 2)) {
                    val tail = seq.takeLast(len).joinToString("-") { it.name }
                    val counts = mutableMapOf(BacBoOutcome.P to 0, BacBoOutcome.B to 0, BacBoOutcome.T to 0)
                    var matches = 0
                    for (i in 0..(seq.size - len - 1)) {
                        if (seq.subList(i, i + len).joinToString("-") { it.name } == tail) {
                            matches++
                            val nxt = seq[i + len]
                            counts[nxt] = (counts[nxt] ?: 0) + 1
                        }
                    }
                    if (matches >= 3) {
                        val pC = counts.getValue(BacBoOutcome.P)
                        val bC = counts.getValue(BacBoOutcome.B)
                        val tC = counts.getValue(BacBoOutcome.T)
                        val top = when {
                            pC > bC && pC >= tC -> BacBoOutcome.P
                            bC > pC && bC >= tC -> BacBoOutcome.B
                            else -> null
                        }
                        if (top != null) {
                            val conf = counts.getValue(top).toDouble() / matches
                            if (conf >= 0.56) {
                                found = StrategySignal(
                                    strategyId = id,
                                    strategyName = name,
                                    active = true,
                                    suggestion = top.toSuggestion(),
                                    reason = "Bloco $tail repetido ${matches}x (seguiu ${sideNamePt(top)} em ${counts.getValue(top)}/$matches)",
                                    patternTag = "Repetição",
                                    confidenceScore = conf
                                )
                                break
                            }
                        }
                    }
                }
                found ?: makeInactive(id, name, "Nenhum bloco recente com predominância clara", "Blocos")
            }
        }
    ),
    StrategyDefinition(
        id = "markov_transition",
        name = "Matriz de Transição (Ordem 1 & 2)",
        description = "Calcula probabilidades condicionais rigorosas após os últimos 1–2 resultados com suporte mínimo estatístico.",
        activationConditions = "Vantagem condicional >= 18 p.p. (Ordem 1 n>=8) ou >= 22 p.p. (Ordem 2 n>=6).",
        evaluate = { rounds, _ ->
            val id = "markov_transition"
            val name = "Matriz de Transição (Ordem 1 & 2)"
            if (rounds.size < 8) {
                makeInactive(id, name, "Mínimo 8 rodadas para transição Markov", "Alternância")
            } else {
                var result: StrategySignal? = null
                if (rounds.size >= 14) {
                    val p2 = rounds[rounds.size - 2].outcome
                    val p1 = rounds[rounds.size - 1].outcome
                    var pC = 0
                    var bC = 0
                    for (i in 0 until rounds.size - 2) {
                        if (rounds[i].outcome == p2 && rounds[i + 1].outcome == p1) {
                            when (rounds[i + 2].outcome) {
                                BacBoOutcome.P -> pC++
                                BacBoOutcome.B -> bC++
                                BacBoOutcome.T -> Unit
                            }
                        }
                    }
                    val pb2 = pC + bC
                    if (pb2 >= 6) {
                        val pShare2 = pC.toDouble() / pb2
                        val bShare2 = bC.toDouble() / pb2
                        if (abs(pShare2 - bShare2) >= 0.22) {
                            val winner = if (pShare2 > bShare2) BacBoOutcome.P else BacBoOutcome.B
                            result = StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = winner.toSuggestion(),
                                reason = "Transição Ordem-2 após ${p2.name}-${p1.name}: ${sideNamePt(winner)} venceu ${max(pC, bC)}/$pb2",
                                patternTag = "Alternância",
                                confidenceScore = clamp(max(pShare2, bShare2), 0.61, 0.84)
                            )
                        }
                    }
                }

                if (result == null) {
                    val last = rounds.last().outcome
                    var pC = 0
                    var bC = 0
                    for (i in 0 until rounds.size - 1) {
                        if (rounds[i].outcome == last) {
                            when (rounds[i + 1].outcome) {
                                BacBoOutcome.P -> pC++
                                BacBoOutcome.B -> bC++
                                BacBoOutcome.T -> Unit
                            }
                        }
                    }
                    val pbTotal = pC + bC
                    result = if (pbTotal < 8) {
                        makeInactive(id, name, "Amostra de transição insuficiente ($pbTotal/8 mín.)", "Alternância")
                    } else {
                        val pShare = pC.toDouble() / pbTotal
                        val bShare = bC.toDouble() / pbTotal
                        if (abs(pShare - bShare) < 0.18) {
                            makeInactive(id, name, "Transição Azul/Vermelho equilibrada após último resultado", "Alternância")
                        } else {
                            val winner = if (pShare > bShare) BacBoOutcome.P else BacBoOutcome.B
                            StrategySignal(
                                strategyId = id,
                                strategyName = name,
                                active = true,
                                suggestion = winner.toSuggestion(),
                                reason = "Após ${last.name}: ${sideNamePt(winner)} ocorreu ${max(pC, bC)}/$pbTotal vezes",
                                patternTag = "Alternância",
                                confidenceScore = clamp(max(pShare, bShare), 0.6, 0.8)
                            )
                        }
                    }
                }
                result
            }
        }
    ),
    StrategyDefinition(
        id = "adaptive_learned_patterns",
        name = "Aprendizagem Dinâmica por Jogada",
        description = "Descobre e valida em tempo real as micro-regras de 2 e 3 passos com maior taxa Bayesiana de acerto.",
        activationConditions = "Micro-padrão com >= 4 ocorrências e taxa suavizada >= 56%.",
        evaluate = { rounds, _ ->
            val id = "adaptive_learned_patterns"
            val name = "Aprendizagem Dinâmica por Jogada"
            if (rounds.size < 12) {
                makeInactive(id, name, "Mínimo 12 rodadas para aprendizagem dinâmica", "Aprendizagem")
            } else {
                val seq = rounds.map { it.outcome }
                var bestPick: BacBoOutcome? = null
                var bestScore = 0.0
                var bestDesc = ""

                for (len in listOf(3, 2)) {
                    val tail = seq.takeLast(len).joinToString("-") { it.name }
                    var pCount = 0
                    var bCount = 0
                    for (i in 0..(seq.size - len - 1)) {
                        if (seq.subList(i, i + len).joinToString("-") { it.name } == tail) {
                            when (seq[i + len]) {
                                BacBoOutcome.P -> pCount++
                                BacBoOutcome.B -> bCount++
                                BacBoOutcome.T -> Unit
                            }
                        }
                    }
                    val totalPB = pCount + bCount
                    if (totalPB >= 4) {
                        val pBayes = (pCount + 2.0) / (totalPB + 4.0)
                        val bBayes = (bCount + 2.0) / (totalPB + 4.0)
                        val maxB = max(pBayes, bBayes)
                        if (maxB >= 0.56 && maxB > bestScore) {
                            bestScore = maxB
                            bestPick = if (pBayes > bBayes) BacBoOutcome.P else BacBoOutcome.B
                            bestDesc = "Regra aprendida [$tail] → ${sideNamePt(bestPick)} (${max(pCount, bCount)}/$totalPB · ${round(maxB * 100).toInt()}%)"
                        }
                    }
                }

                if (bestPick == null) {
                    makeInactive(id, name, "Nenhuma micro-regra aprendida com vantagem >= 56%", "Aprendizagem")
                } else {
                    StrategySignal(
                        strategyId = id,
                        strategyName = name,
                        active = true,
                        suggestion = bestPick.toSuggestion(),
                        reason = bestDesc,
                        patternTag = "Aprendizagem",
                        confidenceScore = clamp(bestScore, 0.56, 0.85)
                    )
                }
            }
        }
    ),
    StrategyDefinition(
        id = "tie_observer",
        name = "Arcos & Proteção de Empate (Amarelo)",
        description = "Deteta arcos, diagonais, clusters de Empate ou números iguais em cores opostas para ativar proteção de 10% no Empate ou entrada direta.",
        activationConditions = "Geometria de arco/diagonal, cluster recente de Amarelo ou números iguais opostos.",
        evaluate = { rounds, _ ->
            val id = "tie_observer"
            val name = "Arcos & Proteção de Empate (Amarelo)"
            if (rounds.size < 4) {
                makeInactive(id, name, "Amostra mínima de 4 rodadas para geometria de Empate", "Empates")
            } else {
                val geo = detectTieGeometry(rounds)
                if (geo.active && geo.reason != null) {
                    StrategySignal(
                        strategyId = id,
                        strategyName = name,
                        active = true,
                        suggestion = BacBoSuggestion.T,
                        reason = geo.reason,
                        patternTag = "Empates",
                        confidenceScore = 0.6
                    )
                } else if (rounds.size >= 10) {
                    val ties15 = rounds.takeLast(15).count { it.outcome == BacBoOutcome.T }
                    val ties8 = rounds.takeLast(8).count { it.outcome == BacBoOutcome.T }
                    if (ties15 >= 4 || (ties8 >= 2 && ties15 >= 3)) {
                        StrategySignal(
                            strategyId = id,
                            strategyName = name,
                            active = true,
                            suggestion = BacBoSuggestion.T,
                            reason = "Cluster de Amarelo ativo ($ties8/8 e $ties15/15 empates recentes)",
                            patternTag = "Empates",
                            confidenceScore = 0.58
                        )
                    } else {
                        makeInactive(id, name, "Frequência e geometria de Amarelo dentro do padrão", "Empates")
                    }
                } else {
                    makeInactive(id, name, "Frequência e geometria de Amarelo dentro do padrão", "Empates")
                }
            }
        }
    ),
    StrategyDefinition(
        id = "derived_roads_consensus",
        name = "Estradas Derivadas (Olho Grande / Pequena / Barata)",
        description = "Leitura profissional multi-estradas da Big Road: verifica alinhamento entre Big Eye Boy (1), Small Road (2) e Cockroach Pig (3) para filtrar ruído e confirmar ritmo.",
        activationConditions = "Alinhamento 100% Estável ou Contra-Ritmo 1-1 limpo com índice de caos < 72%.",
        evaluate = { rounds, context ->
            val id = "derived_roads_consensus"
            val name = "Estradas Derivadas (Olho Grande / Pequena / Barata)"
            if (rounds.size < 6) {
                makeInactive(id, name, "Mínimo 6 rodadas para formar Big Road e Estradas Derivadas", "Estradas Derivadas")
            } else {
                val derived = context?.derivedRoads ?: analyzeDerivedRoads(rounds)
                val cols = derived.bigRoadColumns
                when {
                    cols.size < 3 || derived.alignment == RoadAlignment.INCOMPLETO ->
                        makeInactive(id, name, "Big Road ainda sem colunas suficientes para estradas derivadas", "Estradas Derivadas")
                    derived.justBrokeLongStreak || derived.choppyIndex >= 0.72 ->
                        makeInactive(id, name, "Filtro anti-caos ativo (caos ${(derived.choppyIndex * 100).toInt()}%) — aguardar estabilização", "Estradas Derivadas")
                    derived.alignment == RoadAlignment.DIVIDIDO ->
                        makeInactive(id, name, "Estradas Derivadas divididas (Olho Grande / Pequena / Barata em conflito)", "Estradas Derivadas")
                    else -> {
                        val lastCol = cols.last()
                        when {
                            derived.alignment == RoadAlignment.TODOS_ESTAVEIS && lastCol.length in 2..4 ->
                                StrategySignal(
                                    strategyId = id,
                                    strategyName = name,
                                    active = true,
                                    suggestion = lastCol.side.toSuggestion(),
                                    reason = "Estradas Derivadas 100% Estáveis (${derived.stabilityPct.toInt()}%) confirmam continuidade na coluna ${sideNamePt(lastCol.side)} (${lastCol.length}x)",
                                    patternTag = "Estradas Derivadas",
                                    confidenceScore = clamp(0.68 + (derived.stabilityPct - 50.0) * 0.003, 0.66, 0.8)
                                )
                            derived.alignment == RoadAlignment.TODOS_ESTAVEIS &&
                                lastCol.length == 1 &&
                                cols.size >= 4 &&
                                cols[cols.size - 2].length >= 2 &&
                                cols[cols.size - 3].length >= 2 ->
                                StrategySignal(
                                    strategyId = id,
                                    strategyName = name,
                                    active = true,
                                    suggestion = lastCol.side.toSuggestion(),
                                    reason = "Estradas Derivadas Estáveis após blocos 2+: continuação em ${sideNamePt(lastCol.side)}",
                                    patternTag = "Estradas Derivadas",
                                    confidenceScore = 0.64
                                )
                            derived.alignment == RoadAlignment.TODOS_CAOTICOS &&
                                derived.choppyIndex < 0.68 &&
                                cols.size >= 3 &&
                                cols.takeLast(3).all { it.length == 1 } -> {
                                val opp = if (lastCol.side == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
                                StrategySignal(
                                    strategyId = id,
                                    strategyName = name,
                                    active = true,
                                    suggestion = opp.toSuggestion(),
                                    reason = "Estradas em Contra-Ritmo alinhado (alternância 1-1 limpa): troca para ${sideNamePt(opp)}",
                                    patternTag = "Estradas Derivadas",
                                    confidenceScore = 0.68
                                )
                            }
                            else -> makeInactive(id, name, "Big Road sem padrão estrutural ativo nas estradas derivadas", "Estradas Derivadas")
                        }
                    }
                }
            }
        }
    ),
    StrategyDefinition(
        id = "mirror_column_symmetry",
        name = "Simetria em Espelho na Big Road",
        description = "Deteta colunas simétricas em espelho (ex: 3-1-3 ou 2-1-2-1-2) na Big Road para prever igualação ou inversão exata de coluna.",
        activationConditions = "Formação de espelho simétrico de 3 ou 5 colunas sem índice de caos alto.",
        evaluate = { rounds, context ->
            val id = "mirror_column_symmetry"
            val name = "Simetria em Espelho na Big Road"
            if (rounds.size < 5) {
                makeInactive(id, name, "Mínimo 5 rodadas para leitura em espelho", "Espelho Big Road")
            } else {
                val derived = context?.derivedRoads ?: analyzeDerivedRoads(rounds)
                if (derived.bigRoadColumns.size < 3 || derived.choppyIndex >= 0.72) {
                    makeInactive(id, name, "Sem simetria em espelho estável na Big Road", "Espelho Big Road")
                } else if (derived.mirrorAction != null && derived.mirrorSuggestedSide != null && derived.mirrorInsight != null) {
                    StrategySignal(
                        strategyId = id,
                        strategyName = name,
                        active = true,
                        suggestion = derived.mirrorSuggestedSide.toSuggestion(),
                        reason = derived.mirrorInsight,
                        patternTag = "Espelho Big Road",
                        confidenceScore = if (derived.mirrorAction == MirrorAction.FLIP) 0.72 else 0.7
                    )
                } else {
                    makeInactive(id, name, "Sem coluna espelho ativa no momento", "Espelho Big Road")
                }
            }
        }
    )
)

data class ConsensusOptions(
    val corteMinimoPct: Int = 64,
    val maxGale: Int = 1,
    val tieProtectionPct: Double = 10.0,
    val persistentMemory: BacBoPersistentMemory? = null,
    val previousSuggestedSide: BacBoSuggestion? = null,
    val calibrationDampingFactor: Double = 1.0,
    val validatedOosSample: Int = 0,
    val validatedOosHitRatePct: Double = 0.0
)

data class ConsensusEvaluation(
    val signals: List<StrategySignal>,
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
    val agreeingNames: List<String>,
    val statusLabel: StrategyStatusLabel,
    val rawConvergencePct: Int? = null,
    val candidateBet: BacBoBetOption? = null
)

private fun buildNumberColorSequenceInsight(
    rounds: List<BacBoRoundRecord>,
    persistentMemory: BacBoPersistentMemory? = null
): String? {
    val recentNums = rounds.filter { it.winningTotal != null }.takeLast(4)
    if (recentNums.isEmpty()) return null

    val seqText = recentNums.joinToString(" → ") { "${it.winningTotal} ${sideNamePt(it.outcome)}" }
    val last = recentNums.last()

    var pNext = 0
    var bNext = 0
    var tNext = 0
    for (i in 0 until rounds.size - 1) {
        if (rounds[i].winningTotal == last.winningTotal && rounds[i].outcome == last.outcome) {
            when (rounds[i + 1].outcome) {
                BacBoOutcome.P -> pNext++
                BacBoOutcome.B -> bNext++
                BacBoOutcome.T -> tNext++
            }
        }
    }
    val mem = if (last.winningTotal != null) {
        persistentMemory?.numberColorTransitions?.get(makeNumberColorKey(last.winningTotal, last.outcome))
    } else null
    if (mem != null) {
        pNext += mem[BacBoOutcome.P] ?: 0
        bNext += mem[BacBoOutcome.B] ?: 0
        tNext += mem[BacBoOutcome.T] ?: 0
    }

    val totalNext = pNext + bNext + tNext
    val histNote = if (totalNext >= 3) {
        " · Pós [${last.winningTotal} ${sideNamePt(last.outcome)}]: Az $pNext / Vm $bNext / Am $tNext"
    } else ""
    return "Sequência [Núm, Cor]: $seqText$histNote"
}

private fun buildDualBetRiskSummary(
    side: BacBoOutcome,
    pSidePct: Double,
    pTiePct: Double,
    tieProtectionPct: Double
): DualBetRiskSummary {
    val betOption = if (side == BacBoOutcome.P) BacBoBetOption.PT else BacBoBetOption.BT
    val tiePct = clamp(if (tieProtectionPct > 0.0) tieProtectionPct else 10.0, 5.0, 30.0)
    val winProbPct = round1(clamp(pSidePct + pTiePct, 45.0, 78.0))
    val lossProbPct = round1(max(0.0, 100.0 - winProbPct))

    val netOnColorWin = round1(100.0 - tiePct)
    val netOnTieCoverMin = round1(-10.0 + tiePct * 4.0)
    val netOnTieCoverMax = round1(-10.0 + tiePct * 88.0)
    val netOnLoss = round1(-(100.0 + tiePct))

    val expectedTieReturn = -10.0 + tiePct * 5.6
    val evUnits = (pSidePct / 100.0) * netOnColorWin +
        (pTiePct / 100.0) * expectedTieReturn +
        (lossProbPct / 100.0) * netOnLoss
    val expectedValuePct = round2((evUnits / (100.0 + tiePct)) * 100.0)

    return DualBetRiskSummary(
        betOption = betOption,
        primaryLabel = if (side == BacBoOutcome.P) "Azul + Amarelo" else "Vermelho + Amarelo",
        winProbPct = winProbPct,
        primaryColorProbPct = round1(pSidePct),
        tieCoverProbPct = round1(pTiePct),
        lossProbPct = lossProbPct,
        netOnColorWin = netOnColorWin,
        netOnTieCoverMin = netOnTieCoverMin,
        netOnTieCoverMax = netOnTieCoverMax,
        netOnLoss = netOnLoss,
        expectedValuePct = expectedValuePct,
        riskSummary = String.format(
            Locale.US,
            "Cobre %.1f%% (%.1f%% cor + %.1f%% empate). Se der Empate, devolve 90%% da cor + %.0f%% × (4× a 88×) = +%.0f%% a +%.0f%% da stake.",
            winProbPct, pSidePct, pTiePct, tiePct, netOnTieCoverMin, netOnTieCoverMax
        )
    )
}

private fun evaluateChessScenarios(
    pPInPct: Double,
    pBInPct: Double,
    pTInPct: Double,
    surfLength: Int,
    surfSide: BacBoOutcome?,
    blockedBySixRule: Boolean,
    tiePaused: Boolean,
    tiePressure: Double,
    tieProtectionPct: Double,
    scoreDiffPB: Double,
    topPB: BacBoOutcome
): List<ChessScenarioBranch> {
    val pP = pPInPct / 100.0
    val pB = pBInPct / 100.0
    val pT = pTInPct / 100.0
    val tieRatio = clamp(if (tieProtectionPct > 0.0) tieProtectionPct else 10.0, 5.0, 30.0) / 100.0

    val branches = mutableListOf<ChessScenarioBranch>()

    if (!blockedBySixRule) {
        for (side in listOf(BacBoOutcome.P, BacBoOutcome.B)) {
            val singleOpt = if (side == BacBoOutcome.P) BacBoBetOption.P else BacBoBetOption.B
            val pWin = if (side == BacBoOutcome.P) pP else pB
            val pLose = if (side == BacBoOutcome.P) pB else pP
            val evSingle = (pWin * 1.0 + pT * -0.1 + pLose * -1.0) * 100.0
            val trapPenalty = when {
                surfSide == side && surfLength >= 5 -> -18.0
                surfSide != null && surfSide != side && surfLength >= 3 -> -8.0
                else -> 0.0
            }
            val edgeBonus = if (side == topPB) min(10.0, scoreDiffPB * 6.0) else -min(8.0, scoreDiffPB * 5.0)
            val lookahead = round1(
                clamp(evSingle * 1.8 + (pWin - 0.4437) * 180.0 + trapPenalty + edgeBonus - (if (tiePaused) 12.0 else 0.0), -40.0, 40.0)
            )
            branches.add(
                ChessScenarioBranch(
                    action = singleOpt,
                    actionLabel = formatBetOptionLabel(singleOpt),
                    winCoverProbPct = round1(pWin * 100.0),
                    expectedValuePct = round2(evSingle),
                    worstCaseImpactPct = -100.0,
                    lookaheadScore = lookahead,
                    note = String.format(
                        Locale.US,
                        "Vitória %s (%.1f%%) · Risco Empate perde 10%% · Cor oposta -100%%",
                        sideNamePt(side), pWin * 100.0
                    )
                )
            )

            val dualAction = if (side == BacBoOutcome.P) BacBoBetOption.PT else BacBoBetOption.BT
            val evDual = ((pWin * (1.0 - tieRatio) + pT * (-0.1 + tieRatio * 5.6) + pLose * -(1.0 + tieRatio)) / (1.0 + tieRatio)) * 100.0
            val dualBonus = when {
                tiePressure >= 0.24 -> 10.0
                pT >= 0.115 -> 7.0
                else -> 3.0
            }
            val dualLookahead = round1(
                clamp(
                    evDual * 1.8 + ((pWin + pT) - 0.5563) * 150.0 + trapPenalty + edgeBonus + dualBonus - (if (tiePaused) 10.0 else 0.0),
                    -40.0,
                    45.0
                )
            )
            branches.add(
                ChessScenarioBranch(
                    action = dualAction,
                    actionLabel = formatBetOptionLabel(dualAction),
                    winCoverProbPct = round1((pWin + pT) * 100.0),
                    expectedValuePct = round2(evDual),
                    worstCaseImpactPct = round(-(1.0 + tieRatio) * 100.0),
                    lookaheadScore = dualLookahead,
                    note = String.format(
                        Locale.US,
                        "Cobre %s + Empate (%.1f%%) · Escudo de empate 4×–88×",
                        sideNamePt(side), (pWin + pT) * 100.0
                    )
                )
            )
        }
    }

    val evTie = (pT * 5.6 - (1.0 - pT) * 1.0) * 100.0
    branches.add(
        ChessScenarioBranch(
            action = BacBoBetOption.T,
            actionLabel = formatBetOptionLabel(BacBoBetOption.T),
            winCoverProbPct = round1(pT * 100.0),
            expectedValuePct = round2(evTie),
            worstCaseImpactPct = -100.0,
            lookaheadScore = round1(clamp(evTie * 0.4 + (pT - 0.1127) * 260.0 - 6.0, -45.0, 25.0)),
            note = String.format(Locale.US, "Empate Seco (%.1f%% real): alta variância, paga 4× a 88×", pT * 100.0)
        )
    )

    branches.add(
        ChessScenarioBranch(
            action = BacBoBetOption.NONE,
            actionLabel = "AGUARDAR (PROTEGER BANCA)",
            winCoverProbPct = 0.0,
            expectedValuePct = 0.0,
            worstCaseImpactPct = 0.0,
            lookaheadScore = when {
                blockedBySixRule -> 35.0
                tiePaused -> 16.0
                else -> 0.0
            },
            note = when {
                blockedBySixRule -> "Bloqueio Surf 6+ ativo: melhor jogada é não entrar."
                tiePaused -> "Pausa pós-Empate: aguardar confirmação do fluxo."
                else -> "Risco zero — preserva banca até cenário com vantagem clara."
            }
        )
    )

    return branches.sortedByDescending { it.lookaheadScore }
}

fun evaluateCurrentConsensus(
    rounds: List<BacBoRoundRecord>,
    strategyWeights: Map<String, Double>? = null,
    options: ConsensusOptions = ConsensusOptions()
): ConsensusEvaluation {
    val corteMinimoPct = options.corteMinimoPct
    val maxGale = options.maxGale
    val tieProtectionPct = options.tieProtectionPct
    val damping = clamp(options.calibrationDampingFactor, 0.55, 1.0)
    val galeAdvice = when (maxGale) {
        0 -> "Tiro Seco (G0)"
        1 -> "Tiro Seco (G0) · Máx G1"
        else -> "G0 · Máx G1/G2"
    }

    val derivedRoads = analyzeDerivedRoads(rounds)
    val context = StrategyEvaluationContext(
        persistentMemory = options.persistentMemory,
        derivedRoads = derivedRoads
    )
    val signals = BACBO_STRATEGIES.map { it.evaluate(rounds, context) }
    val regimeInfo = detectMarketRegime(rounds)
    val tieInfo = computeTiePressure(rounds)
    val surf = analyzeStreaks(rounds).surf
    val seqInsight = buildNumberColorSequenceInsight(rounds, options.persistentMemory)

    val n = rounds.size
    val sampleSufficient = n >= 12
    val uncertaintyPct = round(clamp(1.96 * sqrt(0.25 / max(4, n).toDouble()) * 100.0, 3.0, 24.0)).toInt()

    val priorK = 48.0
    val pObsCount = rounds.count { it.outcome == BacBoOutcome.P }
    val bObsCount = rounds.count { it.outcome == BacBoOutcome.B }
    val tObsCount = rounds.count { it.outcome == BacBoOutcome.T }

    var baseP = (((THEORETICAL_PLAYER_RATE_PCT / 100.0) * priorK + pObsCount) / (priorK + n)) * 100.0
    var baseB = (((THEORETICAL_BANKER_RATE_PCT / 100.0) * priorK + bObsCount) / (priorK + n)) * 100.0
    var baseT = (((THEORETICAL_TIE_RATE_PCT / 100.0) * priorK + tObsCount) / (priorK + n)) * 100.0

    if (n < 5) {
        val emptyGates = listOf(
            EntryGateCheck("amostra_estradas", "Amostra & Estradas (>=10 jogadas)", false, "$n/10 jogadas registadas (mínimo 5 para formações Sniper/Escadinha)"),
            EntryGateCheck("convergencia_estrategias", "Convergência (>=2 estratégias)", false, "Aguardar amostra inicial"),
            EntryGateCheck("estradas_derivadas", "Estradas Derivadas sem Caos", false, "Aguardar formação da Big Road"),
            EntryGateCheck("filtro_surf_empate", "Sem Bloqueio Surf 6+ / Pós-Empate", true, "Sem bloqueio ativo"),
            EntryGateCheck("corte_confianca", "Corte Mínimo >= $corteMinimoPct%", false, "0% vs corte mínimo $corteMinimoPct%"),
            EntryGateCheck("xadrez_valor", "Cenário Xadrez supera Aguardar", false, "Sem vantagem positiva")
        )
        return ConsensusEvaluation(
            signals = signals,
            entryDecision = EntryDecision.NAO_APOSTAR,
            entryGateChecks = emptyGates,
            finalSuggestion = BacBoSuggestion.NONE,
            recommendedBet = BacBoBetOption.NONE,
            recommendedLabel = "NÃO APOSTAR · AGUARDAR",
            tieHedgeActive = false,
            stakeSplitLabel = "Aguardar cenário sólido",
            confidencePct = 0,
            realisticProbPct = 0.0,
            uncertaintyPct = uncertaintyPct,
            sampleSufficient = false,
            corteMinimoPct = corteMinimoPct,
            blockedReason = "Amostra insuficiente ($n/5 jogadas mínimas · mínimo 10 para leitura multi-estradas).",
            flipHandAlert = null,
            galeAdvice = galeAdvice,
            dualBetRisk = null,
            chessScenarios = evaluateChessScenarios(
                THEORETICAL_PLAYER_RATE_PCT, THEORETICAL_BANKER_RATE_PCT, THEORETICAL_TIE_RATE_PCT,
                0, null, false, false, 0.0, tieProtectionPct, 0.0, BacBoOutcome.P
            ),
            numberColorSequenceInsight = seqInsight,
            marketRegime = regimeInfo.regime,
            marketRegimeLabel = regimeInfo.label,
            reasons = listOf("Não apostar: amostra inicial insuficiente ($n jogadas)."),
            activeCount = 0,
            agreeingCount = 0,
            agreeingNames = emptyList(),
            statusLabel = StrategyStatusLabel.DADOS_INSUFICIENTES
        )
    }

    val activeSignals = signals.filter { it.active && it.suggestion != BacBoSuggestion.NONE }
    val votes = mutableMapOf(
        BacBoOutcome.P to mutableListOf<StrategySignal>(),
        BacBoOutcome.B to mutableListOf(),
        BacBoOutcome.T to mutableListOf()
    )
    val weightedScores = mutableMapOf(
        BacBoOutcome.P to 0.0,
        BacBoOutcome.B to 0.0,
        BacBoOutcome.T to 0.0
    )

    for (sig in activeSignals) {
        val out = sig.suggestion.toOutcomeOrNull() ?: continue
        votes.getValue(out).add(sig)
        var w = strategyWeights?.get(sig.strategyId) ?: 1.0

        if (regimeInfo.regime == MarketRegime.SURF_TENDENCIA && sig.strategyId == "surf_mesma_cor") {
            w *= 1.3
        } else if (regimeInfo.regime == MarketRegime.ALTERNANCIA && sig.strategyId == "alternation_pingpong") {
            w *= 1.2
        } else if (regimeInfo.regime == MarketRegime.BLOCOS_REPETICAO &&
            (sig.strategyId == "sniper_2x2x2" || sig.strategyId == "repetition_2_1")
        ) {
            w *= 1.2
        }
        weightedScores[out] = weightedScores.getValue(out) + sig.confidenceScore * w
    }

    val rankedPB = listOf(BacBoOutcome.P, BacBoOutcome.B).sortedWith(
        compareByDescending<BacBoOutcome> { weightedScores.getValue(it) }
            .thenByDescending { votes.getValue(it).size }
    )
    val topPB = rankedPB[0]
    val otherPB = rankedPB[1]
    val scoreDiffPB = weightedScores.getValue(topPB) - weightedScores.getValue(otherPB)

    val pbShift = clamp(scoreDiffPB * 2.2 * damping, 0.0, if (n >= 30) 7.5 else if (n >= 12) 4.5 else 2.0)
    if (topPB == BacBoOutcome.P) {
        baseP += pbShift
        baseB -= pbShift * 0.9
        baseT -= pbShift * 0.1
    } else if (scoreDiffPB > 0.1) {
        baseB += pbShift
        baseP -= pbShift * 0.9
        baseT -= pbShift * 0.1
    }
    val tieShift = clamp((tieInfo.pressure - 0.25) * 7.5 * damping, -1.5, 5.5)
    baseT = clamp(baseT + tieShift, 7.5, 22.0)
    val pbNorm = 100.0 - baseT
    val pbRawSum = baseP + baseB
    baseP = (baseP / max(1.0, pbRawSum)) * pbNorm
    baseB = (baseB / max(1.0, pbRawSum)) * pbNorm

    val scenarios = evaluateChessScenarios(
        baseP, baseB, baseT,
        surf.length, surf.side, surf.blockedBySixRule, surf.tiePaused,
        tieInfo.pressure, tieProtectionPct, scoreDiffPB, topPB
    )

    val strongValidatedOos =
        n >= 30 &&
            options.validatedOosSample >= 12 &&
            options.validatedOosHitRatePct >= 68.0

    fun computeHonestProbPct(bet: BacBoBetOption): Double = when (bet) {
        BacBoBetOption.NONE -> 0.0
        BacBoBetOption.T -> round1(clamp(baseT, 8.0, 22.0))
        BacBoBetOption.P -> {
            val cap = if (strongValidatedOos) 72.0 else if (n >= 12) 59.0 else 48.5
            round1(clamp(baseP, 38.0, cap))
        }
        BacBoBetOption.B -> {
            val cap = if (strongValidatedOos) 72.0 else if (n >= 12) 59.0 else 48.5
            round1(clamp(baseB, 38.0, cap))
        }
        BacBoBetOption.PT -> {
            val cap = if (strongValidatedOos) 74.0 else if (n >= 12) 66.0 else 59.5
            round1(clamp(baseP + baseT, 48.0, cap))
        }
        BacBoBetOption.BT -> {
            val cap = if (strongValidatedOos) 74.0 else if (n >= 12) 66.0 else 59.5
            round1(clamp(baseB + baseT, 48.0, cap))
        }
    }

    var candidateSide: BacBoSuggestion = BacBoSuggestion.NONE
    var candidateWinners: List<StrategySignal> = emptyList()
    var rawConvergence = 0.0

    val tVotes = votes.getValue(BacBoOutcome.T)
    val topPbVotes = votes.getValue(topPB)
    val otherPbVotes = votes.getValue(otherPB)

    if (tVotes.isNotEmpty() && tieInfo.pressure >= 0.72 && scoreDiffPB < 0.45) {
        candidateSide = BacBoSuggestion.T
        candidateWinners = tVotes
        rawConvergence = 58.0 + tieInfo.pressure * 18.0
    } else if (topPbVotes.isNotEmpty()) {
        candidateSide = topPB.toSuggestion()
        candidateWinners = topPbVotes
        val avgSigConf = candidateWinners.sumOf { it.confidenceScore } / max(1, candidateWinners.size)
        rawConvergence = avgSigConf * 70.0 + min(15.0, scoreDiffPB * 8.5) + min(10.0, candidateWinners.size * 3.5)
    }

    val roundedConf = round(clamp(rawConvergence, 0.0, 88.0)).toInt()
    val hasExactFormation2Plus =
        candidateWinners.size >= 2 &&
            candidateWinners.any { it.strategyId == "sniper_2x2x2" || it.strategyId == "escadinha_3_2_1" }

    val noneBranch = scenarios.firstOrNull { it.action == BacBoBetOption.NONE }
    val noneScore = noneBranch?.lookaheadScore ?: 0.0

    val bestChessBranch: ChessScenarioBranch? = when (candidateSide) {
        BacBoSuggestion.T -> scenarios.firstOrNull { it.action == BacBoBetOption.T }
        BacBoSuggestion.P -> scenarios.filter { it.action == BacBoBetOption.P || it.action == BacBoBetOption.PT }
            .maxByOrNull { it.lookaheadScore }
        BacBoSuggestion.B -> scenarios.filter { it.action == BacBoBetOption.B || it.action == BacBoBetOption.BT }
            .maxByOrNull { it.lookaheadScore }
        BacBoSuggestion.NONE -> null
    }

    val gateSamplePassed =
        (n >= 10 && derivedRoads.bigRoadColumns.size >= 4) ||
            (n >= 5 && hasExactFormation2Plus)
    val gateConvergencePassed = if (candidateSide == BacBoSuggestion.T) {
        tVotes.isNotEmpty() && tieInfo.pressure >= 0.72 && scoreDiffPB < 0.45
    } else {
        (candidateSide == BacBoSuggestion.P || candidateSide == BacBoSuggestion.B) &&
            candidateWinners.size >= 2 &&
            scoreDiffPB >= 0.85 &&
            weightedScores.getValue(otherPB) <= weightedScores.getValue(topPB) * 0.45
    }
    val gateDerivedRoadsPassed =
        derivedRoads.choppyIndex < 0.72 &&
            !(derivedRoads.alignment == RoadAlignment.DIVIDIDO && candidateWinners.size < 3)
    val gateSurfTiePassed =
        !surf.blockedBySixRule &&
            !(candidateSide != BacBoSuggestion.T && surf.tiePaused) &&
            !derivedRoads.justBrokeLongStreak
    val gateCutPassed = candidateSide != BacBoSuggestion.NONE && roundedConf >= corteMinimoPct
    val gateChessPassed = bestChessBranch != null &&
        bestChessBranch.lookaheadScore > 0.0 &&
        bestChessBranch.lookaheadScore > noneScore

    val entryGateChecks = listOf(
        EntryGateCheck(
            id = "amostra_estradas",
            label = "Amostra & Estradas (>=10 jogadas)",
            passed = gateSamplePassed,
            detail = "$n jogadas · ${derivedRoads.bigRoadColumns.size} colunas Big Road"
        ),
        EntryGateCheck(
            id = "convergencia_estrategias",
            label = "Convergência (>=2 estratégias)",
            passed = gateConvergencePassed,
            detail = if (candidateSide == BacBoSuggestion.T) {
                "Pressão Empate ${(tieInfo.pressure * 100).toInt()}% (${tVotes.size} sinal)"
            } else {
                String.format(
                    Locale.US,
                    "%d a favor (%s) vs %d contra · dif %.2f",
                    candidateWinners.size, sideNamePt(topPB), otherPbVotes.size, scoreDiffPB
                )
            }
        ),
        EntryGateCheck(
            id = "estradas_derivadas",
            label = "Estradas Derivadas sem Caos",
            passed = gateDerivedRoadsPassed,
            detail = "${derivedRoads.alignment.name.replace('_', ' ')} · caos ${(derivedRoads.choppyIndex * 100).toInt()}%"
        ),
        EntryGateCheck(
            id = "filtro_surf_empate",
            label = "Sem Bloqueio Surf 6+ / Pós-Empate",
            passed = gateSurfTiePassed,
            detail = when {
                surf.blockedBySixRule -> surf.summary
                surf.tiePaused -> "Pausa obrigatória pós-Empate no Surf"
                derivedRoads.justBrokeLongStreak -> "Disrupção imediata pós-sequência longa (5+)"
                else -> "Fluxo limpo sem bloqueios"
            }
        ),
        EntryGateCheck(
            id = "corte_confianca",
            label = "Corte Mínimo >= $corteMinimoPct%",
            passed = gateCutPassed,
            detail = "$roundedConf% vs corte mínimo $corteMinimoPct%"
        ),
        EntryGateCheck(
            id = "xadrez_valor",
            label = "Cenário Xadrez supera Aguardar",
            passed = gateChessPassed,
            detail = if (bestChessBranch != null) {
                val bSign = if (bestChessBranch.lookaheadScore >= 0.0) "+" else ""
                val nSign = if (noneScore >= 0.0) "+" else ""
                String.format(
                    Locale.US,
                    "%s: %s%.1f vs Aguardar %s%.1f",
                    bestChessBranch.actionLabel, bSign, bestChessBranch.lookaheadScore, nSign, noneScore
                )
            } else {
                "Sem cenário com vantagem sobre Aguardar"
            }
        )
    )

    val allGatesPassed = entryGateChecks.all { it.passed } && candidateSide != BacBoSuggestion.NONE

    val hasOppositeColorNumberAlertPre = candidateWinners.any { it.strategyId == "opposite_color_equal_numbers" }
    val candidateBetForSim: BacBoBetOption = when (candidateSide) {
        BacBoSuggestion.T -> BacBoBetOption.T
        BacBoSuggestion.P, BacBoSuggestion.B -> {
            val sideEnum = if (candidateSide == BacBoSuggestion.P) BacBoOutcome.P else BacBoOutcome.B
            val singleOpt = if (sideEnum == BacBoOutcome.P) BacBoBetOption.P else BacBoBetOption.B
            val dualOpt = if (sideEnum == BacBoOutcome.P) BacBoBetOption.PT else BacBoBetOption.BT
            val pSideSim = if (sideEnum == BacBoOutcome.P) baseP else baseB
            val singleBr = scenarios.firstOrNull { it.action == singleOpt }
            val dualBr = scenarios.firstOrNull { it.action == dualOpt }
            val chessPrefersDualSim = dualBr != null && singleBr != null && dualBr.lookaheadScore >= singleBr.lookaheadScore
            val shouldHedgeSim =
                tieInfo.pressure >= 0.24 ||
                    tieInfo.roundsSinceLastTie >= 8 ||
                    tieInfo.tiesLast10 >= 1 ||
                    tVotes.isNotEmpty() ||
                    hasOppositeColorNumberAlertPre ||
                    (chessPrefersDualSim && pSideSim < 51.5)
            if (shouldHedgeSim) dualOpt else singleOpt
        }
        BacBoSuggestion.NONE -> BacBoBetOption.NONE
    }

    if (!allGatesPassed) {
        val failedGates = entryGateChecks.filter { !it.passed }
        val statusLabel = when {
            surf.blockedBySixRule -> StrategyStatusLabel.BLOQUEADO_SURF_6_MAIS
            !gateSamplePassed -> StrategyStatusLabel.DADOS_INSUFICIENTES
            votes.getValue(BacBoOutcome.P).size >= 2 && votes.getValue(BacBoOutcome.B).size >= 2 && scoreDiffPB < 0.85 ->
                StrategyStatusLabel.SINAIS_CONTRADITORIOS
            gateSamplePassed && gateConvergencePassed && gateDerivedRoadsPassed && gateSurfTiePassed && !gateCutPassed ->
                StrategyStatusLabel.CORTE_ABAIXO_DO_MINIMO
            else -> StrategyStatusLabel.NAO_APOSTAR_AGUARDAR
        }

        val blockSummary = failedGates.joinToString(" · ") { "${it.label} (${it.detail})" }
        val waitReasons = listOf(
            "NÃO APOSTAR: ${failedGates.size} critério(s) falharam — $blockSummary.",
            derivedRoads.summary
        )

        return ConsensusEvaluation(
            signals = signals,
            entryDecision = EntryDecision.NAO_APOSTAR,
            entryGateChecks = entryGateChecks,
            finalSuggestion = BacBoSuggestion.NONE,
            recommendedBet = BacBoBetOption.NONE,
            recommendedLabel = if (statusLabel == StrategyStatusLabel.BLOQUEADO_SURF_6_MAIS) {
                "BLOQUEADO (SURF 6+)"
            } else {
                "NÃO APOSTAR · AGUARDAR"
            },
            tieHedgeActive = false,
            stakeSplitLabel = if (statusLabel == StrategyStatusLabel.CORTE_ABAIXO_DO_MINIMO) {
                "Abaixo do corte ($roundedConf% < $corteMinimoPct%)"
            } else {
                "Aguardar melhor cenário"
            },
            confidencePct = min(roundedConf, max(0, corteMinimoPct - 1)),
            realisticProbPct = 0.0,
            uncertaintyPct = uncertaintyPct,
            sampleSufficient = sampleSufficient,
            corteMinimoPct = corteMinimoPct,
            blockedReason = blockSummary,
            flipHandAlert = null,
            galeAdvice = galeAdvice,
            dualBetRisk = null,
            chessScenarios = scenarios,
            numberColorSequenceInsight = seqInsight,
            marketRegime = regimeInfo.regime,
            marketRegimeLabel = regimeInfo.label,
            reasons = waitReasons,
            activeCount = activeSignals.size,
            agreeingCount = 0,
            agreeingNames = emptyList(),
            statusLabel = statusLabel,
            rawConvergencePct = roundedConf,
            candidateBet = candidateBetForSim
        )
    }

    var flipHandAlert: String? = null
    val prevSug = options.previousSuggestedSide
    if (
        prevSug != null &&
        (prevSug == BacBoSuggestion.P || prevSug == BacBoSuggestion.B) &&
        (candidateSide == BacBoSuggestion.P || candidateSide == BacBoSuggestion.B) &&
        prevSug != candidateSide
    ) {
        val prevOut = prevSug.toOutcomeOrNull()!!
        val candOut = candidateSide.toOutcomeOrNull()!!
        flipHandAlert = "Virar a mão: leitura inverteu de ${sideNamePt(prevOut)} para ${sideNamePt(candOut)} (convergência $roundedConf%)"
    }

    if (candidateSide == BacBoSuggestion.T) {
        val honestTieProb = computeHonestProbPct(BacBoBetOption.T)
        return ConsensusEvaluation(
            signals = signals,
            entryDecision = EntryDecision.PODES_APOSTAR,
            entryGateChecks = entryGateChecks,
            finalSuggestion = BacBoSuggestion.T,
            recommendedBet = BacBoBetOption.T,
            recommendedLabel = formatBetOptionLabel(BacBoBetOption.T),
            tieHedgeActive = false,
            stakeSplitLabel = "Entrada Seca no Amarelo (Empate)",
            confidencePct = round(clamp(rawConvergence, corteMinimoPct.toDouble(), 78.0)).toInt(),
            realisticProbPct = honestTieProb,
            uncertaintyPct = uncertaintyPct,
            sampleSufficient = sampleSufficient,
            corteMinimoPct = corteMinimoPct,
            blockedReason = null,
            flipHandAlert = flipHandAlert,
            galeAdvice = galeAdvice,
            dualBetRisk = null,
            chessScenarios = scenarios,
            numberColorSequenceInsight = seqInsight,
            marketRegime = regimeInfo.regime,
            marketRegimeLabel = regimeInfo.label,
            reasons = candidateWinners.map { it.reason } + listOf(
                String.format(
                    Locale.US,
                    "Probabilidade realista de Empate: %.1f%% ± %d%% (alta variância, multiplicador 4× a 88×).",
                    honestTieProb, uncertaintyPct
                )
            ),
            activeCount = activeSignals.size,
            agreeingCount = candidateWinners.size,
            agreeingNames = candidateWinners.map { it.strategyName },
            statusLabel = StrategyStatusLabel.PODES_APOSTAR,
            rawConvergencePct = roundedConf,
            candidateBet = BacBoBetOption.T
        )
    }

    val primary = if (candidateSide == BacBoSuggestion.P) BacBoOutcome.P else BacBoOutcome.B
    val hasOppositeColorNumberAlert = candidateWinners.any { it.strategyId == "opposite_color_equal_numbers" }
    val singleProb = if (primary == BacBoOutcome.P) baseP else baseB
    val singleOpt = if (primary == BacBoOutcome.P) BacBoBetOption.P else BacBoBetOption.B
    val dualBetCandidate = if (primary == BacBoOutcome.P) BacBoBetOption.PT else BacBoBetOption.BT
    val singleBranch = scenarios.firstOrNull { it.action == singleOpt }
    val dualBranch = scenarios.firstOrNull { it.action == dualBetCandidate }
    val chessPrefersDual = dualBranch != null && singleBranch != null && dualBranch.lookaheadScore >= singleBranch.lookaheadScore

    val shouldHedgeTie =
        tieInfo.pressure >= 0.24 ||
            tieInfo.roundsSinceLastTie >= 8 ||
            tieInfo.tiesLast10 >= 1 ||
            tVotes.isNotEmpty() ||
            hasOppositeColorNumberAlert ||
            (chessPrefersDual && singleProb < 51.5)

    val recommendedBet = if (shouldHedgeTie) dualBetCandidate else singleOpt
    val realisticProbPct = computeHonestProbPct(recommendedBet)
    val dualBetRisk = if (shouldHedgeTie) {
        buildDualBetRiskSummary(primary, singleProb, baseT, tieProtectionPct)
    } else null

    val finalReasons = mutableListOf<String>()
    candidateWinners.take(4).forEach { finalReasons.add(it.reason) }
    finalReasons.add(derivedRoads.summary)
    if (!sampleSufficient) {
        finalReasons.add("Aviso estatístico: $n jogadas na mesa (mínimo 12 para leitura estável); probabilidade ancorada no padrão teórico dos dados.")
    }
    if (shouldHedgeTie && dualBetRisk != null) {
        val trigger = if (tieInfo.reason != null) {
            "Gatilho Empate: ${tieInfo.reason}."
        } else {
            "Protege 90% da cor + 4× a 88× em caso de Empate."
        }
        finalReasons.add(
            String.format(
                Locale.US,
                "Aposta Dupla recomendada (%s): probabilidade combinada realista %.1f%% (±%d%%). %s",
                dualBetRisk.primaryLabel, realisticProbPct, uncertaintyPct, trigger
            )
        )
    }

    return ConsensusEvaluation(
        signals = signals,
        entryDecision = EntryDecision.PODES_APOSTAR,
        entryGateChecks = entryGateChecks,
        finalSuggestion = primary.toSuggestion(),
        recommendedBet = recommendedBet,
        recommendedLabel = formatBetOptionLabel(recommendedBet),
        tieHedgeActive = shouldHedgeTie,
        stakeSplitLabel = if (shouldHedgeTie) {
            "Dupla: Cor ${sideNamePt(primary)} + ${tieProtectionPct.toInt()}% Empate"
        } else {
            String.format(Locale.US, "Cor %s (%.1f%% est.)", sideNamePt(primary), realisticProbPct)
        },
        confidencePct = roundedConf,
        realisticProbPct = realisticProbPct,
        uncertaintyPct = uncertaintyPct,
        sampleSufficient = sampleSufficient,
        corteMinimoPct = corteMinimoPct,
        blockedReason = null,
        flipHandAlert = flipHandAlert,
        galeAdvice = galeAdvice,
        dualBetRisk = dualBetRisk,
        chessScenarios = scenarios,
        numberColorSequenceInsight = seqInsight,
        marketRegime = regimeInfo.regime,
        marketRegimeLabel = regimeInfo.label,
        reasons = finalReasons,
        activeCount = activeSignals.size,
        agreeingCount = candidateWinners.size,
        agreeingNames = candidateWinners.map { it.strategyName },
        statusLabel = StrategyStatusLabel.PODES_APOSTAR,
        rawConvergencePct = roundedConf,
        candidateBet = recommendedBet
    )
}

data class StrategyEngineDetailedResult(
    val report: StrategyEngineReport,
    val roundEvaluations: List<ConsensusEvaluation?>,
    val calibrationDampingFactor: Double
)

fun runStrategyEngine(
    rounds: List<BacBoRoundRecord>,
    options: ConsensusOptions = ConsensusOptions()
): StrategyEngineReport = runStrategyEngineDetailed(rounds, options).report

fun runStrategyEngineDetailed(
    rounds: List<BacBoRoundRecord>,
    options: ConsensusOptions = ConsensusOptions()
): StrategyEngineDetailedResult {
    data class MutablePerf(
        var hits: Int = 0,
        var misses: Int = 0,
        val priorHits: Double,
        val priorMisses: Double,
        val recent50Results: ArrayDeque<Boolean> = ArrayDeque(),
        val recent25Results: ArrayDeque<Boolean> = ArrayDeque(),
        val seqWinMap: MutableMap<String, Pair<Int, Int>> = mutableMapOf(),
        var adaptiveWeight: Double
    )

    val perfMap = LinkedHashMap<String, MutablePerf>()
    for (s in BACBO_STRATEGIES) {
        val memHist = options.persistentMemory?.strategyHistory?.get(s.id)
        val rawHits = memHist?.hits ?: 0
        val rawMisses = memHist?.misses ?: 0
        val priorTotal = rawHits + rawMisses
        val scale = if (priorTotal > 12) 12.0 / priorTotal else 1.0
        val priorHits = rawHits * scale
        val priorMisses = rawMisses * scale
        val initRate = (priorHits + 3.0 * 0.45) / (priorHits + priorMisses + 3.0)
        perfMap[s.id] = MutablePerf(
            priorHits = priorHits,
            priorMisses = priorMisses,
            adaptiveWeight = round2(clamp(0.35 + (initRate - 0.42) * 3.0, 0.4, 2.0))
        )
    }

    var predSum = 0.0
    var actualHitSum = 0.0
    var liveEvalCnt = 0
    for (r in rounds) {
        val pred = r.predictionBefore
        if (r.source != "import" && pred != null) {
            val b = if (pred.recommendedBet != BacBoBetOption.NONE) pred.recommendedBet else when (pred.suggestion) {
                BacBoSuggestion.P -> BacBoBetOption.P
                BacBoSuggestion.B -> BacBoBetOption.B
                BacBoSuggestion.T -> BacBoBetOption.T
                BacBoSuggestion.NONE -> BacBoBetOption.NONE
            }
            if (b != BacBoBetOption.NONE) {
                val p = (if (pred.realisticProbPct > 0.0) pred.realisticProbPct else pred.confidencePct.toDouble()) / 100.0
                val hit = if (didBetOptionHit(b, r.outcome)) 1.0 else 0.0
                predSum += p
                actualHitSum += hit
                liveEvalCnt++
            }
        }
    }
    var calibrationDampingFactor = 1.0
    if (liveEvalCnt >= 5) {
        val gap = (predSum / liveEvalCnt) - (actualHitSum / liveEvalCnt)
        if (gap > 0.04) {
            calibrationDampingFactor = round2(clamp(1.0 - gap * 1.4, 0.55, 1.0))
        }
    }

    fun currentWeights(): Map<String, Double> = perfMap.mapValues { it.value.adaptiveWeight }

    val n = rounds.size
    val roundEvaluations = MutableList<ConsensusEvaluation?>(n) { null }
    val startIdx = max(0, n - 120)
    var prevSuggested: BacBoSuggestion? = null

    for (i in startIdx until n) {
        val windowStart = max(0, i - 90)
        val prefix = rounds.subList(windowStart, i)
        val weights = currentWeights()
        val consensus = evaluateCurrentConsensus(
            prefix,
            weights,
            options.copy(
                calibrationDampingFactor = calibrationDampingFactor,
                previousSuggestedSide = prevSuggested
            )
        )
        roundEvaluations[i] = consensus
        if (consensus.finalSuggestion == BacBoSuggestion.P || consensus.finalSuggestion == BacBoSuggestion.B) {
            prevSuggested = consensus.finalSuggestion
        }

        if (prefix.size < 3) continue

        val actual = rounds[i].outcome
        val seqKey = prefix.takeLast(min(3, prefix.size)).joinToString("-") { it.outcome.name }

        for (sig in consensus.signals) {
            if (!sig.active || sig.suggestion == BacBoSuggestion.NONE) continue
            val entry = perfMap.getValue(sig.strategyId)
            val isHit = sig.suggestion.toOutcomeOrNull() == actual
            if (isHit) entry.hits++ else entry.misses++

            entry.recent50Results.addLast(isHit)
            if (entry.recent50Results.size > 50) entry.recent50Results.removeFirst()

            entry.recent25Results.addLast(isHit)
            if (entry.recent25Results.size > 25) entry.recent25Results.removeFirst()

            val prevPair = entry.seqWinMap[seqKey] ?: (0 to 0)
            entry.seqWinMap[seqKey] = if (isHit) (prevPair.first + 1 to prevPair.second) else (prevPair.first to prevPair.second + 1)

            val totalEff = entry.hits + entry.misses + entry.priorHits + entry.priorMisses
            val effHits = entry.hits + entry.priorHits
            val bayesianRate = (effHits + 3.0 * 0.45) / (totalEff + 3.0)
            val r25Hits = entry.recent25Results.count { it }
            val recentRate = if (entry.recent25Results.size >= 4) {
                r25Hits.toDouble() / entry.recent25Results.size
            } else {
                bayesianRate
            }
            val blended = bayesianRate * 0.45 + recentRate * 0.55
            entry.adaptiveWeight = round2(clamp(0.35 + (blended - 0.42) * 3.0, 0.25, 2.2))
        }
    }

    var oosSample = 0
    var oosHits = 0
    val oosStart = max(startIdx, (n * 0.7).toInt())
    for (i in oosStart until n) {
        val ev = roundEvaluations[i]
        if (ev != null && ev.recommendedBet != BacBoBetOption.NONE) {
            oosSample++
            if (didBetOptionHit(ev.recommendedBet, rounds[i].outcome)) oosHits++
        }
    }
    val oosRatePct = if (oosSample > 0) (oosHits.toDouble() / oosSample) * 100.0 else 0.0

    val finalWeights = currentWeights()
    val current = evaluateCurrentConsensus(
        rounds.subList(max(0, n - 180), n),
        finalWeights,
        options.copy(
            calibrationDampingFactor = calibrationDampingFactor,
            validatedOosSample = oosSample,
            validatedOosHitRatePct = oosRatePct,
            previousSuggestedSide = prevSuggested
        )
    )
    val currentSigMap = current.signals.associateBy { it.strategyId }

    val strategies = BACBO_STRATEGIES.map { s ->
        val entry = perfMap.getValue(s.id)
        val total = entry.hits + entry.misses
        val rate = if (total > 0) (entry.hits.toDouble() / total) * 100.0 else 0.0
        val last50Hits = entry.recent50Results.count { it }
        val last50Samples = entry.recent50Results.size
        val last50Rate = if (last50Samples > 0) (last50Hits.toDouble() / last50Samples) * 100.0 else 0.0

        val r25Hits = entry.recent25Results.count { it }
        val r25Samples = entry.recent25Results.size
        val r25Rate = if (r25Samples > 0) (r25Hits.toDouble() / r25Samples) * 100.0 else 0.0

        data class SeqPerf(val seq: String, val total: Int, val rate: Double, val wins: Int, val losses: Int)
        val seqEntries = entry.seqWinMap.map { (seq, counts) ->
            val t = counts.first + counts.second
            SeqPerf(seq, t, counts.first.toDouble() / max(1, t), counts.first, counts.second)
        }

        val bestSequences = seqEntries
            .filter { it.total >= 2 && it.wins > it.losses }
            .sortedWith(compareByDescending<SeqPerf> { it.rate }.thenByDescending { it.total })
            .take(3)
            .map { "${it.seq} (${it.wins}/${it.total})" }

        val worstSequences = seqEntries
            .filter { it.total >= 2 && it.losses > it.wins }
            .sortedWith(compareBy<SeqPerf> { it.rate }.thenByDescending { it.total })
            .take(3)
            .map { "${it.seq} (${it.wins}/${it.total})" }

        StrategyPerformance(
            id = s.id,
            name = s.name,
            description = s.description,
            activationConditions = s.activationConditions,
            suggestionsCount = total,
            hits = entry.hits,
            misses = entry.misses,
            hitRatePct = rate,
            last50HitRatePct = last50Rate,
            last50Samples = last50Samples,
            recent25HitRatePct = r25Rate,
            recent25Samples = r25Samples,
            adaptiveWeight = entry.adaptiveWeight,
            bestSequences = bestSequences,
            worstSequences = worstSequences,
            currentSignal = currentSigMap[s.id] ?: makeInactive(s.id, s.name, "Inativa")
        )
    }

    val qualifiedBest = strategies
        .filter { it.suggestionsCount >= 4 }
        .sortedWith(
            compareByDescending<StrategyPerformance> { it.adaptiveWeight }
                .thenByDescending { it.hitRatePct }
                .thenByDescending { it.suggestionsCount }
        )
        .firstOrNull()

    return StrategyEngineDetailedResult(
        report = StrategyEngineReport(
            strategies = strategies,
            entryDecision = current.entryDecision,
            entryGateChecks = current.entryGateChecks,
            finalSuggestion = current.finalSuggestion,
            recommendedBet = current.recommendedBet,
            recommendedLabel = current.recommendedLabel,
            tieHedgeActive = current.tieHedgeActive,
            stakeSplitLabel = current.stakeSplitLabel,
            confidencePct = current.confidencePct,
            realisticProbPct = current.realisticProbPct,
            uncertaintyPct = current.uncertaintyPct,
            sampleSufficient = current.sampleSufficient,
            corteMinimoPct = current.corteMinimoPct,
            blockedReason = current.blockedReason,
            flipHandAlert = current.flipHandAlert,
            galeAdvice = current.galeAdvice,
            dualBetRisk = current.dualBetRisk,
            chessScenarios = current.chessScenarios,
            numberColorSequenceInsight = current.numberColorSequenceInsight,
            marketRegime = current.marketRegime,
            marketRegimeLabel = current.marketRegimeLabel,
            reasons = current.reasons,
            activeCount = current.activeCount,
            agreeingCount = current.agreeingCount,
            totalStrategies = BACBO_STRATEGIES.size,
            agreeingNames = current.agreeingNames,
            bestStrategyName = qualifiedBest?.name,
            statusLabel = current.statusLabel
        ),
        roundEvaluations = roundEvaluations,
        calibrationDampingFactor = calibrationDampingFactor
    )
}
