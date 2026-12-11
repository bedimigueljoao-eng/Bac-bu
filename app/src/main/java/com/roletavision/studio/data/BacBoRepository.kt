package com.roletavision.studio.data

import com.roletavision.studio.engine.BacBoBankrollConfig
import com.roletavision.studio.engine.BacBoPersistentMemory
import com.roletavision.studio.engine.BacBoRoundRecord
import com.roletavision.studio.engine.StrategySignal
import com.roletavision.studio.engine.createEmptyPersistentMemory
import com.roletavision.studio.engine.incrementPersistentSessionCount
import com.roletavision.studio.engine.learnBatchIntoPersistentMemory
import com.roletavision.studio.engine.updatePersistentMemoryWithRound
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class BacBoRepository(
    private val dao: BacBoRoundDao,
    private val prefsStore: BacBoPreferencesStore
) {
    val roundsFlow: Flow<List<BacBoRoundRecord>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    val preferencesFlow: Flow<AppPreferencesState> = prefsStore.stateFlow

    suspend fun appendRound(
        record: BacBoRoundRecord,
        prevRound: BacBoRoundRecord?,
        activeSignalsBefore: List<StrategySignal>?,
        nextBankrollConfig: BacBoBankrollConfig?
    ) {
        dao.insert(record.toEntity())
        val prefs = prefsStore.stateFlow.first()
        val nextMemory = updatePersistentMemoryWithRound(
            memory = prefs.persistentMemory,
            newRound = record,
            prevRound = prevRound,
            activeSignalsBefore = activeSignalsBefore
        )
        prefsStore.savePersistentMemory(nextMemory)
        if (nextBankrollConfig != null) {
            prefsStore.saveBankrollConfig(nextBankrollConfig)
        }
    }

    suspend fun undoLastRound() {
        val current = dao.getAllOnce().map { it.toDomain() }
        val last = current.lastOrNull() ?: return
        dao.deleteById(last.id)
        val snap = last.bankrollSnapshotBefore
        if (snap != null) {
            val prefs = prefsStore.stateFlow.first()
            prefsStore.saveBankrollConfig(
                prefs.bankrollConfig.copy(
                    bancaAtual = snap.bancaAtual,
                    operandoGordura = snap.operandoGordura,
                    galeStep = snap.galeStep
                )
            )
        }
    }

    suspend fun updateRound(updated: BacBoRoundRecord) {
        dao.update(updated.toEntity())
    }

    suspend fun replaceOrAppendImported(
        fullNextList: List<BacBoRoundRecord>,
        newlyImportedSlice: List<BacBoRoundRecord>,
        resetBaseCount: Boolean
    ) {
        dao.replaceAll(fullNextList.map { it.toEntity() })
        val prefs = prefsStore.stateFlow.first()
        val updatedMemory = learnBatchIntoPersistentMemory(prefs.persistentMemory, newlyImportedSlice)
        prefsStore.savePersistentMemory(updatedMemory)
        if (resetBaseCount) {
            prefsStore.setBaseCount(0)
        }
    }

    suspend fun resetSessionZeroPercent() {
        dao.deleteAll()
        val prefs = prefsStore.stateFlow.first()
        val nextMem = incrementPersistentSessionCount(prefs.persistentMemory)
        prefsStore.savePersistentMemory(nextMem)
        prefsStore.setBaseCount(0)
        prefsStore.saveBankrollConfig(
            prefs.bankrollConfig.copy(
                bancaAtual = prefs.bankrollConfig.bancaInicial,
                operandoGordura = false,
                galeStep = 0
            )
        )
    }

    suspend fun restoreBackup(
        rounds: List<BacBoRoundRecord>,
        restoredMemory: BacBoPersistentMemory? = null
    ) {
        dao.replaceAll(rounds.map { it.toEntity() })
        if (restoredMemory != null) {
            prefsStore.savePersistentMemory(restoredMemory)
        }
    }

    suspend fun clearPersistentMemory() {
        prefsStore.savePersistentMemory(createEmptyPersistentMemory())
    }

    suspend fun saveBankrollConfig(cfg: BacBoBankrollConfig) = prefsStore.saveBankrollConfig(cfg)
    suspend fun setBaseCount(count: Int) = prefsStore.setBaseCount(count)
    suspend fun setBrowserUrl(url: String) = prefsStore.setBrowserUrl(url)
    suspend fun setSoundAlertsEnabled(enabled: Boolean) = prefsStore.setSoundAlertsEnabled(enabled)
}
