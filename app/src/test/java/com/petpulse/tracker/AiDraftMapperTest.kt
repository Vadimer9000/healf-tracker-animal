package com.petpulse.tracker

import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.ui.components.DosageUnit
import com.petpulse.tracker.feature.ai.AiDraftMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AiDraftMapperTest {

    @Test
    fun `parses exact API_CONTRACT analyze-document JSON and maps medication schedule`() {
        val contractJson = """
            {
              "documentType": "PRESCRIPTION",
              "summary": "Назначен антибактериальный и противовоспалительный курс на 14 дней.",
              "diagnosis": "Респираторный синдром",
              "labParameters": [],
              "proposedMedications": [
                {
                  "medicationName": "Энрофлоксацин 2.5%",
                  "dosageValue": 0.16,
                  "dosageUnitName": "ML",
                  "dosageDisplay": "0.16 мл",
                  "route": "ORAL",
                  "pattern": "DAILY_FIXED_TIMES",
                  "timesOfDayMinutes": [540, 1260],
                  "intervalHours": null,
                  "intervalDays": null,
                  "durationDays": 14,
                  "priority": "CRITICAL",
                  "instructions": "Строго после еды"
                }
              ],
              "speciesRisks": [
                {
                  "severity": "WARNING",
                  "title": "Контроль микродозы",
                  "detail": "Сверьте расчёт дозы по фактическому весу 410 г с врачом."
                }
              ],
              "watchFor48h": ["Усиление одышки или хрипов", "Отказ от еды и воды"],
              "questionsForVet": ["Нужно ли корректировать дозу при снижении веса?"],
              "disclaimer": "Ответ сформирован ИИ исключительно в справочных целях...",
              "quotaRemaining": 49
            }
        """.trimIndent()

        val response = AiDraftMapper.decodeAnalyzeResponse(contractJson)
        assertEquals("PRESCRIPTION", response.documentType)
        assertEquals("Респираторный синдром", response.diagnosis)
        assertEquals(49, response.quotaRemaining)
        assertEquals(1, response.proposedMedications.size)
        assertEquals(1, response.speciesRisks.size)

        val schedule = AiDraftMapper.toMedicationSchedule(
            draft = response.proposedMedications.first(),
            petUuid = "pet-1",
            episodeUuid = "ep-1",
            startDateEpochDay = 20_000L,
            uuid = "sched-1",
            nowMillis = 1_735_000_000_000L
        )
        assertEquals("pet-1", schedule.petUuid)
        assertEquals("ep-1", schedule.episodeUuid)
        assertEquals("Энрофлоксацин 2.5%", schedule.medicationName)
        assertEquals(0.16f, schedule.dosageValue, 0.0001f)
        assertEquals("ML", schedule.dosageUnitName)
        assertEquals(MedicationRoute.ORAL, schedule.route)
        assertEquals(SchedulePattern.DAILY_FIXED_TIMES, schedule.pattern)
        assertEquals(listOf(540, 1260), schedule.timesOfDayMinutes)
        assertEquals(20_000L, schedule.startDateEpochDay)
        assertEquals(20_013L, schedule.endDateEpochDay)
        assertEquals(ReminderPriority.CRITICAL, schedule.priority)
        assertEquals("Строго после еды", schedule.instructions)
    }

    @Test
    fun `maps all four dosage units including singular DROP and GRAM`() {
        assertEquals(DosageUnit.ML, AiDraftMapper.mapDosageUnit("ML"))
        assertEquals(DosageUnit.TABLET, AiDraftMapper.mapDosageUnit("TABLET"))
        assertEquals(DosageUnit.DROP, AiDraftMapper.mapDosageUnit("DROP"))
        assertEquals(DosageUnit.GRAM, AiDraftMapper.mapDosageUnit("GRAM"))
        // Defensive fallbacks for unknown or pluralized strings
        assertEquals(DosageUnit.DROP, AiDraftMapper.mapDosageUnit("DROPS"))
        assertEquals(DosageUnit.GRAM, AiDraftMapper.mapDosageUnit("GRAMS"))
        assertEquals(DosageUnit.ML, AiDraftMapper.mapDosageUnit("UNKNOWN_UNIT"))
    }

    @Test
    fun `applies safe fallbacks for unknown enums and empty times`() {
        val raw = """
            {
              "documentType": "OTHER",
              "summary": "Тест",
              "proposedMedications": [
                {
                  "medicationName": "Витамин C",
                  "dosageValue": 1.0,
                  "dosageUnitName": "INVALID",
                  "dosageDisplay": "1 капля",
                  "route": "TELEPORT",
                  "pattern": "MAGIC",
                  "timesOfDayMinutes": [2000, -5],
                  "priority": "EXTREME"
                }
              ],
              "disclaimer": "Справочно",
              "quotaRemaining": 10
            }
        """.trimIndent()
        val parsed = AiDraftMapper.decodeAnalyzeResponse(raw)
        val schedule = AiDraftMapper.toMedicationSchedule(
            draft = parsed.proposedMedications.first(),
            petUuid = "p",
            episodeUuid = null,
            startDateEpochDay = 100L,
            uuid = "s",
            nowMillis = 1L
        )
        assertEquals("ML", schedule.dosageUnitName)
        assertEquals(MedicationRoute.ORAL, schedule.route)
        assertEquals(SchedulePattern.DAILY_FIXED_TIMES, schedule.pattern)
        assertEquals(ReminderPriority.REGULAR, schedule.priority)
        assertEquals(listOf(AiDraftMapper.DEFAULT_FALLBACK_TIME_MINUTES), schedule.timesOfDayMinutes)
        assertNull(schedule.endDateEpochDay)
        assertNotNull(schedule.uuid)
    }

    @Test
    fun `parses exact API_CONTRACT anamnesis JSON`() {
        val json = """
            {
              "clinicalSummary": "Крыса, 1 г. 4 мес., вес 410 г (-5.7% за 30 дней)...",
              "keyTrends": ["Снижение массы на 5.7% за месяц", "Повышение ЧДД во сне выше 115/мин"],
              "redFlags": ["Потеря веса > 3% для крысы"],
              "questionsForVet": ["Нужен ли повторный рентген грудной клетки?"],
              "disclaimer": "Ответ сформирован ИИ исключительно в справочных целях...",
              "quotaRemaining": 48
            }
        """.trimIndent()
        val response = AiDraftMapper.decodeAnamnesisResponse(json)
        assertEquals(48, response.quotaRemaining)
        assertEquals(2, response.keyTrends.size)
        assertEquals(1, response.redFlags.size)
    }
}
