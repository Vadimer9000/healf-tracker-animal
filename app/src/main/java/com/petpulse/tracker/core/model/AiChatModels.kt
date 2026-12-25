package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class AiChatRole {
    USER,
    ASSISTANT
}

@Serializable
enum class AiChangeOperation(val labelRu: String) {
    CREATE("Добавление"),
    UPDATE("Изменение"),
    DELETE("Удаление")
}

@Immutable
@Serializable
data class AiChatThread(
    val uuid: String,
    val title: String,
    val isPinned: Boolean = false,
    val isChangeLog: Boolean = false,
    val lastMessagePreview: String? = null,
    val createdByUserId: String? = null,
    val createdByName: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class AiChatMessage(
    val uuid: String,
    val threadUuid: String,
    val role: AiChatRole,
    val authorUserId: String? = null,
    val authorName: String? = null,
    val text: String = "",
    val transcript: String? = null,
    val audioPath: String? = null,
    val audioDurationMs: Long? = null,
    val attachmentPaths: List<String> = emptyList(),
    val attachmentNames: List<String> = emptyList(),
    val proposedActionsJson: String? = null,
    val appliedActionIdsJson: String? = null,
    val warningsJson: String? = null,
    val questionsJson: String? = null,
    val verificationJson: String? = null,
    val disclaimer: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class AiChangeLogEntry(
    val uuid: String,
    val threadUuid: String? = null,
    val messageUuid: String? = null,
    val petUuid: String? = null,
    val petName: String? = null,
    val entityType: String,
    val recordUuid: String,
    val operation: AiChangeOperation,
    val title: String,
    val summary: String,
    val previousPayloadJson: String? = null,
    val appliedPayloadJson: String? = null,
    val authorUserId: String? = null,
    val authorName: String? = null,
    val isReverted: Boolean = false,
    val revertedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)
