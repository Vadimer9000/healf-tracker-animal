package com.petpulse.tracker.core.preferences

enum class ThemeMode(val labelRu: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

enum class HandednessMode(val labelRu: String) {
    STANDARD("Правша"),
    LEFT_HANDED("Левша")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val handednessMode: HandednessMode = HandednessMode.STANDARD,
    val selectedCity: String = "",
    val lastSelectedPetUuid: String? = null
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
