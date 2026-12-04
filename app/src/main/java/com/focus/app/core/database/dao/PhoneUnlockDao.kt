package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focus.app.core.database.entity.PhoneLockUnlockEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PhoneUnlockDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: PhoneLockUnlockEventEntity)

    @Query(
        """
        SELECT COUNT(*) FROM phone_lock_unlock_event
        WHERE event_timestamp >= :startTs AND event_timestamp <= :endTs AND event_type = 'UNLOCK'
        """,
    )
    suspend fun getUnlockCountBetween(startTs: Long, endTs: Long): Int

    @Query(
        """
        SELECT COUNT(*) FROM phone_lock_unlock_event
        WHERE event_timestamp >= :startTs AND event_timestamp <= :endTs AND event_type = 'UNLOCK'
        """,
    )
    fun observeUnlockCountBetween(startTs: Long, endTs: Long): Flow<Int>

    @Query(
        """
        SELECT * FROM phone_lock_unlock_event
        WHERE event_timestamp >= :startTs AND event_timestamp <= :endTs
        ORDER BY event_timestamp ASC
        """,
    )
    suspend fun getEventsBetween(startTs: Long, endTs: Long): List<PhoneLockUnlockEventEntity>
}
