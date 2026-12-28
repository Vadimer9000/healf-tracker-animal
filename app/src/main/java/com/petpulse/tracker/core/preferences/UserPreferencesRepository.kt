package com.petpulse.tracker.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
        val APP_ICON = stringPreferencesKey("app_icon")
        val SEASONAL_THEMES_ENABLED = booleanPreferencesKey("seasonal_themes_enabled")
        val BIRTHDAY_THEME_ENABLED = booleanPreferencesKey("birthday_theme_enabled")
        val SELECTED_CITY = stringPreferencesKey("selected_city")
        val LAST_SELECTED_PET_UUID = stringPreferencesKey("last_selected_pet_uuid")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val AUTO_SYNC_WIFI_ONLY = booleanPreferencesKey("auto_sync_wifi_only")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START_MINUTES = intPreferencesKey("quiet_hours_start_minutes")
        val QUIET_HOURS_END_MINUTES = intPreferencesKey("quiet_hours_end_minutes")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")

        val AI_REPLIES_NOTIFY_ENABLED = booleanPreferencesKey("ai_replies_notify_enabled")
        val AI_REPLIES_SHOW_PREVIEW = booleanPreferencesKey("ai_replies_show_preview")
        val NOTIFY_MEDICATIONS_ENABLED = booleanPreferencesKey("notify_medications_enabled")
        val NOTIFY_FEEDINGS_ENABLED = booleanPreferencesKey("notify_feedings_enabled")
        val NOTIFY_VACCINATIONS_ENABLED = booleanPreferencesKey("notify_vaccinations_enabled")
        val VACCINATION_LEAD_DAYS_CSV = stringPreferencesKey("vaccination_lead_days_csv")
        val VACCINATION_CLINIC_BOOKING_ENABLED = booleanPreferencesKey("vaccination_clinic_booking_enabled")
        val VACCINATION_CLINIC_BOOKING_DAYS = intPreferencesKey("vaccination_clinic_booking_days")
        val NOTIFY_DEWORMING_ENABLED = booleanPreferencesKey("notify_deworming_enabled")
        val DEWORMING_LEAD_DAYS_CSV = stringPreferencesKey("deworming_lead_days_csv")
        val NOTIFY_FLEA_TICK_ENABLED = booleanPreferencesKey("notify_flea_tick_enabled")
        val FLEA_TICK_LEAD_DAYS_CSV = stringPreferencesKey("flea_tick_lead_days_csv")
        val NOTIFY_CARE_EVENTS_ENABLED = booleanPreferencesKey("notify_care_events_enabled")
        val CARE_EVENTS_LEAD_DAYS_CSV = stringPreferencesKey("care_events_lead_days_csv")
        val NOTIFY_VET_VISITS_ENABLED = booleanPreferencesKey("notify_vet_visits_enabled")
        val VET_VISIT_LEAD_DAYS_CSV = stringPreferencesKey("vet_visit_lead_days_csv")
        val NOTIFY_LOW_FOOD_ENABLED = booleanPreferencesKey("notify_low_food_enabled")
        val LOW_FOOD_DAYS_THRESHOLD = intPreferencesKey("low_food_days_threshold")
        val ADVANCE_NOTIFY_TIME_MINUTES = intPreferencesKey("advance_notify_time_minutes")
        val PROMO_BANNER_DISMISSED_UNTIL_MS = longPreferencesKey("promo_banner_dismissed_until_ms")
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
            val appIcon = prefs[Keys.APP_ICON]
                ?.let { raw -> AppIconOption.entries.firstOrNull { it.name == raw } }
                ?: AppIconOption.BASE

            UserPreferences(
                themeMode = themeMode,
                colorPalette = colorPalette,
                appIcon = appIcon,
                seasonalThemesEnabled = prefs[Keys.SEASONAL_THEMES_ENABLED] ?: true,
                birthdayThemeEnabled = prefs[Keys.BIRTHDAY_THEME_ENABLED] ?: true,
                selectedCity = prefs[Keys.SELECTED_CITY].orEmpty(),
                lastSelectedPetUuid = prefs[Keys.LAST_SELECTED_PET_UUID]?.takeIf { it.isNotBlank() },
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
                autoSyncWifiOnly = prefs[Keys.AUTO_SYNC_WIFI_ONLY] ?: false,
                quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
                quietHoursStartMinutes = (prefs[Keys.QUIET_HOURS_START_MINUTES] ?: (22 * 60)).coerceIn(0, 1439),
                quietHoursEndMinutes = (prefs[Keys.QUIET_HOURS_END_MINUTES] ?: (8 * 60)).coerceIn(0, 1439),
                snoozeMinutes = (prefs[Keys.SNOOZE_MINUTES] ?: 60).coerceIn(5, 240),
                aiRepliesNotifyEnabled = prefs[Keys.AI_REPLIES_NOTIFY_ENABLED] ?: true,
                aiRepliesShowPreview = prefs[Keys.AI_REPLIES_SHOW_PREVIEW] ?: true,
                notifyMedicationsEnabled = prefs[Keys.NOTIFY_MEDICATIONS_ENABLED] ?: true,
                notifyFeedingsEnabled = prefs[Keys.NOTIFY_FEEDINGS_ENABLED] ?: true,
                notifyVaccinationsEnabled = prefs[Keys.NOTIFY_VACCINATIONS_ENABLED] ?: true,
                vaccinationLeadDaysCsv = prefs[Keys.VACCINATION_LEAD_DAYS_CSV] ?: "14,7,1",
                vaccinationClinicBookingEnabled = prefs[Keys.VACCINATION_CLINIC_BOOKING_ENABLED] ?: true,
                vaccinationClinicBookingDays = (prefs[Keys.VACCINATION_CLINIC_BOOKING_DAYS] ?: 7).coerceIn(1, 30),
                notifyDewormingEnabled = prefs[Keys.NOTIFY_DEWORMING_ENABLED] ?: true,
                dewormingLeadDaysCsv = prefs[Keys.DEWORMING_LEAD_DAYS_CSV] ?: "3,1",
                notifyFleaTickEnabled = prefs[Keys.NOTIFY_FLEA_TICK_ENABLED] ?: true,
                fleaTickLeadDaysCsv = prefs[Keys.FLEA_TICK_LEAD_DAYS_CSV] ?: "3,1",
                notifyCareEventsEnabled = prefs[Keys.NOTIFY_CARE_EVENTS_ENABLED] ?: true,
                careEventsLeadDaysCsv = prefs[Keys.CARE_EVENTS_LEAD_DAYS_CSV] ?: "1",
                notifyVetVisitsEnabled = prefs[Keys.NOTIFY_VET_VISITS_ENABLED] ?: true,
                vetVisitLeadDaysCsv = prefs[Keys.VET_VISIT_LEAD_DAYS_CSV] ?: "7,1",
                notifyLowFoodEnabled = prefs[Keys.NOTIFY_LOW_FOOD_ENABLED] ?: true,
                lowFoodDaysThreshold = (prefs[Keys.LOW_FOOD_DAYS_THRESHOLD] ?: 5).coerceIn(1, 30),
                advanceNotifyTimeMinutes = (prefs[Keys.ADVANCE_NOTIFY_TIME_MINUTES] ?: (10 * 60)).coerceIn(0, 1439),
                promoBannerDismissedUntilMs = prefs[Keys.PROMO_BANNER_DISMISSED_UNTIL_MS] ?: 0L
            )
        }

    suspend fun current(): UserPreferences = preferences.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorPalette(palette: ColorPalette) {
        dataStore.edit { prefs -> prefs[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setAppIcon(icon: AppIconOption) {
        dataStore.edit { prefs -> prefs[Keys.APP_ICON] = icon.name }
    }

    suspend fun setSeasonalThemesEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.SEASONAL_THEMES_ENABLED] = enabled }
    }

    suspend fun setBirthdayThemeEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.BIRTHDAY_THEME_ENABLED] = enabled }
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

    suspend fun setAiRepliesNotifyEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AI_REPLIES_NOTIFY_ENABLED] = enabled }
    }

    suspend fun setAiRepliesShowPreview(show: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AI_REPLIES_SHOW_PREVIEW] = show }
    }

    suspend fun setNotifyMedicationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_MEDICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotifyFeedingsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_FEEDINGS_ENABLED] = enabled }
    }

    suspend fun setNotifyVaccinationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_VACCINATIONS_ENABLED] = enabled }
    }

    suspend fun setVaccinationLeadDaysCsv(csv: String) {
        dataStore.edit { prefs -> prefs[Keys.VACCINATION_LEAD_DAYS_CSV] = csv }
    }

    suspend fun setVaccinationClinicBookingEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.VACCINATION_CLINIC_BOOKING_ENABLED] = enabled }
    }

    suspend fun setVaccinationClinicBookingDays(days: Int) {
        dataStore.edit { prefs -> prefs[Keys.VACCINATION_CLINIC_BOOKING_DAYS] = days.coerceIn(1, 30) }
    }

    suspend fun setNotifyDewormingEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_DEWORMING_ENABLED] = enabled }
    }

    suspend fun setDewormingLeadDaysCsv(csv: String) {
        dataStore.edit { prefs -> prefs[Keys.DEWORMING_LEAD_DAYS_CSV] = csv }
    }

    suspend fun setNotifyFleaTickEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_FLEA_TICK_ENABLED] = enabled }
    }

    suspend fun setFleaTickLeadDaysCsv(csv: String) {
        dataStore.edit { prefs -> prefs[Keys.FLEA_TICK_LEAD_DAYS_CSV] = csv }
    }

    suspend fun setNotifyCareEventsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_CARE_EVENTS_ENABLED] = enabled }
    }

    suspend fun setCareEventsLeadDaysCsv(csv: String) {
        dataStore.edit { prefs -> prefs[Keys.CARE_EVENTS_LEAD_DAYS_CSV] = csv }
    }

    suspend fun setNotifyVetVisitsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_VET_VISITS_ENABLED] = enabled }
    }

    suspend fun setVetVisitLeadDaysCsv(csv: String) {
        dataStore.edit { prefs -> prefs[Keys.VET_VISIT_LEAD_DAYS_CSV] = csv }
    }

    suspend fun setNotifyLowFoodEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.NOTIFY_LOW_FOOD_ENABLED] = enabled }
    }

    suspend fun setLowFoodDaysThreshold(days: Int) {
        dataStore.edit { prefs -> prefs[Keys.LOW_FOOD_DAYS_THRESHOLD] = days.coerceIn(1, 30) }
    }

    suspend fun setAdvanceNotifyTimeMinutes(minutes: Int) {
        dataStore.edit { prefs -> prefs[Keys.ADVANCE_NOTIFY_TIME_MINUTES] = minutes.coerceIn(0, 1439) }
    }

    suspend fun setPromoBannerDismissedUntilMs(timestampMs: Long) {
        dataStore.edit { prefs -> prefs[Keys.PROMO_BANNER_DISMISSED_UNTIL_MS] = timestampMs.coerceAtLeast(0L) }
    }
}
