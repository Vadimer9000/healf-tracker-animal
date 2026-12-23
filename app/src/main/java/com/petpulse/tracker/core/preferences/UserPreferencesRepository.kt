package com.petpulse.tracker.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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
        val HANDEDNESS_MODE = stringPreferencesKey("handedness_mode")
        val SELECTED_CITY = stringPreferencesKey("selected_city")
        val LAST_SELECTED_PET_UUID = stringPreferencesKey("last_selected_pet_uuid")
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
            val handednessMode = prefs[Keys.HANDEDNESS_MODE]
                ?.let { raw -> HandednessMode.entries.firstOrNull { it.name == raw } }
                ?: HandednessMode.STANDARD
            val selectedCity = prefs[Keys.SELECTED_CITY].orEmpty()
            val lastSelectedPetUuid = prefs[Keys.LAST_SELECTED_PET_UUID]?.takeIf { it.isNotBlank() }

            UserPreferences(
                themeMode = themeMode,
                handednessMode = handednessMode,
                selectedCity = selectedCity,
                lastSelectedPetUuid = lastSelectedPetUuid
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setHandednessMode(mode: HandednessMode) {
        dataStore.edit { prefs ->
            prefs[Keys.HANDEDNESS_MODE] = mode.name
        }
    }

    suspend fun setSelectedCity(city: String) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_CITY] = city.trim()
        }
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
}
