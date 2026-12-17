package com.bandpilot.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AttemptEntity::class, MistakeLogEntity::class],
    version = 2,
    exportSchema = false
)
abstract class BandPilotDatabase : RoomDatabase() {
    abstract fun attemptDao(): AttemptDao
    abstract fun mistakeLogDao(): MistakeLogDao
    abstract fun bffCacheSyncDao(): BffCacheSyncDao
}
