package com.petpulse.tracker.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val HANDEDNESS_MODE = stringPreferencesKey("handedness_mode")
        val SELECTED_CITY = stringPreferencesKey("selected_city")
        val LAST_SELECTED_PET_UUID = stringPreferencesKey("last_selected_pet_uuid")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val AUTO_SYNC_WIFI_ONLY = booleanPreferencesKey("auto_sync_wifi_only")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START_MINUTES = intPreferencesKey("quiet_hours_start_minutes")
        val QUIET_HOURS_END_MINUTES = intPreferencesKey("quiet_hours_end_minutes")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
    }

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
                ?: ThemeMode.SYSTEM
            val colorPalette = prefs[Keys.COLOR_PALETTE]
                ?.let { raw -> ColorPalette.entries.firstOrNull { it.name == raw } }
                ?: ColorPalette.MINT_TEAL
            // Right-handed mode is fixed as the default across the app
            val handednessMode = HandednessMode.STANDARD
            val selectedCity = prefs[Keys.SELECTED_CITY].orEmpty()
            val lastSelectedPetUuid = prefs[Keys.LAST_SELECTED_PET_UUID]?.takeIf { it.isNotBlank() }

            UserPreferences(
                themeMode = themeMode,
                colorPalette = colorPalette,
                handednessMode = handednessMode,
                selectedCity = selectedCity,
                lastSelectedPetUuid = lastSelectedPetUuid,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
                autoSyncWifiOnly = prefs[Keys.AUTO_SYNC_WIFI_ONLY] ?: false,
                quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
                quietHoursStartMinutes = (prefs[Keys.QUIET_HOURS_START_MINUTES] ?: (22 * 60)).coerceIn(0, 1439),
                quietHoursEndMinutes = (prefs[Keys.QUIET_HOURS_END_MINUTES] ?: (8 * 60)).coerceIn(0, 1439),
                snoozeMinutes = (prefs[Keys.SNOOZE_MINUTES] ?: 60).coerceIn(5, 240)
            )
        }

    suspend fun current(): UserPreferences = preferences.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorPalette(palette: ColorPalette) {
        dataStore.edit { prefs -> prefs[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setHandednessMode(mode: HandednessMode) {
        dataStore.edit { prefs -> prefs[Keys.HANDEDNESS_MODE] = mode.name }
    }

    suspend fun setSelectedCity(city: String) {
        dataStore.edit { prefs -> prefs[Keys.SELECTED_CITY] = city.trim() }
    }

    suspend fun setLastSelectedPetUuid(uuid: String?) {
        dataStore.edit { prefs ->
            if (uuid.isNullOrBlank()) {
                prefs.remove(Keys.LAST_SELECTED_PET_UUID)
            } else {
                prefs[Keys.LAST_SELECTED_PET_UUID] = uuid
            }
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AUTO_SYNC_ENABLED] = enabled }
    }

    suspend fun setAutoSyncWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AUTO_SYNC_WIFI_ONLY] = wifiOnly }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietHoursStartMinutes(minutes: Int) {
        dataStore.edit { prefs -> prefs[Keys.QUIET_HOURS_START_MINUTES] = minutes.coerceIn(0, 1439) }
    }

    suspend fun setQuietHoursEndMinutes(minutes: Int) {
        dataStore.edit { prefs -> prefs[Keys.QUIET_HOURS_END_MINUTES] = minutes.coerceIn(0, 1439) }
    }

    suspend fun setSnoozeMinutes(minutes: Int) {
        dataStore.edit { prefs -> prefs[Keys.SNOOZE_MINUTES] = minutes.coerceIn(5, 240) }
    }
}
