package com.focus.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tracks bundled seed dataset versions imported into Room for incremental updates.
 */
@Entity(tableName = "seed_meta")
data class SeedMetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "dataset_key")
    val datasetKey: String,
    @ColumnInfo(name = "version")
    val version: String,
    @ColumnInfo(name = "row_count")
    val rowCount: Int,
    @ColumnInfo(name = "imported_at")
    val importedAt: Long,
)
