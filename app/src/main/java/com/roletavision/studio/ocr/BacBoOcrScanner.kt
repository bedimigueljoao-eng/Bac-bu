package com.roletavision.studio.ocr

import android.graphics.Bitmap
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoPredictionSnapshot
import com.roletavision.studio.engine.BacBoRoundRecord
import com.roletavision.studio.engine.RawBacBoInput
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.engine.isoTimestampFromMillis
import com.roletavision.studio.engine.validateAndBuildBacBoRound
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Offline Bac Bo OCR scanner & reconciler utilities:
 * - HSV Bead Plate 2D grid scanner with 5x7 white glyph recognition (2..12)
 * - Lower-left quadrant & full-image screenshot scanning
 * - Batch sequence parser ("P8 B10 T7" and "8 AZUL, 10 VERMELHO, 7 EMPATE")
 * - Native detection intake & alignment deduplication
 */
object BacBoOcrScanner {

    private val GLYPH_TEMPLATES_5X7: Map<Char, List<String>> = mapOf(
        '0' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
        '1' to listOf("00100", "01100", "10100", "00100", "00100", "00100", "11111"),
        '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        // Rejection letters so P/B/T badges aren't mistaken for digits
        'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
        'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
        'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100")
    )

    fun processNativeBacBoDetection(
        itemsNewestFirst: List<BacBoCellEvent>,
        isFullPlate: Boolean,
        existingRounds: List<BacBoRoundRecord>,
        currentPrediction: BacBoPredictionSnapshot? = null
    ): BacBoOcrIntakeResult {
        if (itemsNewestFirst.isEmpty()) {
            return BacBoOcrIntakeResult(
                newRecords = emptyList(),
                ignoredCount = 0,
                lastDetectedSummary = "Sem leitura"
            )
        }

        val chronological = itemsNewestFirst.reversed()
        fun sig(o: BacBoOutcome, t: Int?): String = "${o.name}:${t ?: -1}"

        var toInsert = chronological

        if (isFullPlate && existingRounds.isNotEmpty()) {
            val tail = existingRounds.takeLast(min(6, existingRounds.size))
            val tailSigs = tail.map { sig(it.outcome, it.winningTotal) }
            val incomingSigs = chronological.map { sig(it.outcome, if (it.total > 0) it.total else null) }

            var matchedEndIdx = -1
            for (endIdx in incomingSigs.size downTo tailSigs.size) {
                var ok = true
                for (k in tailSigs.indices) {
                    val inc = incomingSigs[endIdx - tailSigs.size + k]
                    val prevSig = tailSigs[k]
                    if (inc != prevSig) {
                        val incParts = inc.split(":")
                        val prevParts = prevSig.split(":")
                        if (!(incParts[0] == prevParts[0] && (incParts[1] == "-1" || prevParts[1] == "-1"))) {
                            ok = false
                            break
                        }
                    }
                }
                if (ok) {
                    matchedEndIdx = endIdx
                    break
                }
            }

            if (matchedEndIdx >= 0) {
                toInsert = chronological.drop(matchedEndIdx)
            } else if (existingRounds.size >= 4) {
                val last = existingRounds.last()
                val newest = itemsNewestFirst.first()
                val newestTotal = if (newest.total > 0) newest.total else null
                if (last.outcome == newest.outcome &&
                    (last.winningTotal == newestTotal || last.winningTotal == null || newestTotal == null)
                ) {
                    toInsert = emptyList()
                }
            }
        }

        val created = mutableListOf<BacBoRoundRecord>()
        var ignored = 0
        val runningRounds = existingRounds.toMutableList()
        val isBatch = toInsert.size > 1
        val baseNow = System.currentTimeMillis()

        for ((idx, item) in toInsert.withIndex()) {
            val validTotal = if (item.total in 2..12) item.total else null
            val validP = if (item.playerTotal != null && item.playerTotal in 2..12) item.playerTotal else null
            val validB = if (item.bankerTotal != null && item.bankerTotal in 2..12) item.bankerTotal else null

            var useP = validP
            var useB = validB
            if (useP != null && useB != null) {
                val derived = when {
                    useP > useB -> BacBoOutcome.P
                    useB > useP -> BacBoOutcome.B
                    else -> BacBoOutcome.T
                }
                if (derived != item.outcome) {
                    useP = null
                    useB = null
                }
            } else {
                useP = null
                useB = null
            }

            val roundTs = if (isBatch) {
                isoTimestampFromMillis(baseNow - (toInsert.size - 1 - idx) * 20_000L)
            } else {
                isoTimestampFromMillis(baseNow)
            }

            val res = validateAndBuildBacBoRound(
                raw = RawBacBoInput(
                    outcome = item.outcome,
                    playerTotal = useP,
                    bankerTotal = useB,
                    winningTotal = validTotal,
                    source = "ocr",
                    externalSource = "android-ocr",
                    readingStatus = "confirmed",
                    timestamp = roundTs,
                    skipDuplicateWindow = isBatch
                ),
                existingRounds = runningRounds,
                predictionBefore = if (!isBatch) currentPrediction else null
            )
            if (res.valid && res.record != null) {
                created.add(res.record)
                runningRounds.add(res.record)
            } else {
                ignored++
            }
        }

        val head = itemsNewestFirst.first()
        val scorePart = when {
            head.playerTotal != null && head.playerTotal in 2..12 &&
                head.bankerTotal != null && head.bankerTotal in 2..12 ->
                " ${head.playerTotal}×${head.bankerTotal}"
            head.total in 2..12 -> " (${head.total})"
            else -> ""
        }
        val summary = "${formatOutcomeShort(head.outcome)}$scorePart"

        return BacBoOcrIntakeResult(
            newRecords = created,
            ignoredCount = ignored,
            lastDetectedSummary = summary
        )
    }

    /**
     * Converts RGB (0..255) to HSV (H: 0..360, S: 0..1, V: 0..1).
     */
    fun rgbToHsv(r: Int, g: Int, b: Int): FloatArray {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC

        var h = 0f
        if (delta > 0.0001f) {
            h = when (maxC) {
                rf -> 60f * (((gf - bf) / delta) % 6f)
                gf -> 60f * ((bf - rf) / delta + 2f)
                else -> 60f * ((rf - gf) / delta + 4f)
            }
            if (h < 0f) h += 360f
        }

        val s = if (maxC > 0f) delta / maxC else 0f
        return floatArrayOf(h, s, maxC)
    }

    /**
     * Classifies a Bac Bo Bead Plate pixel (P=Blue, B=Red, T=Gold/Mustard/Green),
     * filtering white digit ink, white/gray card background, and dark brown table felt.
     */
    fun classifyBacBoPixelHsv(r: Int, g: Int, b: Int): BacBoOutcome? {
        val hsv = rgbToHsv(r, g, b)
        val h = hsv[0]
        val s = hsv[1]
        val v = hsv[2]
        if (s < 0.16f || v < 0.16f) return null
        if (s < 0.22f && v > 0.65f) return null

        if (h in 186f..255f && s >= 0.17f && v >= 0.22f) {
            return BacBoOutcome.P
        }
        if ((h <= 20f || h >= 330f) && s >= 0.24f && v >= 0.22f) {
            return BacBoOutcome.B
        }
        if ((h in 24f..62f && s >= 0.40f && v >= 0.60f) || (h in 82f..165f && s >= 0.26f)) {
            return BacBoOutcome.T
        }
        return null
    }

    private fun isWhiteGridBackgroundPixel(r: Int, g: Int, b: Int): Boolean {
        val hsv = rgbToHsv(r, g, b)
        return hsv[1] <= 0.22f && hsv[2] >= 0.72f
    }

    private fun isWhiteGlyphPixel(r: Int, g: Int, b: Int): Boolean {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val lum = (r + g + b) / 3f
        return lum >= 182f && maxC >= 195 && (maxC - minC) <= 64
    }

    private data class GlyphMatch(val ch: Char, val score: Float)

    private fun scoreGlyphPatch(
        grid: IntArray,
        gw: Int,
        xStart: Int,
        xEnd: Int,
        yStart: Int,
        yEnd: Int,
        candidates: List<Char>
    ): GlyphMatch? {
        val bw = xEnd - xStart + 1
        val bh = yEnd - yStart + 1
        if (bw < 2 || bh < 4) return null

        val sampled = IntArray(35)
        for (ty in 0 until 7) {
            val sy0 = yStart + (ty * bh) / 7
            val sy1 = max(sy0, yStart + ((ty + 1) * bh) / 7 - 1)
            for (tx in 0 until 5) {
                val sx0 = xStart + (tx * bw) / 5
                val sx1 = max(sx0, xStart + ((tx + 1) * bw) / 5 - 1)
                var sum = 0
                var cnt = 0
                for (yy in sy0..sy1) {
                    for (xx in sx0..sx1) {
                        sum += grid[yy * gw + xx]
                        cnt++
                    }
                }
                sampled[ty * 5 + tx] = if (cnt > 0 && sum.toFloat() / cnt >= 0.36f) 1 else 0
            }
        }

        var bestChar: Char? = null
        var bestScore = -999f

        for (ch in candidates) {
            val tpl = GLYPH_TEMPLATES_5X7[ch] ?: continue
            var tp = 0
            var fp = 0
            var fn = 0
            for (r in 0 until 7) {
                val rowStr = tpl[r]
                for (c in 0 until 5) {
                    val tVal = if (rowStr[c] == '1') 1 else 0
                    val sVal = sampled[r * 5 + c]
                    when {
                        tVal == 1 && sVal == 1 -> tp++
                        tVal == 0 && sVal == 1 -> fp++
                        tVal == 1 && sVal == 0 -> fn++
                    }
                }
            }
            val union = tp + fp + fn
            val iou = if (union > 0) tp.toFloat() / union.toFloat() else 0f
            if (iou > bestScore) {
                bestScore = iou
                bestChar = ch
            }
        }

        return bestChar?.let { GlyphMatch(it, bestScore) }
    }

    /**
     * Recognizes white digits (2..12) printed inside a colored Bead Plate ball using ARGB pixels.
     * Returns null for P/B/T letters or noisy patches.
     */
    fun recognizeBeadBallNumber(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        x0: Int,
        x1: Int,
        y0: Int,
        y1: Int
    ): Int? {
        val cw = x1 - x0 + 1
        val ch = y1 - y0 + 1
        if (cw < 10 || ch < 10) return null

        val padX = max(1, floor(cw * 0.04f).toInt())
        val padY = max(1, floor(ch * 0.04f).toInt())
        val rx0 = max(0, x0 + padX)
        val rx1 = min(width - 1, x1 - padX)
        val ry0 = max(0, y0 + padY)
        val ry1 = min(height - 1, y1 - padY)
        val rw = rx1 - rx0 + 1
        val rh = ry1 - ry0 + 1
        if (rw < 7 || rh < 7) return null

        val mask = IntArray(rw * rh)
        var whiteCount = 0
        var minGX = rw
        var maxGX = -1
        var minGY = rh
        var maxGY = -1

        for (y in ry0..ry1) {
            for (x in rx0..rx1) {
                val p = argbPixels[y * width + x]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                if (isWhiteGlyphPixel(r, g, b)) {
                    val lx = x - rx0
                    val ly = y - ry0
                    mask[ly * rw + lx] = 1
                    whiteCount++
                    if (lx < minGX) minGX = lx
                    if (lx > maxGX) maxGX = lx
                    if (ly < minGY) minGY = ly
                    if (ly > maxGY) maxGY = ly
                }
            }
        }

        if (whiteCount < 6 || maxGX <= minGX || maxGY <= minGY) return null
        val gw = maxGX - minGX + 1
        val gh = maxGY - minGY + 1
        if (gh < 5 || gh > rh * 0.92f || gw > rw * 0.95f) return null

        // Vertical projection to split 10, 11, 12
        val colCounts = IntArray(gw)
        for (lx in minGX..maxGX) {
            var c = 0
            for (ly in minGY..maxGY) {
                c += mask[ly * rw + lx]
            }
            colCounts[lx - minGX] = c
        }

        var splitRel = -1
        if (gw >= 7 && gw.toFloat() / gh.toFloat() >= 0.68f) {
            var minColVal = 999
            val searchStart = max(2, floor(gw * 0.16f).toInt())
            val searchEnd = min(gw - 3, floor(gw * 0.68f).toInt())
            for (k in searchStart..searchEnd) {
                if (colCounts[k] < minColVal) {
                    minColVal = colCounts[k]
                    splitRel = k
                }
            }
            if (minColVal > max(1, floor(gh * 0.22f).toInt())) {
                splitRel = -1
            }
        }

        if (splitRel > 0) {
            var leftEnd = minGX + splitRel - if (colCounts[splitRel] == 0) 1 else 0
            var rightStart = minGX + splitRel + 1
            while (leftEnd > minGX && colCounts[leftEnd - minGX] == 0) leftEnd--
            while (rightStart < maxGX && colCounts[rightStart - minGX] == 0) rightStart++
            if (leftEnd >= minGX + 1 && maxGX >= rightStart + 1) {
                val leftRes = scoreGlyphPatch(mask, rw, minGX, leftEnd, minGY, maxGY, listOf('1', '7', '2'))
                val rightRes = scoreGlyphPatch(mask, rw, rightStart, maxGX, minGY, maxGY, listOf('0', '1', '2', '8'))
                if (leftRes != null && rightRes != null &&
                    leftRes.ch == '1' &&
                    (rightRes.ch == '0' || rightRes.ch == '1' || rightRes.ch == '2') &&
                    leftRes.score >= 0.36f &&
                    rightRes.score >= 0.38f
                ) {
                    val value = 10 + (rightRes.ch - '0')
                    if (value in 10..12) return value
                }
            }
        }

        val singleRes = scoreGlyphPatch(
            mask, rw, minGX, maxGX, minGY, maxGY,
            listOf('2', '3', '4', '5', '6', '7', '8', '9', 'P', 'B', 'T')
        ) ?: return null
        if (singleRes.score < 0.42f) return null
        if (singleRes.ch == 'P' || singleRes.ch == 'B' || singleRes.ch == 'T') return null
        val num = singleRes.ch - '0'
        return if (num in 2..9) num else null
    }

    /**
     * Deterministic offline 6-row Bead Plate detector operating on an ARGB IntArray pixel buffer.
     * Returns cells in chronological order (left->right, top->bottom).
     */
    fun scanBacBoBeadPlatePixels(
        argbPixels: IntArray,
        width: Int,
        height: Int
    ): List<BacBoScannedCell> {
        if (width < 48 || height < 24 || argbPixels.size < width * height) return emptyList()

        val step = max(1, min(width, height) / 90)
        var anchorMinX = width
        var anchorMaxX = -1
        var anchorMinY = height
        var anchorMaxY = -1
        var anchorCount = 0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val p = argbPixels[y * width + x]
                val hsv = rgbToHsv((p ushr 16) and 0xFF, (p ushr 8) and 0xFF, p and 0xFF)
                val anyP = hsv[0] in 188f..254f && hsv[1] >= 0.18f && hsv[2] >= 0.22f
                val anyB = (hsv[0] <= 20f || hsv[0] >= 330f) && hsv[1] >= 0.24f && hsv[2] >= 0.22f
                if (anyP || anyB) {
                    anchorCount++
                    if (x < anchorMinX) anchorMinX = x
                    if (x > anchorMaxX) anchorMaxX = x
                    if (y < anchorMinY) anchorMinY = y
                    if (y > anchorMaxY) anchorMaxY = y
                }
                x += step
            }
            y += step
        }

        var gridTop = 0
        var gridBottom = height - 1
        var scanLeft = 0
        var scanRight = width - 1

        if (anchorCount >= 10 && anchorMaxY > anchorMinY + 12 && anchorMaxX > anchorMinX + 12) {
            val spanY = anchorMaxY - anchorMinY
            val padY = max(2, (spanY * 0.045f).roundToInt())
            gridTop = max(0, anchorMinY - padY)
            gridBottom = min(height - 1, anchorMaxY + padY)
            val estRowH = max(8, (gridBottom - gridTop) / 6)
            scanLeft = max(0, anchorMinX - (estRowH * 0.25f).roundToInt())
            scanRight = min(width - 1, anchorMaxX + (estRowH * 1.15f).roundToInt())
        }

        val gridH = gridBottom - gridTop + 1
        val rows = if (gridH >= 48) 6 else 1
        val rowH = gridH.toFloat() / rows.toFloat()
        val colStep = max(1, (rowH / 12f).roundToInt())
        val yStep = max(1, (rowH / 10f).roundToInt())

        val xBins = max(1, (scanRight - scanLeft) / colStep + 1)
        val colHits = IntArray(xBins)
        var yRowsChecked = 0

        val yStartScan = gridTop + max(1, (rowH * 0.12f).roundToInt())
        val yEndScan = gridBottom - (rowH * 0.12f).roundToInt()
        var yy = yStartScan
        while (yy <= yEndScan) {
            yRowsChecked++
            for (bi in 0 until xBins) {
                val xx = min(scanRight, scanLeft + bi * colStep)
                val p = argbPixels[yy * width + xx]
                if (classifyBacBoPixelHsv((p ushr 16) and 0xFF, (p ushr 8) and 0xFF, p and 0xFF) != null) {
                    colHits[bi]++
                }
            }
            yy += yStep
        }
        if (yRowsChecked < 3) return emptyList()

        val minColBinHits = max(2, yRowsChecked / 7)
        val rawBands = mutableListOf<IntRange>()
        var inBand = false
        var bandStart = scanLeft

        for (bi in 0 until xBins) {
            val xx = min(scanRight, scanLeft + bi * colStep)
            if (colHits[bi] >= minColBinHits) {
                if (!inBand) {
                    inBand = true
                    bandStart = xx
                }
            } else if (inBand) {
                if (xx - bandStart >= max(4f, rowH * 0.35f)) {
                    rawBands.add(bandStart..xx)
                }
                inBand = false
            }
        }
        if (inBand && scanRight - bandStart >= max(4f, rowH * 0.35f)) {
            rawBands.add(bandStart..scanRight)
        }

        val colIntervals = mutableListOf<IntRange>()
        for (band in rawBands) {
            val bw = band.last - band.first
            if (band.first <= 2 && bw < rowH * 0.45f) continue
            val subCols = if (bw < rowH * 1.45f) {
                1
            } else {
                max(1, (bw / max(6f, rowH * 0.98f)).roundToInt())
            }
            val subW = bw.toFloat() / subCols.toFloat()
            for (sc in 0 until subCols) {
                val c0 = (band.first + sc * subW).roundToInt()
                val c1 = (band.first + (sc + 1) * subW).roundToInt()
                if (c1 - c0 >= 4) {
                    colIntervals.add(c0..c1)
                }
            }
        }

        val cells = mutableListOf<BacBoScannedCell>()
        var acceptedColIdx = 0

        for (col in colIntervals) {
            val marginX = max(1, (col.last - col.first) / 6)
            val x0 = max(0, col.first + marginX)
            val x1 = min(width - 1, col.last - marginX)
            if (x1 <= x0) continue

            val cxCol = (x0 + x1) / 2
            var whiteBgSamples = 0
            var colPbCount = 0
            val bgStepY = max(1, (rowH / 6f).toInt())
            var gy = gridTop
            while (gy <= gridBottom) {
                val p = argbPixels[gy * width + cxCol]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                if (isWhiteGridBackgroundPixel(r, g, b)) whiteBgSamples++
                val out = classifyBacBoPixelHsv(r, g, b)
                if (out == BacBoOutcome.P || out == BacBoOutcome.B) colPbCount++
                gy += bgStepY
            }
            if (colPbCount == 0 && whiteBgSamples < 2) continue

            val colCells = mutableListOf<BacBoScannedCell>()
            for (r in 0 until rows) {
                val y0 = max(0, (gridTop + r * rowH + rowH * 0.14f).roundToInt())
                val y1 = min(height - 1, (gridTop + (r + 1) * rowH - rowH * 0.14f).roundToInt())
                if (y1 <= y0) continue

                var votesP = 0
                var votesB = 0
                var votesT = 0
                var totalSamples = 0
                val sx = max(1, (x1 - x0) / 4)
                val sy = max(1, (y1 - y0) / 4)

                var py = y0
                while (py <= y1) {
                    var px = x0
                    while (px <= x1) {
                        totalSamples++
                        val p = argbPixels[py * width + px]
                        val rVal = (p ushr 16) and 0xFF
                        val gVal = (p ushr 8) and 0xFF
                        val bVal = p and 0xFF
                        var out = classifyBacBoPixelHsv(rVal, gVal, bVal)
                        if (out == null && whiteBgSamples >= 2) {
                            val hsv = rgbToHsv(rVal, gVal, bVal)
                            if (hsv[0] in 20f..64f && hsv[1] >= 0.36f && hsv[2] >= 0.50f) {
                                out = BacBoOutcome.T
                            }
                        }
                        when (out) {
                            BacBoOutcome.P -> votesP++
                            BacBoOutcome.B -> votesB++
                            BacBoOutcome.T -> votesT++
                            null -> Unit
                        }
                        px += sx
                    }
                    py += sy
                }

                val best = max(votesP, max(votesB, votesT))
                if (totalSamples >= 4 && best >= max(3, (totalSamples * 0.20f).toInt())) {
                    val outcome = when {
                        votesP == best -> BacBoOutcome.P
                        votesT == best -> BacBoOutcome.T
                        else -> BacBoOutcome.B
                    }
                    val detectedNumber = recognizeBeadBallNumber(argbPixels, width, height, x0, x1, y0, y1)
                    colCells.add(
                        BacBoScannedCell(
                            outcome = outcome,
                            total = detectedNumber,
                            row = r,
                            col = acceptedColIdx
                        )
                    )
                }
            }

            if (colCells.isNotEmpty()) {
                cells.addAll(colCells)
                acceptedColIdx++
            }
        }

        return cells
    }

    /**
     * Scans an Android Bitmap (either cropped Bead Plate or full table screenshot) offline via HSV 2D grid.
     */
    fun scanBacBoScreenshotBitmap(
        bitmap: Bitmap,
        fullImage: Boolean? = null,
        roiTopPct: Float = 64f,
        roiHeightPct: Float = 28f
    ): BacBoScreenshotScanResult {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 24 || h < 24) {
            return BacBoScreenshotScanResult(emptyList(), emptyList(), w, h, "hsv-grid")
        }

        val looksLikeCroppedPlate = w.toFloat() / max(1, h).toFloat() >= 1.9f
        val useFullImage = fullImage ?: looksLikeCroppedPlate
        val topPct = if (useFullImage) 0f else roiTopPct
        val heightPct = if (useFullImage) 100f else roiHeightPct

        val topY = max(0, (h * (topPct / 100f)).toInt())
        val cropH = max(24, min(h - topY, (h * (heightPct / 100f)).toInt()))

        fun scanRegion(rx: Int, ry: Int, rw: Int, rh: Int): List<BacBoScannedCell> {
            val safeW = rw.coerceIn(1, w - rx)
            val safeH = rh.coerceIn(1, h - ry)
            val px = IntArray(safeW * safeH)
            bitmap.getPixels(px, 0, safeW, rx, ry, safeW, safeH)
            return scanBacBoBeadPlatePixels(px, safeW, safeH)
        }

        var cells = scanRegion(0, topY, w, cropH)

        // Automatic fallback to lower-left quadrant (Evolution/Kwanzabet Bead Plate position) and full image
        if (cells.size < 4 && w >= 200 && h >= 120) {
            val quadW = (w * 0.45f).toInt()
            val quadY = (h * 0.62f).toInt()
            val quadH = max(24, h - quadY - (h * 0.04f).toInt())
            if (quadW >= 48 && quadH >= 24) {
                val quadCells = scanRegion(0, quadY, quadW, quadH)
                if (quadCells.size > cells.size) cells = quadCells
            }
            if (cells.size < 4 && !useFullImage) {
                val fullCells = scanRegion(0, 0, w, h)
                if (fullCells.size > cells.size) cells = fullCells
            }
        }

        return BacBoScreenshotScanResult(
            cells = cells,
            outcomes = cells.map { it.outcome },
            width = w,
            height = h,
            engine = "hsv-grid"
        )
    }

    /**
     * Parses batch sequences in both compact ("P8 B10 T7") and Portuguese ("8 AZUL, 10 VERMELHO, 7 EMPATE") formats.
     */
    fun parseBacBoBatchSequence(rawText: String): BacBoBatchParseResult {
        val items = mutableListOf<BacBoBatchItem>()
        val invalidTokens = mutableListOf<String>()

        if (rawText.isBlank()) {
            return BacBoBatchParseResult(items, invalidTokens)
        }

        fun mapColorToken(tok: String): BacBoOutcome? = when (tok.trim().uppercase()) {
            "P", "J", "AZUL", "PLAYER", "JOGADOR" -> BacBoOutcome.P
            "B", "VERMELHO", "BANKER", "BANCA" -> BacBoOutcome.B
            "T", "E", "EMPATE", "AMARELO", "TIE" -> BacBoOutcome.T
            else -> null
        }

        val tokens = rawText.trim()
            .split(Regex("[\\s,;|\\n\\r/\\[\\]()]+"))
            .filter { it.isNotBlank() }

        val digitRegex = Regex("^\\d{1,2}$")
        val compactRegex = Regex("^([PBTEJ])[:\\-]?(\\d{1,2})?$")

        var i = 0
        while (i < tokens.size) {
            val upper = tokens[i].trim().uppercase()

            // Format "8 AZUL" / "10 VERMELHO" / "7 EMPATE"
            if (digitRegex.matches(upper) && i + 1 < tokens.size) {
                val nextColor = mapColorToken(tokens[i + 1])
                if (nextColor != null) {
                    val num = upper.toIntOrNull()
                    if (num != null && num in 2..12) {
                        items.add(BacBoBatchItem(outcome = nextColor, total = num))
                    } else {
                        invalidTokens.add("${tokens[i]} ${tokens[i + 1]}")
                    }
                    i += 2
                    continue
                }
            }

            // Format "AZUL 8" / "VERMELHO 10"
            val directColor = mapColorToken(upper)
            if (directColor != null) {
                var num: Int? = null
                if (i + 1 < tokens.size && digitRegex.matches(tokens[i + 1])) {
                    val candidate = tokens[i + 1].toIntOrNull()
                    if (candidate != null && candidate in 2..12) {
                        num = candidate
                        i++
                    }
                }
                items.add(BacBoBatchItem(outcome = directColor, total = num))
                i++
                continue
            }

            val match = compactRegex.matchEntire(upper)
            if (match == null) {
                invalidTokens.add(tokens[i])
                i++
                continue
            }

            val letter = match.groupValues[1]
            val outcome = when (letter) {
                "P", "J" -> BacBoOutcome.P
                "B" -> BacBoOutcome.B
                else -> BacBoOutcome.T
            }

            val numGroup = match.groupValues[2]
            var total: Int? = null
            if (numGroup.isNotEmpty()) {
                val parsedNum = numGroup.toIntOrNull()
                if (parsedNum == null || parsedNum !in 2..12) {
                    invalidTokens.add(tokens[i])
                    i++
                    continue
                }
                total = parsedNum
            }

            items.add(BacBoBatchItem(outcome = outcome, total = total))
            i++
        }

        return BacBoBatchParseResult(items, invalidTokens)
    }

    fun buildPreSessionBacBoRounds(
        items: List<BacBoBatchItem>,
        existingRounds: List<BacBoRoundRecord>,
        replace: Boolean
    ): List<BacBoRoundRecord> {
        val running = if (replace) mutableListOf() else existingRounds.toMutableList()
        val now = System.currentTimeMillis()
        val spacingMs = 20_000L

        items.forEachIndexed { idx, item ->
            val ts = isoTimestampFromMillis(now - (items.size - idx) * spacingMs)
            val res = validateAndBuildBacBoRound(
                raw = RawBacBoInput(
                    outcome = item.outcome,
                    winningTotal = if (item.total != null && item.total in 2..12) item.total else null,
                    source = "import",
                    externalSource = "manual-panel",
                    timestamp = ts,
                    skipDuplicateWindow = true
                ),
                existingRounds = running,
                predictionBefore = null
            )
            if (res.valid && res.record != null) {
                running.add(res.record)
            }
        }
        return running
    }
}
