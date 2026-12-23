package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "synced_file_mappings",
    indices = [
        Index(value = ["remoteFileId"])
    ]
)
data class SyncedFileMappingEntity(
    @PrimaryKey
    val localPath: String,
    val remoteFileId: String,
    val sha256: String,
    val syncedAt: Long
)

@Entity(
    tableName = "ai_analysis_records",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["createdAt"])
    ]
)
data class AiAnalysisRecordEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val kind: String,
    val title: String,
    val summary: String,
    val responseJson: String,
    val createdAt: Long
)
