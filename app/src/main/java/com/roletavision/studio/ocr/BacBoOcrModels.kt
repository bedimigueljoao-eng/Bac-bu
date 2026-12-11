package com.roletavision.studio.ocr

import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoRoundRecord

data class BacBoCellEvent(
    val outcome: BacBoOutcome,
    val total: Int = -1,
    val playerTotal: Int? = null,
    val bankerTotal: Int? = null,
    val centerX: Int = 0,
    val centerY: Int = 0,
    val boxHeight: Int = 0,
    val colorFallback: Boolean = false
)

data class BacBoOcrIntakeResult(
    val newRecords: List<BacBoRoundRecord>,
    val ignoredCount: Int,
    val lastDetectedSummary: String
)

data class BacBoScannedCell(
    val outcome: BacBoOutcome,
    val total: Int?,
    val row: Int,
    val col: Int
)

data class BacBoScreenshotScanResult(
    val cells: List<BacBoScannedCell>,
    val outcomes: List<BacBoOutcome>,
    val width: Int,
    val height: Int,
    val engine: String = "hsv-grid",
    val notes: String? = null
)

data class BacBoBatchItem(
    val outcome: BacBoOutcome,
    val total: Int? = null
)

data class BacBoBatchParseResult(
    val items: List<BacBoBatchItem>,
    val invalidTokens: List<String>
)
