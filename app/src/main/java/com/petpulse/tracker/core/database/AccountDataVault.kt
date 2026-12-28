package com.petpulse.tracker.core.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import coil.imageLoader
import com.petpulse.tracker.core.notifications.AiChatPendingJobsStore
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class VaultAccountMeta(
    val userId: String = "",
    val lastSyncServerTs: Long = 0L,
    val lastSyncLocalAt: Long = 0L,
    val lastSelectedPetUuid: String? = null,
    val alarmPrefsJson: Map<String, String> = emptyMap(),
    val aiJobsJson: String? = null,
    val savedAt: Long = 0L
)

data class VaultRestoreResult(
    val restoredFromSnapshot: Boolean,
    val lastSyncServerTs: Long,
    val lastSyncLocalAt: Long,
    val lastSelectedPetUuid: String?
)

/**
 * Physically isolates each user's local Room data, media folders, alarm dedup prefs,
 * pending AI jobs, last selected pet and delta-sync cursor inside `filesDir/account_vault/<id>/`.
 *
 * Logging out parks the current user's live data into their vault instead of deleting it,
 * so logging back into the same account immediately restores all data offline.
 * Switching to another user (including admin impersonation) never leaks or overwrites data.
 */
@Singleton
class AccountDataVault @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PetPulseDatabase,
    private val photoStorage: PetPhotoStorage,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val vaultMutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val vaultRoot: File
        get() = File(context.filesDir, VAULT_ROOT_DIR).apply { if (!exists()) mkdirs() }

    private val activeOwnerFile: File
        get() = File(vaultRoot, ACTIVE_OWNER_FILE)

    private fun readActiveOwner(): String? = runCatching {
        if (!activeOwnerFile.exists()) return@runCatching null
        activeOwnerFile.readText().trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun writeActiveOwner(userId: String?) {
        runCatching {
            if (userId.isNullOrBlank()) {
                activeOwnerFile.delete()
            } else {
                activeOwnerFile.writeText(userId)
            }
        }
    }

    private fun vaultDirFor(userId: String): File {
        val safeKey = sha256Short(userId)
        return File(vaultRoot, "u_$safeKey")
    }

    private fun dbFileFor(userId: String): File =
        File(File(vaultDirFor(userId), "db"), SNAPSHOT_DB_NAME)

    private fun mediaRootFor(userId: String): File =
        File(vaultDirFor(userId), "media")

    private fun metaFileFor(userId: String): File =
        File(vaultDirFor(userId), "meta.json")

    private fun sha256Short(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun hasAnyLiveData(): Boolean {
        val dbHasRows = runCatching {
            val db = database.openHelper.readableDatabase
            val tables = listUserTables(db)
            tables.any { table ->
                db.query("SELECT 1 FROM `$table` LIMIT 1").use { it.moveToFirst() }
            }
        }.getOrDefault(false)
        if (dbHasRows) return true
        return MANAGED_MEDIA_DIRS.any { dirName ->
            val dir = File(context.filesDir, dirName)
            dir.exists() && dir.listFiles()?.isNotEmpty() == true
        }
    }

    /**
     * Parks the currently live data into `ownerUserId`'s vault and clears the live DB/media.
     * Used on logout / logoutAll so no data is ever lost on device until app data is cleared.
     */
    suspend fun parkCurrentUser(
        ownerUserId: String,
        lastSyncServerTs: Long,
        lastSyncLocalAt: Long
    ) = vaultMutex.withLock {
        withContext(Dispatchers.IO) {
            val effectiveOwner = readActiveOwner() ?: ownerUserId.takeIf { it.isNotBlank() }
            if (!effectiveOwner.isNullOrBlank()) {
                snapshotLiveToVaultInternal(
                    userId = effectiveOwner,
                    lastSyncServerTs = lastSyncServerTs,
                    lastSyncLocalAt = lastSyncLocalAt,
                    moveMedia = true
                )
            }
            clearLiveContainerInternal()
            writeActiveOwner(null)
        }
    }

    /**
     * Switches the live DB/media/prefs from `previousUserId` (if different and non-blank)
     * to `targetUserId`. Returns the restored sync cursor and metadata for `targetUserId`.
     */
    suspend fun switchToUser(
        previousUserId: String?,
        previousLastSyncServerTs: Long,
        previousLastSyncLocalAt: Long,
        targetUserId: String
    ): VaultRestoreResult = vaultMutex.withLock {
        withContext(Dispatchers.IO) {
            val cleanedTarget = targetUserId.trim()
            if (cleanedTarget.isEmpty()) {
                return@withContext VaultRestoreResult(
                    restoredFromSnapshot = false,
                    lastSyncServerTs = 0L,
                    lastSyncLocalAt = 0L,
                    lastSelectedPetUuid = null
                )
            }

            val currentOwner = readActiveOwner()
                ?: previousUserId?.takeIf { it.isNotBlank() && hasAnyLiveData() }

            // Same user already loaded in live DB: keep data untouched and return current cursor.
            if (currentOwner == cleanedTarget) {
                writeActiveOwner(cleanedTarget)
                val prefs = preferencesRepository.current()
                return@withContext VaultRestoreResult(
                    restoredFromSnapshot = true,
                    lastSyncServerTs = previousLastSyncServerTs,
                    lastSyncLocalAt = previousLastSyncLocalAt,
                    lastSelectedPetUuid = prefs.lastSelectedPetUuid
                )
            }

            // 1. Park previous owner's live data safely into their vault first.
            if (!currentOwner.isNullOrBlank()) {
                snapshotLiveToVaultInternal(
                    userId = currentOwner,
                    lastSyncServerTs = previousLastSyncServerTs,
                    lastSyncLocalAt = previousLastSyncLocalAt,
                    moveMedia = true
                )
            }

            // 2. Clear live container before restoring the target user.
            clearLiveContainerInternal()

            // 3. Restore target user's vault (if present).
            val result = restoreVaultToLiveInternal(cleanedTarget)
            writeActiveOwner(cleanedTarget)
            result
        }
    }

    /**
     * Permanently deletes both the live container and the saved vault for a deleted account.
     */
    suspend fun deleteAccountData(userId: String) = vaultMutex.withLock {
        withContext(Dispatchers.IO) {
            val currentOwner = readActiveOwner()
            if (currentOwner == null || currentOwner == userId) {
                clearLiveContainerInternal()
                writeActiveOwner(null)
            }
            if (userId.isNotBlank()) {
                runCatching { vaultDirFor(userId).deleteRecursively() }
            }
        }
    }

    /**
     * Ensures the active owner marker is set when upgrading from an older version
     * that had a single shared DB and already-authenticated session.
     */
    suspend fun ensureActiveOwnerMarked(userId: String) = vaultMutex.withLock {
        withContext(Dispatchers.IO) {
            if (userId.isBlank()) return@withContext
            if (readActiveOwner() == null) {
                writeActiveOwner(userId)
            }
        }
    }

    private suspend fun snapshotLiveToVaultInternal(
        userId: String,
        lastSyncServerTs: Long,
        lastSyncLocalAt: Long,
        moveMedia: Boolean
    ) {
        val dir = vaultDirFor(userId).apply { if (!exists()) mkdirs() }
        val dbDir = File(dir, "db").apply { if (!exists()) mkdirs() }
        val targetDbFile = File(dbDir, SNAPSHOT_DB_NAME)
        val tmpDbFile = File(dbDir, "$SNAPSHOT_DB_NAME.tmp")

        // Flush WAL into main DB file so raw file copy is consistent.
        val writable = database.openHelper.writableDatabase
        runCatching {
            writable.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                while (c.moveToNext()) { /* drain */ }
            }
        }

        val liveDbFile = context.getDatabasePath(PetPulseDatabase.DATABASE_NAME)
        if (liveDbFile.exists() && liveDbFile.length() > 0L) {
            runCatching {
                if (tmpDbFile.exists()) tmpDbFile.delete()
                liveDbFile.copyTo(tmpDbFile, overwrite = true)
                // Clean any stale wal/shm next to snapshot
                File(dbDir, "$SNAPSHOT_DB_NAME-wal").delete()
                File(dbDir, "$SNAPSHOT_DB_NAME-shm").delete()
                if (targetDbFile.exists()) targetDbFile.delete()
                if (!tmpDbFile.renameTo(targetDbFile)) {
                    tmpDbFile.copyTo(targetDbFile, overwrite = true)
                    tmpDbFile.delete()
                }
            }
        }

        // Move or copy media directories preserving exact filenames/paths on restore.
        val mediaRoot = mediaRootFor(userId)
        if (moveMedia) {
            runCatching { mediaRoot.deleteRecursively() }
        }
        mediaRoot.mkdirs()
        MANAGED_MEDIA_DIRS.forEach { dirName ->
            val src = File(context.filesDir, dirName)
            if (!src.exists()) return@forEach
            val dst = File(mediaRoot, dirName)
            if (moveMedia) {
                moveDirectoryContents(src, dst)
            } else {
                copyDirectoryContents(src, dst)
            }
        }

        // Save lightweight per-user metadata (sync cursor, selected pet, alarm prefs, AI jobs).
        val alarmPrefs = context.getSharedPreferences(ALARM_PREFS_NAME, Context.MODE_PRIVATE)
        val alarmMap = HashMap<String, String>()
        alarmPrefs.all.forEach { (k, v) ->
            when (v) {
                is Boolean -> alarmMap[k] = "b:$v"
                is Int -> alarmMap[k] = "i:$v"
                is Long -> alarmMap[k] = "l:$v"
                is Float -> alarmMap[k] = "f:$v"
                is String -> alarmMap[k] = "s:$v"
                is Set<*> -> {
                    val joined = v.filterIsInstance<String>().joinToString("\u001F")
                    alarmMap[k] = "set:$joined"
                }
            }
        }
        val aiJobsRaw = context.getSharedPreferences(AI_JOBS_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(AI_JOBS_KEY, null)
        val selectedPet = preferencesRepository.current().lastSelectedPetUuid

        val meta = VaultAccountMeta(
            userId = userId,
            lastSyncServerTs = lastSyncServerTs,
            lastSyncLocalAt = lastSyncLocalAt,
            lastSelectedPetUuid = selectedPet,
            alarmPrefsJson = alarmMap,
            aiJobsJson = aiJobsRaw,
            savedAt = System.currentTimeMillis()
        )
        runCatching {
            metaFileFor(userId).writeText(json.encodeToString(VaultAccountMeta.serializer(), meta))
        }
    }

    private suspend fun restoreVaultToLiveInternal(userId: String): VaultRestoreResult {
        val snapshotDb = dbFileFor(userId)
        val metaFile = metaFileFor(userId)
        val meta = if (metaFile.exists()) {
            runCatching {
                json.decodeFromString(VaultAccountMeta.serializer(), metaFile.readText())
            }.getOrNull()
        } else {
            null
        }

        var restoredDb = false
        if (snapshotDb.exists() && snapshotDb.length() > 0L) {
            restoredDb = restoreDatabaseViaAttach(snapshotDb)
        }

        // Restore media back into the exact live directories so DB file paths stay valid.
        val mediaRoot = mediaRootFor(userId)
        if (mediaRoot.exists()) {
            MANAGED_MEDIA_DIRS.forEach { dirName ->
                val src = File(mediaRoot, dirName)
                if (!src.exists()) return@forEach
                val dst = File(context.filesDir, dirName)
                moveDirectoryContents(src, dst)
            }
        }

        // Restore alarm prefs & AI pending jobs.
        if (meta != null) {
            val alarmEditor = context.getSharedPreferences(ALARM_PREFS_NAME, Context.MODE_PRIVATE).edit()
            alarmEditor.clear()
            meta.alarmPrefsJson.forEach { (k, encoded) ->
                when {
                    encoded.startsWith("b:") -> alarmEditor.putBoolean(k, encoded.removePrefix("b:").toBooleanStrictOrNull() ?: false)
                    encoded.startsWith("i:") -> encoded.removePrefix("i:").toIntOrNull()?.let { alarmEditor.putInt(k, it) }
                    encoded.startsWith("l:") -> encoded.removePrefix("l:").toLongOrNull()?.let { alarmEditor.putLong(k, it) }
                    encoded.startsWith("f:") -> encoded.removePrefix("f:").toFloatOrNull()?.let { alarmEditor.putFloat(k, it) }
                    encoded.startsWith("s:") -> alarmEditor.putString(k, encoded.removePrefix("s:"))
                    encoded.startsWith("set:") -> {
                        val raw = encoded.removePrefix("set:")
                        val set = if (raw.isEmpty()) emptySet() else raw.split("\u001F").toSet()
                        alarmEditor.putStringSet(k, set)
                    }
                }
            }
            alarmEditor.apply()

            val aiPrefs = context.getSharedPreferences(AI_JOBS_PREFS_NAME, Context.MODE_PRIVATE)
            if (!meta.aiJobsJson.isNullOrBlank()) {
                aiPrefs.edit().putString(AI_JOBS_KEY, meta.aiJobsJson).apply()
                AiChatPendingJobsStore.load(context)
            } else {
                AiChatPendingJobsStore.clearAll(context)
            }
            preferencesRepository.setLastSelectedPetUuid(meta.lastSelectedPetUuid)
        }

        database.invalidationTracker.refreshVersionsAsync()
        clearCoilCaches()

        return VaultRestoreResult(
            restoredFromSnapshot = restoredDb || meta != null,
            lastSyncServerTs = meta?.lastSyncServerTs ?: 0L,
            lastSyncLocalAt = meta?.lastSyncLocalAt ?: 0L,
            lastSelectedPetUuid = meta?.lastSelectedPetUuid
        )
    }

    private fun restoreDatabaseViaAttach(snapshotDb: File): Boolean {
        val db = database.openHelper.writableDatabase
        val escapedPath = snapshotDb.absolutePath.replace("'", "''")
        var attached = false
        return runCatching {
            // Note: ATTACH DATABASE cannot run inside a SQLite transaction.
            db.execSQL("ATTACH DATABASE '$escapedPath' AS vault_src")
            attached = true
            val mainTables = listUserTables(db)
            val srcTables = listUserTablesInSchema(db, "vault_src").toSet()

            db.execSQL("PRAGMA foreign_keys = OFF")
            db.beginTransaction()
            try {
                mainTables.forEach { table ->
                    db.execSQL("DELETE FROM main.`$table`")
                }
                mainTables.forEach { table ->
                    if (table !in srcTables) return@forEach
                    val mainCols = listColumns(db, "main", table)
                    val srcCols = listColumns(db, "vault_src", table).toSet()
                    val commonCols = mainCols.filter { it in srcCols }
                    if (commonCols.isEmpty()) return@forEach
                    val colList = commonCols.joinToString(", ") { "`$it`" }
                    db.execSQL("INSERT OR REPLACE INTO main.`$table` ($colList) SELECT $colList FROM vault_src.`$table`")
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
                db.execSQL("PRAGMA foreign_keys = ON")
            }
            true
        }.also {
            if (attached) {
                runCatching { db.execSQL("DETACH DATABASE vault_src") }
            }
        }.getOrDefault(false)
    }

    private fun listUserTables(db: SupportSQLiteDatabase): List<String> =
        listUserTablesInSchema(db, "main")

    private fun listUserTablesInSchema(db: SupportSQLiteDatabase, schema: String): List<String> {
        val result = ArrayList<String>()
        db.query(
            "SELECT name FROM `$schema`.sqlite_master " +
                "WHERE type='table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('android_metadata', 'room_master_table')"
        ).use { c ->
            while (c.moveToNext()) {
                result.add(c.getString(0))
            }
        }
        return result
    }

    private fun listColumns(db: SupportSQLiteDatabase, schema: String, table: String): List<String> {
        val result = ArrayList<String>()
        db.query("PRAGMA `$schema`.table_info(`$table`)").use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0) result.add(c.getString(nameIdx))
            }
        }
        return result
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    private suspend fun clearLiveContainerInternal() {
        AiChatPendingJobsStore.clearAll(context)
        context.getSharedPreferences(ALARM_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        database.clearAllTables()
        photoStorage.clearAllMedia()
        runCatching { File(context.filesDir, ACCOUNT_AVATAR_DIR).deleteRecursively() }
        MANAGED_MEDIA_DIRS.forEach { dirName ->
            runCatching { File(context.filesDir, dirName).deleteRecursively() }
        }
        preferencesRepository.setLastSelectedPetUuid(null)
        database.invalidationTracker.refreshVersionsAsync()
        clearCoilCaches()
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    private fun clearCoilCaches() {
        runCatching { context.imageLoader.memoryCache?.clear() }
        runCatching { context.imageLoader.diskCache?.clear() }
    }

    private fun moveDirectoryContents(src: File, dst: File) {
        if (!src.exists()) return
        if (dst.exists()) runCatching { dst.deleteRecursively() }
        dst.parentFile?.mkdirs()
        if (src.renameTo(dst)) return
        copyDirectoryContents(src, dst)
        runCatching { src.deleteRecursively() }
    }

    private fun copyDirectoryContents(src: File, dst: File) {
        if (!src.exists()) return
        runCatching {
            src.copyRecursively(dst, overwrite = true)
        }
    }

    companion object {
        private const val VAULT_ROOT_DIR = "account_vault"
        private const val ACTIVE_OWNER_FILE = "active_owner.txt"
        private const val SNAPSHOT_DB_NAME = "petpulse_local.db"
        private const val ALARM_PREFS_NAME = "petpulse_alarm_prefs"
        private const val AI_JOBS_PREFS_NAME = "petpulse_ai_jobs"
        private const val AI_JOBS_KEY = "pending_jobs_json"
        private const val ACCOUNT_AVATAR_DIR = "account_avatar"

        private val MANAGED_MEDIA_DIRS = listOf(
            "pet_photos",
            "symptom_photos",
            "vaccine_stickers",
            "visit_attachments",
            PetPhotoStorage.AI_CHAT_ATTACHMENTS_DIR_NAME,
            PetPhotoStorage.AI_CHAT_AUDIO_DIR_NAME,
            ACCOUNT_AVATAR_DIR
        )
    }
}
