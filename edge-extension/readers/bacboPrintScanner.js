(function (root) {
  "use strict";

  var GLYPH_TEMPLATES_5X7 = {
    "0": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "1": ["00100", "01100", "10100", "00100", "00100", "00100", "11111"],
    "2": ["01110", "10001", "00001", "00110", "01000", "10000", "11111"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    "4": ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    "5": ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    "6": ["01110", "10000", "10000", "11110", "10001", "10001", "01110"],
    "7": ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    "8": ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    "9": ["01110", "10001", "10001", "01111", "00001", "00001", "01110"],
    // Rejection letters so P/B/T badges are never mistaken for digits
    "P": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    "B": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"]
  };

  function rgbToHsv(r, g, b) {
    var rf = r / 255;
    var gf = g / 255;
    var bf = b / 255;
    var maxC = Math.max(rf, gf, bf);
    var minC = Math.min(rf, gf, bf);
    var delta = maxC - minC;

    var h = 0;
    if (delta > 0.0001) {
      if (maxC === rf) {
        h = 60 * (((gf - bf) / delta) % 6);
      } else if (maxC === gf) {
        h = 60 * ((bf - rf) / delta + 2);
      } else {
        h = 60 * ((rf - gf) / delta + 4);
      }
      if (h < 0) h += 360;
    }

    var s = maxC > 0 ? delta / maxC : 0;
    return [h, s, maxC];
  }

  function classifyBacBoPixelHsv(r, g, b) {
    var hsv = rgbToHsv(r, g, b);
    var h = hsv[0];
    var s = hsv[1];
    var v = hsv[2];
    if (s < 0.16 || v < 0.16) return null;
    if (s < 0.22 && v > 0.65) return null;

    if (h >= 186 && h <= 255 && s >= 0.17 && v >= 0.22) return "P";
    if ((h <= 20 || h >= 330) && s >= 0.24 && v >= 0.22) return "B";
    if ((h >= 24 && h <= 62 && s >= 0.40 && v >= 0.60) || (h >= 82 && h <= 165 && s >= 0.26)) {
      return "T";
    }
    return null;
  }

  function isWhiteGridBackgroundPixel(r, g, b) {
    var hsv = rgbToHsv(r, g, b);
    return hsv[1] <= 0.22 && hsv[2] >= 0.72;
  }

  function isWhiteGlyphPixel(r, g, b) {
    var maxC = Math.max(r, g, b);
    var minC = Math.min(r, g, b);
    var lum = (r + g + b) / 3;
    return lum >= 182 && maxC >= 195 && (maxC - minC) <= 64;
  }

  function scoreGlyphPatch(grid, gw, xStart, xEnd, yStart, yEnd, candidates) {
    var bw = xEnd - xStart + 1;
    var bh = yEnd - yStart + 1;
    if (bw < 2 || bh < 4) return null;

    var sampled = new Uint8Array(35);
    for (var ty = 0; ty < 7; ty++) {
      var sy0 = yStart + Math.floor((ty * bh) / 7);
      var sy1 = Math.max(sy0, yStart + Math.floor(((ty + 1) * bh) / 7) - 1);
      for (var tx = 0; tx < 5; tx++) {
        var sx0 = xStart + Math.floor((tx * bw) / 5);
        var sx1 = Math.max(sx0, xStart + Math.floor(((tx + 1) * bw) / 5) - 1);
        var sum = 0;
        var cnt = 0;
        for (var yy = sy0; yy <= sy1; yy++) {
          var rowOff = yy * gw;
          for (var xx = sx0; xx <= sx1; xx++) {
            sum += grid[rowOff + xx];
            cnt++;
          }
        }
        sampled[ty * 5 + tx] = cnt > 0 && sum / cnt >= 0.36 ? 1 : 0;
      }
    }

    var bestChar = null;
    var bestScore = -999;

    for (var ci = 0; ci < candidates.length; ci++) {
      var ch = candidates[ci];
      var tpl = GLYPH_TEMPLATES_5X7[ch];
      if (!tpl) continue;
      var tp = 0;
      var fp = 0;
      var fn = 0;
      for (var r = 0; r < 7; r++) {
        var rowStr = tpl[r];
        for (var c = 0; c < 5; c++) {
          var tVal = rowStr[c] === "1" ? 1 : 0;
          var sVal = sampled[r * 5 + c];
          if (tVal === 1 && sVal === 1) tp++;
          else if (tVal === 0 && sVal === 1) fp++;
          else if (tVal === 1 && sVal === 0) fn++;
        }
      }
      var union = tp + fp + fn;
      var iou = union > 0 ? tp / union : 0;
      if (iou > bestScore) {
        bestScore = iou;
        bestChar = ch;
      }
    }

    return bestChar ? { ch: bestChar, score: bestScore } : null;
  }

  /**
   * Recognizes white digits (2..12) printed inside a colored Bead Plate ball on an RGBA Uint8Array/Uint8ClampedArray.
   * Returns null for P/B/T badges or noisy patches.
   */
  function recognizeBeadBallNumber(rgbaPixels, width, height, x0, x1, y0, y1) {
    var cw = x1 - x0 + 1;
    var ch = y1 - y0 + 1;
    if (cw < 10 || ch < 10) return null;

    var padX = Math.max(1, Math.floor(cw * 0.04));
    var padY = Math.max(1, Math.floor(ch * 0.04));
    var rx0 = Math.max(0, x0 + padX);
    var rx1 = Math.min(width - 1, x1 - padX);
    var ry0 = Math.max(0, y0 + padY);
    var ry1 = Math.min(height - 1, y1 - padY);
    var rw = rx1 - rx0 + 1;
    var rh = ry1 - ry0 + 1;
    if (rw < 7 || rh < 7) return null;

    var mask = new Uint8Array(rw * rh);
    var whiteCount = 0;
    var minGX = rw;
    var maxGX = -1;
    var minGY = rh;
    var maxGY = -1;

    for (var y = ry0; y <= ry1; y++) {
      for (var x = rx0; x <= rx1; x++) {
        var idx = (y * width + x) * 4;
        var r = rgbaPixels[idx];
        var g = rgbaPixels[idx + 1];
        var b = rgbaPixels[idx + 2];
        if (isWhiteGlyphPixel(r, g, b)) {
          var lx = x - rx0;
          var ly = y - ry0;
          mask[ly * rw + lx] = 1;
          whiteCount++;
          if (lx < minGX) minGX = lx;
          if (lx > maxGX) maxGX = lx;
          if (ly < minGY) minGY = ly;
          if (ly > maxGY) maxGY = ly;
        }
      }
    }

    if (whiteCount < 6 || maxGX <= minGX || maxGY <= minGY) return null;
    var gw = maxGX - minGX + 1;
    var gh = maxGY - minGY + 1;
    if (gh < 5 || gh > rh * 0.92 || gw > rw * 0.95) return null;

    var colCounts = new Int32Array(gw);
    for (var lx2 = minGX; lx2 <= maxGX; lx2++) {
      var colSum = 0;
      for (var ly2 = minGY; ly2 <= maxGY; ly2++) {
        colSum += mask[ly2 * rw + lx2];
      }
      colCounts[lx2 - minGX] = colSum;
    }

    var splitRel = -1;
    if (gw >= 7 && gw / gh >= 0.68) {
      var minColVal = 999;
      var searchStart = Math.max(2, Math.floor(gw * 0.16));
      var searchEnd = Math.min(gw - 3, Math.floor(gw * 0.68));
      for (var k = searchStart; k <= searchEnd; k++) {
        if (colCounts[k] < minColVal) {
          minColVal = colCounts[k];
          splitRel = k;
        }
      }
      if (minColVal > Math.max(1, Math.floor(gh * 0.22))) {
        splitRel = -1;
      }
    }

    if (splitRel > 0) {
      var leftEnd = minGX + splitRel - (colCounts[splitRel] === 0 ? 1 : 0);
      var rightStart = minGX + splitRel + 1;
      while (leftEnd > minGX && colCounts[leftEnd - minGX] === 0) leftEnd--;
      while (rightStart < maxGX && colCounts[rightStart - minGX] === 0) rightStart++;
      if (leftEnd >= minGX + 1 && maxGX >= rightStart + 1) {
        var leftRes = scoreGlyphPatch(mask, rw, minGX, leftEnd, minGY, maxGY, ["1", "7", "2"]);
        var rightRes = scoreGlyphPatch(mask, rw, rightStart, maxGX, minGY, maxGY, ["0", "1", "2", "8"]);
        if (
          leftRes &&
          rightRes &&
          leftRes.ch === "1" &&
          (rightRes.ch === "0" || rightRes.ch === "1" || rightRes.ch === "2") &&
          leftRes.score >= 0.36 &&
          rightRes.score >= 0.38
        ) {
          var twoDigit = 10 + Number(rightRes.ch);
          if (twoDigit >= 10 && twoDigit <= 12) return twoDigit;
        }
      }
    }

    var singleRes = scoreGlyphPatch(
      mask,
      rw,
      minGX,
      maxGX,
      minGY,
      maxGY,
      ["2", "3", "4", "5", "6", "7", "8", "9", "P", "B", "T"]
    );
    if (!singleRes || singleRes.score < 0.42) return null;
    if (singleRes.ch === "P" || singleRes.ch === "B" || singleRes.ch === "T") return null;
    var num = Number(singleRes.ch);
    return num >= 2 && num <= 9 ? num : null;
  }

  /**
   * Deterministic offline 6-row Bead Plate detector operating on an RGBA pixel buffer.
   * Returns cells in chronological order (left->right, top->bottom).
   */
  function scanBacBoBeadPlatePixels(rgbaPixels, width, height) {
    if (!rgbaPixels || width < 48 || height < 24 || rgbaPixels.length < width * height * 4) {
      return [];
    }

    var step = Math.max(1, Math.floor(Math.min(width, height) / 90));
    var anchorMinX = width;
    var anchorMaxX = -1;
    var anchorMinY = height;
    var anchorMaxY = -1;
    var anchorCount = 0;

    for (var y = 0; y < height; y += step) {
      for (var x = 0; x < width; x += step) {
        var idx = (y * width + x) * 4;
        var hsv = rgbToHsv(rgbaPixels[idx], rgbaPixels[idx + 1], rgbaPixels[idx + 2]);
        var anyP = hsv[0] >= 188 && hsv[0] <= 254 && hsv[1] >= 0.18 && hsv[2] >= 0.22;
        var anyB = (hsv[0] <= 20 || hsv[0] >= 330) && hsv[1] >= 0.24 && hsv[2] >= 0.22;
        if (anyP || anyB) {
          anchorCount++;
          if (x < anchorMinX) anchorMinX = x;
          if (x > anchorMaxX) anchorMaxX = x;
          if (y < anchorMinY) anchorMinY = y;
          if (y > anchorMaxY) anchorMaxY = y;
        }
      }
    }

    var gridTop = 0;
    var gridBottom = height - 1;
    var scanLeft = 0;
    var scanRight = width - 1;

    if (anchorCount >= 10 && anchorMaxY > anchorMinY + 12 && anchorMaxX > anchorMinX + 12) {
      var spanY = anchorMaxY - anchorMinY;
      var padY = Math.max(2, Math.round(spanY * 0.045));
      gridTop = Math.max(0, anchorMinY - padY);
      gridBottom = Math.min(height - 1, anchorMaxY + padY);
      var estRowH = Math.max(8, Math.floor((gridBottom - gridTop) / 6));
      scanLeft = Math.max(0, anchorMinX - Math.round(estRowH * 0.25));
      scanRight = Math.min(width - 1, anchorMaxX + Math.round(estRowH * 1.15));
    }

    var gridH = gridBottom - gridTop + 1;
    var rows = gridH >= 48 ? 6 : 1;
    var rowH = gridH / rows;
    var colStep = Math.max(1, Math.round(rowH / 12));
    var yStep = Math.max(1, Math.round(rowH / 10));

    var xBins = Math.max(1, Math.floor((scanRight - scanLeft) / colStep) + 1);
    var colHits = new Int32Array(xBins);
    var yRowsChecked = 0;

    var yStartScan = gridTop + Math.max(1, Math.round(rowH * 0.12));
    var yEndScan = gridBottom - Math.round(rowH * 0.12);
    for (var yy = yStartScan; yy <= yEndScan; yy += yStep) {
      yRowsChecked++;
      for (var bi = 0; bi < xBins; bi++) {
        var xx = Math.min(scanRight, scanLeft + bi * colStep);
        var pIdx = (yy * width + xx) * 4;
        if (classifyBacBoPixelHsv(rgbaPixels[pIdx], rgbaPixels[pIdx + 1], rgbaPixels[pIdx + 2]) !== null) {
          colHits[bi]++;
        }
      }
    }
    if (yRowsChecked < 3) return [];

    var minColBinHits = Math.max(2, Math.floor(yRowsChecked / 7));
    var rawBands = [];
    var inBand = false;
    var bandStart = scanLeft;

    for (var bi2 = 0; bi2 < xBins; bi2++) {
      var xx2 = Math.min(scanRight, scanLeft + bi2 * colStep);
      if (colHits[bi2] >= minColBinHits) {
        if (!inBand) {
          inBand = true;
          bandStart = xx2;
        }
      } else if (inBand) {
        if (xx2 - bandStart >= Math.max(4, rowH * 0.35)) {
          rawBands.push([bandStart, xx2]);
        }
        inBand = false;
      }
    }
    if (inBand && scanRight - bandStart >= Math.max(4, rowH * 0.35)) {
      rawBands.push([bandStart, scanRight]);
    }

    var colIntervals = [];
    for (var bIdx = 0; bIdx < rawBands.length; bIdx++) {
      var band = rawBands[bIdx];
      var bw = band[1] - band[0];
      if (band[0] <= 2 && bw < rowH * 0.45) continue;
      var subCols = bw < rowH * 1.45 ? 1 : Math.max(1, Math.round(bw / Math.max(6, rowH * 0.98)));
      var subW = bw / subCols;
      for (var sc = 0; sc < subCols; sc++) {
        var c0 = Math.round(band[0] + sc * subW);
        var c1 = Math.round(band[0] + (sc + 1) * subW);
        if (c1 - c0 >= 4) {
          colIntervals.push([c0, c1]);
        }
      }
    }

    var cells = [];
    var acceptedColIdx = 0;

    for (var ci2 = 0; ci2 < colIntervals.length; ci2++) {
      var col = colIntervals[ci2];
      var marginX = Math.max(1, Math.floor((col[1] - col[0]) / 6));
      var x0 = Math.max(0, col[0] + marginX);
      var x1 = Math.min(width - 1, col[1] - marginX);
      if (x1 <= x0) continue;

      var cxCol = Math.floor((x0 + x1) / 2);
      var whiteBgSamples = 0;
      var colPbCount = 0;
      var bgStepY = Math.max(1, Math.floor(rowH / 6));
      for (var gy = gridTop; gy <= gridBottom; gy += bgStepY) {
        var gIdx = (gy * width + cxCol) * 4;
        var rr = rgbaPixels[gIdx];
        var gg = rgbaPixels[gIdx + 1];
        var bb = rgbaPixels[gIdx + 2];
        if (isWhiteGridBackgroundPixel(rr, gg, bb)) whiteBgSamples++;
        var outBg = classifyBacBoPixelHsv(rr, gg, bb);
        if (outBg === "P" || outBg === "B") colPbCount++;
      }
      if (colPbCount === 0 && whiteBgSamples < 2) continue;

      var colCells = [];
      for (var r = 0; r < rows; r++) {
        var y0 = Math.max(0, Math.round(gridTop + r * rowH + rowH * 0.14));
        var y1 = Math.min(height - 1, Math.round(gridTop + (r + 1) * rowH - rowH * 0.14));
        if (y1 <= y0) continue;

        var votesP = 0;
        var votesB = 0;
        var votesT = 0;
        var totalSamples = 0;
        var sx = Math.max(1, Math.floor((x1 - x0) / 4));
        var sy = Math.max(1, Math.floor((y1 - y0) / 4));

        for (var py = y0; py <= y1; py += sy) {
          for (var px = x0; px <= x1; px += sx) {
            totalSamples++;
            var p2 = (py * width + px) * 4;
            var rVal = rgbaPixels[p2];
            var gVal = rgbaPixels[p2 + 1];
            var bVal = rgbaPixels[p2 + 2];
            var out = classifyBacBoPixelHsv(rVal, gVal, bVal);
            if (out === null && whiteBgSamples >= 2) {
              var hsv2 = rgbToHsv(rVal, gVal, bVal);
              if (hsv2[0] >= 20 && hsv2[0] <= 64 && hsv2[1] >= 0.36 && hsv2[2] >= 0.50) {
                out = "T";
              }
            }
            if (out === "P") votesP++;
            else if (out === "B") votesB++;
            else if (out === "T") votesT++;
          }
        }

        var best = Math.max(votesP, votesB, votesT);
        if (totalSamples >= 4 && best >= Math.max(3, Math.floor(totalSamples * 0.20))) {
          var outcome = votesP === best ? "P" : votesT === best ? "T" : "B";
          var detectedNumber = recognizeBeadBallNumber(rgbaPixels, width, height, x0, x1, y0, y1);
          colCells.push({
            outcome: outcome,
            total: detectedNumber,
            row: r,
            col: acceptedColIdx
          });
        }
      }

      if (colCells.length > 0) {
        for (var k2 = 0; k2 < colCells.length; k2++) {
          cells.push(colCells[k2]);
        }
        acceptedColIdx++;
      }
    }

    return cells;
  }

  function extractSubRgba(rgbaPixels, fullW, rx, ry, rw, rh) {
    var out = new Uint8ClampedArray(rw * rh * 4);
    for (var y = 0; y < rh; y++) {
      var srcRow = ((ry + y) * fullW + rx) * 4;
      var dstRow = y * rw * 4;
      out.set(rgbaPixels.subarray(srcRow, srcRow + rw * 4), dstRow);
    }
    return out;
  }

  /**
   * Scans an RGBA image buffer (cropped Bead Plate or full table screenshot)
   * using the exact same lower-left quadrant and full-image fallback as Android.
   */
  function scanBacBoScreenshotPixels(rgbaPixels, w, h, fullImage, roiTopPct, roiHeightPct) {
    if (w < 24 || h < 24 || !rgbaPixels) {
      return { cells: [], outcomes: [], width: w || 0, height: h || 0, engine: "hsv-grid" };
    }

    var looksLikeCroppedPlate = w / Math.max(1, h) >= 1.9;
    var useFullImage = fullImage === null || fullImage === undefined ? looksLikeCroppedPlate : !!fullImage;
    var topPct = useFullImage ? 0 : (roiTopPct !== undefined ? roiTopPct : 64);
    var heightPct = useFullImage ? 100 : (roiHeightPct !== undefined ? roiHeightPct : 28);

    var topY = Math.max(0, Math.floor(h * (topPct / 100)));
    var cropH = Math.max(24, Math.min(h - topY, Math.floor(h * (heightPct / 100))));

    function scanRegion(rx, ry, rw, rh) {
      var safeW = Math.max(1, Math.min(rw, w - rx));
      var safeH = Math.max(1, Math.min(rh, h - ry));
      if (rx === 0 && ry === 0 && safeW === w && safeH === h) {
        return scanBacBoBeadPlatePixels(rgbaPixels, w, h);
      }
      var sub = extractSubRgba(rgbaPixels, w, rx, ry, safeW, safeH);
      return scanBacBoBeadPlatePixels(sub, safeW, safeH);
    }

    var cells = scanRegion(0, topY, w, cropH);

    // Automatic fallback to lower-left quadrant (Evolution/Kwanzabet Bead Plate position) and full image
    if (cells.length < 4 && w >= 200 && h >= 120) {
      var quadW = Math.floor(w * 0.45);
      var quadY = Math.floor(h * 0.62);
      var quadH = Math.max(24, h - quadY - Math.floor(h * 0.04));
      if (quadW >= 48 && quadH >= 24) {
        var quadCells = scanRegion(0, quadY, quadW, quadH);
        if (quadCells.length > cells.length) cells = quadCells;
      }
      if (cells.length < 4 && !useFullImage) {
        var fullCells = scanRegion(0, 0, w, h);
        if (fullCells.length > cells.length) cells = fullCells;
      }
    }

    return {
      cells: cells,
      outcomes: cells.map(function (c) { return c.outcome; }),
      width: w,
      height: h,
      engine: "hsv-grid"
    };
  }

  /**
   * Parses batch sequences in both compact ("P8 B10 T7") and Portuguese ("8 AZUL, 10 VERMELHO, 7 EMPATE") formats.
   */
  function parseBacBoBatchSequence(rawText) {
    var items = [];
    var invalidTokens = [];
    if (!rawText || !String(rawText).trim()) {
      return { items: items, invalidTokens: invalidTokens };
    }

    function mapColorToken(tok) {
      var u = String(tok || "").trim().toUpperCase();
      if (u === "P" || u === "J" || u === "AZUL" || u === "PLAYER" || u === "JOGADOR") return "P";
      if (u === "B" || u === "VERMELHO" || u === "BANKER" || u === "BANCA") return "B";
      if (u === "T" || u === "E" || u === "EMPATE" || u === "AMARELO" || u === "TIE") return "T";
      return null;
    }

    var tokens = String(rawText).trim().split(/[\s,;|/\[\]()\n\r]+/).filter(Boolean);
    var digitRegex = /^\d{1,2}$/;
    var compactRegex = /^([PBTEJ])[:\-]?(\d{1,2})?$/;

    var i = 0;
    while (i < tokens.length) {
      var upper = tokens[i].trim().toUpperCase();

      if (digitRegex.test(upper) && i + 1 < tokens.length) {
        var nextColor = mapColorToken(tokens[i + 1]);
        if (nextColor) {
          var num = parseInt(upper, 10);
          if (num >= 2 && num <= 12) {
            items.push({ outcome: nextColor, total: num });
          } else {
            invalidTokens.push(tokens[i] + " " + tokens[i + 1]);
          }
          i += 2;
          continue;
        }
      }

      var directColor = mapColorToken(upper);
      if (directColor) {
        var num2 = null;
        if (i + 1 < tokens.length && digitRegex.test(tokens[i + 1])) {
          var cand = parseInt(tokens[i + 1], 10);
          if (cand >= 2 && cand <= 12) {
            num2 = cand;
            i++;
          }
        }
        items.push({ outcome: directColor, total: num2 });
        i++;
        continue;
      }

      var match = compactRegex.exec(upper);
      if (!match) {
        invalidTokens.push(tokens[i]);
        i++;
        continue;
      }

      var letter = match[1];
      var outcome = (letter === "P" || letter === "J") ? "P" : letter === "B" ? "B" : "T";
      var total = null;
      if (match[2]) {
        var parsedNum = parseInt(match[2], 10);
        if (isNaN(parsedNum) || parsedNum < 2 || parsedNum > 12) {
          invalidTokens.push(tokens[i]);
          i++;
          continue;
        }
        total = parsedNum;
      }

      items.push({ outcome: outcome, total: total });
      i++;
    }

    return { items: items, invalidTokens: invalidTokens };
  }

  var api = {
    rgbToHsv: rgbToHsv,
    classifyBacBoPixelHsv: classifyBacBoPixelHsv,
    recognizeBeadBallNumber: recognizeBeadBallNumber,
    scanBacBoBeadPlatePixels: scanBacBoBeadPlatePixels,
    scanBacBoScreenshotPixels: scanBacBoScreenshotPixels,
    parseBacBoBatchSequence: parseBacBoBatchSequence
  };

  if (typeof module !== "undefined" && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.BacBoPrintScanner = api;
  }
})(typeof window !== "undefined" ? window : globalThis);
