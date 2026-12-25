package com.petpulse.tracker

import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.feature.care.sheets.splitPreventativeSourceAndNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoctorSuggestionHelperTest {

    private val clinicA = VetClinic(uuid = "c1", name = "Правобережный ветучасток", city = "СПб")
    private val clinicB = VetClinic(uuid = "c2", name = "ЗооКлиника Плюс", city = "СПб")

    private val legacyDoc = VetDoctor(
        uuid = "d1",
        clinicUuid = "c1",
        fullName = "Малышева Елена Сергеевна",
        specialization = "Терапевт",
        phone = "+7 900 111-22-33",
        note = "Вт/Чт 10:00–20:00"
    )

    @Test
    fun splitDoctorNameAndCommentSeparatesLegacyMergedString() {
        val (name, comment) = DoctorSuggestionHelper.splitDoctorNameAndComment(
            "Врач: Малышева Елена Сергеевна. По результатам коагулограммы возможна коррекция."
        )
        assertEquals("Малышева Елена Сергеевна", name)
        assertEquals("По результатам коагулограммы возможна коррекция.", comment)
    }

    @Test
    fun splitDoctorNameDoesNotSplitInitials() {
        val (name, comment) = DoctorSuggestionHelper.splitDoctorNameAndComment("Малышева Е. С.")
        assertEquals("Малышева Е. С.", name)
        assertNull(comment)
    }

    @Test
    fun shortDoctorNameFormatsFullName() {
        assertEquals("Малышева Е. С.", DoctorSuggestionHelper.shortDoctorName("Малышева Елена Сергеевна"))
        assertEquals("Иванов П.", DoctorSuggestionHelper.shortDoctorName("Иванов Пётр"))
    }

    @Test
    fun suggestDoctorsForExistingClinicFiltersAndSortsByDateThenCurrentPet() {
        val visits = listOf(
            VetVisit(
                uuid = "v1",
                petUuid = "pet1",
                clinicName = "Правобережный ветучасток",
                doctorName = "Иванов Пётр Алексеевич",
                doctorSchedule = "Пн/Ср 09:00–18:00",
                visitedAt = 1_000L,
                reason = "Осмотр"
            ),
            VetVisit(
                uuid = "v2",
                petUuid = "pet2",
                clinicName = "правобережный ветучасток",
                doctorName = "Сидорова Анна",
                doctorSchedule = "2/2",
                visitedAt = 2_000L,
                reason = "Вакцинация"
            ),
            VetVisit(
                uuid = "v3",
                petUuid = "pet1",
                clinicName = "Правобережный ветучасток",
                doctorName = "Петрова Ольга",
                doctorSchedule = "Вт/Чт 10:00–20:00",
                visitedAt = 2_000L,
                reason = "Контроль"
            ),
            VetVisit(
                uuid = "v4",
                petUuid = "pet1",
                clinicName = "ЗооКлиника Плюс",
                doctorName = "Чужой Врач",
                visitedAt = 9_000L,
                reason = "УЗИ"
            )
        )

        val result = DoctorSuggestionHelper.suggestDoctors(
            selectedClinicName = "Правобережный ветучасток",
            selectedClinicUuid = null,
            visits = visits,
            clinics = listOf(clinicA, clinicB),
            doctors = emptyList(),
            currentPetUuid = "pet1"
        )

        // Only doctors from selected clinic; Petрова ties Сидорова at 2_000L but wins because pet1 is current pet
        assertEquals(listOf("Петрова Ольга", "Сидорова Анна", "Иванов Пётр Алексеевич"), result.inClinic.map { it.fullName })
        assertTrue(result.fromOtherClinics.isEmpty())
    }

    @Test
    fun suggestDoctorsDeduplicatesAndUsesFreshestScheduleWithLegacyFallback() {
        val visits = listOf(
            VetVisit(
                uuid = "v1",
                petUuid = "pet1",
                clinicUuid = "c1",
                doctorUuid = "d1",
                doctorName = "Малышева   Елена Сергеевна",
                doctorSchedule = "Пн–Пт 12:00–21:00",
                visitedAt = 5_000L,
                reason = "Повторный приём"
            ),
            VetVisit(
                uuid = "v2",
                petUuid = "pet2",
                clinicUuid = "c1",
                doctorUuid = "d1",
                doctorName = "малышева елена сергеевна",
                doctorSchedule = "Старый график",
                visitedAt = 1_000L,
                reason = "Первый приём"
            )
        )

        val result = DoctorSuggestionHelper.suggestDoctors(
            selectedClinicName = clinicA.name,
            selectedClinicUuid = clinicA.uuid,
            visits = visits,
            clinics = listOf(clinicA),
            doctors = listOf(legacyDoc),
            currentPetUuid = "pet1"
        )

        assertEquals(1, result.inClinic.size)
        val doc = result.inClinic.first()
        assertEquals("Пн–Пт 12:00–21:00", doc.schedule)
        // Phone wasn't overridden in visits -> falls back to legacy directory phone!
        assertEquals("+7 900 111-22-33", doc.phone)
    }

    @Test
    fun suggestDoctorsForNewClinicFallsBackToFromOtherClinics() {
        val visits = listOf(
            VetVisit(
                uuid = "v1",
                petUuid = "pet1",
                clinicName = "Правобережный ветучасток",
                doctorName = "Малышева Елена Сергеевна",
                doctorSchedule = "Вт/Чт 10:00–20:00",
                visitedAt = 3_000L,
                reason = "Осмотр"
            )
        )

        val result = DoctorSuggestionHelper.suggestDoctors(
            selectedClinicName = "Совсем новая клиника",
            selectedClinicUuid = null,
            visits = visits,
            clinics = listOf(clinicA),
            doctors = listOf(legacyDoc),
            currentPetUuid = "pet1"
        )

        assertTrue(result.inClinic.isEmpty())
        assertEquals(1, result.fromOtherClinics.size)
        assertEquals("Малышева Е. С.", result.fromOtherClinics.first().shortName)
        assertEquals("Вт/Чт 10:00–20:00", result.fromOtherClinics.first().schedule)
    }

    @Test
    fun legacyDirectoryDoctorAppearsEvenWithoutVisits() {
        val result = DoctorSuggestionHelper.suggestDoctors(
            selectedClinicName = clinicA.name,
            selectedClinicUuid = clinicA.uuid,
            visits = emptyList(),
            clinics = listOf(clinicA),
            doctors = listOf(legacyDoc),
            currentPetUuid = "pet1"
        )

        assertEquals(1, result.inClinic.size)
        assertEquals("Малышева Елена Сергеевна", result.inClinic.first().fullName)
        assertEquals("Вт/Чт 10:00–20:00", result.inClinic.first().schedule)
        assertEquals("+7 900 111-22-33", result.inClinic.first().phone)
        assertTrue(result.inClinic.first().isFromLegacyDirectory)
    }

    @Test
    fun suggestClinicsSortsByMostRecentVisit() {
        val visits = listOf(
            VetVisit(uuid = "v1", petUuid = "pet1", clinicName = "Старая", visitedAt = 1_000L, reason = "A"),
            VetVisit(uuid = "v2", petUuid = "pet2", clinicName = "Новая", visitedAt = 5_000L, reason = "B")
        )
        val result = DoctorSuggestionHelper.suggestClinics(visits, listOf(clinicA), "pet1")
        assertEquals(listOf("Новая", "Старая", "Правобережный ветучасток"), result)
    }

    @Test
    fun preventativeSourceSplitterAndNbspFormatting() {
        val (src, note) = splitPreventativeSourceAndNote("Внесено из ветпаспорта. Серия проверена.")
        assertEquals("Внесено из ветпаспорта", src)
        assertEquals("Серия проверена.", note)

        assertEquals("№\u00A010", CareFormatting.withNbspUnits("№ 10"))
        assertEquals("14\u00A0888\u00A0₽", CareFormatting.withNbspUnits("14\u00A0888 ₽"))
        assertEquals("210\u00A0г/день", CareFormatting.withNbspUnits("210 г/день"))
        assertEquals("1\u00A0назначение", CareFormatting.pluralAppointments(1))
        assertEquals("2\u00A0назначения", CareFormatting.pluralAppointments(2))
        assertEquals("5\u00A0назначений", CareFormatting.pluralAppointments(5))
        assertEquals("4\u00A0препарата", CareFormatting.pluralMedications(4))
        assertEquals("4\u00A0фото", CareFormatting.pluralPhotos(4))
    }
}
