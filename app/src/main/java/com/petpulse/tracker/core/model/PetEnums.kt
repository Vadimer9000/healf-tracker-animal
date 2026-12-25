package com.petpulse.tracker.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PetSpecies(val labelRu: String, val pluralShortRu: String) {
    CAT("Кошка", "Кошка"),
    DOG("Собака", "Собака"),
    RAT("Крыса", "Крыса"),
    GUINEA_PIG("Морская свинка", "Свинка"),
    PARROT("Попугай", "Попугай"),
    CUSTOM("Свой вид", "Другое")
}

@Serializable
enum class PetSex(val labelRu: String) {
    MALE("Самец"),
    FEMALE("Самка"),
    UNKNOWN("Не указан")
}

@Serializable
enum class WeightUnit(val symbolRu: String, val labelRu: String) {
    GRAMS("г", "Граммы (г)"),
    KILOGRAMS("кг", "Килограммы (кг)")
}

@Serializable
enum class SyncStatus {
    LOCAL_ONLY,
    PENDING_UPLOAD,
    SYNCED
}

@Serializable
enum class PetModuleGroup(val titleRu: String) {
    NUMERIC_METRICS("Показатели для графиков"),
    EVENTS_AND_SECTIONS("Разделы и события")
}

@Serializable
enum class PetModule(
    val titleRu: String,
    val descriptionRu: String,
    val shortLabelRu: String,
    val group: PetModuleGroup
) {
    WEIGHT(
        titleRu = "Отслеживание веса",
        descriptionRu = "Динамика массы и сигнал снижения",
        shortLabelRu = "Вес",
        group = PetModuleGroup.NUMERIC_METRICS
    ),
    TEMPERATURE(
        titleRu = "Температура",
        descriptionRu = "Сравнение с нормой вида",
        shortLabelRu = "Температура",
        group = PetModuleGroup.NUMERIC_METRICS
    ),
    BREATHING_RR(
        titleRu = "Частота дыхания (ЧДД)",
        descriptionRu = "Вдохи во сне и пороги нормы",
        shortLabelRu = "ЧДД",
        group = PetModuleGroup.NUMERIC_METRICS
    ),
    SYMPTOMS(
        titleRu = "Симптомы",
        descriptionRu = "Дневник и заметки для врача",
        shortLabelRu = "Симптомы",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    MEDICATIONS(
        titleRu = "Лекарства и курсы",
        descriptionRu = "График приёма и дозировки",
        shortLabelRu = "Лечение",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    VACCINATIONS(
        titleRu = "Прививки",
        descriptionRu = "Вакцинация и ревакцинация",
        shortLabelRu = "Прививки",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    ANTIPARASITIC(
        titleRu = "Обработки от паразитов",
        descriptionRu = "От блох, клещей и гельминтов",
        shortLabelRu = "Обработки",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    FOOD(
        titleRu = "Питание",
        descriptionRu = "Рацион, аппетит и смена корма",
        shortLabelRu = "Питание",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    VITAMIN_C(
        titleRu = "Витамин C",
        descriptionRu = "Ежедневный контроль добавки",
        shortLabelRu = "Витамин C",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    CAGE_CLEANING(
        titleRu = "Уборка клетки",
        descriptionRu = "Чистка и замена наполнителя",
        shortLabelRu = "Клетка",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    MOLTING_DROPPINGS(
        titleRu = "Линька и помёт",
        descriptionRu = "Перо и пищеварение",
        shortLabelRu = "Линька и помёт",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    TEETH_CLAWS_BEAK(
        titleRu = "Зубы, когти и клюв",
        descriptionRu = "Уход и контроль перерастания",
        shortLabelRu = "Уход",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    ),
    VET_VISITS(
        titleRu = "Визиты к врачу",
        descriptionRu = "Приёмы, диагнозы и выписки",
        shortLabelRu = "Визиты",
        group = PetModuleGroup.EVENTS_AND_SECTIONS
    );

    fun titleForSpecies(species: PetSpecies): String = when {
        this == TEETH_CLAWS_BEAK && species in setOf(PetSpecies.CAT, PetSpecies.DOG, PetSpecies.RAT, PetSpecies.GUINEA_PIG) ->
            "Зубы и когти"
        this == TEETH_CLAWS_BEAK && species == PetSpecies.PARROT ->
            "Когти и клюв"
        else -> titleRu
    }

    fun shortLabelForSpecies(species: PetSpecies): String = when {
        this == TEETH_CLAWS_BEAK && species in setOf(PetSpecies.CAT, PetSpecies.DOG, PetSpecies.RAT, PetSpecies.GUINEA_PIG) ->
            "Зубы и когти"
        this == TEETH_CLAWS_BEAK && species == PetSpecies.PARROT ->
            "Когти и клюв"
        else -> shortLabelRu
    }

    fun descriptionForSpecies(species: PetSpecies): String = when {
        this == TEETH_CLAWS_BEAK && species in setOf(PetSpecies.CAT, PetSpecies.DOG) ->
            "Стрижка когтей и гигиена зубов"
        this == TEETH_CLAWS_BEAK && species == PetSpecies.PARROT ->
            "Контроль когтей и клюва"
        else -> descriptionRu
    }
}
