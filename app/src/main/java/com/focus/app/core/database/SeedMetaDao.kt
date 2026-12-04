package com.focus.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for seed import tracking.
 */
@Dao
interface SeedMetaDao {
    @Query("SELECT * FROM seed_meta ORDER BY dataset_key ASC")
    fun observeAll(): Flow<List<SeedMetaEntity>>

    @Query("SELECT * FROM seed_meta WHERE dataset_key = :key LIMIT 1")
    suspend fun getByKey(key: String): SeedMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SeedMetaEntity)
}
