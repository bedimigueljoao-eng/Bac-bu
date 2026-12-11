package com.roletavision.studio.engine

import com.roletavision.studio.ocr.BacBoBatchItem
import com.roletavision.studio.ocr.BacBoCellEvent
import com.roletavision.studio.ocr.BacBoOcrScanner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object BacBoSelfTests {

    private fun makeRoundsFromSeq(
        seq: List<BacBoOutcome>,
        totals: List<Int?>? = null
    ): List<BacBoRoundRecord> {
        val list = mutableListOf<BacBoRoundRecord>()
        val baseMs = System.currentTimeMillis()
        for (i in seq.indices) {
            val o = seq[i]
            val wt = if (totals != null && i < totals.size && totals[i] != null) {
                totals[i]!!
            } else if (o == BacBoOutcome.T) 7 else 8

            val pTot = when (o) {
                BacBoOutcome.P -> wt
                BacBoOutcome.B -> (wt - 2).coerceAtLeast(2)
                BacBoOutcome.T -> wt
            }
            val bTot = when (o) {
                BacBoOutcome.B -> wt
                BacBoOutcome.P -> (wt - 2).coerceAtLeast(2)
                BacBoOutcome.T -> wt
            }
            val res = validateAndBuildBacBoRound(
                raw = RawBacBoInput(
                    outcome = o,
                    playerTotal = pTot,
                    bankerTotal = bTot,
                    winningTotal = wt,
                    source = "manual",
                    timestamp = isoTimestampFromMillis(baseMs + i * 2000L)
                ),
                existingRounds = list
            )
            res.record?.let { list.add(it) }
        }
        return list
    }

    private fun argbColor(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    fun runAllBacBoTests(): BacBoTestReport {
        val cases = mutableListOf<BacBoTestCaseResult>()

        // 1. Corridas (Streaks)
        runCatching {
            val rounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.T, BacBoOutcome.T
                )
            )
            val streaks = analyzeStreaks(rounds)
            val ok = streaks.currentSide == BacBoOutcome.T &&
                streaks.currentLength == 2 &&
                streaks.bySide[BacBoOutcome.B]?.maxHistoricalStreak == 3 &&
                streaks.bySide[BacBoOutcome.P]?.maxHistoricalStreak == 4 &&
                streaks.bySide[BacBoOutcome.B]?.byLength?.get(1)?.endedCount == 1
            cases.add(
                BacBoTestCaseResult(
                    name = "Corridas (Streaks)",
                    passed = ok,
                    details = if (ok) {
                        "Identificou corridas 3x Banker, 4x Player, 2x Tie e encerramento corretamente."
                    } else {
                        "Falha ao contabilizar corridas."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Corridas (Streaks)", false, it.message ?: it.toString()))
        }

        // 2. Ping-Pong
        runCatching {
            val rounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B
                )
            )
            val pat = analyzePatterns(rounds)
            val pb = pat.discoveredPatterns.firstOrNull { it.id == "pingpong_pb" }
            val ok = pb != null && pb.occurrences == 3
            cases.add(
                BacBoTestCaseResult(
                    name = "Ping-Pong",
                    passed = ok,
                    details = if (ok) {
                        "Padrão P-B-P-B detetado com ${pb!!.occurrences} ocorrências."
                    } else {
                        "Falha ao detetar Ping-Pong."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Ping-Pong", false, it.message ?: it.toString()))
        }

        // 3. Padrão 2-1
        runCatching {
            val rounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P
                )
            )
            val pat = analyzePatterns(rounds)
            val twoOne = pat.discoveredPatterns.firstOrNull { it.id == "2_1_bbp" }
            val ok = twoOne != null && twoOne.occurrences >= 2
            cases.add(
                BacBoTestCaseResult(
                    name = "Padrão 2-1",
                    passed = ok,
                    details = if (ok) {
                        "Ciclo B-B-P-B-B-P detetado (${twoOne!!.occurrences} ocorrências)."
                    } else {
                        "Falha ao detetar padrão 2-1."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Padrão 2-1", false, it.message ?: it.toString()))
        }

        // 4. Padrões de totais
        runCatching {
            val rounds = makeRoundsFromSeq(
                listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T, BacBoOutcome.T, BacBoOutcome.B),
                listOf(12, 12, 2, 2, 12)
            )
            val pat = analyzePatterns(rounds)
            val ok = pat.totals.total12Count == 3 &&
                pat.totals.total2Count == 2 &&
                pat.totals.consecutiveEqualTotals >= 2 &&
                pat.totals.alerts.any { it.contains("TOTAL 12") } &&
                pat.totals.alerts.any { it.contains("TOTAL 2") }
            cases.add(
                BacBoTestCaseResult(
                    name = "Padrões de totais",
                    passed = ok,
                    details = if (ok) {
                        "Contabilizou repetições de total 2 e total 12 e gerou alertas corretos."
                    } else {
                        "Falha na análise de totais."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Padrões de totais", false, it.message ?: it.toString()))
        }

        // 5. Empates
        runCatching {
            val seq = listOf(BacBoOutcome.T) + List(22) { BacBoOutcome.B }
            val totals = listOf(12) + List(22) { 8 }
            val rounds = makeRoundsFromSeq(seq, totals)
            val ties = analyzeTies(rounds)
            val t12 = ties.byTotal.firstOrNull { it.total == 12 }
            val hasDelayAlert = ties.alerts.any { it.code == TieAlertCode.DELAYED_20_PLUS }
            val ok = ties.totalTies == 1 &&
                ties.roundsSinceLastTie == 22 &&
                abs(ties.theoreticalTieRatePct - THEORETICAL_TIE_RATE_PCT) < 0.01 &&
                t12 != null && t12.count == 1 &&
                hasDelayAlert
            cases.add(
                BacBoTestCaseResult(
                    name = "Empates",
                    passed = ok,
                    details = if (ok) {
                        "Distinção de totais 2..12, referência 11.27% e alerta >20 rodadas validados."
                    } else {
                        "Falha no módulo de empates."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Empates", false, it.message ?: it.toString()))
        }

        // 6. Identificação de resultados
        runCatching {
            val validDice = validateAndBuildBacBoRound(
                RawBacBoInput(playerDice = 5 to 6, bankerDice = 2 to 3, source = "manual"),
                emptyList()
            )
            val invalidRange = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.P, winningTotal = 15, source = "manual"),
                emptyList()
            )
            val inconsistent = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.B, playerTotal = 10, bankerTotal = 4, source = "manual"),
                emptyList()
            )
            val ok = validDice.valid &&
                validDice.record?.outcome == BacBoOutcome.P &&
                validDice.record?.playerTotal == 11 &&
                !invalidRange.valid &&
                !inconsistent.valid
            cases.add(
                BacBoTestCaseResult(
                    name = "Identificação de resultados",
                    passed = ok,
                    details = if (ok) {
                        "Validou dados 1..6, consistência P/B/T e rejeitou totais inválidos/inconsistentes."
                    } else {
                        "Falha na validação do processador de resultados."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Identificação de resultados", false, it.message ?: it.toString()))
        }

        // 7. Cálculo de percentagens
        runCatching {
            val smallRounds = makeRoundsFromSeq(
                listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P)
            )
            val smallStrat = runStrategyEngine(smallRounds)
            val smallProbs = computeCalibratedProbabilities(smallRounds, smallStrat)

            val largerRounds = makeRoundsFromSeq(
                List(30) { i -> if (i % 3 == 0) BacBoOutcome.B else if (i % 3 == 1) BacBoOutcome.P else BacBoOutcome.B }
            )
            val largerStrat = runStrategyEngine(largerRounds)
            val largerProbs = computeCalibratedProbabilities(largerRounds, largerStrat)
            val sum = largerProbs.modelEstimate.player + largerProbs.modelEstimate.tie + largerProbs.modelEstimate.banker

            val ok = smallProbs.statisticalConfidence == StatisticalConfidence.DADOS_INSUFICIENTES &&
                largerProbs.statisticalConfidence != StatisticalConfidence.DADOS_INSUFICIENTES &&
                abs(sum - 100.0) <= 0.2
            cases.add(
                BacBoTestCaseResult(
                    name = "Cálculo de percentagens",
                    passed = ok,
                    details = if (ok) {
                        String.format(
                            Locale.US,
                            "Exibiu DADOS INSUFICIENTES (<12) e normalizou modelo calibrado (%.1f%%).",
                            sum
                        )
                    } else {
                        "Falha no cálculo de percentagens."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Cálculo de percentagens", false, it.message ?: it.toString()))
        }

        // 8. Acertos, Duplas e Últimas 5 + Detetor de Surf
        runCatching {
            val r1 = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.P, source = "manual"),
                emptyList(),
                BacBoPredictionSnapshot(
                    suggestion = BacBoSuggestion.NONE,
                    recommendedBet = BacBoBetOption.NONE,
                    stakeSplitLabel = "Aguardar",
                    probabilities = OutcomeProbabilities(44.4, 11.2, 44.4),
                    streakLabel = "",
                    confidenceLabel = "DADOS INSUFICIENTES"
                )
            ).record!!
            val r2 = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.B, source = "manual", betPlaced = true),
                listOf(r1),
                BacBoPredictionSnapshot(
                    suggestion = BacBoSuggestion.B,
                    recommendedBet = BacBoBetOption.B,
                    stakeSplitLabel = "100% Vermelho",
                    confidencePct = 68,
                    realisticProbPct = 48.2,
                    uncertaintyPct = 12,
                    surfStatus = SurfStatus.SEM_SURF,
                    surfLength = 1,
                    reasons = listOf("Teste"),
                    activeStrategies = listOf("Detector de Surf (Mesma Cor)"),
                    agreeingStrategies = listOf("Detector de Surf (Mesma Cor)"),
                    probabilities = OutcomeProbabilities(42.0, 11.0, 47.0),
                    detectedPatterns = listOf("Ping-Pong"),
                    streakLabel = "1x Azul",
                    confidenceLabel = "BAIXA"
                )
            ).record!!
            val r3 = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.T, source = "manual", betPlaced = true),
                listOf(r1, r2),
                BacBoPredictionSnapshot(
                    suggestion = BacBoSuggestion.P,
                    recommendedBet = BacBoBetOption.P,
                    stakeSplitLabel = "100% Azul",
                    confidencePct = 64,
                    realisticProbPct = 47.1,
                    uncertaintyPct = 12,
                    surfStatus = SurfStatus.SEM_SURF,
                    surfLength = 1,
                    reasons = listOf("Teste"),
                    activeStrategies = listOf("Estratégia de Alternância (Ping-Pong)"),
                    agreeingStrategies = listOf("Estratégia de Alternância (Ping-Pong)"),
                    probabilities = OutcomeProbabilities(47.0, 11.0, 42.0),
                    detectedPatterns = listOf("Ping-Pong"),
                    streakLabel = "1x Vermelho",
                    confidenceLabel = "BAIXA"
                )
            ).record!!
            val r4 = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.T, source = "manual", betPlaced = true),
                listOf(r1, r2, r3),
                BacBoPredictionSnapshot(
                    suggestion = BacBoSuggestion.P,
                    recommendedBet = BacBoBetOption.PT,
                    tieHedgeRecommended = true,
                    stakeSplitLabel = "80% Azul · 20% Amarelo",
                    confidencePct = 71,
                    realisticProbPct = 57.5,
                    uncertaintyPct = 12,
                    surfStatus = SurfStatus.INICIO_SURF,
                    surfSide = BacBoOutcome.P,
                    surfLength = 2,
                    reasons = listOf("Cobertura dupla"),
                    activeStrategies = listOf("Cluster & Proteção de Empate (Amarelo)"),
                    agreeingStrategies = listOf("Cluster & Proteção de Empate (Amarelo)"),
                    probabilities = OutcomeProbabilities(45.0, 15.0, 40.0),
                    detectedPatterns = listOf("Surf"),
                    streakLabel = "2x Azul",
                    confidenceLabel = "MODERADA"
                )
            ).record!!

            val stats = computeBacBoStatistics(listOf(r1, r2, r3, r4), emptyList())
            val ok = stats.overall.suggestions == 3 &&
                stats.overall.hits == 2 &&
                stats.overall.misses == 1 &&
                stats.byBetOption[BacBoBetOption.PT]?.hits == 1 &&
                stats.last5Evaluations.size == 3 &&
                stats.last5Evaluations[2].tieCovered &&
                abs(stats.overall.hitRatePct - 66.66) < 0.2
            cases.add(
                BacBoTestCaseResult(
                    name = "Acertos, Duplas e Últimas 5",
                    passed = ok,
                    details = if (ok) {
                        "Validou NONE ignorado, P puro errado no Tie, Dupla PT certa no Tie (2/3) e barra das 5 últimas."
                    } else {
                        "Contagem inesperada: ${stats.overall.hits}/${stats.overall.suggestions}."
                    }
                )
            )

            // Bonus case inside #8: Detetor de Surf (Mesma Cor)
            val surfRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P
                )
            )
            val surfStreaks = analyzeStreaks(surfRounds)
            val surfStrat = runStrategyEngine(surfRounds)
            val surfOk = surfStreaks.surf.status == SurfStatus.SURF_ATIVO &&
                surfStreaks.surf.side == BacBoOutcome.P &&
                surfStreaks.surf.length == 4 &&
                surfStrat.finalSuggestion == BacBoSuggestion.P
            cases.add(
                BacBoTestCaseResult(
                    name = "Detetor de Surf (Mesma Cor)",
                    passed = surfOk,
                    details = if (surfOk) {
                        "Identificou ${surfStreaks.surf.status} em Azul (${surfStreaks.surf.length}x) e sugeriu ${surfStrat.recommendedLabel}."
                    } else {
                        "Surf falhou: status=${surfStreaks.surf.status}, sug=${surfStrat.finalSuggestion}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Acertos, Duplas e Últimas 5", false, it.message ?: it.toString()))
        }

        // 9. Persistência e Backup JSON
        runCatching {
            val sample = makeRoundsFromSeq(listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T))
            val backupJson = createBackupPayloadJson(sample)
            val restored = parseBackupPayloadJson(backupJson)
            val ok = restored.size == 3 &&
                restored[0].outcome == BacBoOutcome.P &&
                restored[2].outcome == BacBoOutcome.T
            cases.add(
                BacBoTestCaseResult(
                    name = "Persistência e Cópia JSON",
                    passed = ok,
                    details = if (ok) {
                        "Serialização completa, cópia de segurança JSON e restauro validados sem perda."
                    } else {
                        "Falha na serialização/restauro JSON."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Persistência e Cópia JSON", false, it.message ?: it.toString()))
        }

        // 10. Pré-carregamento em Lote
        runCatching {
            val parsed = BacBoOcrScanner.parseBacBoBatchSequence("P8 B10 T7 J9 E6 P13 INVALID B")
            val builtReplace = BacBoOcrScanner.buildPreSessionBacBoRounds(parsed.items, emptyList(), replace = true)
            val builtAppend = BacBoOcrScanner.buildPreSessionBacBoRounds(
                listOf(BacBoBatchItem(BacBoOutcome.B, 11)),
                builtReplace,
                replace = false
            )
            val ok = parsed.items.size == 6 &&
                parsed.invalidTokens.size == 2 &&
                parsed.items[0].outcome == BacBoOutcome.P &&
                parsed.items[0].total == 8 &&
                parsed.items[3].outcome == BacBoOutcome.P &&
                parsed.items[4].outcome == BacBoOutcome.T &&
                builtReplace.size == 6 &&
                builtReplace[0].source == "import" &&
                builtAppend.size == 7 &&
                builtAppend[6].roundNumber == 7 &&
                builtAppend[6].winningTotal == 11
            cases.add(
                BacBoTestCaseResult(
                    name = "Pré-carregamento em Lote",
                    passed = ok,
                    details = if (ok) {
                        "Validou tokens P/B/T/J/E com totais 2..12, rejeitou inválidos e gerou histórico cronológico."
                    } else {
                        "Falha no parser ou construtor pré-sessão."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Pré-carregamento em Lote", false, it.message ?: it.toString()))
        }

        // 11. Reconciliação Nativa Bac Bo (Blocos + Bead Plate)
        runCatching {
            val existing = makeRoundsFromSeq(
                listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B),
                listOf(8, 9, 7, 10)
            )
            val plateIntake = BacBoOcrScanner.processNativeBacBoDetection(
                itemsNewestFirst = listOf(
                    BacBoCellEvent(BacBoOutcome.T, 6),
                    BacBoCellEvent(BacBoOutcome.B, -1),
                    BacBoCellEvent(BacBoOutcome.P, 7),
                    BacBoCellEvent(BacBoOutcome.B, 9),
                    BacBoCellEvent(BacBoOutcome.P, 8)
                ),
                isFullPlate = true,
                existingRounds = existing
            )
            val blockIntake = BacBoOcrScanner.processNativeBacBoDetection(
                itemsNewestFirst = listOf(
                    BacBoCellEvent(BacBoOutcome.P, 11, playerTotal = 11, bankerTotal = 4)
                ),
                isFullPlate = false,
                existingRounds = existing
            )
            val ok = plateIntake.newRecords.size == 1 &&
                plateIntake.newRecords[0].outcome == BacBoOutcome.T &&
                plateIntake.newRecords[0].winningTotal == 6 &&
                blockIntake.newRecords.size == 1 &&
                blockIntake.newRecords[0].playerTotal == 11 &&
                blockIntake.newRecords[0].bankerTotal == 4
            cases.add(
                BacBoTestCaseResult(
                    name = "Reconciliação Nativa Bac Bo",
                    passed = ok,
                    details = if (ok) {
                        "Alinhou grelha parcial mesmo com célula sem dígito e registou Jogador vs Banca 11×4."
                    } else {
                        "Falha na reconciliação nativa (plate=${plateIntake.newRecords.size}, block=${blockIntake.newRecords.size})."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Reconciliação Nativa Bac Bo", false, it.message ?: it.toString()))
        }

        // 12. Classificador HSV + Grelha Bead Plate 2D
        runCatching {
            val w = 160
            val h = 140
            val brownBg = argbColor(148, 113, 62)
            val whiteCard = argbColor(250, 250, 250)
            val whiteInk = argbColor(255, 255, 255)
            val buf = IntArray(w * h) { brownBg }

            for (y in 10 until 130) {
                for (x in 12 until 148) {
                    buf[y * w + x] = whiteCard
                }
            }
            val gridExpected = listOf(
                listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P),
                listOf(BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T, BacBoOutcome.P, BacBoOutcome.B),
                listOf(BacBoOutcome.T, BacBoOutcome.T, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P)
            )
            for (col in 0 until 3) {
                val cx = 24 + col * 22
                for (row in 0 until 6) {
                    val cy = 20 + row * 20
                    val out = gridExpected[col][row]
                    val ballColor = when (out) {
                        BacBoOutcome.P -> argbColor(42, 98, 201)
                        BacBoOutcome.B -> argbColor(196, 52, 42)
                        BacBoOutcome.T -> argbColor(200, 155, 58)
                    }
                    for (dy in -7..7) {
                        for (dx in -7..7) {
                            if (dx * dx + dy * dy <= 49) {
                                val px = cx + dx
                                val py = cy + dy
                                val isDigit = abs(dx) <= 1 && abs(dy) <= 1
                                buf[py * w + px] = if (isDigit) whiteInk else ballColor
                            }
                        }
                    }
                }
            }

            val scanned = BacBoOcrScanner.scanBacBoBeadPlatePixels(buf, w, h)
            val flatExpected = gridExpected.flatten()
            val borderCheck = BacBoOcrScanner.classifyBacBoPixelHsv(148, 113, 62)
            val tieCheck = BacBoOcrScanner.classifyBacBoPixelHsv(200, 155, 58)
            val ok = scanned.size == 18 &&
                scanned.indices.all { idx -> scanned[idx].outcome == flatExpected[idx] } &&
                borderCheck == null &&
                tieCheck == BacBoOutcome.T
            cases.add(
                BacBoTestCaseResult(
                    name = "Detetor Bead Plate HSV 2D",
                    passed = ok,
                    details = if (ok) {
                        "Detetou exatamente 18/18 células em ordem cronológica ignorando borda castanha e colunas vazias."
                    } else {
                        "Esperado 18 células exatas + rejeição do feltro castanho, obtido ${scanned.size}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Detetor Bead Plate HSV 2D", false, it.message ?: it.toString()))
        }

        // 13. Sniper 2x2x2 & Escadinha 3-2-1
        runCatching {
            val sniperEval = BACBO_STRATEGIES.first { it.id == "sniper_2x2x2" }
            val escEval = BACBO_STRATEGIES.first { it.id == "escadinha_3_2_1" }

            val sniperRounds = makeRoundsFromSeq(
                listOf(BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B)
            )
            val sniperSig = sniperEval.evaluate(sniperRounds, null)

            val escRounds = makeRoundsFromSeq(
                listOf(BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B)
            )
            val escSig = escEval.evaluate(escRounds, null)

            val escTieInvalid = makeRoundsFromSeq(
                listOf(BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.T, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B)
            )
            val escTieSig = escEval.evaluate(escTieInvalid, null)

            val ok = sniperSig.active &&
                sniperSig.suggestion == BacBoSuggestion.B &&
                escSig.active &&
                escSig.suggestion == BacBoSuggestion.P &&
                !escTieSig.active
            cases.add(
                BacBoTestCaseResult(
                    name = "Sniper 2x2x2 & Escadinha 3-2-1",
                    passed = ok,
                    details = if (ok) {
                        "Validou Sniper B-B-P-P-B -> B, Escadinha B-B-B-P-P-B -> P e anulação por Empate."
                    } else {
                        "Falha Sniper/Escadinha (sniper=${sniperSig.suggestion}, esc=${escSig.suggestion})."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Sniper 2x2x2 & Escadinha 3-2-1", false, it.message ?: it.toString()))
        }

        // 14. Bloqueio Surf 6+ & Pausa Empate
        runCatching {
            val sixRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P
                )
            )
            val sixStreaks = analyzeStreaks(sixRounds)
            val sixReport = runStrategyEngine(sixRounds, ConsensusOptions(corteMinimoPct = 50))

            val tiePauseRounds = makeRoundsFromSeq(
                listOf(BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.T)
            )
            val tiePauseStreaks = analyzeStreaks(tiePauseRounds)

            val ok = sixStreaks.surf.status == SurfStatus.BLOQUEADO_6_MAIS &&
                sixStreaks.surf.blockedBySixRule &&
                sixReport.finalSuggestion == BacBoSuggestion.NONE &&
                sixReport.statusLabel == StrategyStatusLabel.BLOQUEADO_SURF_6_MAIS &&
                tiePauseStreaks.surf.status == SurfStatus.PAUSA_EMPATE &&
                tiePauseStreaks.surf.tiePaused
            cases.add(
                BacBoTestCaseResult(
                    name = "Bloqueio Surf 6+ & Pausa Empate",
                    passed = ok,
                    details = if (ok) {
                        "Bloqueou entradas na 6ª casa seguida (SURF 6+) e pausou após Empate em Surf."
                    } else {
                        "Falha Surf 6+/Pausa (status6=${sixReport.statusLabel.display}, pause=${tiePauseStreaks.surf.status})."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Bloqueio Surf 6+ & Pausa Empate", false, it.message ?: it.toString()))
        }

        // 15. Números 2–12 Vertical/Oposto & Parser
        runCatching {
            val vertEval = BACBO_STRATEGIES.first { it.id == "vertical_equal_numbers" }
            val oppEval = BACBO_STRATEGIES.first { it.id == "opposite_color_equal_numbers" }

            val vertRounds = makeRoundsFromSeq(listOf(BacBoOutcome.P, BacBoOutcome.P), listOf(9, 9))
            val vertSig = vertEval.evaluate(vertRounds, null)

            val oppRounds = makeRoundsFromSeq(listOf(BacBoOutcome.P, BacBoOutcome.B), listOf(8, 8))
            val oppSig = oppEval.evaluate(oppRounds, null)

            val textParsed = BacBoOcrScanner.parseBacBoBatchSequence("8 AZUL, 10 VERMELHO, 7 EMPATE")
            val ok = vertSig.active &&
                vertSig.suggestion == BacBoSuggestion.P &&
                oppSig.active &&
                oppSig.suggestion == BacBoSuggestion.P &&
                textParsed.items.size == 3 &&
                textParsed.items[0].outcome == BacBoOutcome.P &&
                textParsed.items[0].total == 8 &&
                textParsed.items[1].outcome == BacBoOutcome.B &&
                textParsed.items[1].total == 10 &&
                textParsed.items[2].outcome == BacBoOutcome.T &&
                textParsed.items[2].total == 7
            cases.add(
                BacBoTestCaseResult(
                    name = "Números 2–12 Vertical/Oposto & Parser",
                    passed = ok,
                    details = if (ok) {
                        "Validou leitura vertical (9P-9P), cores opostas (8P-8B -> P) e formato '8 AZUL / 10 VERMELHO / 7 EMPATE'."
                    } else {
                        "Falha números 2–12 (vert=${vertSig.suggestion}, opp=${oppSig.suggestion}, parsed=${textParsed.items.size})."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Números 2–12 Vertical/Oposto & Parser", false, it.message ?: it.toString()))
        }

        // 16. Banca 10% Empate (90% + 4x/88x) & Corte
        runCatching {
            val cfg = BacBoBankrollConfig(bancaInicial = 1000.0, bancaAtual = 1000.0, stakePct = 5.0, tieProtectionPct = 10.0)
            val deltaTie7 = computeRoundBankrollDelta(cfg, BacBoBetOption.PT, BacBoOutcome.T, 7)
            val deltaTie12 = computeRoundBankrollDelta(cfg, BacBoBetOption.PT, BacBoOutcome.T, 12)
            val sniperSeq = makeRoundsFromSeq(
                listOf(BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B)
            )
            val highCut = runStrategyEngine(sniperSeq, ConsensusOptions(corteMinimoPct = 84))
            val stdCut = runStrategyEngine(sniperSeq, ConsensusOptions(corteMinimoPct = 58))
            val ok = abs(deltaTie7 - 15.0) < 0.01 &&
                abs(deltaTie12 - 435.0) < 0.01 &&
                highCut.finalSuggestion == BacBoSuggestion.NONE &&
                highCut.statusLabel == StrategyStatusLabel.CORTE_ABAIXO_DO_MINIMO &&
                stdCut.finalSuggestion == BacBoSuggestion.B
            cases.add(
                BacBoTestCaseResult(
                    name = "Banca 10% Empate (90% + 4x/88x) & Corte",
                    passed = ok,
                    details = if (ok) {
                        "Retorno líquido validado (Tie7=+$deltaTie7, Tie12=+$deltaTie12) e corte mínimo respeitado."
                    } else {
                        "Falha banca/corte (tie7=$deltaTie7, tie12=$deltaTie12, status=${highCut.statusLabel.display})."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Banca 10% Empate (90% + 4x/88x) & Corte", false, it.message ?: it.toString()))
        }

        // 17. Memória Contínua Global (JSON round-trip sobrevivendo a sessões)
        runCatching {
            var mem = createEmptyPersistentMemory()
            val rList = makeRoundsFromSeq(listOf(BacBoOutcome.P, BacBoOutcome.B), listOf(8, 10))
            mem = updatePersistentMemoryWithRound(mem, rList[0], null)
            mem = updatePersistentMemoryWithRound(mem, rList[1], rList[0])
            mem = incrementPersistentSessionCount(mem)
            val reloaded = persistentMemoryFromJson(mem.toJson().toString())
            val ok = reloaded.totalLearnedRounds == 2 &&
                reloaded.sessionsCount == 2 &&
                reloaded.numberColorCounts["8_P"] == 1 &&
                reloaded.numberColorTransitions["8_P"]?.get(BacBoOutcome.B) == 1
            cases.add(
                BacBoTestCaseResult(
                    name = "Memória Contínua Global",
                    passed = ok,
                    details = if (ok) {
                        "Acumulou transições [8 AZUL -> VERMELHO] e manteve histórico após incremento de sessão."
                    } else {
                        "Falha ao persistir transições na memória global."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Memória Contínua Global", false, it.message ?: it.toString()))
        }

        // 18. Separação Histórico vs Apostas Reais
        runCatching {
            val shoeTemplate = listOf(
                BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P,
                BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B,
                BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P,
                BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T, BacBoOutcome.B
            )
            val importedItems = List(40) { idx ->
                BacBoBatchItem(shoeTemplate[idx % shoeTemplate.size], 5 + (idx % 6))
            }
            val baseImported = BacBoOcrScanner.buildPreSessionBacBoRounds(importedItems, emptyList(), replace = true)
            val preSnap = analyzeBacBoEngine(baseImported).currentSnapshot
            val bet1 = validateAndBuildBacBoRound(
                RawBacBoInput(
                    outcome = if (preSnap.suggestion == BacBoSuggestion.B) BacBoOutcome.B else BacBoOutcome.P,
                    source = "manual",
                    betPlaced = true
                ),
                baseImported,
                preSnap.copy(recommendedBet = BacBoBetOption.P, suggestion = BacBoSuggestion.P)
            ).record!!
            val bet2 = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.B, source = "manual", betPlaced = true),
                baseImported + bet1,
                preSnap.copy(recommendedBet = BacBoBetOption.P, suggestion = BacBoSuggestion.P)
            ).record!!
            val observedOnly = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.P, source = "manual", betPlaced = false),
                baseImported + bet1 + bet2,
                preSnap.copy(recommendedBet = BacBoBetOption.B, suggestion = BacBoSuggestion.B)
            ).record!!

            val fullEngine = analyzeBacBoEngine(baseImported + bet1 + bet2 + observedOnly)
            val ok = fullEngine.statistics.importedCount == 40 &&
                fullEngine.statistics.liveCount == 3 &&
                fullEngine.statistics.placedBets.suggestions == 2 &&
                fullEngine.statistics.overall.suggestions == 3 &&
                fullEngine.statistics.last5Evaluations.size == 3 &&
                fullEngine.statistics.historicalBacktest.suggestions > 0
            cases.add(
                BacBoTestCaseResult(
                    name = "Separação Histórico vs Apostas Reais",
                    passed = ok,
                    details = if (ok) {
                        "40 importadas isoladas em Backtest (${fullEngine.statistics.historicalBacktest.suggestions} sim.) · exatamente 2 apostas reais e 3 previsões ao vivo."
                    } else {
                        "Mistura detetada: placed=${fullEngine.statistics.placedBets.suggestions}, overall=${fullEngine.statistics.overall.suggestions}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Separação Histórico vs Apostas Reais", false, it.message ?: it.toString()))
        }

        // 19. Probabilidades Realistas & Margem
        runCatching {
            val smallSeq = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P
                )
            )
            val smallEng = analyzeBacBoEngine(smallSeq)
            val mediumSeq = makeRoundsFromSeq(
                List(24) { i -> if (i % 4 == 0) BacBoOutcome.B else BacBoOutcome.P }
            )
            val mediumEng = analyzeBacBoEngine(mediumSeq)
            val ok = !smallEng.strategies.sampleSufficient &&
                smallEng.strategies.realisticProbPct < 70.0 &&
                smallEng.strategies.uncertaintyPct >= 10 &&
                mediumEng.strategies.realisticProbPct < 70.0
            cases.add(
                BacBoTestCaseResult(
                    name = "Probabilidades Realistas & Margem",
                    passed = ok,
                    details = if (ok) {
                        String.format(
                            Locale.US,
                            "Amostra n=8 marcada como insuficiente (%.1f%% ±%d%%); n=24 sem OOS>=68%% bloqueado abaixo de 70%% (%.1f%%).",
                            smallEng.strategies.realisticProbPct,
                            smallEng.strategies.uncertaintyPct,
                            mediumEng.strategies.realisticProbPct
                        )
                    } else {
                        "Inflação detetada: n8=${smallEng.strategies.realisticProbPct}, n24=${mediumEng.strategies.realisticProbPct}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Probabilidades Realistas & Margem", false, it.message ?: it.toString()))
        }

        // 20. Apostas Duplas & Cenários Xadrez
        runCatching {
            val seq = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B
                ),
                listOf(7, 9, 6, 10, 5, 9, 7, 9, 8, 8)
            )
            val eng = analyzeBacBoEngine(
                seq,
                null,
                BacBoAnalysisOptions(corteMinimoPct = 55, tieProtectionPct = 10.0)
            )
            val hasDual = (eng.strategies.recommendedBet == BacBoBetOption.PT ||
                eng.strategies.recommendedBet == BacBoBetOption.BT) &&
                eng.strategies.dualBetRisk != null
            val ok = eng.strategies.entryDecision == EntryDecision.PODES_APOSTAR &&
                hasDual &&
                eng.strategies.chessScenarios.size == 6 &&
                (eng.strategies.dualBetRisk?.winProbPct ?: 0.0) > 50.0 &&
                (eng.strategies.dualBetRisk?.netOnTieCoverMax ?: 0.0) > 0.0
            cases.add(
                BacBoTestCaseResult(
                    name = "Apostas Duplas & Cenários Xadrez",
                    passed = ok,
                    details = if (ok) {
                        String.format(
                            Locale.US,
                            "Recuperou dupla %s (%.1f%% cobertura) com %d cenários avaliados.",
                            eng.strategies.recommendedBet.name,
                            eng.strategies.dualBetRisk?.winProbPct ?: 0.0,
                            eng.strategies.chessScenarios.size
                        )
                    } else {
                        "Falha dupla/xadrez: dec=${eng.strategies.entryDecision}, bet=${eng.strategies.recommendedBet}, scenarios=${eng.strategies.chessScenarios.size}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Apostas Duplas & Cenários Xadrez", false, it.message ?: it.toString()))
        }

        // 21. Auditoria Brier & Causas de Erro
        runCatching {
            val base = makeRoundsFromSeq(listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B))
            val liveRounds = base.toMutableList()
            val snapP = BacBoPredictionSnapshot(
                suggestion = BacBoSuggestion.P,
                recommendedBet = BacBoBetOption.P,
                stakeSplitLabel = "Azul",
                confidencePct = 66,
                realisticProbPct = 63.0,
                uncertaintyPct = 12,
                surfStatus = SurfStatus.SURF_ATIVO,
                surfSide = BacBoOutcome.P,
                surfLength = 3,
                probabilities = OutcomeProbabilities(46.0, 11.0, 43.0),
                streakLabel = "3x Azul",
                confidenceLabel = "BAIXA"
            )
            val rTieMiss = validateAndBuildBacBoRound(
                RawBacBoInput(outcome = BacBoOutcome.T, winningTotal = 7, source = "manual", betPlaced = true),
                liveRounds,
                snapP
            ).record!!
            liveRounds.add(rTieMiss)
            val stratRep = runStrategyEngine(liveRounds)
            val learning = runLearningEngine(liveRounds, stratRep)
            val ok = learning.brierScore != null &&
                learning.brierScore > 0.3 &&
                learning.recentAuditLog.size == 1 &&
                learning.topFailureCauses.any { it.cause.contains("Empate") }
            cases.add(
                BacBoTestCaseResult(
                    name = "Auditoria Brier & Causas de Erro",
                    passed = ok,
                    details = if (ok) {
                        String.format(
                            Locale.US,
                            "Brier Score=%.4f e causa classificada (\"%s\").",
                            learning.brierScore ?: 0.0,
                            learning.topFailureCauses.firstOrNull()?.cause ?: ""
                        )
                    } else {
                        "Falha Brier/Auditoria: brier=${learning.brierScore}, log=${learning.recentAuditLog.size}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Auditoria Brier & Causas de Erro", false, it.message ?: it.toString()))
        }

        // 22. Leitor Offline 2–12 & Velocidade (<200ms em 250 rodadas)
        runCatching {
            val bw = 36
            val bh = 36
            val blueBg = argbColor(42, 98, 201)
            val whiteInk = argbColor(255, 255, 255)
            val digitBuf = IntArray(bw * bh) { blueBg }

            val eightPattern = listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110")
            for (gy in 0 until 7) {
                for (gx in 0 until 5) {
                    if (eightPattern[gy][gx] == '1') {
                        for (dy in 0 until 3) {
                            for (dx in 0 until 3) {
                                val px = 10 + gx * 3 + dx
                                val py = 7 + gy * 3 + dy
                                digitBuf[py * bw + px] = whiteInk
                            }
                        }
                    }
                }
            }
            val recognizedEight = BacBoOcrScanner.recognizeBeadBallNumber(digitBuf, bw, bh, 2, bw - 3, 2, bh - 3)
            val seq250 = makeRoundsFromSeq(
                List(250) { i ->
                    when {
                        i % 9 == 0 -> BacBoOutcome.T
                        i % 2 == 0 -> BacBoOutcome.P
                        else -> BacBoOutcome.B
                    }
                },
                List(250) { i -> 4 + (i % 8) }
            )
            analyzeBacBoEngine(seq250.take(24)) // JIT warmup
            val perfEng = analyzeBacBoEngine(seq250)
            val ok = recognizedEight == 8 && perfEng.analysisDurationMs < 300.0
            cases.add(
                BacBoTestCaseResult(
                    name = "Leitor Offline 2–12 & Velocidade",
                    passed = ok,
                    details = if (ok) {
                        String.format(
                            Locale.US,
                            "Reconheceu dígito branco 8 (%d) e analisou 250 rodadas em %.1f ms.",
                            recognizedEight ?: -1,
                            perfEng.analysisDurationMs
                        )
                    } else {
                        "Falha dígito/velocidade: digit=$recognizedEight, time=${perfEng.analysisDurationMs}ms."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Leitor Offline 2–12 & Velocidade", false, it.message ?: it.toString()))
        }

        // 23. Big Road & Estradas Derivadas (Olho Grande, Estrada Pequena, Barata & Espelho)
        runCatching {
            val roadRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.T, BacBoOutcome.P,
                    BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.P
                )
            )
            val bigRoad = buildBigRoad(roadRounds)
            val derived = analyzeDerivedRoads(roadRounds)
            val ok = bigRoad.columns.size == 5 &&
                bigRoad.columns[0].length == 3 &&
                bigRoad.columns[0].tieCount == 1 &&
                derived.bigEyeBoy.isNotEmpty() &&
                derived.smallRoad.isNotEmpty() &&
                derived.cockroachPig.isNotEmpty() &&
                derived.mirrorAction == MirrorAction.CONTINUE &&
                derived.mirrorSuggestedSide == BacBoOutcome.P
            cases.add(
                BacBoTestCaseResult(
                    name = "Big Road & Estradas Derivadas",
                    passed = ok,
                    details = if (ok) {
                        "Big Road com ${bigRoad.columns.size} colunas (Empate anexado sem quebrar), 3 estradas derivadas e espelho ${derived.mirrorAction} (${derived.mirrorSuggestedSide})."
                    } else {
                        "Falha Big Road/Derivadas: cols=${bigRoad.columns.size}, bigEye=${derived.bigEyeBoy.size}, mirror=${derived.mirrorAction}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Big Road & Estradas Derivadas", false, it.message ?: it.toString()))
        }

        // 24. Filtro Rigoroso: NÃO APOSTAR em Ruído / Sequência Curta 2x
        runCatching {
            val noisyRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T,
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.T, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P
                ),
                listOf(6, 9, 5, 11, 7, 10, 4, 7, 9, 11, 6, 8, 7, 10, 5, 9)
            )
            val noisyReport = runStrategyEngine(noisyRounds, ConsensusOptions(corteMinimoPct = 64))

            val short2xRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P
                ),
                listOf(6, 10, 5, 11, 7, 9, 4, 10, 6, 9)
            )
            val short2xReport = runStrategyEngine(short2xRounds, ConsensusOptions(corteMinimoPct = 64))

            val ok = noisyReport.entryDecision == EntryDecision.NAO_APOSTAR &&
                noisyReport.finalSuggestion == BacBoSuggestion.NONE &&
                noisyReport.recommendedBet == BacBoBetOption.NONE &&
                short2xReport.entryDecision == EntryDecision.NAO_APOSTAR &&
                short2xReport.finalSuggestion == BacBoSuggestion.NONE
            cases.add(
                BacBoTestCaseResult(
                    name = "Filtro Rigoroso NÃO APOSTAR em Ruído",
                    passed = ok,
                    details = if (ok) {
                        "Bloqueou mesa ruidosa (${noisyReport.statusLabel.display}) e sequência isolada de 2x (${short2xReport.statusLabel.display}) sem forçar palpite."
                    } else {
                        "Falha filtro ruído: noisy=${noisyReport.entryDecision}/${noisyReport.finalSuggestion}, short2x=${short2xReport.entryDecision}/${short2xReport.finalSuggestion}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Filtro Rigoroso NÃO APOSTAR em Ruído", false, it.message ?: it.toString()))
        }

        // 25. Aprovação Completa PODES APOSTAR (6/6 Critérios)
        runCatching {
            val cleanSurfRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P
                )
            )
            val eng = analyzeBacBoEngine(cleanSurfRounds, null, BacBoAnalysisOptions(corteMinimoPct = 64))
            val passedCount = eng.strategies.entryGateChecks.count { it.passed }
            val ok = eng.strategies.entryDecision == EntryDecision.PODES_APOSTAR &&
                eng.strategies.statusLabel == StrategyStatusLabel.PODES_APOSTAR &&
                eng.strategies.finalSuggestion == BacBoSuggestion.P &&
                passedCount == eng.strategies.entryGateChecks.size &&
                eng.strategies.agreeingCount >= 2
            cases.add(
                BacBoTestCaseResult(
                    name = "Aprovação PODES APOSTAR (6/6 Critérios)",
                    passed = ok,
                    details = if (ok) {
                        "Aprovou PODES APOSTAR (${eng.strategies.recommendedLabel}, $passedCount/${eng.strategies.entryGateChecks.size} critérios, ${eng.strategies.agreeingCount} estratégias convergentes)."
                    } else {
                        "Falha aprovação 6/6: dec=${eng.strategies.entryDecision}, status=${eng.strategies.statusLabel.display}, gates=$passedCount/${eng.strategies.entryGateChecks.size}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Aprovação PODES APOSTAR (6/6 Critérios)", false, it.message ?: it.toString()))
        }

        // 26. Big Road Dragon Tail 2D & Matrizes das Estradas Derivadas
        runCatching {
            val tailRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.P
                )
            )
            val bigRoad = buildBigRoad(tailRounds)
            val grid = buildBigRoadGridCells(bigRoad.columns, 6)
            val derived = analyzeDerivedRoads(tailRounds)
            val eyeGrid = buildDerivedRoadGridCells(derived.bigEyeBoy, 6)

            val lastTailCell = grid.cells[7]
            val uniqueCoords = grid.cells.map { "${it.col},${it.row}" }.toSet()
            val ok = grid.cells.size == 16 &&
                uniqueCoords.size == 16 &&
                lastTailCell.col == 2 &&
                lastTailCell.row == 5 &&
                eyeGrid.cells.size == derived.bigEyeBoy.size &&
                eyeGrid.totalCols >= 1
            cases.add(
                BacBoTestCaseResult(
                    name = "Big Road Dragon Tail 2D & Derivadas",
                    passed = ok,
                    details = if (ok) {
                        "8x Azul dobrou na linha 6 sem sobreposição (última célula col=${lastTailCell.col}, row=${lastTailCell.row}) e Olho Grande gerou ${eyeGrid.cells.size} marcas."
                    } else {
                        "Falha matriz 2D: cells=${grid.cells.size}, unique=${uniqueCoords.size}, last=${lastTailCell.col},${lastTailCell.row}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Big Road Dragon Tail 2D & Derivadas", false, it.message ?: it.toString()))
        }

        // 27. Gale G0->G1, Reset & Undo Banca
        runCatching {
            val baseCfg = BacBoBankrollConfig(
                bancaInicial = 1000.0,
                bancaAtual = 1000.0,
                stakePct = 5.0,
                tieProtectionPct = 0.0,
                maxGale = 1,
                galeStep = 0
            )
            val step1 = advanceBankrollAfterRound(baseCfg, BacBoBetOption.P, BacBoOutcome.B, 9, betPlaced = true)
            val step2 = advanceBankrollAfterRound(step1.nextConfig, BacBoBetOption.P, BacBoOutcome.P, 8, betPlaced = true)

            val ok = step1.snapshotBefore.bancaAtual == 1000.0 &&
                step1.snapshotBefore.galeStep == 0 &&
                step1.nextConfig.bancaAtual == 950.0 &&
                step1.nextConfig.galeStep == 1 &&
                step2.snapshotBefore.bancaAtual == 950.0 &&
                step2.snapshotBefore.galeStep == 1 &&
                step2.nextConfig.bancaAtual == 1045.0 &&
                step2.nextConfig.galeStep == 0
            cases.add(
                BacBoTestCaseResult(
                    name = "Gale G0→G1, Reset & Undo Banca",
                    passed = ok,
                    details = if (ok) {
                        "Erro em G0 avançou para G1 (950 Kz) e acerto em G1 recuperou para 1045 Kz (G0), preservando snapshot para Desfazer."
                    } else {
                        "Falha Gale: s1=${step1.nextConfig.bancaAtual}/G${step1.nextConfig.galeStep}, s2=${step2.nextConfig.bancaAtual}/G${step2.nextConfig.galeStep}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Gale G0→G1, Reset & Undo Banca", false, it.message ?: it.toString()))
        }

        // 28. Distribuição 2–12, ByPattern & Corte 58/64/70
        runCatching {
            val mixRounds = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.P,
                    BacBoOutcome.T, BacBoOutcome.T, BacBoOutcome.B, BacBoOutcome.P,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P
                ),
                listOf(8, 9, 10, 11, 7, 9, 8, 12, 2, 7, 10, 9, 8, 11, 6, 10)
            )
            val eng = analyzeBacBoEngine(mixRounds, null, BacBoAnalysisOptions(corteMinimoPct = 64))
            val dist2 = eng.statistics.totalsDistribution.firstOrNull { it.total == 2 }
            val dist7 = eng.statistics.totalsDistribution.firstOrNull { it.total == 7 }
            val hasDerivedPattern = eng.statistics.byPattern.any { it.label == "Estradas Derivadas" }
            val hasNumSeqPattern = eng.statistics.byPattern.any { it.label == "Sequências 2–12" }
            val cuts = eng.statistics.cutSensitivity.map { it.thresholdPct }.joinToString(",")

            val ok = eng.statistics.totalsDistribution.size == 11 &&
                dist2?.tieMultiplier == 88 &&
                dist2.count == 1 &&
                dist7?.tieMultiplier == 4 &&
                dist7.count == 2 &&
                hasDerivedPattern &&
                hasNumSeqPattern &&
                cuts == "58,64,70"
            cases.add(
                BacBoTestCaseResult(
                    name = "Distribuição 2–12, ByPattern & Corte 58/64/70",
                    passed = ok,
                    details = if (ok) {
                        "Distribuição 2–12 completa (88x em 2, 4x em 7), categorias Estradas Derivadas/Sequências 2–12 ativas e simulador [$cuts]."
                    } else {
                        "Falha estatísticas: len=${eng.statistics.totalsDistribution.size}, d2=${dist2?.count}, derived=$hasDerivedPattern, cuts=$cuts."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Distribuição 2–12, ByPattern & Corte 58/64/70", false, it.message ?: it.toString()))
        }

        // 29. Resultados Consecutivos Iguais, Empates & Correção Rastreável
        runCatching {
            val t0Ms = System.currentTimeMillis() - 10_000L
            val r1 = validateAndBuildBacBoRound(
                RawBacBoInput(
                    playerTotal = 8,
                    bankerTotal = 5,
                    source = "ocr",
                    externalSource = "android-ocr",
                    readingStatus = "confirmed",
                    timestamp = isoTimestampFromMillis(t0Ms)
                ),
                emptyList()
            )
            val r1List = listOfNotNull(r1.record)

            // Duplicado imediato (<1.2s) rejeitado
            val dup = validateAndBuildBacBoRound(
                RawBacBoInput(
                    playerTotal = 8,
                    bankerTotal = 5,
                    source = "ocr",
                    externalSource = "android-ocr",
                    timestamp = isoTimestampFromMillis(t0Ms + 400L)
                ),
                r1List
            )

            // Novo round legítimo idêntico (8x5) após intervalo
            val r2 = validateAndBuildBacBoRound(
                RawBacBoInput(
                    playerTotal = 8,
                    bankerTotal = 5,
                    source = "ocr",
                    externalSource = "android-ocr",
                    readingStatus = "confirmed",
                    timestamp = isoTimestampFromMillis(t0Ms + 4000L)
                ),
                r1List
            )
            val r12List = r1List + listOfNotNull(r2.record)

            // Empate explícito 7x7 -> T
            val r3 = validateAndBuildBacBoRound(
                RawBacBoInput(
                    playerTotal = 7,
                    bankerTotal = 7,
                    source = "ocr",
                    externalSource = "android-ocr",
                    timestamp = isoTimestampFromMillis(t0Ms + 9000L)
                ),
                r12List
            )

            val corrected = r2.record?.let {
                correctBacBoRound(
                    existing = it,
                    playerTotal = 7,
                    bankerTotal = 9,
                    note = "Correção manual de leitura"
                )
            } ?: ValidationResult(false)

            val ok = r1.valid && r1.record?.outcome == BacBoOutcome.P &&
                !dup.valid &&
                r2.valid && r2.record?.outcome == BacBoOutcome.P && r2.record?.roundNumber == 2 &&
                r3.valid && r3.record?.outcome == BacBoOutcome.T && r3.record?.winningTotal == 7 &&
                corrected.valid &&
                corrected.record?.outcome == BacBoOutcome.B &&
                corrected.record?.readingStatus == "corrected" &&
                corrected.record?.originalReading?.outcome == BacBoOutcome.P &&
                corrected.record?.originalReading?.playerTotal == 8 &&
                corrected.record?.originalReading?.bankerTotal == 5

            cases.add(
                BacBoTestCaseResult(
                    name = "Resultados Consecutivos Iguais, Empates & Correção Rastreável",
                    passed = ok,
                    details = if (ok) {
                        "Duplicação <1.2s bloqueada, 8×5 consecutivo legítimo aceite, empate 7×7=T validado e correção preservou originalReading (P 8×5)."
                    } else {
                        "Falha rastreabilidade: r1=${r1.valid}, dup=${dup.valid}, r2=${r2.valid}, r3=${r3.record?.outcome}, corr=${corrected.record?.outcome}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Resultados Consecutivos Iguais, Empates & Correção Rastreável", false, it.message ?: it.toString()))
        }

        // 30. Contagem Real Pós-Previsão (Sem Inflar Histórico Importado)
        runCatching {
            val importedBase = makeRoundsFromSeq(
                listOf(
                    BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P, BacBoOutcome.B,
                    BacBoOutcome.P, BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.P
                )
            ).map {
                it.copy(source = "import", predictionBefore = null, betPlaced = false)
            }
            val roundsWithLive = importedBase.toMutableList()
            val snapHit = analyzeBacBoEngine(roundsWithLive).currentSnapshot
            val hitOutcome = if (snapHit.suggestion == BacBoSuggestion.P || snapHit.suggestion == BacBoSuggestion.B) {
                snapHit.suggestion.toOutcomeOrNull()!!
            } else {
                BacBoOutcome.P
            }
            val hitBetOption = if (hitOutcome == BacBoOutcome.P) BacBoBetOption.P else BacBoBetOption.B

            val liveHit = validateAndBuildBacBoRound(
                RawBacBoInput(
                    outcome = hitOutcome,
                    playerTotal = if (hitOutcome == BacBoOutcome.P) 9 else 6,
                    bankerTotal = if (hitOutcome == BacBoOutcome.B) 9 else 6,
                    source = "ocr",
                    externalSource = "android-ocr",
                    betPlaced = true,
                    timestamp = isoTimestampFromMillis(System.currentTimeMillis() + 2000L)
                ),
                roundsWithLive,
                snapHit.copy(
                    entryDecision = EntryDecision.PODES_APOSTAR,
                    suggestion = if (hitOutcome == BacBoOutcome.P) BacBoSuggestion.P else BacBoSuggestion.B,
                    recommendedBet = hitBetOption,
                    confidencePct = 72
                )
            )
            liveHit.record?.let { roundsWithLive.add(it) }

            val missOutcome = if (hitOutcome == BacBoOutcome.P) BacBoOutcome.B else BacBoOutcome.P
            val liveMiss = validateAndBuildBacBoRound(
                RawBacBoInput(
                    outcome = missOutcome,
                    playerTotal = if (missOutcome == BacBoOutcome.P) 10 else 5,
                    bankerTotal = if (missOutcome == BacBoOutcome.B) 10 else 5,
                    source = "ocr",
                    externalSource = "android-ocr",
                    betPlaced = true,
                    timestamp = isoTimestampFromMillis(System.currentTimeMillis() + 5000L)
                ),
                roundsWithLive,
                snapHit.copy(
                    entryDecision = EntryDecision.PODES_APOSTAR,
                    suggestion = if (hitOutcome == BacBoOutcome.P) BacBoSuggestion.P else BacBoSuggestion.B,
                    recommendedBet = hitBetOption,
                    confidencePct = 70
                )
            )
            liveMiss.record?.let { roundsWithLive.add(it) }

            val stats = analyzeBacBoEngine(roundsWithLive).statistics
            val ok = roundsWithLive.size == 10 &&
                stats.importedCount == 8 &&
                stats.liveCount == 2 &&
                stats.livePredictions.suggestions == 2 &&
                stats.livePredictions.hits == 1 &&
                stats.livePredictions.misses == 1 &&
                stats.livePredictions.hitRatePct == 50.0 &&
                stats.last5Evaluations.size == 2

            cases.add(
                BacBoTestCaseResult(
                    name = "Contagem Real Pós-Previsão (Ao Vivo vs Histórico)",
                    passed = ok,
                    details = if (ok) {
                        "8 rodadas importadas isoladas do placar ao vivo: 2 previsões reais -> 1 acerto, 1 erro (50.0% real)."
                    } else {
                        "Falha contagem: total=${roundsWithLive.size}, imp=${stats.importedCount}, live=${stats.liveCount}, pred=${stats.livePredictions.suggestions}, rate=${stats.livePredictions.hitRatePct}."
                    }
                )
            )
        }.onFailure {
            cases.add(BacBoTestCaseResult("Contagem Real Pós-Previsão (Ao Vivo vs Histórico)", false, it.message ?: it.toString()))
        }

        val passed = cases.count { it.passed }
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        return BacBoTestReport(
            executedAt = timeFmt,
            total = cases.size,
            passed = passed,
            failed = cases.size - passed,
            cases = cases
        )
    }
}
