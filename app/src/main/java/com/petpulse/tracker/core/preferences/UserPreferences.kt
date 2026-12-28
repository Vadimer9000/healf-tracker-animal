package com.petpulse.tracker.core.preferences

enum class ThemeMode(val labelRu: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

enum class ColorPalette(val labelRu: String, val descriptionRu: String) {
    MINT_TEAL("Мята и бирюза", "Свежий основной"),
    OCEAN("Океан", "Холодный синий"),
    LAVENDER("Лаванда", "Мягкий фиолетовый"),
    TERRACOTTA("Терракота", "Тёплый персик"),
    GRAPHITE("Графит", "Строгий монохром"),
    SAGE("Шалфей", "Прежний зелёный"),
    DYNAMIC("Material You", "Цвета обоев (Android 12+)")
}

enum class AppIconOption(
    val aliasClassName: String,
    val labelRu: String,
    val isPremium: Boolean
) {
    BASE("com.petpulse.tracker.MainActivityAliasBase", "Базовая", isPremium = false),
    DOG("com.petpulse.tracker.MainActivityAliasDog", "Собака", isPremium = true),
    CAT("com.petpulse.tracker.MainActivityAliasCat", "Кошка", isPremium = true),
    GUINEA_PIG("com.petpulse.tracker.MainActivityAliasGuineaPig", "Морская свинка", isPremium = true),
    RAT("com.petpulse.tracker.MainActivityAliasRat", "Крыса", isPremium = true),
    PARROT("com.petpulse.tracker.MainActivityAliasParrot", "Попугай", isPremium = true),
    RABBIT("com.petpulse.tracker.MainActivityAliasRabbit", "Кролик", isPremium = true),
    HAMSTER("com.petpulse.tracker.MainActivityAliasHamster", "Хомяк", isPremium = true),
    DOG_CAT("com.petpulse.tracker.MainActivityAliasDogCat", "Собака и кошка", isPremium = true),
    RAT_GUINEA_PIG("com.petpulse.tracker.MainActivityAliasRatGuineaPig", "Крыса и морская свинка", isPremium = true)
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorPalette: ColorPalette = ColorPalette.MINT_TEAL,
    val appIcon: AppIconOption = AppIconOption.BASE,
    val seasonalThemesEnabled: Boolean = true,
    val birthdayThemeEnabled: Boolean = true,
    val selectedCity: String = "",
    val lastSelectedPetUuid: String? = null,
    val hapticsEnabled: Boolean = true,
    val autoSyncEnabled: Boolean = true,
    val autoSyncWifiOnly: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinutes: Int = 22 * 60,
    val quietHoursEndMinutes: Int = 8 * 60,
    val snoozeMinutes: Int = 60,
    // Configurable notifications
    val aiRepliesNotifyEnabled: Boolean = true,
    val aiRepliesShowPreview: Boolean = true,
    val notifyMedicationsEnabled: Boolean = true,
    val notifyFeedingsEnabled: Boolean = true,
    val notifyVaccinationsEnabled: Boolean = true,
    val vaccinationLeadDaysCsv: String = "14,7,1",
    val vaccinationClinicBookingEnabled: Boolean = true,
    val vaccinationClinicBookingDays: Int = 7,
    val notifyDewormingEnabled: Boolean = true,
    val dewormingLeadDaysCsv: String = "3,1",
    val notifyFleaTickEnabled: Boolean = true,
    val fleaTickLeadDaysCsv: String = "3,1",
    val notifyCareEventsEnabled: Boolean = true,
    val careEventsLeadDaysCsv: String = "1",
    val notifyVetVisitsEnabled: Boolean = true,
    val vetVisitLeadDaysCsv: String = "7,1",
    val notifyLowFoodEnabled: Boolean = true,
    val lowFoodDaysThreshold: Int = 5,
    val advanceNotifyTimeMinutes: Int = 10 * 60,
    val promoBannerDismissedUntilMs: Long = 0L
)

object ReminderLeadDaysCodec {
    const val DISABLED_TOKEN = "off"

    fun parse(csv: String?): List<Int> {
        val raw = csv?.trim().orEmpty()
        if (raw.isEmpty() || raw.equals(DISABLED_TOKEN, ignoreCase = true)) return emptyList()
        return raw.split(',', ';', ' ')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..90 }
            .distinct()
            .sortedDescending()
    }

    fun format(days: Collection<Int>): String =
        days.filter { it in 0..90 }.distinct().sortedDescending().joinToString(",")

    fun labelRu(days: Collection<Int>): String {
        val sorted = days.filter { it in 0..90 }.distinct().sortedDescending()
        if (sorted.isEmpty()) return "Выкл"
        return sorted.joinToString(", ") { d -> if (d == 0) "в день события" else "за $d дн." }
    }
}

object PresetCities {
    val majorRussianCities: List<String> = listOf(
        "Москва",
        "Санкт-Петербург",
        "Новосибирск",
        "Екатеринбург",
        "Казань",
        "Нижний Новгород",
        "Челябинск",
        "Самара",
        "Омск",
        "Ростов-на-Дону",
        "Уфа",
        "Красноярск",
        "Воронеж",
        "Пермь",
        "Волгоград",
        "Краснодар"
    )
}
