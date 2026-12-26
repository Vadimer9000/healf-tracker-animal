package com.petpulse.tracker.core.domain.care

/**
 * Splits a combined medication title like "Синулокс, Мелоксидил" into individual names
 * so the user can optionally split them into independent MedicationSchedule items.
 */
object MedicationNameSplitter {
    private val SPLIT_REGEX = Regex("""(?<!\d),(?!\d)|;""")

    fun split(rawName: String): List<String> {
        val parts = rawName
            .split(SPLIT_REGEX)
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
        .replace(Regex("(\\d)\\s+(₽|мг|мл|мкг|г/дн\\.?|г/день|кг/дн\\.?|г|кг|ч\\.?|дн\\.?|мин\\.?|кап\\.?|капли|капель|табл\\.?|из|фото|день|дня|дней|препарат\\w*|назначен\\w*)"), "$1$NBSP$2")

    fun dayProgress(day: Int, total: Int): String = "День$NBSP$day${NBSP}из$NBSP$total"

    fun durationDays(days: Long): String = "$days${NBSP}дн."

    fun everyHours(hours: Int): String = "Каждые$NBSP$hours${NBSP}ч"

    fun everyDays(days: Int): String = "Раз в$NBSP$days${NBSP}дн."

    private fun pluralRu(count: Int, one: String, few: String, many: String): String {
        val mod100 = count % 100
        val mod10 = count % 10
        val word = when {
            mod100 in 11..14 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
        return "$count$NBSP$word"
    }

    fun pluralAppointments(count: Int): String =
        pluralRu(count, "назначение", "назначения", "назначений")

    fun pluralMedications(count: Int): String =
        pluralRu(count, "препарат", "препарата", "препаратов")

    fun pluralPhotos(count: Int): String = "$count${NBSP}фото"

    fun pluralDaysFull(count: Int): String =
        pluralRu(count, "день", "дня", "дней")
}
