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
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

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
    val premiumCheckedAt: Long = 0L,
    val lastSyncServerTs: Long = 0L,
    val lastSyncLocalAt: Long = 0L
) {
    val isAuthenticated: Boolean
        get() = accessToken.isNotBlank() && refreshToken.isNotBlank() && userId.isNotBlank()

    val hasValidServerUrl: Boolean
        get() = ServerUrlNormalizer.normalize(serverBaseUrl) != null

    val canUseCloudFeatures: Boolean
        get() = isAuthenticated && isPremium && hasValidServerUrl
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
        val PREMIUM_CHECKED_AT = longPreferencesKey("premium_checked_at")
        val LAST_SYNC_SERVER_TS = longPreferencesKey("last_sync_server_ts")
        val LAST_SYNC_LOCAL_AT = longPreferencesKey("last_sync_local_at")
    }

    val session: Flow<AccountSession> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val storedUrl = prefs[Keys.SERVER_BASE_URL]
                ?.takeIf { it.isNotBlank() }
                ?: BuildConfig.DEFAULT_API_BASE_URL
            val hasUntil = prefs[Keys.HAS_PREMIUM_UNTIL] ?: false
            val premiumUntil = if (hasUntil) prefs[Keys.PREMIUM_UNTIL] else null
            AccountSession(
                serverBaseUrl = storedUrl,
                accessToken = prefs[Keys.ACCESS_TOKEN_ENC]?.let(tokenCrypto::decrypt).orEmpty(),
                refreshToken = prefs[Keys.REFRESH_TOKEN_ENC]?.let(tokenCrypto::decrypt).orEmpty(),
                userId = prefs[Keys.USER_ID].orEmpty(),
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
                premiumUntil = premiumUntil,
                aiQuotaLimit = prefs[Keys.AI_QUOTA_LIMIT] ?: 0,
                aiQuotaUsed = prefs[Keys.AI_QUOTA_USED] ?: 0,
                aiQuotaRemaining = prefs[Keys.AI_QUOTA_REMAINING] ?: 0,
                quotaScope = prefs[Keys.QUOTA_SCOPE] ?: "USER",
                premiumCheckedAt = prefs[Keys.PREMIUM_CHECKED_AT] ?: 0L,
                lastSyncServerTs = prefs[Keys.LAST_SYNC_SERVER_TS] ?: 0L,
                lastSyncLocalAt = prefs[Keys.LAST_SYNC_LOCAL_AT] ?: 0L
            )
        }

    suspend fun current(): AccountSession = session.first()

    suspend fun setServerBaseUrl(rawUrl: String) {
        val normalized = ServerUrlNormalizer.normalize(rawUrl) ?: rawUrl.trim()
        dataStore.edit { prefs ->
            prefs[Keys.SERVER_BASE_URL] = normalized
        }
    }

    suspend fun saveAuthResponse(response: AuthTokensResponse, checkedAt: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN_ENC] = tokenCrypto.encrypt(response.accessToken)
            prefs[Keys.REFRESH_TOKEN_ENC] = tokenCrypto.encrypt(response.refreshToken)
            applyUserProfileToPrefs(prefs, response.user, checkedAt)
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
            prefs[Keys.IS_PREMIUM] = false
            prefs[Keys.HAS_OWN_PREMIUM] = false
            prefs[Keys.INHERITED_FROM_OWNER] = false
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

    suspend fun clearTokensOnly() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN_ENC)
            prefs.remove(Keys.REFRESH_TOKEN_ENC)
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
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN_ENC)
            prefs.remove(Keys.REFRESH_TOKEN_ENC)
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
            prefs.remove(Keys.PREMIUM_CHECKED_AT)
            prefs.remove(Keys.LAST_SYNC_SERVER_TS)
            prefs.remove(Keys.LAST_SYNC_LOCAL_AT)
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
        prefs[Keys.PREMIUM_CHECKED_AT] = checkedAt
    }

    companion object {
        private const val STORE_NAME = "petpulse_account_session"
    }
}
