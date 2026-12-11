package com.roletavision.studio.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roletavision.studio.data.AppDatabase
import com.roletavision.studio.data.AppPreferencesState
import com.roletavision.studio.data.BacBoPreferencesStore
import com.roletavision.studio.data.BacBoRepository
import com.roletavision.studio.engine.BacBoAnalysisOptions
import com.roletavision.studio.engine.BacBoBankrollConfig
import com.roletavision.studio.engine.BacBoBankrollPlan
import com.roletavision.studio.engine.BacBoBetOption
import com.roletavision.studio.engine.BacBoEngineAnalysis
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoPersistentMemory
import com.roletavision.studio.engine.BacBoRoundCycleStatus
import com.roletavision.studio.engine.BacBoRoundRecord
import com.roletavision.studio.engine.BacBoSelfTests
import com.roletavision.studio.engine.BacBoTestReport
import com.roletavision.studio.engine.EntryDecision
import com.roletavision.studio.engine.OutcomeProbabilities
import com.roletavision.studio.engine.RawBacBoInput
import com.roletavision.studio.engine.advanceBankrollAfterRound
import com.roletavision.studio.engine.analyzeBacBoEngine
import com.roletavision.studio.engine.computeBankrollPlan
import com.roletavision.studio.engine.correctBacBoRound
import com.roletavision.studio.engine.createBackupPayloadJson
import com.roletavision.studio.engine.exportRoundsToCsv
import com.roletavision.studio.engine.getBacBoRoundCycleStatus
import com.roletavision.studio.engine.parseBackupPayloadJson
import com.roletavision.studio.engine.persistentMemoryFromJson
import com.roletavision.studio.engine.validateAndBuildBacBoRound
import com.roletavision.studio.ocr.BacBoBatchItem
import com.roletavision.studio.ocr.BacBoOcrScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class MainUiState(
    val rounds: List<BacBoRoundRecord> = emptyList(),
    val prefs: AppPreferencesState = AppPreferencesState(),
    val analysis: BacBoEngineAnalysis = analyzeBacBoEngine(emptyList()),
    val bankrollPlan: BacBoBankrollPlan = computeBankrollPlan(BacBoBankrollConfig()),
    val cycleStatus: BacBoRoundCycleStatus = getBacBoRoundCycleStatus(null, System.currentTimeMillis()),
    val lastLiveResultAtMs: Long? = null,
    val stagedPreloadItems: List<BacBoBatchItem> = emptyList(),
    val stagedPreloadNote: String? = null,
    val isScanningScreenshot: Boolean = false,
    val testReport: BacBoTestReport? = null,
    val isRunningTests: Boolean = false,
    val statusBannerMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val prefsStore = BacBoPreferencesStore(application)
    private val repository = BacBoRepository(database.bacBoRoundDao(), prefsStore)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var previousProbs: OutcomeProbabilities? = null
    private var previousDecision: EntryDecision? = null

    private val sampleItems = listOf(
        BacBoBatchItem(BacBoOutcome.P, 8),
        BacBoBatchItem(BacBoOutcome.P, 9),
        BacBoBatchItem(BacBoOutcome.B, 10),
        BacBoBatchItem(BacBoOutcome.P, 7),
        BacBoBatchItem(BacBoOutcome.B, 8),
        BacBoBatchItem(BacBoOutcome.P, 9),
        BacBoBatchItem(BacBoOutcome.T, 7),
        BacBoBatchItem(BacBoOutcome.B, 10),
        BacBoBatchItem(BacBoOutcome.B, 11),
        BacBoBatchItem(BacBoOutcome.B, 9),
        BacBoBatchItem(BacBoOutcome.P, 8),
        BacBoBatchItem(BacBoOutcome.P, 10),
        BacBoBatchItem(BacBoOutcome.B, 9),
        BacBoBatchItem(BacBoOutcome.P, 7),
        BacBoBatchItem(BacBoOutcome.P, 11),
        BacBoBatchItem(BacBoOutcome.T, 6),
        BacBoBatchItem(BacBoOutcome.P, 9),
        BacBoBatchItem(BacBoOutcome.P, 10),
        BacBoBatchItem(BacBoOutcome.B, 8),
        BacBoBatchItem(BacBoOutcome.P, 10),
        BacBoBatchItem(BacBoOutcome.B, 9),
        BacBoBatchItem(BacBoOutcome.B, 11),
        BacBoBatchItem(BacBoOutcome.B, 10),
        BacBoBatchItem(BacBoOutcome.B, 8),
        BacBoBatchItem(BacBoOutcome.T, 8),
        BacBoBatchItem(BacBoOutcome.B, 9),
        BacBoBatchItem(BacBoOutcome.P, 10),
        BacBoBatchItem(BacBoOutcome.P, 8),
        BacBoBatchItem(BacBoOutcome.P, 11),
        BacBoBatchItem(BacBoOutcome.P, 9),
        BacBoBatchItem(BacBoOutcome.P, 10),
        BacBoBatchItem(BacBoOutcome.P, 7)
    )

    init {
        viewModelScope.launch {
            combine(repository.roundsFlow, repository.preferencesFlow) { rounds, prefs ->
                rounds to prefs
            }.collect { (rounds, prefs) ->
                val computed = withContext(Dispatchers.Default) {
                    val eng = analyzeBacBoEngine(
                        rounds = rounds,
                        previousProbs = previousProbs,
                        options = BacBoAnalysisOptions(
                            corteMinimoPct = prefs.bankrollConfig.corteMinimoPct,
                            maxGale = prefs.bankrollConfig.maxGale,
                            tieProtectionPct = prefs.bankrollConfig.tieProtectionPct,
                            persistentMemory = prefs.persistentMemory
                        )
                    )
                    val plan = computeBankrollPlan(prefs.bankrollConfig, eng.strategies.recommendedBet)
                    eng to plan
                }
                val eng = computed.first
                val plan = computed.second
                previousProbs = eng.probabilities.modelEstimate

                val curDec = eng.strategies.entryDecision
                if (previousDecision == EntryDecision.NAO_APOSTAR &&
                    curDec == EntryDecision.PODES_APOSTAR &&
                    prefs.soundAlertsEnabled
                ) {
                    playEntryChime()
                }
                previousDecision = curDec

                _uiState.update { curr ->
                    curr.copy(
                        rounds = rounds,
                        prefs = prefs,
                        analysis = eng,
                        bankrollPlan = plan
                    )
                }
            }
        }

        // 1s cycle ticker for 9s/21s Kwanzabet round countdown
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val lastAt = _uiState.value.lastLiveResultAtMs
                if (lastAt != null) {
                    _uiState.update { curr ->
                        curr.copy(cycleStatus = getBacBoRoundCycleStatus(lastAt, System.currentTimeMillis()))
                    }
                }
            }
        }
    }

    private fun playEntryChime() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
            viewModelScope.launch {
                delay(300L)
                runCatching { tg.release() }
            }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun addManualRound(
        outcome: BacBoOutcome?,
        playerTotal: Int? = null,
        bankerTotal: Int? = null,
        winningTotal: Int? = null,
        playerDice: Pair<Int, Int>? = null,
        bankerDice: Pair<Int, Int>? = null,
        countAsPlacedBet: Boolean = true,
        onError: (String) -> Unit = {}
    ) {
        val state = _uiState.value
        val snap = state.analysis.currentSnapshot
        val shouldMarkBet = countAsPlacedBet && snap.recommendedBet != BacBoBetOption.NONE

        val res = validateAndBuildBacBoRound(
            raw = RawBacBoInput(
                outcome = outcome,
                playerTotal = playerTotal,
                bankerTotal = bankerTotal,
                winningTotal = winningTotal,
                playerDice = playerDice,
                bankerDice = bankerDice,
                source = "manual",
                betPlaced = shouldMarkBet,
                externalSource = "manual-panel"
            ),
            existingRounds = state.rounds,
            predictionBefore = snap
        )
        if (!res.valid || res.record == null) {
            onError(res.reason ?: "Dados inválidos.")
            return
        }

        val rec = res.record
        val bankResult = advanceBankrollAfterRound(
            cfg = state.prefs.bankrollConfig,
            betOption = snap.recommendedBet,
            actualOutcome = rec.outcome,
            winningTotal = rec.winningTotal,
            betPlaced = rec.betPlaced
        )
        val enrichedRecord = rec.copy(bankrollSnapshotBefore = bankResult.snapshotBefore)
        val activeSignals = state.analysis.strategies.strategies
            .map { it.currentSignal }
            .filter { it.active }

        viewModelScope.launch {
            repository.appendRound(
                record = enrichedRecord,
                prevRound = state.rounds.lastOrNull(),
                activeSignalsBefore = activeSignals,
                nextBankrollConfig = if (rec.betPlaced) bankResult.nextConfig else null
            )
            val nowMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    lastLiveResultAtMs = nowMs,
                    cycleStatus = getBacBoRoundCycleStatus(nowMs, nowMs)
                )
            }
        }
    }

    fun submitQuickCommand(
        rawCommand: String,
        selectedWinningNum: Int?,
        countAsPlacedBet: Boolean,
        onError: (String) -> Unit = {},
        onSuccess: (String) -> Unit = {}
    ) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.uppercase(java.util.Locale.ROOT).contains("ZERAR")) {
            resetSessionZeroPercent()
            onSuccess("Sessão reiniciada a 0%.")
            return
        }
        val parsed = BacBoOcrScanner.parseBacBoBatchSequence(trimmed)
        if (parsed.items.isEmpty()) {
            onError("Formato inválido. Use ex: \"8 AZUL\", \"10 VERMELHO\", \"7 EMPATE\" ou \"P8 B10 T7\".")
            return
        }
        if (parsed.items.size == 1) {
            val item = parsed.items.first()
            addManualRound(
                outcome = item.outcome,
                winningTotal = item.total ?: selectedWinningNum,
                countAsPlacedBet = countAsPlacedBet,
                onError = onError
            )
            onSuccess("Jogada registada.")
        } else {
            importBatchItems(parsed.items, replace = false)
            onSuccess("${parsed.items.size} jogadas importadas em sequência.")
        }
    }

    fun undoLastRound() {
        viewModelScope.launch {
            repository.undoLastRound()
            _uiState.update { it.copy(statusBannerMessage = "Última rodada desfeita com restauro da banca.") }
        }
    }

    fun correctLastRound(
        outcome: BacBoOutcome?,
        playerTotal: Int?,
        bankerTotal: Int?,
        winningTotal: Int?,
        note: String?,
        onResult: (Boolean, String) -> Unit
    ) {
        val last = _uiState.value.rounds.lastOrNull()
        if (last == null) {
            onResult(false, "Sem rodada para corrigir.")
            return
        }
        val res = correctBacBoRound(
            existing = last,
            outcome = outcome ?: last.outcome,
            playerTotal = playerTotal,
            bankerTotal = bankerTotal,
            winningTotal = winningTotal,
            winningTotalProvided = winningTotal != null,
            outcomeProvided = outcome != null,
            note = note
        )
        if (!res.valid || res.record == null) {
            onResult(false, res.reason ?: "Correção inválida.")
            return
        }
        viewModelScope.launch {
            repository.updateRound(res.record)
            onResult(true, "Rodada #${last.roundNumber} corrigida mantendo original.")
        }
    }

    fun resetSessionZeroPercent() {
        viewModelScope.launch {
            previousProbs = null
            previousDecision = null
            repository.resetSessionZeroPercent()
            _uiState.update {
                it.copy(
                    lastLiveResultAtMs = null,
                    statusBannerMessage = "Sessão zerada a 0%. Memória contínua global preservada."
                )
            }
        }
    }

    fun resetAllClearMemory() {
        viewModelScope.launch {
            previousProbs = null
            previousDecision = null
            repository.resetSessionZeroPercent()
            repository.clearPersistentMemory()
            _uiState.update {
                it.copy(
                    lastLiveResultAtMs = null,
                    statusBannerMessage = "Mesa e memória contínua global limpas a 0%."
                )
            }
        }
    }

    fun loadSampleSession() {
        importBatchItems(sampleItems, replace = true)
        _uiState.update { it.copy(statusBannerMessage = "Mesa de demonstração Kwanzabet (32 jogadas) carregada.") }
    }

    fun importBatchItems(items: List<BacBoBatchItem>, replace: Boolean) {
        if (items.isEmpty()) return
        val existing = _uiState.value.rounds
        val built = BacBoOcrScanner.buildPreSessionBacBoRounds(items, existing, replace)
        val newlyImported = if (replace) built else built.drop(existing.size)
        viewModelScope.launch {
            repository.replaceOrAppendImported(
                fullNextList = built,
                newlyImportedSlice = newlyImported,
                resetBaseCount = replace
            )
            _uiState.update {
                it.copy(
                    stagedPreloadItems = emptyList(),
                    stagedPreloadNote = null,
                    statusBannerMessage = "${newlyImported.size} jogada(s) importadas (${if (replace) "mesa substituída" else "anexadas"})."
                )
            }
        }
    }

    /**
     * Single Print Reader: decodes a gallery image URI and scans it via BacBoOcrScanner.
     */
    fun scanScreenshotFromUri(uri: Uri, cropIsPlateOnly: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningScreenshot = true, stagedPreloadNote = "A analisar grelha Bead Plate...") }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val src = ImageDecoder.createSource(app.contentResolver, uri)
                        ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            decoder.isMutableRequired = false
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(app.contentResolver, uri)
                    }
                    val scan = BacBoOcrScanner.scanBacBoScreenshotBitmap(
                        bitmap = bitmap,
                        fullImage = cropIsPlateOnly
                    )
                    bitmap.recycle()
                    scan
                }
            }
            applyScreenshotScanResult(result)
        }
    }

    /**
     * Same Single Print Reader used on a manual one-shot Bitmap capture from the browser tab.
     */
    fun scanScreenshotBitmap(bitmap: Bitmap, cropIsPlateOnly: Boolean = false, onFinished: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningScreenshot = true, stagedPreloadNote = "A analisar print capturado...") }
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val scan = BacBoOcrScanner.scanBacBoScreenshotBitmap(
                        bitmap = bitmap,
                        fullImage = cropIsPlateOnly
                    )
                    if (!bitmap.isRecycled) bitmap.recycle()
                    scan
                }
            }
            applyScreenshotScanResult(result)
            onFinished()
        }
    }

    private fun applyScreenshotScanResult(result: Result<com.roletavision.studio.ocr.BacBoScreenshotScanResult>) {
        result.onSuccess { scan ->
            val batch = scan.cells.map { BacBoBatchItem(it.outcome, it.total) }
            val withNum = batch.count { it.total != null }
            val note = if (batch.isEmpty()) {
                "Nenhuma bola azul/vermelha/dourada detetada. Tente recortar mais perto da grelha ou cole em texto."
            } else {
                "Detetadas ${batch.size} células ($withNum com número 2–12) via leitor único HSV 2D."
            }
            _uiState.update {
                it.copy(
                    isScanningScreenshot = false,
                    stagedPreloadItems = batch,
                    stagedPreloadNote = note
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isScanningScreenshot = false,
                    stagedPreloadNote = "Erro ao ler imagem: ${err.message}"
                )
            }
        }
    }

    fun updateStagedItem(index: Int, outcome: BacBoOutcome, total: Int?) {
        _uiState.update { curr ->
            val list = curr.stagedPreloadItems.toMutableList()
            if (index in list.indices) {
                list[index] = BacBoBatchItem(outcome, total)
            }
            curr.copy(stagedPreloadItems = list)
        }
    }

    fun removeStagedItem(index: Int) {
        _uiState.update { curr ->
            val list = curr.stagedPreloadItems.toMutableList()
            if (index in list.indices) list.removeAt(index)
            curr.copy(stagedPreloadItems = list)
        }
    }

    fun clearStagedItems() {
        _uiState.update { it.copy(stagedPreloadItems = emptyList(), stagedPreloadNote = null) }
    }

    fun runSelfTests() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningTests = true) }
            val report = withContext(Dispatchers.Default) {
                BacBoSelfTests.runAllBacBoTests()
            }
            _uiState.update { it.copy(isRunningTests = false, testReport = report) }
        }
    }

    fun buildBackupJson(): String {
        val state = _uiState.value
        return createBackupPayloadJson(state.rounds, state.prefs.persistentMemory)
    }

    fun buildCsvExport(): String = exportRoundsToCsv(_uiState.value.rounds)

    fun restoreFromJson(rawJson: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                runCatching {
                    val rounds = parseBackupPayloadJson(rawJson)
                    var mem: BacBoPersistentMemory? = null
                    val trimmed = rawJson.trim()
                    if (trimmed.startsWith("{")) {
                        val obj = JSONObject(trimmed)
                        obj.optJSONObject("persistentMemory")?.let {
                            mem = persistentMemoryFromJson(it.toString())
                        }
                    }
                    rounds to mem
                }
            }
            parsed.onSuccess { (rounds, mem) ->
                repository.restoreBackup(rounds, mem)
                onResult(true, "Cópia restaurada (${rounds.size} rodadas).")
            }.onFailure { err ->
                onResult(false, err.message ?: "Ficheiro JSON inválido.")
            }
        }
    }

    fun updateBankrollConfig(cfg: BacBoBankrollConfig) {
        viewModelScope.launch { repository.saveBankrollConfig(cfg) }
    }

    fun clearGlobalMemory() {
        viewModelScope.launch {
            repository.clearPersistentMemory()
            _uiState.update { it.copy(statusBannerMessage = "Memória contínua global limpa.") }
        }
    }

    fun setBrowserUrl(url: String) {
        viewModelScope.launch { repository.setBrowserUrl(url) }
    }

    fun setSoundAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundAlertsEnabled(enabled) }
    }
}
