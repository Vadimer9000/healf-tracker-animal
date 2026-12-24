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

enum class HandednessMode(val labelRu: String) {
    STANDARD("Правша"),
    LEFT_HANDED("Левша")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorPalette: ColorPalette = ColorPalette.MINT_TEAL,
    val handednessMode: HandednessMode = HandednessMode.STANDARD,
    val selectedCity: String = "",
    val lastSelectedPetUuid: String? = null,
    val hapticsEnabled: Boolean = true,
    val autoSyncEnabled: Boolean = true,
    val autoSyncWifiOnly: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinutes: Int = 22 * 60,
    val quietHoursEndMinutes: Int = 8 * 60,
    val snoozeMinutes: Int = 60
)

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
