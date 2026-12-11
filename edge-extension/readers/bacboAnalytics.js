(function (root) {
  "use strict";

  var THEORETICAL_TIE_PCT = 11.11;
  var BEAD_ROWS = 6;

  function buildRoundsFromBatch(items, existingRounds, replace) {
    var base = replace ? [] : existingRounds.slice();
    var startNum = base.length > 0 ? base[base.length - 1].roundNumber : 0;
    var now = Date.now();
    var spacing = 20000;

    for (var i = 0; i < items.length; i++) {
      var item = items[i];
      if (!item || (item.outcome !== "P" && item.outcome !== "B" && item.outcome !== "T")) continue;
      var winTotal = (typeof item.total === "number" && item.total >= 2 && item.total <= 12)
        ? item.total
        : null;
      startNum++;
      base.push({
        id: "r_" + startNum + "_" + (now + i),
        roundNumber: startNum,
        timestamp: new Date(now - (items.length - i) * spacing).toISOString(),
        outcome: item.outcome,
        winningTotal: winTotal,
        source: item.source || "print"
      });
    }
    return base;
  }

  function analyzeStreaks(rounds) {
    if (!rounds.length) {
      return {
        currentSide: null,
        currentLength: 0,
        maxP: 0,
        maxB: 0,
        maxT: 0,
        surfStatus: "SEM_SURF",
        surfSide: null,
        surfLength: 0,
        blockedBySix: false,
        tiePaused: false,
        surfSummary: "Sem jogadas registadas."
      };
    }

    var maxP = 0, maxB = 0, maxT = 0;
    var curOut = null, curRun = 0;
    for (var i = 0; i < rounds.length; i++) {
      var o = rounds[i].outcome;
      if (o === curOut) curRun++;
      else { curOut = o; curRun = 1; }
      if (o === "P" && curRun > maxP) maxP = curRun;
      if (o === "B" && curRun > maxB) maxB = curRun;
      if (o === "T" && curRun > maxT) maxT = curRun;
    }

    var last = rounds[rounds.length - 1].outcome;
    var tiePaused = last === "T";

    // Surf chain with single tie bridge preserved (matches Android StreakEngine)
    var surfSide = null;
    var surfLen = 0;
    var tiesSeen = 0;
    for (var j = rounds.length - 1; j >= 0; j--) {
      var rOut = rounds[j].outcome;
      if (rOut === "T") {
        tiesSeen++;
        if (tiesSeen > 1) break;
        continue;
      }
      if (surfSide === null) {
        surfSide = rOut;
        surfLen = 1;
      } else if (rOut === surfSide) {
        surfLen++;
      } else {
        break;
      }
    }

    var blockedBySix = !!(surfSide && surfLen >= 6);
    var surfStatus = "SEM_SURF";
    var surfSummary = "Sem sequência Surf ativa.";

    if (blockedBySix) {
      surfStatus = "BLOQUEADO_6_MAIS";
      surfSummary = "Sequência de " + surfLen + "x " + (surfSide === "P" ? "Azul" : "Vermelho") + " — Regra 6+ bloqueia entrada.";
    } else if (tiePaused && surfLen >= 3) {
      surfStatus = "PAUSA_EMPATE";
      surfSummary = "Empate interrompeu temporariamente o Surf (" + surfLen + "x). Aguardar confirmação.";
    } else if (surfLen >= 3 && surfSide) {
      surfStatus = "SURF_ATIVO";
      surfSummary = "Surf " + surfLen + "x " + (surfSide === "P" ? "Azul" : "Vermelho") + " ativo.";
    } else if (surfLen === 2 && !tiePaused && surfSide) {
      surfStatus = "INICIO_SURF";
      surfSummary = "Possível início de Surf (2x " + (surfSide === "P" ? "Azul" : "Vermelho") + "). Aguardar 3.ª.";
    }

    return {
      currentSide: curOut,
      currentLength: curRun,
      maxP: maxP,
      maxB: maxB,
      maxT: maxT,
      surfStatus: surfStatus,
      surfSide: surfSide,
      surfLength: surfLen,
      blockedBySix: blockedBySix,
      tiePaused: tiePaused,
      surfSummary: surfSummary
    };
  }

  function analyzeTies(rounds) {
    var total = rounds.length;
    var totalTies = 0;
    var lastTieIdx = -1;
    var intervals = [];

    for (var i = 0; i < total; i++) {
      if (rounds[i].outcome === "T") {
        totalTies++;
        if (lastTieIdx >= 0) intervals.push(i - lastTieIdx);
        lastTieIdx = i;
      }
    }

    var roundsSinceLastTie = lastTieIdx >= 0 ? (total - 1 - lastTieIdx) : total;
    var observedPct = total > 0 ? (totalTies / total) * 100 : 0;
    var meanInterval = intervals.length > 0
      ? intervals.reduce(function (a, b) { return a + b; }, 0) / intervals.length
      : null;

    var alerts = [];
    if (total >= 8 && roundsSinceLastTie === 0) {
      alerts.push("Empate acabou de sair na última jogada (pausa de proteção recomendada).");
    } else if (total >= 20 && roundsSinceLastTie >= 20) {
      alerts.push(roundsSinceLastTie + " jogadas sem Empate (acima da média 2d6 ~9 rodadas).");
    }

    return {
      totalTies: totalTies,
      roundsSinceLastTie: roundsSinceLastTie,
      observedPct: observedPct,
      theoreticalPct: THEORETICAL_TIE_PCT,
      meanInterval: meanInterval,
      alerts: alerts
    };
  }

  function buildBeadPlate(rounds) {
    return rounds.map(function (r, idx) {
      return {
        roundNumber: r.roundNumber,
        outcome: r.outcome,
        winningTotal: r.winningTotal,
        row: idx % BEAD_ROWS,
        col: Math.floor(idx / BEAD_ROWS)
      };
    });
  }

  function analyzeSession(rounds) {
    var total = rounds.length;
    var countP = 0, countB = 0, countT = 0;
    for (var i = 0; i < total; i++) {
      if (rounds[i].outcome === "P") countP++;
      else if (rounds[i].outcome === "B") countB++;
      else countT++;
    }

    var streaks = analyzeStreaks(rounds);
    var ties = analyzeTies(rounds);
    var beadPlate = buildBeadPlate(rounds);

    var pPct = total > 0 ? (countP / total) * 100 : 44.44;
    var bPct = total > 0 ? (countB / total) * 100 : 44.44;
    var tPct = total > 0 ? (countT / total) * 100 : 11.11;

    var entryDecision = "NAO_APOSTAR";
    var recommendedBet = "NONE";
    var confidencePct = 0;
    var reason = "Mínimo de 8 jogadas para leitura consistente.";

    if (total >= 8) {
      if (streaks.blockedBySix) {
        reason = streaks.surfSummary;
      } else if (streaks.tiePaused) {
        reason = "Empate recente — aguardar confirmação da próxima cor.";
      } else if (streaks.surfStatus === "SURF_ATIVO" && streaks.surfSide) {
        entryDecision = "PODES_APOSTAR";
        recommendedBet = streaks.surfSide === "P" ? "PT" : "BT";
        confidencePct = Math.min(76, 62 + streaks.surfLength * 3);
        reason = streaks.surfSummary + " Entrada favorável com proteção Empate.";
      } else {
        // Check 1-1 alternation (P-B-P-B) or 2-2 block (P-P-B-B-P)
        var nonTies = rounds.filter(function (r) { return r.outcome !== "T"; });
        if (nonTies.length >= 4) {
          var n = nonTies.length;
          var a = nonTies[n - 4].outcome;
          var b = nonTies[n - 3].outcome;
          var c = nonTies[n - 2].outcome;
          var d = nonTies[n - 1].outcome;
          if (a !== b && b !== c && c !== d) {
            entryDecision = "PODES_APOSTAR";
            recommendedBet = d === "P" ? "BT" : "PT";
            confidencePct = 66;
            reason = "Alternância limpa 1-1 detetada (" + a + "-" + b + "-" + c + "-" + d + ").";
          } else if (a === b && b !== c && c === d) {
            entryDecision = "PODES_APOSTAR";
            recommendedBet = d === "P" ? "BT" : "PT";
            confidencePct = 65;
            reason = "Bloco 2-2 detetado (" + a + a + "-" + c + d + ").";
          } else {
            reason = "Mesa sem padrão convergente forte (aguardar).";
          }
        }
      }
    }

    return {
      totalRounds: total,
      counts: { P: countP, B: countB, T: countT },
      probs: { P: pPct, B: bPct, T: tPct },
      streaks: streaks,
      ties: ties,
      beadPlate: beadPlate,
      entryDecision: entryDecision,
      recommendedBet: recommendedBet,
      confidencePct: confidencePct,
      reason: reason
    };
  }

  function exportRoundsToCsv(rounds) {
    var lines = ["roundNumber,timestamp,outcome,winningTotal,source"];
    for (var i = 0; i < rounds.length; i++) {
      var r = rounds[i];
      lines.push([
        r.roundNumber,
        r.timestamp || "",
        r.outcome,
        r.winningTotal !== null && r.winningTotal !== undefined ? r.winningTotal : "",
        r.source || "print"
      ].join(","));
    }
    return lines.join("\n");
  }

  var api = {
    buildRoundsFromBatch: buildRoundsFromBatch,
    analyzeSession: analyzeSession,
    exportRoundsToCsv: exportRoundsToCsv
  };

  if (typeof module !== "undefined" && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.BacBoAnalytics = api;
  }
})(typeof window !== "undefined" ? window : globalThis);
