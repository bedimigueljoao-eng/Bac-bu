package com.roletavision.studio.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoRoundRecord
import com.roletavision.studio.engine.bankrollSnapshotFromJson
import com.roletavision.studio.engine.originalReadingFromJson
import com.roletavision.studio.engine.predictionSnapshotFromJson
import com.roletavision.studio.engine.toJson
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

@Entity(
    tableName = "bacbo_rounds",
    indices = [Index(value = ["roundNumber"])]
)
data class BacBoRoundEntity(
    @PrimaryKey val id: String,
    val roundNumber: Int,
    val timestamp: String,
    val outcome: String,
    val playerTotal: Int?,
    val bankerTotal: Int?,
    val winningTotal: Int?,
    val playerDie1: Int?,
    val playerDie2: Int?,
    val bankerDie1: Int?,
    val bankerDie2: Int?,
    val source: String,
    val betPlaced: Boolean,
    val predictionBeforeJson: String?,
    val bankrollSnapshotBeforeJson: String?,
    val externalSource: String?,
    val readingStatus: String?,
    val originalReadingJson: String?,
    val correctedAt: String?,
    val correctionNote: String?
)

fun BacBoRoundRecord.toEntity(): BacBoRoundEntity = BacBoRoundEntity(
    id = id,
    roundNumber = roundNumber,
    timestamp = timestamp,
    outcome = outcome.name,
    playerTotal = playerTotal,
    bankerTotal = bankerTotal,
    winningTotal = winningTotal,
    playerDie1 = playerDice?.first,
    playerDie2 = playerDice?.second,
    bankerDie1 = bankerDice?.first,
    bankerDie2 = bankerDice?.second,
    source = source,
    betPlaced = betPlaced,
    predictionBeforeJson = predictionBefore?.toJson()?.toString(),
    bankrollSnapshotBeforeJson = bankrollSnapshotBefore?.toJson()?.toString(),
    externalSource = externalSource,
    readingStatus = readingStatus,
    originalReadingJson = originalReading?.toJson()?.toString(),
    correctedAt = correctedAt,
    correctionNote = correctionNote
)

fun BacBoRoundEntity.toDomain(): BacBoRoundRecord = BacBoRoundRecord(
    id = id,
    roundNumber = roundNumber,
    timestamp = timestamp,
    outcome = BacBoOutcome.entries.firstOrNull { it.name == outcome } ?: BacBoOutcome.P,
    playerTotal = playerTotal,
    bankerTotal = bankerTotal,
    winningTotal = winningTotal,
    playerDice = if (playerDie1 != null && playerDie2 != null) playerDie1 to playerDie2 else null,
    bankerDice = if (bankerDie1 != null && bankerDie2 != null) bankerDie1 to bankerDie2 else null,
    source = source,
    betPlaced = betPlaced,
    predictionBefore = predictionBeforeJson?.let {
        runCatching { predictionSnapshotFromJson(JSONObject(it)) }.getOrNull()
    },
    bankrollSnapshotBefore = bankrollSnapshotBeforeJson?.let {
        runCatching { bankrollSnapshotFromJson(JSONObject(it)) }.getOrNull()
    },
    externalSource = externalSource,
    readingStatus = readingStatus,
    originalReading = originalReadingJson?.let {
        runCatching { originalReadingFromJson(JSONObject(it)) }.getOrNull()
    },
    correctedAt = correctedAt,
    correctionNote = correctionNote
)

@Dao
interface BacBoRoundDao {
    @Query("SELECT * FROM bacbo_rounds ORDER BY roundNumber ASC")
    fun observeAll(): Flow<List<BacBoRoundEntity>>

    @Query("SELECT * FROM bacbo_rounds ORDER BY roundNumber ASC")
    suspend fun getAllOnce(): List<BacBoRoundEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BacBoRoundEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<BacBoRoundEntity>)

    @Update
    suspend fun update(entity: BacBoRoundEntity)

    @Query("DELETE FROM bacbo_rounds WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM bacbo_rounds")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(entities: List<BacBoRoundEntity>) {
        deleteAll()
        if (entities.isNotEmpty()) {
            insertAll(entities)
        }
    }
}

@Database(
    entities = [BacBoRoundEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bacBoRoundDao(): BacBoRoundDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "roletavision_bacbo.db"
                ).build().also { INSTANCE = it }
            }
    }
}
