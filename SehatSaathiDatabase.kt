package com.sehatsaathi.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface SehatSaathiDao {
    // Health records (upsert prevents duplicate records from Health Connect)
    @Query("SELECT * FROM daily_health ORDER BY date DESC LIMIT 60")
    fun observeRecentHealth(): Flow<List<DailyHealthEntity>>

    @Query("SELECT * FROM daily_health WHERE date = :date")
    suspend fun getHealthForDate(date: String): List<DailyHealthEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthRecords(records: List<DailyHealthEntity>)

    // Runs
    @Query("SELECT * FROM run_sessions ORDER BY startedAtIso DESC")
    fun observeRuns(): Flow<List<RunSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRun(run: RunSessionEntity)

    // Nutrition meals
    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY createdAtIso DESC")
    fun observeMealsForDate(date: String): Flow<List<MealEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeal(meal: MealEntryEntity)

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun deleteMeal(id: String)

    // AI Coach history
    @Query("SELECT * FROM chat_messages ORDER BY createdAtIso ASC")
    fun observeChatHistory(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: ChatMessageEntity)

    // Offline sync queue
    @Query("SELECT * FROM pending_sync ORDER BY createdAtIso ASC")
    suspend fun getPendingSync(): List<PendingSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSync(item: PendingSyncEntity)

    @Query("DELETE FROM pending_sync WHERE id IN (:ids)")
    suspend fun removeSynced(ids: List<String>)

    // Complete user data deletion (privacy requirement)
    @Query("DELETE FROM daily_health")
    suspend fun clearHealth()

    @Query("DELETE FROM run_sessions")
    suspend fun clearRuns()

    @Query("DELETE FROM meal_entries")
    suspend fun clearMeals()

    @Query("DELETE FROM chat_messages")
    suspend fun clearChats()

    @Query("DELETE FROM pending_sync")
    suspend fun clearQueue()
}

@Database(
    entities = [
        DailyHealthEntity::class,
        RunSessionEntity::class,
        MealEntryEntity::class,
        ChatMessageEntity::class,
        PendingSyncEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SehatSaathiDatabase : RoomDatabase() {
    abstract fun dao(): SehatSaathiDao

    companion object {
        @Volatile
        private var INSTANCE: SehatSaathiDatabase? = null

        fun getInstance(context: Context): SehatSaathiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SehatSaathiDatabase::class.java,
                    "sehat_saathi.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
