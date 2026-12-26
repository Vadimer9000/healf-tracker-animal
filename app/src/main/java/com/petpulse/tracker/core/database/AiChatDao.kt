package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AiChatDao {
    // --- Threads ---
    @Query("SELECT * FROM ai_chat_threads WHERE isDeleted = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeThreads(): Flow<List<AiChatThreadEntity>>

    @Query("SELECT * FROM ai_chat_threads WHERE uuid = :uuid LIMIT 1")
    suspend fun getThreadById(uuid: String): AiChatThreadEntity?

    @Query("SELECT * FROM ai_chat_threads")
    suspend fun getAllThreadsIncludingDeleted(): List<AiChatThreadEntity>

    @Upsert
    suspend fun upsertThread(entity: AiChatThreadEntity)

    @Upsert
    suspend fun upsertThreads(entities: List<AiChatThreadEntity>)

    @Query("DELETE FROM ai_chat_threads")
    suspend fun deleteAllThreads()

    @Query("UPDATE ai_chat_threads SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE uuid = :uuid")
    suspend fun softDeleteThread(uuid: String, updatedAt: Long, syncStatus: SyncStatus)

    @Query("UPDATE ai_chat_messages SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE threadUuid = :threadUuid AND isDeleted = 0")
    suspend fun softDeleteMessagesForThread(threadUuid: String, updatedAt: Long, syncStatus: SyncStatus)

    @Query("SELECT * FROM ai_chat_threads WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingThreads(): List<AiChatThreadEntity>

    @Query("UPDATE ai_chat_threads SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markThreadsSynced(uuids: List<String>)

    // --- Messages ---
    @Query("SELECT * FROM ai_chat_messages WHERE threadUuid = :threadUuid AND isDeleted = 0 ORDER BY createdAt ASC")
    fun observeMessagesForThread(threadUuid: String): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE threadUuid = :threadUuid AND isDeleted = 0 ORDER BY createdAt ASC")
    suspend fun getMessagesForThread(threadUuid: String): List<AiChatMessageEntity>

    @Query("SELECT * FROM ai_chat_messages WHERE uuid = :uuid LIMIT 1")
    suspend fun getMessageById(uuid: String): AiChatMessageEntity?

    @Query("SELECT * FROM ai_chat_messages")
    suspend fun getAllMessagesIncludingDeleted(): List<AiChatMessageEntity>

    @Upsert
    suspend fun upsertMessage(entity: AiChatMessageEntity)

    @Upsert
    suspend fun upsertMessages(entities: List<AiChatMessageEntity>)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun deleteAllMessages()

    @Query("SELECT * FROM ai_chat_messages WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingMessages(): List<AiChatMessageEntity>

    @Query("UPDATE ai_chat_messages SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markMessagesSynced(uuids: List<String>)

    // --- Change Logs ---
    @Query("SELECT * FROM ai_change_logs WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeChangeLogs(): Flow<List<AiChangeLogEntity>>

    @Query("SELECT * FROM ai_change_logs WHERE uuid = :uuid LIMIT 1")
    suspend fun getChangeLogById(uuid: String): AiChangeLogEntity?

    @Query("SELECT * FROM ai_change_logs")
    suspend fun getAllChangeLogsIncludingDeleted(): List<AiChangeLogEntity>

    @Upsert
    suspend fun upsertChangeLog(entity: AiChangeLogEntity)

    @Upsert
    suspend fun upsertChangeLogs(entities: List<AiChangeLogEntity>)

    @Query("DELETE FROM ai_change_logs")
    suspend fun deleteAllChangeLogs()

    @Query("SELECT * FROM ai_change_logs WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingChangeLogs(): List<AiChangeLogEntity>

    @Query("UPDATE ai_change_logs SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markChangeLogsSynced(uuids: List<String>)
}
