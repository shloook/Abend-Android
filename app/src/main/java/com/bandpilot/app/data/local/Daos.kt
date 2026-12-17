package com.bandpilot.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AttemptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attempt: AttemptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(attempts: List<AttemptEntity>)

    @Query("SELECT * FROM attempts ORDER BY createdAtEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 25): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE id = :attemptId LIMIT 1")
    fun observeById(attemptId: Long): Flow<AttemptEntity?>

    @Query("SELECT * FROM attempts WHERE id = :attemptId LIMIT 1")
    suspend fun getById(attemptId: Long): AttemptEntity?

    @Query("SELECT overallBand FROM attempts ORDER BY createdAtEpochMs DESC LIMIT 10")
    fun observeRecentScores(): Flow<List<Double>>

    @Query("DELETE FROM attempts")
    suspend fun deleteAll()
}

@Dao
interface MistakeLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MistakeLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MistakeLogEntity>)

    @Query("SELECT * FROM mistake_log ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<MistakeLogEntity>>

    @Query("SELECT originalText FROM mistake_log WHERE attemptId = :attemptId")
    fun observeSavedOriginalsForAttempt(attemptId: Long): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM mistake_log WHERE attemptId = :attemptId AND originalText = :originalText)")
    suspend fun exists(attemptId: Long, originalText: String): Boolean

    @Query("DELETE FROM mistake_log WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM mistake_log")
    suspend fun deleteAll()
}

@Dao
interface BffCacheSyncDao {
    @Transaction
    suspend fun replaceSyncedData(
        attemptDao: AttemptDao,
        mistakeLogDao: MistakeLogDao,
        attempts: List<AttemptEntity>,
        mistakes: List<MistakeLogEntity>
    ) {
        mistakeLogDao.deleteAll()
        attemptDao.deleteAll()
        if (attempts.isNotEmpty()) {
            attemptDao.insertAll(attempts)
        }
        if (mistakes.isNotEmpty()) {
            mistakeLogDao.insertAll(mistakes)
        }
    }
}
