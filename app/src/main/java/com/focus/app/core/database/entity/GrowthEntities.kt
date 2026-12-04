package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_study_goal")
data class DailyStudyGoalEntity(
    @PrimaryKey
    @ColumnInfo(name = "epoch_day")
    val epochDay: Long,
    @ColumnInfo(name = "goal_minutes")
    val goalMinutes: Int,
    @ColumnInfo(name = "is_active_day")
    val isActiveDay: Boolean = true,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "study_stamp")
data class StudyStampEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "epoch_day")
    val epochDay: Long,
    @ColumnInfo(name = "session_id")
    val sessionId: Long? = null,
    @ColumnInfo(name = "session_start_ms")
    val sessionStartMs: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "caption")
    val caption: String = "",
    @ColumnInfo(name = "filter")
    val filter: String = "Original",
    @ColumnInfo(name = "shape")
    val shape: String = "Scalloped",
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "upload_status")
    val uploadStatus: String = "LOCAL_ONLY",
    @ColumnInfo(name = "remote_key")
    val remoteKey: String? = null,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)
