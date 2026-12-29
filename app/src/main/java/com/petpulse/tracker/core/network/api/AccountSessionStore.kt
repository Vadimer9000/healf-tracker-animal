package com.petpulse.tracker.core.network.api

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.petpulse.tracker.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class AdminImpersonationBackup(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val displayName: String,
    val avatarFileId: String? = null,
    val localAvatarPath: String? = null,
    val birthDate: String? = null,
    val householdId: String = "",
    val householdName: String = "",
    val isHouseholdOwner: Boolean = false,
    val isPremium: Boolean = false,
    val isAdmin: Boolean = true,
    val hasOwnPremium: Boolean = false,
    val inheritedFromHouseholdOwner: Boolean = false,
    val premiumUntil: Long? = null,
    val aiQuotaLimit: Int = 0,
    val aiQuotaUsed: Int = 0,
    val aiQuotaRemaining: Int = 0,
    val quotaScope: String = "USER",
    val aiTrialLimit: Int = 3,
    val aiTrialUsed: Int = 0,
    val aiTrialRemaining: Int = 0,
    val maxHouseholdMembers: Int = 2,
    val householdCooldownUntil: Long? = null,
    val entitlementsToken: String? = null,
    val premiumCheckedAt: Long = 0L,
    val lastSyncServerTs: Long = 0L,
    val lastSyncLocalAt: Long = 0L
)

data class AccountSession(
    val serverBaseUrl: String = BuildConfig.DEFAULT_API_BASE_URL,
    val accessToken: String = "",
    val refreshToken: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarFileId: String? = null,
    val localAvatarPath: String? = null,
    val birthDate: String? = null,
    val householdId: String = "",
    val householdName: String = "",
    val isHouseholdOwner: Boolean = false,
    val isPremium: Boolean = false,
    val isAdmin: Boolean = false,
    val hasOwnPremium: Boolean = false,
    val inheritedFromHouseholdOwner: Boolean = false,
    val premiumUntil: Long? = null,
    val aiQuotaLimit: Int = 0,
    val aiQuotaUsed: Int = 0,
    val aiQuotaRemaining: Int = 0,
    val quotaScope: String = "USER",
    val aiTrialLimit: Int = 3,
    val aiTrialUsed: Int = 0,
    val aiTrialRemaining: Int = 0,
    val maxHouseholdMembers: Int = 2,
    val householdCooldownUntil: Long? = null,
    val entitlementsVerified: Boolean = false,
    val premiumCheckedAt: Long = 0L,
    val lastSyncServerTs: Long = 0L,
    val lastSyncLocalAt: Long = 0L,
    val isImpersonating: Boolean = false,
    val adminReturnEmail: String? = null,
    val hasStoredTokens: Boolean = false
) {
    val isAuthenticated: Boolean
        get() = accessToken.isNotBlank() && refreshToken.isNotBlank() && userId.isNotBlank()

    val hasValidServerUrl: Boolean
        get() = ServerUrlNormalizer.normalize(serverBaseUrl) != null

    val canUseCloudFeatures: Boolean
        get() = isAuthenticated && isPremium && hasValidServerUrl

    val canUseAiChat: Boolean
        get() = isAuthenticated && hasValidServerUrl && (isPremium || aiTrialRemaining > 0)

    val canUseAiMedia: Boolean
        get() = canUseCloudFeatures
}

/**
 * Separate Preferences DataStore for account session, encrypted tokens, server rights cache
 * and delta-sync cursor. Keeps user local data untouched on logout/token revocation.
 */
@Singleton
class AccountSessionStore @Inject constructor(
    @ApplicationContext context: Context,
    private val tokenCrypto: TokenCrypto
) {
    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile(STORE_NAME) }
    )

    private object Keys {
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val ACCESS_TOKEN_ENC = stringPreferencesKey("access_token_enc")
        val REFRESH_TOKEN_ENC = stringPreferencesKey("refresh_token_enc")
        val USER_ID = stringPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val AVATAR_FILE_ID = stringPreferencesKey("avatar_file_id")
        val LOCAL_AVATAR_PATH = stringPreferencesKey("local_avatar_path")
        val BIRTH_DATE = stringPreferencesKey("birth_date")
        val HOUSEHOLD_ID = stringPreferencesKey("household_id")
        val HOUSEHOLD_NAME = stringPreferencesKey("household_name")
        val IS_HOUSEHOLD_OWNER = booleanPreferencesKey("is_household_owner")
        val IS_PREMIUM = booleanPreferencesKey("is_premium")
        val IS_ADMIN = booleanPreferencesKey("is_admin")
        val HAS_OWN_PREMIUM = booleanPreferencesKey("has_own_premium")
        val INHERITED_FROM_OWNER = booleanPreferencesKey("inherited_from_owner")
        val PREMIUM_UNTIL = longPreferencesKey("premium_until")
        val HAS_PREMIUM_UNTIL = booleanPreferencesKey("has_premium_until")
        val AI_QUOTA_LIMIT = intPreferencesKey("ai_quota_limit")
        val AI_QUOTA_USED = intPreferencesKey("ai_quota_used")
        val AI_QUOTA_REMAINING = intPreferencesKey("ai_quota_remaining")
        val QUOTA_SCOPE = stringPreferencesKey("quota_scope")
        val AI_TRIAL_LIMIT = intPreferencesKey("ai_trial_limit")
        val AI_TRIAL_USED = intPreferencesKey("ai_trial_used")
        val AI_TRIAL_REMAINING = intPreferencesKey("ai_trial_remaining")
        val MAX_HOUSEHOLD_MEMBERS = intPreferencesKey("max_household_members")
        val HOUSEHOLD_COOLDOWN_UNTIL = longPreferencesKey("household_cooldown_until")
        val HAS_HOUSEHOLD_COOLDOWN_UNTIL = booleanPreferencesKey("has_household_cooldown_until")
        val ENTITLEMENTS_TOKEN_ENC = stringPreferencesKey("entitlements_token_enc")
        val ENTITLEMENTS_PUBKEY_ENC = stringPreferencesKey("entitlements_pubkey_enc")
        val PREMIUM_CHECKED_AT = longPreferencesKey("premium_checked_at")
        val LAST_SYNC_SERVER_TS = longPreferencesKey("last_sync_server_ts")
        val LAST_SYNC_LOCAL_AT = longPreferencesKey("last_sync_local_at")
        val ADMIN_RETURN_BACKUP_ENC = stringPreferencesKey("admin_return_backup_enc")
        val ADMIN_RETURN_EMAIL = stringPreferencesKey("admin_return_email")
        val PENDING_REFRESH_KEY = stringPreferencesKey("pending_refresh_key")
    }

    val session: Flow<AccountSession> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            // In release builds always lock the backend URL to the compiled-in production URL
            val storedUrl = if (BuildConfig.DEBUG) {
                prefs[Keys.SERVER_BASE_URL]
                    ?.takeIf { it.isNotBlank() }
                    ?: BuildConfig.DEFAULT_API_BASE_URL
            } else {
                BuildConfig.DEFAULT_API_BASE_URL
            }
            val userId = prefs[Keys.USER_ID].orEmpty()
            val hasUntil = prefs[Keys.HAS_PREMIUM_UNTIL] ?: false
            val rawPremiumUntil = if (hasUntil) prefs[Keys.PREMIUM_UNTIL] else null
            val hasCooldown = prefs[Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL] ?: false
            val cooldownUntil = if (hasCooldown) prefs[Keys.HOUSEHOLD_COOLDOWN_UNTIL] else null

            // Prefer compiled-in ECDSA P-256 public key when configured for release pinning
            val pinnedKey = BuildConfig.ENTITLEMENTS_PUBLIC_KEY_SPKI.trim()
            val cachedKey = prefs[Keys.ENTITLEMENTS_PUBKEY_ENC]?.let(tokenCrypto::decrypt).orEmpty().trim()
            val activePubKey = pinnedKey.ifBlank { cachedKey }
            val signedToken = prefs[Keys.ENTITLEMENTS_TOKEN_ENC]?.let(tokenCrypto::decrypt).orEmpty()

            val verifiedPayload = if (signedToken.isNotBlank() && activePubKey.isNotBlank()) {
                EntitlementsVerifier.verify(signedToken, activePubKey, userId)
            } else {
                null
            }

            // Fail-closed: if a signed token is expected (pinned key present) or stored and fails verification,
            // downgrade local cached flags to Free so editing Preferences XML cannot unlock Premium UI.
            val mustVerify = pinnedKey.isNotBlank() || (signedToken.isNotBlank() && activePubKey.isNotBlank())
            val rawIsPremium = prefs[Keys.IS_PREMIUM] ?: false
            val rawHasOwn = prefs[Keys.HAS_OWN_PREMIUM] ?: false
            val rawInherited = prefs[Keys.INHERITED_FROM_OWNER] ?: false
            val effectiveIsPremium = if (mustVerify) verifiedPayload?.prem ?: false else rawIsPremium
            val effectiveHasOwn = if (mustVerify) verifiedPayload?.own ?: false else rawHasOwn
            val effectiveInherited = if (mustVerify) verifiedPayload?.inh ?: false else rawInherited
            val effectiveUntil = if (mustVerify) verifiedPayload?.until else rawPremiumUntil
            val effectiveTrialLim = verifiedPayload?.trialLim ?: (prefs[Keys.AI_TRIAL_LIMIT] ?: 3)
            val effectiveTrialRem = if (mustVerify) {
                verifiedPayload?.trialRem ?: 0
            } else {
                prefs[Keys.AI_TRIAL_REMAINING] ?: 0
            }
            val effectiveMaxMembers = verifiedPayload?.maxMem ?: (prefs[Keys.MAX_HOUSEHOLD_MEMBERS] ?: 2)

            val accessEnc = prefs[Keys.ACCESS_TOKEN_ENC]
            val refreshEnc = prefs[Keys.REFRESH_TOKEN_ENC]
            val hasStoredTokens = !accessEnc.isNullOrBlank() && !refreshEnc.isNullOrBlank()
            AccountSession(
                serverBaseUrl = storedUrl,
                accessToken = accessEnc?.let(tokenCrypto::decrypt).orEmpty(),
                refreshToken = refreshEnc?.let(tokenCrypto::decrypt).orEmpty(),
                userId = userId,
                email = prefs[Keys.EMAIL].orEmpty(),
                displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
                avatarFileId = prefs[Keys.AVATAR_FILE_ID]?.takeIf { it.isNotBlank() },
                localAvatarPath = prefs[Keys.LOCAL_AVATAR_PATH]?.takeIf { it.isNotBlank() },
                birthDate = prefs[Keys.BIRTH_DATE]?.takeIf { it.isNotBlank() },
                householdId = prefs[Keys.HOUSEHOLD_ID].orEmpty(),
                householdName = prefs[Keys.HOUSEHOLD_NAME].orEmpty(),
                isHouseholdOwner = prefs[Keys.IS_HOUSEHOLD_OWNER] ?: false,
                isPremium = effectiveIsPremium,
                isAdmin = prefs[Keys.IS_ADMIN] ?: false,
                hasOwnPremium = effectiveHasOwn,
                inheritedFromHouseholdOwner = effectiveInherited,
                premiumUntil = effectiveUntil,
                aiQuotaLimit = prefs[Keys.AI_QUOTA_LIMIT] ?: 0,
                aiQuotaUsed = prefs[Keys.AI_QUOTA_USED] ?: 0,
                aiQuotaRemaining = prefs[Keys.AI_QUOTA_REMAINING] ?: 0,
                quotaScope = prefs[Keys.QUOTA_SCOPE] ?: "USER",
                aiTrialLimit = effectiveTrialLim,
                aiTrialUsed = prefs[Keys.AI_TRIAL_USED] ?: 0,
                aiTrialRemaining = effectiveTrialRem,
                maxHouseholdMembers = effectiveMaxMembers,
                householdCooldownUntil = cooldownUntil,
                entitlementsVerified = verifiedPayload != null,
                premiumCheckedAt = prefs[Keys.PREMIUM_CHECKED_AT] ?: 0L,
                lastSyncServerTs = prefs[Keys.LAST_SYNC_SERVER_TS] ?: 0L,
                lastSyncLocalAt = prefs[Keys.LAST_SYNC_LOCAL_AT] ?: 0L,
                isImpersonating = !prefs[Keys.ADMIN_RETURN_BACKUP_ENC].isNullOrBlank(),
                adminReturnEmail = prefs[Keys.ADMIN_RETURN_EMAIL]?.takeIf { it.isNotBlank() },
                hasStoredTokens = hasStoredTokens
            )
        }

    suspend fun current(): AccountSession = session.first()

    suspend fun setServerBaseUrl(rawUrl: String) {
        if (!BuildConfig.DEBUG) return
        val normalized = ServerUrlNormalizer.normalize(rawUrl) ?: rawUrl.trim()
        dataStore.edit { prefs ->
            prefs[Keys.SERVER_BASE_URL] = normalized
        }
    }

    suspend fun saveEntitlementsPublicKey(spkiBase64: String) {
        val cleaned = spkiBase64.trim()
        if (cleaned.isEmpty() || BuildConfig.ENTITLEMENTS_PUBLIC_KEY_SPKI.isNotBlank()) return
        dataStore.edit { prefs ->
            prefs[Keys.ENTITLEMENTS_PUBKEY_ENC] = tokenCrypto.encrypt(cleaned)
        }
    }

    suspend fun saveAuthResponse(
        response: AuthTokensResponse,
        checkedAt: Long = System.currentTimeMillis(),
        overrideLastSyncServerTs: Long? = null,
        overrideLastSyncLocalAt: Long? = null
    ) {
        dataStore.edit { prefs ->
            val previousUserId = prefs[Keys.USER_ID].orEmpty()
            prefs[Keys.ACCESS_TOKEN_ENC] = tokenCrypto.encrypt(response.accessToken)
            prefs[Keys.REFRESH_TOKEN_ENC] = tokenCrypto.encrypt(response.refreshToken)
            prefs.remove(Keys.PENDING_REFRESH_KEY)
            applyUserProfileToPrefs(prefs, response.user, checkedAt)
            if (overrideLastSyncServerTs != null) {
                prefs[Keys.LAST_SYNC_SERVER_TS] = overrideLastSyncServerTs.coerceAtLeast(0L)
                prefs[Keys.LAST_SYNC_LOCAL_AT] = (overrideLastSyncLocalAt ?: 0L).coerceAtLeast(0L)
            } else if (previousUserId.isNotBlank() && previousUserId != response.user.id) {
                // Never carry one user's sync cursor into another user's account
                prefs[Keys.LAST_SYNC_SERVER_TS] = 0L
                prefs[Keys.LAST_SYNC_LOCAL_AT] = 0L
            }
        }
    }

    suspend fun saveAdminReturnBackupIfNotImpersonating() {
        dataStore.edit { prefs ->
            if (!prefs[Keys.ADMIN_RETURN_BACKUP_ENC].isNullOrBlank()) return@edit
            val userId = prefs[Keys.USER_ID].orEmpty()
            val access = prefs[Keys.ACCESS_TOKEN_ENC]?.let(tokenCrypto::decrypt).orEmpty()
            val refresh = prefs[Keys.REFRESH_TOKEN_ENC]?.let(tokenCrypto::decrypt).orEmpty()
            if (userId.isBlank() || access.isBlank() || refresh.isBlank()) return@edit
            val hasUntil = prefs[Keys.HAS_PREMIUM_UNTIL] ?: false
            val hasCooldown = prefs[Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL] ?: false
            val backup = AdminImpersonationBackup(
                accessToken = access,
                refreshToken = refresh,
                userId = userId,
                email = prefs[Keys.EMAIL].orEmpty(),
                displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
                avatarFileId = prefs[Keys.AVATAR_FILE_ID]?.takeIf { it.isNotBlank() },
                localAvatarPath = prefs[Keys.LOCAL_AVATAR_PATH]?.takeIf { it.isNotBlank() },
                birthDate = prefs[Keys.BIRTH_DATE]?.takeIf { it.isNotBlank() },
                householdId = prefs[Keys.HOUSEHOLD_ID].orEmpty(),
                householdName = prefs[Keys.HOUSEHOLD_NAME].orEmpty(),
                isHouseholdOwner = prefs[Keys.IS_HOUSEHOLD_OWNER] ?: false,
                isPremium = prefs[Keys.IS_PREMIUM] ?: false,
                isAdmin = prefs[Keys.IS_ADMIN] ?: false,
                hasOwnPremium = prefs[Keys.HAS_OWN_PREMIUM] ?: false,
                inheritedFromHouseholdOwner = prefs[Keys.INHERITED_FROM_OWNER] ?: false,
                premiumUntil = if (hasUntil) prefs[Keys.PREMIUM_UNTIL] else null,
                aiQuotaLimit = prefs[Keys.AI_QUOTA_LIMIT] ?: 0,
                aiQuotaUsed = prefs[Keys.AI_QUOTA_USED] ?: 0,
                aiQuotaRemaining = prefs[Keys.AI_QUOTA_REMAINING] ?: 0,
                quotaScope = prefs[Keys.QUOTA_SCOPE] ?: "USER",
                aiTrialLimit = prefs[Keys.AI_TRIAL_LIMIT] ?: 3,
                aiTrialUsed = prefs[Keys.AI_TRIAL_USED] ?: 0,
                aiTrialRemaining = prefs[Keys.AI_TRIAL_REMAINING] ?: 0,
                maxHouseholdMembers = prefs[Keys.MAX_HOUSEHOLD_MEMBERS] ?: 2,
                householdCooldownUntil = if (hasCooldown) prefs[Keys.HOUSEHOLD_COOLDOWN_UNTIL] else null,
                entitlementsToken = prefs[Keys.ENTITLEMENTS_TOKEN_ENC]?.let(tokenCrypto::decrypt)?.takeIf { it.isNotBlank() },
                premiumCheckedAt = prefs[Keys.PREMIUM_CHECKED_AT] ?: 0L,
                lastSyncServerTs = prefs[Keys.LAST_SYNC_SERVER_TS] ?: 0L,
                lastSyncLocalAt = prefs[Keys.LAST_SYNC_LOCAL_AT] ?: 0L
            )
            val encoded = ApiJson.instance.encodeToString(AdminImpersonationBackup.serializer(), backup)
            prefs[Keys.ADMIN_RETURN_BACKUP_ENC] = tokenCrypto.encrypt(encoded)
            prefs[Keys.ADMIN_RETURN_EMAIL] = backup.email
        }
    }

    suspend fun peekAdminReturnBackup(): AdminImpersonationBackup? {
        val prefs = dataStore.data.first()
        val enc = prefs[Keys.ADMIN_RETURN_BACKUP_ENC]?.takeIf { it.isNotBlank() } ?: return null
        val decoded = tokenCrypto.decrypt(enc)
        if (decoded.isBlank()) return null
        return runCatching {
            ApiJson.instance.decodeFromString(AdminImpersonationBackup.serializer(), decoded)
        }.getOrNull()
    }

    suspend fun restoreAdminReturnBackup(
        overrideLastSyncServerTs: Long? = null,
        overrideLastSyncLocalAt: Long? = null
    ): AdminImpersonationBackup? {
        val backup = peekAdminReturnBackup() ?: return null
        dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN_ENC] = tokenCrypto.encrypt(backup.accessToken)
            prefs[Keys.REFRESH_TOKEN_ENC] = tokenCrypto.encrypt(backup.refreshToken)
            prefs[Keys.USER_ID] = backup.userId
            prefs[Keys.EMAIL] = backup.email
            prefs[Keys.DISPLAY_NAME] = backup.displayName
            if (!backup.avatarFileId.isNullOrBlank()) {
                prefs[Keys.AVATAR_FILE_ID] = backup.avatarFileId
            } else {
                prefs.remove(Keys.AVATAR_FILE_ID)
            }
            if (!backup.localAvatarPath.isNullOrBlank()) {
                prefs[Keys.LOCAL_AVATAR_PATH] = backup.localAvatarPath
            } else {
                prefs.remove(Keys.LOCAL_AVATAR_PATH)
            }
            if (!backup.birthDate.isNullOrBlank()) {
                prefs[Keys.BIRTH_DATE] = backup.birthDate
            } else {
                prefs.remove(Keys.BIRTH_DATE)
            }
            prefs[Keys.HOUSEHOLD_ID] = backup.householdId
            prefs[Keys.HOUSEHOLD_NAME] = backup.householdName
            prefs[Keys.IS_HOUSEHOLD_OWNER] = backup.isHouseholdOwner
            prefs[Keys.IS_PREMIUM] = backup.isPremium
            prefs[Keys.IS_ADMIN] = backup.isAdmin
            prefs[Keys.HAS_OWN_PREMIUM] = backup.hasOwnPremium
            prefs[Keys.INHERITED_FROM_OWNER] = backup.inheritedFromHouseholdOwner
            if (backup.premiumUntil != null) {
                prefs[Keys.HAS_PREMIUM_UNTIL] = true
                prefs[Keys.PREMIUM_UNTIL] = backup.premiumUntil
            } else {
                prefs[Keys.HAS_PREMIUM_UNTIL] = false
                prefs.remove(Keys.PREMIUM_UNTIL)
            }
            prefs[Keys.AI_QUOTA_LIMIT] = backup.aiQuotaLimit
            prefs[Keys.AI_QUOTA_USED] = backup.aiQuotaUsed
            prefs[Keys.AI_QUOTA_REMAINING] = backup.aiQuotaRemaining
            prefs[Keys.QUOTA_SCOPE] = backup.quotaScope
            prefs[Keys.AI_TRIAL_LIMIT] = backup.aiTrialLimit
            prefs[Keys.AI_TRIAL_USED] = backup.aiTrialUsed
            prefs[Keys.AI_TRIAL_REMAINING] = backup.aiTrialRemaining
            prefs[Keys.MAX_HOUSEHOLD_MEMBERS] = backup.maxHouseholdMembers
            if (backup.householdCooldownUntil != null) {
                prefs[Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL] = true
                prefs[Keys.HOUSEHOLD_COOLDOWN_UNTIL] = backup.householdCooldownUntil
            } else {
                prefs[Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL] = false
                prefs.remove(Keys.HOUSEHOLD_COOLDOWN_UNTIL)
            }
            if (!backup.entitlementsToken.isNullOrBlank()) {
                prefs[Keys.ENTITLEMENTS_TOKEN_ENC] = tokenCrypto.encrypt(backup.entitlementsToken)
            } else {
                prefs.remove(Keys.ENTITLEMENTS_TOKEN_ENC)
            }
            prefs[Keys.PREMIUM_CHECKED_AT] = backup.premiumCheckedAt
            prefs[Keys.LAST_SYNC_SERVER_TS] = (overrideLastSyncServerTs ?: backup.lastSyncServerTs).coerceAtLeast(0L)
            prefs[Keys.LAST_SYNC_LOCAL_AT] = (overrideLastSyncLocalAt ?: backup.lastSyncLocalAt).coerceAtLeast(0L)
            prefs.remove(Keys.ADMIN_RETURN_BACKUP_ENC)
            prefs.remove(Keys.ADMIN_RETURN_EMAIL)
            prefs.remove(Keys.PENDING_REFRESH_KEY)
        }
        return backup
    }

    suspend fun clearAdminReturnBackup() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ADMIN_RETURN_BACKUP_ENC)
            prefs.remove(Keys.ADMIN_RETURN_EMAIL)
        }
    }

    suspend fun updateUserProfile(profile: UserProfileDto, checkedAt: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            applyUserProfileToPrefs(prefs, profile, checkedAt)
        }
    }

    suspend fun updateHouseholdSummary(household: HouseholdSummaryDto) {
        dataStore.edit { prefs ->
            val currentUserId = prefs[Keys.USER_ID].orEmpty()
            prefs[Keys.HOUSEHOLD_ID] = household.id
            prefs[Keys.HOUSEHOLD_NAME] = household.name
            prefs[Keys.IS_HOUSEHOLD_OWNER] = household.ownerUserId == currentUserId
        }
    }

    suspend fun setPremiumDenied(checkedAt: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            val wasPremium = prefs[Keys.IS_PREMIUM] ?: false
            prefs[Keys.IS_PREMIUM] = false
            prefs[Keys.HAS_OWN_PREMIUM] = false
            prefs[Keys.INHERITED_FROM_OWNER] = false
            if (wasPremium) {
                // Only drop signed token when downgrading from Premium so Free users
                // trying a Premium-only endpoint keep their verified trial counter.
                prefs.remove(Keys.ENTITLEMENTS_TOKEN_ENC)
            }
            prefs[Keys.PREMIUM_CHECKED_AT] = checkedAt
        }
    }

    suspend fun updateAiQuotaRemaining(remaining: Int) {
        dataStore.edit { prefs ->
            val limit = prefs[Keys.AI_QUOTA_LIMIT] ?: 0
            val clamped = remaining.coerceAtLeast(0)
            prefs[Keys.AI_QUOTA_REMAINING] = clamped
            if (limit >= clamped) {
                prefs[Keys.AI_QUOTA_USED] = (limit - clamped).coerceAtLeast(0)
            }
        }
    }

    suspend fun updateSyncCursor(serverTs: Long, localSyncedAt: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_SERVER_TS] = serverTs.coerceAtLeast(0L)
            prefs[Keys.LAST_SYNC_LOCAL_AT] = localSyncedAt
        }
    }

    suspend fun resetSyncCursor() {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_SERVER_TS] = 0L
        }
    }

    suspend fun getOrCreatePendingRefreshKey(currentRefreshToken: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(currentRefreshToken.toByteArray(Charsets.UTF_8))
        val tokenPrefix = digest.joinToString("") { "%02x".format(it) }.take(16)
        var resolved = ""
        dataStore.edit { prefs ->
            val existing = prefs[Keys.PENDING_REFRESH_KEY].orEmpty()
            val expectedPrefix = "$tokenPrefix:"
            if (existing.startsWith(expectedPrefix) && existing.length > expectedPrefix.length) {
                resolved = existing.removePrefix(expectedPrefix)
            } else {
                val fresh = java.util.UUID.randomUUID().toString()
                prefs[Keys.PENDING_REFRESH_KEY] = "$expectedPrefix$fresh"
                resolved = fresh
            }
        }
        return resolved
    }

    suspend fun clearTokensOnly() {
        tokenCrypto.clearCache()
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN_ENC)
            prefs.remove(Keys.REFRESH_TOKEN_ENC)
            prefs.remove(Keys.PENDING_REFRESH_KEY)
        }
    }

    suspend fun updateLocalAvatarPath(path: String?) {
        dataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.LOCAL_AVATAR_PATH)
            } else {
                prefs[Keys.LOCAL_AVATAR_PATH] = path
            }
        }
    }

    suspend fun setBirthDate(isoDate: String?) {
        dataStore.edit { prefs ->
            val cleaned = isoDate?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.BIRTH_DATE)
            } else {
                prefs[Keys.BIRTH_DATE] = cleaned
            }
        }
    }

    suspend fun clearAuthKeepingServerUrl() {
        tokenCrypto.clearCache()
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN_ENC)
            prefs.remove(Keys.REFRESH_TOKEN_ENC)
            prefs.remove(Keys.PENDING_REFRESH_KEY)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.AVATAR_FILE_ID)
            prefs.remove(Keys.LOCAL_AVATAR_PATH)
            prefs.remove(Keys.BIRTH_DATE)
            prefs.remove(Keys.HOUSEHOLD_ID)
            prefs.remove(Keys.HOUSEHOLD_NAME)
            prefs.remove(Keys.IS_HOUSEHOLD_OWNER)
            prefs.remove(Keys.IS_PREMIUM)
            prefs.remove(Keys.IS_ADMIN)
            prefs.remove(Keys.HAS_OWN_PREMIUM)
            prefs.remove(Keys.INHERITED_FROM_OWNER)
            prefs.remove(Keys.PREMIUM_UNTIL)
            prefs.remove(Keys.HAS_PREMIUM_UNTIL)
            prefs.remove(Keys.AI_QUOTA_LIMIT)
            prefs.remove(Keys.AI_QUOTA_USED)
            prefs.remove(Keys.AI_QUOTA_REMAINING)
            prefs.remove(Keys.QUOTA_SCOPE)
            prefs.remove(Keys.AI_TRIAL_LIMIT)
            prefs.remove(Keys.AI_TRIAL_USED)
            prefs.remove(Keys.AI_TRIAL_REMAINING)
            prefs.remove(Keys.MAX_HOUSEHOLD_MEMBERS)
            prefs.remove(Keys.HOUSEHOLD_COOLDOWN_UNTIL)
            prefs.remove(Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL)
            prefs.remove(Keys.ENTITLEMENTS_TOKEN_ENC)
            prefs.remove(Keys.PREMIUM_CHECKED_AT)
            prefs.remove(Keys.LAST_SYNC_SERVER_TS)
            prefs.remove(Keys.LAST_SYNC_LOCAL_AT)
            prefs.remove(Keys.ADMIN_RETURN_BACKUP_ENC)
            prefs.remove(Keys.ADMIN_RETURN_EMAIL)
        }
    }

    private fun applyUserProfileToPrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        profile: UserProfileDto,
        checkedAt: Long
    ) {
        val status = profile.premiumStatus
        val isPremium = status?.isPremium ?: profile.isPremium
        val hasOwn = status?.hasOwnPremium ?: profile.isPremium
        val inherited = status?.inheritedFromHouseholdOwner ?: false
        val premiumUntil = status?.premiumUntil ?: profile.premiumUntil
        val quotaLimit = status?.aiQuotaLimit ?: profile.aiQuotaLimit
        val quotaUsed = status?.aiQuotaUsedThisMonth ?: profile.aiQuotaUsedThisMonth
        val quotaRemaining = status?.aiQuotaRemaining ?: profile.aiQuotaRemaining
        val quotaScope = status?.quotaScope ?: "USER"
        val trialLimit = status?.aiTrialLimit ?: 3
        val trialUsed = status?.aiTrialUsed ?: 0
        val trialRemaining = status?.aiTrialRemaining ?: 0
        val maxMembers = status?.maxHouseholdMembers ?: (profile.household?.maxMembers ?: 2)
        val cooldownUntil = status?.householdCooldownUntil ?: profile.household?.cooldownUntil
        val signedToken = status?.entitlementsToken?.takeIf { it.isNotBlank() }

        prefs[Keys.USER_ID] = profile.id
        prefs[Keys.EMAIL] = profile.email
        prefs[Keys.DISPLAY_NAME] = profile.displayName
        if (!profile.avatarFileId.isNullOrBlank()) {
            prefs[Keys.AVATAR_FILE_ID] = profile.avatarFileId
        } else {
            prefs.remove(Keys.AVATAR_FILE_ID)
            prefs.remove(Keys.LOCAL_AVATAR_PATH)
        }
        if (!profile.birthDate.isNullOrBlank()) {
            prefs[Keys.BIRTH_DATE] = profile.birthDate.trim()
        }
        prefs[Keys.HOUSEHOLD_ID] = profile.householdId
        profile.household?.let { hh ->
            prefs[Keys.HOUSEHOLD_NAME] = hh.name
            prefs[Keys.IS_HOUSEHOLD_OWNER] = hh.ownerUserId == profile.id
        }
        prefs[Keys.IS_PREMIUM] = isPremium
        prefs[Keys.IS_ADMIN] = profile.isAdmin
        prefs[Keys.HAS_OWN_PREMIUM] = hasOwn
        prefs[Keys.INHERITED_FROM_OWNER] = inherited
        if (premiumUntil != null) {
            prefs[Keys.HAS_PREMIUM_UNTIL] = true
            prefs[Keys.PREMIUM_UNTIL] = premiumUntil
        } else {
            prefs[Keys.HAS_PREMIUM_UNTIL] = false
            prefs.remove(Keys.PREMIUM_UNTIL)
        }
        prefs[Keys.AI_QUOTA_LIMIT] = quotaLimit
        prefs[Keys.AI_QUOTA_USED] = quotaUsed
        prefs[Keys.AI_QUOTA_REMAINING] = quotaRemaining
        prefs[Keys.QUOTA_SCOPE] = quotaScope
        prefs[Keys.AI_TRIAL_LIMIT] = trialLimit
        prefs[Keys.AI_TRIAL_USED] = trialUsed
        prefs[Keys.AI_TRIAL_REMAINING] = trialRemaining
        prefs[Keys.MAX_HOUSEHOLD_MEMBERS] = maxMembers
        if (cooldownUntil != null) {
            prefs[Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL] = true
            prefs[Keys.HOUSEHOLD_COOLDOWN_UNTIL] = cooldownUntil
        } else {
            prefs[Keys.HAS_HOUSEHOLD_COOLDOWN_UNTIL] = false
            prefs.remove(Keys.HOUSEHOLD_COOLDOWN_UNTIL)
        }
        if (signedToken != null) {
            prefs[Keys.ENTITLEMENTS_TOKEN_ENC] = tokenCrypto.encrypt(signedToken)
        } else {
            prefs.remove(Keys.ENTITLEMENTS_TOKEN_ENC)
        }
        prefs[Keys.PREMIUM_CHECKED_AT] = checkedAt
    }

    companion object {
        private const val STORE_NAME = "petpulse_account_session"
    }
}
