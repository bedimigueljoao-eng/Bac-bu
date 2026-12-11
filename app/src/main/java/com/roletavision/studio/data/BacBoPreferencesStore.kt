package com.roletavision.studio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.roletavision.studio.engine.BacBoBankrollConfig
import com.roletavision.studio.engine.BacBoPersistentMemory
import com.roletavision.studio.engine.createEmptyPersistentMemory
import com.roletavision.studio.engine.persistentMemoryFromJson
import com.roletavision.studio.engine.toJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.roletaVisionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "roletavision_preferences"
)

data class AppPreferencesState(
    val bankrollConfig: BacBoBankrollConfig = BacBoBankrollConfig(),
    val persistentMemory: BacBoPersistentMemory = createEmptyPersistentMemory(),
    val baseCount: Int = 0,
    val browserUrl: String = DEFAULT_KWANZABET_URL,
    val soundAlertsEnabled: Boolean = true
) {
    companion object {
        const val DEFAULT_KWANZABET_URL = "https://www.kwanzabet.ao"
    }
}

class BacBoPreferencesStore(context: Context) {

    private val dataStore = context.applicationContext.roletaVisionDataStore

    private object Keys {
        val BANCA_INICIAL = doublePreferencesKey("bankroll_banca_inicial")
        val BANCA_ATUAL = doublePreferencesKey("bankroll_banca_atual")
        val STAKE_PCT = doublePreferencesKey("bankroll_stake_pct")
        val TIE_PROTECTION_PCT = doublePreferencesKey("bankroll_tie_protection_pct")
        val CORTE_MINIMO_PCT = intPreferencesKey("bankroll_corte_minimo_pct")
        val STOP_GREEN_PCT = doublePreferencesKey("bankroll_stop_green_pct")
        val STOP_LOSS_PCT = doublePreferencesKey("bankroll_stop_loss_pct")
        val MAX_GALE = intPreferencesKey("bankroll_max_gale")
        val GALE_STEP = intPreferencesKey("bankroll_gale_step")
        val OPERANDO_GORDURA = booleanPreferencesKey("bankroll_operando_gordura")
        val AUTO_GORDURA = booleanPreferencesKey("bankroll_auto_gordura")

        val PERSISTENT_MEMORY_JSON = stringPreferencesKey("persistent_memory_json")
        val BASE_COUNT = intPreferencesKey("base_count")
        val BROWSER_URL = stringPreferencesKey("browser_url")
        val SOUND_ALERTS = booleanPreferencesKey("sound_alerts_enabled")
    }

    val stateFlow: Flow<AppPreferencesState> = dataStore.data.map { prefs ->
        val bankroll = BacBoBankrollConfig(
            bancaInicial = prefs[Keys.BANCA_INICIAL] ?: 1000.0,
            bancaAtual = prefs[Keys.BANCA_ATUAL] ?: 1000.0,
            stakePct = prefs[Keys.STAKE_PCT] ?: 3.0,
            tieProtectionPct = prefs[Keys.TIE_PROTECTION_PCT] ?: 10.0,
            corteMinimoPct = prefs[Keys.CORTE_MINIMO_PCT] ?: 64,
            stopGreenPct = prefs[Keys.STOP_GREEN_PCT] ?: 5.0,
            stopLossPct = prefs[Keys.STOP_LOSS_PCT] ?: 15.0,
            maxGale = (prefs[Keys.MAX_GALE] ?: 1).coerceIn(0, 2),
            galeStep = (prefs[Keys.GALE_STEP] ?: 0).coerceIn(0, 2),
            operandoGordura = prefs[Keys.OPERANDO_GORDURA] ?: false,
            autoGordura = prefs[Keys.AUTO_GORDURA] ?: true
        )
        val memRaw = prefs[Keys.PERSISTENT_MEMORY_JSON]
        val memory = if (!memRaw.isNullOrBlank()) {
            persistentMemoryFromJson(memRaw)
        } else {
            createEmptyPersistentMemory()
        }
        AppPreferencesState(
            bankrollConfig = bankroll,
            persistentMemory = memory,
            baseCount = (prefs[Keys.BASE_COUNT] ?: 0).coerceAtLeast(0),
            browserUrl = prefs[Keys.BROWSER_URL]?.takeIf { it.isNotBlank() }
                ?: AppPreferencesState.DEFAULT_KWANZABET_URL,
            soundAlertsEnabled = prefs[Keys.SOUND_ALERTS] ?: true
        )
    }

    suspend fun saveBankrollConfig(cfg: BacBoBankrollConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.BANCA_INICIAL] = cfg.bancaInicial
            prefs[Keys.BANCA_ATUAL] = cfg.bancaAtual
            prefs[Keys.STAKE_PCT] = cfg.stakePct
            prefs[Keys.TIE_PROTECTION_PCT] = cfg.tieProtectionPct
            prefs[Keys.CORTE_MINIMO_PCT] = cfg.corteMinimoPct
            prefs[Keys.STOP_GREEN_PCT] = cfg.stopGreenPct
            prefs[Keys.STOP_LOSS_PCT] = cfg.stopLossPct
            prefs[Keys.MAX_GALE] = cfg.maxGale.coerceIn(0, 2)
            prefs[Keys.GALE_STEP] = cfg.galeStep.coerceIn(0, 2)
            prefs[Keys.OPERANDO_GORDURA] = cfg.operandoGordura
            prefs[Keys.AUTO_GORDURA] = cfg.autoGordura
        }
    }

    suspend fun savePersistentMemory(memory: BacBoPersistentMemory) {
        dataStore.edit { prefs ->
            prefs[Keys.PERSISTENT_MEMORY_JSON] = memory.toJson().toString()
        }
    }

    suspend fun setBaseCount(count: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.BASE_COUNT] = count.coerceAtLeast(0)
        }
    }

    suspend fun setBrowserUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[Keys.BROWSER_URL] = url.trim().ifBlank { AppPreferencesState.DEFAULT_KWANZABET_URL }
        }
    }

    suspend fun setSoundAlertsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SOUND_ALERTS] = enabled
        }
    }
}
