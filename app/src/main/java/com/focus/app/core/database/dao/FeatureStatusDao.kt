package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focus.app.core.database.entity.AppHeartbeatEntity
import com.focus.app.core.database.entity.FeatureStatusEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FeatureStatusDao {

    @Query("SELECT * FROM feature_status")
    fun observeAll(): Flow<List<FeatureStatusEntity>>

    @Query("SELECT * FROM feature_status WHERE feature_id = :featureId LIMIT 1")
    suspend fun getById(featureId: String): FeatureStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FeatureStatusEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHeartbeat(heartbeat: AppHeartbeatEntity)
}
