package com.petpulse.tracker.core.domain.care

/**
 * Splits a combined medication title like "Синулокс, Мелоксидил" into individual names
 * so the user can optionally split them into independent MedicationSchedule items.
 */
object MedicationNameSplitter {
    fun split(rawName: String): List<String> {
        val parts = rawName
            .split(',', ';')
            .map { it.trim() }
            .filter { it.length >= 2 }
        val unique = LinkedHashSet<String>()
        parts.forEach { unique.add(it) }
        return if (unique.size >= 2) unique.toList() else emptyList()
    }
}

/**
 * Formatting helpers with non-breaking spaces for numbers/units and № on narrow screens.
 */
object CareFormatting {
    const val NBSP = "\u00A0"

    fun withNbspUnits(text: String): String = text
        .replace(Regex("№\\s+"), "№$NBSP")
        .replace(
            Regex("(\\d)\\s+(мг|мл|мкг|г|кг|ч\\.?|дн\\.?|мин\\.?|кап\\.?|капли|капель|табл\\.?|из)\\b"),
            "$1$NBSP$2"
        )

    fun dayProgress(day: Int, total: Int): String = "День$NBSP$day${NBSP}из$NBSP$total"

    fun durationDays(days: Long): String = "$days${NBSP}дн."

    fun everyHours(hours: Int): String = "Каждые$NBSP$hours${NBSP}ч"

    fun everyDays(days: Int): String = "Раз в$NBSP$days${NBSP}дн."
}
