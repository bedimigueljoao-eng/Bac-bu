(function () {
  "use strict";

  var STORAGE_KEY = "roletavision_bacbo_rounds_v2";
  var rounds = [];
  var stagedItems = [];
  var selectedNum = null;
  var historyFilter = "ALL";

  var Scanner = window.BacBoPrintScanner;
  var Analytics = window.BacBoAnalytics;

  // DOM refs
  var roundBadge = document.getElementById("roundBadge");
  var decisionBanner = document.getElementById("decisionBanner");
  var decisionLabel = document.getElementById("decisionLabel");
  var decisionReason = document.getElementById("decisionReason");
  var betOptionBadge = document.getElementById("betOptionBadge");
  var probLabel = document.getElementById("probLabel");

  var cropPlateOnly = document.getElementById("cropPlateOnly");
  var dropZone = document.getElementById("dropZone");
  var printFileInput = document.getElementById("printFileInput");
  var captureTabBtn = document.getElementById("captureTabBtn");
  var scanStatus = document.getElementById("scanStatus");
  var stagedContainer = document.getElementById("stagedContainer");
  var stagedSummary = document.getElementById("stagedSummary");
  var stagedChips = document.getElementById("stagedChips");
  var clearStagedBtn = document.getElementById("clearStagedBtn");
  var appendStagedBtn = document.getElementById("appendStagedBtn");
  var replaceStagedBtn = document.getElementById("replaceStagedBtn");

  var numGrid = document.getElementById("numGrid");
  var addPBtn = document.getElementById("addPBtn");
  var addTBtn = document.getElementById("addTBtn");
  var addBBtn = document.getElementById("addBBtn");
  var batchInput = document.getElementById("batchInput");
  var applyBatchBtn = document.getElementById("applyBatchBtn");
  var undoBtn = document.getElementById("undoBtn");
  var resetBtn = document.getElementById("resetBtn");

  var countsLine = document.getElementById("countsLine");
  var beadPlateGrid = document.getElementById("beadPlateGrid");
  var surfStatusBadge = document.getElementById("surfStatusBadge");
  var surfSummaryText = document.getElementById("surfSummaryText");
  var statsGrid = document.getElementById("statsGrid");
  var tieStatsBody = document.getElementById("tieStatsBody");
  var historyList = document.getElementById("historyList");
  var exportJsonBtn = document.getElementById("exportJsonBtn");
  var exportCsvBtn = document.getElementById("exportCsvBtn");
  var importJsonInput = document.getElementById("importJsonInput");
  var decodeCanvas = document.getElementById("decodeCanvas");

  function saveRounds(nextRounds, done) {
    rounds = nextRounds;
    chrome.storage.local.set({ [STORAGE_KEY]: rounds }, function () {
      renderAll();
      if (done) done();
    });
  }

  function formatBetShort(bet) {
    if (bet === "PT") return "Azul + Amarelo";
    if (bet === "BT") return "Vermelho + Amarelo";
    if (bet === "P") return "Azul";
    if (bet === "B") return "Vermelho";
    if (bet === "T") return "Amarelo";
    return "Aguardar";
  }

  function formatOutcomeName(o) {
    if (o === "P") return "Azul (P)";
    if (o === "B") return "Vermelho (B)";
    return "Empate (T)";
  }

  function renderNumberButtons() {
    numGrid.innerHTML = "";
    for (var n = 2; n <= 12; n++) {
      (function (val) {
        var btn = document.createElement("button");
        btn.type = "button";
        btn.className = "num-btn" + (selectedNum === val ? " selected" : "");
        btn.textContent = String(val);
        btn.addEventListener("click", function () {
          selectedNum = selectedNum === val ? null : val;
          renderNumberButtons();
        });
        numGrid.appendChild(btn);
      })(n);
    }
  }

  function renderStaged() {
    if (!stagedItems.length) {
      stagedContainer.classList.add("hidden");
      stagedChips.innerHTML = "";
      return;
    }
    stagedContainer.classList.remove("hidden");
    var withNum = stagedItems.filter(function (c) { return c.total !== null && c.total !== undefined; }).length;
    stagedSummary.textContent = stagedItems.length + " células (" + withNum + " c/ número). Clique para alternar cor:";
    stagedChips.innerHTML = "";

    stagedItems.forEach(function (item, idx) {
      var chip = document.createElement("span");
      chip.className = "cell-chip cell-" + item.outcome;
      chip.title = "Clique para mudar P -> B -> T";

      var label = document.createElement("span");
      label.textContent = item.outcome + (item.total ? String(item.total) : "");
      chip.appendChild(label);

      var rm = document.createElement("span");
      rm.className = "cell-remove";
      rm.textContent = "×";
      rm.title = "Remover célula";
      rm.addEventListener("click", function (ev) {
        ev.stopPropagation();
        stagedItems.splice(idx, 1);
        renderStaged();
      });
      chip.appendChild(rm);

      chip.addEventListener("click", function () {
        var next = item.outcome === "P" ? "B" : item.outcome === "B" ? "T" : "P";
        stagedItems[idx] = { outcome: next, total: item.total };
        renderStaged();
      });
      stagedChips.appendChild(chip);
    });
  }

  function renderAll() {
    var report = Analytics.analyzeSession(rounds);

    roundBadge.textContent = report.totalRounds + (report.totalRounds === 1 ? " jogada" : " jogadas");
    undoBtn.disabled = report.totalRounds === 0;

    var isGo = report.entryDecision === "PODES_APOSTAR";
    decisionBanner.className = "decision-card " + (isGo ? "decision-go" : "decision-wait");
    decisionLabel.textContent = isGo ? "PODES APOSTAR" : "NÃO APOSTAR";
    decisionReason.textContent = report.reason;
    betOptionBadge.textContent = formatBetShort(report.recommendedBet);
    probLabel.textContent = report.confidencePct > 0 ? report.confidencePct + "%" : "--%";

    countsLine.textContent = "P:" + report.counts.P + " · B:" + report.counts.B + " · T:" + report.counts.T;

    beadPlateGrid.innerHTML = "";
    report.beadPlate.forEach(function (cell) {
      var el = document.createElement("div");
      el.className = "bead-ball cell-" + cell.outcome;
      el.textContent = cell.winningTotal ? String(cell.winningTotal) : cell.outcome;
      el.title = "#" + cell.roundNumber + " " + formatOutcomeName(cell.outcome);
      beadPlateGrid.appendChild(el);
    });

    surfStatusBadge.textContent = report.streaks.surfStatus.replace(/_/g, " ");
    surfSummaryText.textContent = report.streaks.surfSummary;

    statsGrid.innerHTML = [
      { v: report.counts.P + " (" + report.probs.P.toFixed(1) + "%)", l: "Azul (P) · Máx " + report.streaks.maxP + "x" },
      { v: report.counts.B + " (" + report.probs.B.toFixed(1) + "%)", l: "Verm. (B) · Máx " + report.streaks.maxB + "x" },
      { v: report.counts.T + " (" + report.probs.T.toFixed(1) + "%)", l: "Emp. (T) · Máx " + report.streaks.maxT + "x" }
    ].map(function (b) {
      return '<div class="stat-box"><div class="stat-val">' + b.v + '</div><div class="stat-lbl">' + b.l + "</div></div>";
    }).join("");

    var tieMean = report.ties.meanInterval !== null ? report.ties.meanInterval.toFixed(1) + " jog." : "--";
    tieStatsBody.innerHTML =
      "Empates observados: <strong>" + report.ties.totalTies + "</strong> (" +
      report.ties.observedPct.toFixed(1) + "% vs teórico 11.11%)<br>" +
      "Jogadas sem Empate: <strong>" + report.ties.roundsSinceLastTie + "</strong> · Intervalo médio: <strong>" + tieMean + "</strong>" +
      (report.ties.alerts.length ? "<br><span style='color:#fbbf24'>" + report.ties.alerts.join(" ") + "</span>" : "");

    var filtered = rounds.filter(function (r) {
      return historyFilter === "ALL" || r.outcome === historyFilter;
    }).slice().reverse().slice(0, 80);

    historyList.innerHTML = "";
    if (!filtered.length) {
      historyList.innerHTML = '<div class="muted">Sem jogadas para este filtro.</div>';
    } else {
      filtered.forEach(function (r) {
        var row = document.createElement("div");
        row.className = "history-item";
        var numTxt = r.winningTotal ? " · Nº " + r.winningTotal : "";
        row.innerHTML =
          '<span><strong>#' + r.roundNumber + "</strong> " + formatOutcomeName(r.outcome) + numTxt + "</span>" +
          '<span class="muted">' + (r.source || "print") + "</span>";
        historyList.appendChild(row);
      });
    }
  }

  function scanImageSource(imgSrc, forcedFullImage) {
    scanStatus.textContent = "A analisar print no leitor único HSV 2D...";
    var img = new Image();
    img.onload = function () {
      var w = img.naturalWidth || img.width;
      var h = img.naturalHeight || img.height;
      if (w < 24 || h < 24) {
        scanStatus.textContent = "Imagem demasiado pequena para leitura.";
        return;
      }
      decodeCanvas.width = w;
      decodeCanvas.height = h;
      var ctx = decodeCanvas.getContext("2d", { willReadFrequently: true });
      ctx.drawImage(img, 0, 0, w, h);
      var imageData = ctx.getImageData(0, 0, w, h);

      var useFull = forcedFullImage !== null && forcedFullImage !== undefined
        ? forcedFullImage
        : cropPlateOnly.checked;

      var result = Scanner.scanBacBoScreenshotPixels(imageData.data, w, h, useFull);
      stagedItems = result.cells.map(function (c) {
        return { outcome: c.outcome, total: c.total };
      });
      if (!stagedItems.length) {
        scanStatus.textContent = "Nenhuma bola azul/vermelha/dourada detetada. Tente recortar mais perto da grelha.";
      } else {
        var withNum = stagedItems.filter(function (c) { return c.total !== null; }).length;
        scanStatus.textContent = "Detetadas " + stagedItems.length + " células (" + withNum + " com número 2–12).";
      }
      renderStaged();
    };
    img.onerror = function () {
      scanStatus.textContent = "Erro ao carregar a imagem selecionada.";
    };
    img.src = imgSrc;
  }

  function handleFileOrBlob(file) {
    if (!file) return;
    var reader = new FileReader();
    reader.onload = function (ev) {
      if (ev.target && ev.target.result) {
        scanImageSource(ev.target.result, cropPlateOnly.checked);
      }
    };
    reader.readAsDataURL(file);
  }

  // Tab switching
  document.querySelectorAll(".tab").forEach(function (tabBtn) {
    tabBtn.addEventListener("click", function () {
      var target = tabBtn.getAttribute("data-tab");
      document.querySelectorAll(".tab").forEach(function (t) { t.classList.remove("active"); });
      document.querySelectorAll(".tab-panel").forEach(function (p) { p.classList.remove("active"); });
      tabBtn.classList.add("active");
      document.getElementById("tab-" + target).classList.add("active");
    });
  });

  // History filter
  document.querySelectorAll(".filter-btn").forEach(function (btn) {
    btn.addEventListener("click", function () {
      historyFilter = btn.getAttribute("data-filter");
      document.querySelectorAll(".filter-btn").forEach(function (b) { b.classList.remove("active"); });
      btn.classList.add("active");
      renderAll();
    });
  });

  // File picker, drag-drop, clipboard paste, and one-shot visible tab print capture
  printFileInput.addEventListener("change", function (ev) {
    var file = ev.target.files && ev.target.files[0];
    if (file) handleFileOrBlob(file);
    printFileInput.value = "";
  });

  dropZone.addEventListener("dragover", function (ev) {
    ev.preventDefault();
    dropZone.classList.add("drag-over");
  });
  dropZone.addEventListener("dragleave", function () {
    dropZone.classList.remove("drag-over");
  });
  dropZone.addEventListener("drop", function (ev) {
    ev.preventDefault();
    dropZone.classList.remove("drag-over");
    var file = ev.dataTransfer && ev.dataTransfer.files && ev.dataTransfer.files[0];
    if (file) handleFileOrBlob(file);
  });

  document.addEventListener("paste", function (ev) {
    var items = ev.clipboardData && ev.clipboardData.items;
    if (!items) return;
    for (var i = 0; i < items.length; i++) {
      if (items[i].type.indexOf("image") !== -1) {
        var blob = items[i].getAsFile();
        if (blob) handleFileOrBlob(blob);
        break;
      }
    }
  });

  captureTabBtn.addEventListener("click", function () {
    scanStatus.textContent = "A capturar print único da aba visível...";
    chrome.tabs.captureVisibleTab(null, { format: "png" }, function (dataUrl) {
      if (chrome.runtime.lastError || !dataUrl) {
        scanStatus.textContent = "Não foi possível capturar a aba. Use Escolher Print ou Ctrl+V.";
        return;
      }
      // Full-tab print uses lower-left Bead Plate scan + full fallback (same as Android)
      scanImageSource(dataUrl, false);
    });
  });

  clearStagedBtn.addEventListener("click", function () {
    stagedItems = [];
    scanStatus.textContent = "Pré-visualização limpa.";
    renderStaged();
  });

  appendStagedBtn.addEventListener("click", function () {
    if (!stagedItems.length) return;
    var items = stagedItems.map(function (c) { return { outcome: c.outcome, total: c.total, source: "print" }; });
    saveRounds(Analytics.buildRoundsFromBatch(items, rounds, false), function () {
      scanStatus.textContent = items.length + " jogadas anexadas à mesa.";
      stagedItems = [];
      renderStaged();
    });
  });

  replaceStagedBtn.addEventListener("click", function () {
    if (!stagedItems.length) return;
    var items = stagedItems.map(function (c) { return { outcome: c.outcome, total: c.total, source: "print" }; });
    saveRounds(Analytics.buildRoundsFromBatch(items, rounds, true), function () {
      scanStatus.textContent = "Mesa substituída com " + items.length + " jogadas.";
      stagedItems = [];
      renderStaged();
    });
  });

  function addSingleManual(outcome) {
    var next = Analytics.buildRoundsFromBatch(
      [{ outcome: outcome, total: selectedNum, source: "manual" }],
      rounds,
      false
    );
    selectedNum = null;
    renderNumberButtons();
    saveRounds(next);
  }

  addPBtn.addEventListener("click", function () { addSingleManual("P"); });
  addTBtn.addEventListener("click", function () { addSingleManual("T"); });
  addBBtn.addEventListener("click", function () { addSingleManual("B"); });

  applyBatchBtn.addEventListener("click", function () {
    var raw = batchInput.value.trim();
    if (!raw) return;
    var parsed = Scanner.parseBacBoBatchSequence(raw);
    if (!parsed.items.length) {
      scanStatus.textContent = "Formato inválido. Use P8 B10 T7 ou 8 AZUL, 10 VERMELHO.";
      return;
    }
    var items = parsed.items.map(function (c) { return { outcome: c.outcome, total: c.total, source: "batch" }; });
    saveRounds(Analytics.buildRoundsFromBatch(items, rounds, false), function () {
      batchInput.value = "";
      scanStatus.textContent = items.length + " jogadas importadas em sequência.";
    });
  });

  undoBtn.addEventListener("click", function () {
    if (!rounds.length) return;
    saveRounds(rounds.slice(0, -1));
  });

  resetBtn.addEventListener("click", function () {
    saveRounds([], function () {
      scanStatus.textContent = "Sessão zerada a 0%.";
    });
  });

  function downloadFile(filename, content, mime) {
    var blob = new Blob([content], { type: mime });
    var url = URL.createObjectURL(blob);
    var a = document.createElement("a");
    a.href = url;
    a.download = filename;
    a.click();
    setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
  }

  exportJsonBtn.addEventListener("click", function () {
    var payload = JSON.stringify({ version: 2, exportedAt: new Date().toISOString(), rounds: rounds }, null, 2);
    downloadFile("roletavision-ext-backup.json", payload, "application/json");
  });

  exportCsvBtn.addEventListener("click", function () {
    downloadFile("roletavision-ext-historico.csv", Analytics.exportRoundsToCsv(rounds), "text/csv");
  });

  importJsonInput.addEventListener("change", function (ev) {
    var file = ev.target.files && ev.target.files[0];
    if (!file) return;
    var reader = new FileReader();
    reader.onload = function (rEv) {
      try {
        var parsed = JSON.parse(String(rEv.target.result || "{}"));
        var arr = Array.isArray(parsed) ? parsed : parsed.rounds;
        if (!Array.isArray(arr)) throw new Error("JSON inválido");
        var normalized = arr.filter(function (item) {
          return item && (item.outcome === "P" || item.outcome === "B" || item.outcome === "T");
        }).map(function (item, idx) {
          return {
            id: item.id || "imp_" + (idx + 1),
            roundNumber: idx + 1,
            timestamp: item.timestamp || new Date().toISOString(),
            outcome: item.outcome,
            winningTotal: (typeof item.winningTotal === "number" && item.winningTotal >= 2 && item.winningTotal <= 12) ? item.winningTotal : null,
            source: item.source || "import"
          };
        });
        saveRounds(normalized, function () {
          scanStatus.textContent = "Backup importado (" + normalized.length + " jogadas).";
        });
      } catch (_e) {
        scanStatus.textContent = "Ficheiro JSON inválido.";
      }
    };
    reader.readAsText(file);
    importJsonInput.value = "";
  });

  // Initial load from local extension storage
  renderNumberButtons();
  chrome.storage.local.get([STORAGE_KEY], function (res) {
    rounds = Array.isArray(res[STORAGE_KEY]) ? res[STORAGE_KEY] : [];
    renderAll();
  });
})();
