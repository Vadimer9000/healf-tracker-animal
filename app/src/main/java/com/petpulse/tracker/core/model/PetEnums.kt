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
enum class PetModule(
    val titleRu: String,
    val descriptionRu: String
) {
    WEIGHT("Вес и тревога падения", "Динамика массы и сигнал снижения"),
    TEMPERATURE("Температура", "Сравнение с нормой вида"),
    BREATHING_RR("Частота дыхания (ЧДД)", "Вдохи во сне и пороги нормы"),
    SYMPTOMS("Симптомы", "Дневник и заметки для врача"),
    MEDICATIONS("Лекарства и курсы", "График приёма и дозировки"),
    VACCINATIONS("Прививки", "Вакцинация и ревакцинация"),
    ANTIPARASITIC("Обработки от паразитов", "От блох, клещей и гельминтов"),
    FOOD("Питание", "Рацион, аппетит и смена корма"),
    VITAMIN_C("Витамин C", "Ежедневный контроль добавки"),
    CAGE_CLEANING("Уборка клетки", "Чистка и замена наполнителя"),
    MOLTING_DROPPINGS("Линька и помёт", "Перо и пищеварение"),
    TEETH_CLAWS_BEAK("Зубы, когти и клюв", "Уход и контроль перерастания"),
    VET_VISITS("Визиты к врачу", "Приёмы, диагнозы и выписки")
}
