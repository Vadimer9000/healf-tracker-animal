package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChangeOperation
import com.petpulse.tracker.core.model.AiChatMessage
import com.petpulse.tracker.core.model.AiChatRole
import com.petpulse.tracker.core.model.AiChatThread
import com.petpulse.tracker.core.model.SyncStatus

@Entity(
    tableName = "ai_chat_threads",
    indices = [
        Index(value = ["isPinned", "updatedAt"])
    ]
)
data class AiChatThreadEntity(
    @PrimaryKey
    val uuid: String,
    val title: String,
    val isPinned: Boolean = false,
    val isChangeLog: Boolean = false,
    val lastMessagePreview: String? = null,
    val createdByUserId: String? = null,
    val createdByName: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "ai_chat_messages",
    indices = [
        Index(value = ["threadUuid", "createdAt"])
    ]
)
data class AiChatMessageEntity(
    @PrimaryKey
    val uuid: String,
    val threadUuid: String,
    val role: String,
    val authorUserId: String? = null,
    val authorName: String? = null,
    val text: String,
    val transcript: String? = null,
    val audioPath: String? = null,
    val audioDurationMs: Long? = null,
    val attachmentPaths: List<String>,
    val attachmentNames: List<String>,
    val proposedActionsJson: String? = null,
    val appliedActionIdsJson: String? = null,
    val warningsJson: String? = null,
    val questionsJson: String? = null,
    val verificationJson: String? = null,
    val disclaimer: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "ai_change_logs",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["petUuid"]),
        Index(value = ["recordUuid"])
    ]
)
data class AiChangeLogEntity(
    @PrimaryKey
    val uuid: String,
    val threadUuid: String? = null,
    val messageUuid: String? = null,
    val petUuid: String? = null,
    val petName: String? = null,
    val entityType: String,
    val recordUuid: String,
    val operation: String,
    val title: String,
    val summary: String,
    val previousPayloadJson: String? = null,
    val appliedPayloadJson: String? = null,
    val authorUserId: String? = null,
    val authorName: String? = null,
    val isReverted: Boolean = false,
    val revertedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

fun AiChatThreadEntity.toDomain(): AiChatThread = AiChatThread(
    uuid = uuid,
    title = title,
    isPinned = isPinned,
    isChangeLog = isChangeLog,
    lastMessagePreview = lastMessagePreview,
    createdByUserId = createdByUserId,
    createdByName = createdByName,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun AiChatThread.toEntity(): AiChatThreadEntity = AiChatThreadEntity(
    uuid = uuid,
    title = title,
    isPinned = isPinned,
    isChangeLog = isChangeLog,
    lastMessagePreview = lastMessagePreview,
    createdByUserId = createdByUserId,
    createdByName = createdByName,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun AiChatMessageEntity.toDomain(): AiChatMessage = AiChatMessage(
    uuid = uuid,
    threadUuid = threadUuid,
    role = runCatching { AiChatRole.valueOf(role) }.getOrDefault(AiChatRole.USER),
    authorUserId = authorUserId,
    authorName = authorName,
    text = text,
    transcript = transcript,
    audioPath = audioPath,
    audioDurationMs = audioDurationMs,
    attachmentPaths = attachmentPaths,
    attachmentNames = attachmentNames,
    proposedActionsJson = proposedActionsJson,
    appliedActionIdsJson = appliedActionIdsJson,
    warningsJson = warningsJson,
    questionsJson = questionsJson,
    verificationJson = verificationJson,
    disclaimer = disclaimer,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun AiChatMessage.toEntity(): AiChatMessageEntity = AiChatMessageEntity(
    uuid = uuid,
    threadUuid = threadUuid,
    role = role.name,
    authorUserId = authorUserId,
    authorName = authorName,
    text = text,
    transcript = transcript,
    audioPath = audioPath,
    audioDurationMs = audioDurationMs,
    attachmentPaths = attachmentPaths,
    attachmentNames = attachmentNames,
    proposedActionsJson = proposedActionsJson,
    appliedActionIdsJson = appliedActionIdsJson,
    warningsJson = warningsJson,
    questionsJson = questionsJson,
    verificationJson = verificationJson,
    disclaimer = disclaimer,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun AiChangeLogEntity.toDomain(): AiChangeLogEntry = AiChangeLogEntry(
    uuid = uuid,
    threadUuid = threadUuid,
    messageUuid = messageUuid,
    petUuid = petUuid,
    petName = petName,
    entityType = entityType,
    recordUuid = recordUuid,
    operation = runCatching { AiChangeOperation.valueOf(operation) }.getOrDefault(AiChangeOperation.CREATE),
    title = title,
    summary = summary,
    previousPayloadJson = previousPayloadJson,
    appliedPayloadJson = appliedPayloadJson,
    authorUserId = authorUserId,
    authorName = authorName,
    isReverted = isReverted,
    revertedAt = revertedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun AiChangeLogEntry.toEntity(): AiChangeLogEntity = AiChangeLogEntity(
    uuid = uuid,
    threadUuid = threadUuid,
    messageUuid = messageUuid,
    petUuid = petUuid,
    petName = petName,
    entityType = entityType,
    recordUuid = recordUuid,
    operation = operation.name,
    title = title,
    summary = summary,
    previousPayloadJson = previousPayloadJson,
    appliedPayloadJson = appliedPayloadJson,
    authorUserId = authorUserId,
    authorName = authorName,
    isReverted = isReverted,
    revertedAt = revertedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)
