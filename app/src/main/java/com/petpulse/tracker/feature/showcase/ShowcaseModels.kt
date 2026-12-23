package com.petpulse.tracker.feature.showcase

import java.time.LocalTime

enum class DemoSpecies(
    val labelRu: String,
    val petName: String,
    val tempMin: Float,
    val tempMax: Float,
    val tempStep: Float,
    val tempNormalRange: ClosedFloatingPointRange<Float>,
    val defaultTemp: Float,
    val weightMin: Float,
    val weightMax: Float,
    val weightStep: Float,
    val weightUnit: String,
    val weightNormalRange: ClosedFloatingPointRange<Float>,
    val defaultWeight: Float,
    val weightMajorEvery: Int
) {
    RAT(
        labelRu = "Крыса",
        petName = "Бублик",
        tempMin = 35.0f,
        tempMax = 41.0f,
        tempStep = 0.1f,
        tempNormalRange = 37.0f..38.0f,
        defaultTemp = 37.5f,
        weightMin = 100f,
        weightMax = 900f,
        weightStep = 5f,
        weightUnit = "г",
        weightNormalRange = 320f..560f,
        defaultWeight = 430f,
        weightMajorEvery = 10
    ),
    CAT(
        labelRu = "Кот",
        petName = "Шелти",
        tempMin = 36.0f,
        tempMax = 42.0f,
        tempStep = 0.1f,
        tempNormalRange = 38.0f..39.2f,
        defaultTemp = 38.6f,
        weightMin = 1.0f,
        weightMax = 10.0f,
        weightStep = 0.05f,
        weightUnit = "кг",
        weightNormalRange = 3.5f..5.5f,
        defaultWeight = 4.45f,
        weightMajorEvery = 10
    ),
    PARROT(
        labelRu = "Попугай",
        petName = "Кеша",
        tempMin = 38.0f,
        tempMax = 44.0f,
        tempStep = 0.1f,
        tempNormalRange = 40.5f..42.0f,
        defaultTemp = 41.2f,
        weightMin = 20f,
        weightMax = 200f,
        weightStep = 1f,
        weightUnit = "г",
        weightNormalRange = 32f..46f,
        defaultWeight = 38f,
        weightMajorEvery = 10
    )
}

data class DemoTask(
    val id: Int,
    val title: String,
    val subtitle: String,
    val time: LocalTime,
    val completed: Boolean = false,
    val skipped: Boolean = false
) {
    val timeBadge: String
        get() = if (skipped) "Пропущено" else "%02d:%02d".format(time.hour, time.minute)
}

object ShowcaseSeed {
    fun defaultTasks(): List<DemoTask> = listOf(
        DemoTask(
            id = 1,
            title = "Энрофлоксацин · 0.05 мл",
            subtitle = "Крыса Бублик · после еды",
            time = LocalTime.of(9, 0)
        ),
        DemoTask(
            id = 2,
            title = "Контрольное взвешивание",
            subtitle = "Кот Шелти · натощак",
            time = LocalTime.of(14, 30)
        ),
        DemoTask(
            id = 3,
            title = "Витамин D3 · 1 капля",
            subtitle = "Попугай Кеша · в поилку",
            time = LocalTime.of(20, 0)
        )
    )
}
