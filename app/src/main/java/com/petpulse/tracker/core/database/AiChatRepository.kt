package com.petpulse.tracker.core.database

import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChatMessage
import com.petpulse.tracker.core.model.AiChatThread
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface AiChatRepository {
    fun observeThreads(): Flow<List<AiChatThread>>
    fun observeMessages(threadUuid: String): Flow<List<AiChatMessage>>
    fun observeChangeLogs(): Flow<List<AiChangeLogEntry>>
    suspend fun getThreadById(uuid: String): AiChatThread?
    suspend fun getMessages(threadUuid: String): List<AiChatMessage>
    suspend fun getMessageById(uuid: String): AiChatMessage?
    suspend fun saveThread(thread: AiChatThread): AiChatThread
    suspend fun saveMessage(message: AiChatMessage): AiChatMessage
    suspend fun softDeleteThread(uuid: String)
    suspend fun saveChangeLog(entry: AiChangeLogEntry): AiChangeLogEntry
    suspend fun getChangeLogById(uuid: String): AiChangeLogEntry?
}

@Singleton
class AiChatRepositoryImpl(
    private val aiChatDao: AiChatDao,
    private val onLocalChange: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis
) : AiChatRepository {

    @Inject
    constructor(aiChatDao: AiChatDao) : this(aiChatDao = aiChatDao, onLocalChange = {}, clock = System::currentTimeMillis)

    override fun observeThreads(): Flow<List<AiChatThread>> =
        aiChatDao.observeThreads().map { list -> list.map(AiChatThreadEntity::toDomain) }

    override fun observeMessages(threadUuid: String): Flow<List<AiChatMessage>> =
        aiChatDao.observeMessagesForThread(threadUuid).map { list -> list.map(AiChatMessageEntity::toDomain) }

    override fun observeChangeLogs(): Flow<List<AiChangeLogEntry>> =
        aiChatDao.observeChangeLogs().map { list -> list.map(AiChangeLogEntity::toDomain) }

    override suspend fun getThreadById(uuid: String): AiChatThread? =
        aiChatDao.getThreadById(uuid)?.toDomain()

    override suspend fun getMessages(threadUuid: String): List<AiChatMessage> =
        aiChatDao.getMessagesForThread(threadUuid).map(AiChatMessageEntity::toDomain)

    override suspend fun getMessageById(uuid: String): AiChatMessage? =
        aiChatDao.getMessageById(uuid)?.toDomain()

    override suspend fun saveThread(thread: AiChatThread): AiChatThread {
        val now = clock()
        val resolvedUuid = thread.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = aiChatDao.getThreadById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (thread.createdAt > 0L) thread.createdAt else now
        val entity = thread.copy(
            uuid = resolvedUuid,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        aiChatDao.upsertThread(entity)
        onLocalChange()
        return entity.toDomain()
    }

    override suspend fun saveMessage(message: AiChatMessage): AiChatMessage {
        val now = clock()
        val resolvedUuid = message.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = aiChatDao.getMessageById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (message.createdAt > 0L) message.createdAt else now
        val entity = message.copy(
            uuid = resolvedUuid,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        aiChatDao.upsertMessage(entity)
        onLocalChange()
        return entity.toDomain()
    }

    override suspend fun softDeleteThread(uuid: String) {
        val now = clock()
        aiChatDao.softDeleteThread(uuid, now, SyncStatus.PENDING_UPLOAD)
        aiChatDao.softDeleteMessagesForThread(uuid, now, SyncStatus.PENDING_UPLOAD)
        onLocalChange()
    }

    override suspend fun saveChangeLog(entry: AiChangeLogEntry): AiChangeLogEntry {
        val now = clock()
        val resolvedUuid = entry.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = aiChatDao.getChangeLogById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (entry.createdAt > 0L) entry.createdAt else now
        val entity = entry.copy(
            uuid = resolvedUuid,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        aiChatDao.upsertChangeLog(entity)
        onLocalChange()
        return entity.toDomain()
    }

    override suspend fun getChangeLogById(uuid: String): AiChangeLogEntry? =
        aiChatDao.getChangeLogById(uuid)?.toDomain()
}
