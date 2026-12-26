package com.petpulse.tracker.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareTaskItem
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.feature.care.sheets.CompletePreventativeSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class CalendarViewSpan(val labelRu: String) {
    MONTH("Месяц"),
    WEEK("Неделя")
}

enum class CalendarEventCategory(val labelRu: String) {
    ALL("Все"),
    MEDICATION("Лекарства"),
    PREVENTATIVE("Прививки и уход"),
    VISIT("Визиты"),
    FOOD("Корм"),
    VITALS("Виталы")
}

@Immutable
data class CalendarDayItem(
    val id: String,
    val petName: String,
    val title: String,
    val subtitle: String,
    val timeText: String,
    val category: CalendarEventCategory,
    val isDone: Boolean,
    val isOverdue: Boolean,
    val canToggleComplete: Boolean = false,
    val sourceTask: CareTaskItem? = null,
    val sourcePreventative: PreventativeRecord? = null
)

@Immutable
data class CalendarUiState(
    val pets: List<Pet> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
    val displayedMonth: YearMonth = YearMonth.now(),
    val viewSpan: CalendarViewSpan = CalendarViewSpan.MONTH,
    val selectedPetUuid: String? = null,
    val selectedCategory: CalendarEventCategory = CalendarEventCategory.ALL,
    val markersByDate: Map<LocalDate, Set<CalendarEventCategory>> = emptyMap(),
    val plannedItems: List<CalendarDayItem> = emptyList(),
    val doneItems: List<CalendarDayItem> = emptyList(),
    val preventativePendingComplete: PreventativeRecord? = null
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    petRepository: PetRepository,
    private val careRepository: CareRepository,
    clinicRepository: ClinicRepository,
    vitalsRepository: VitalsRepository
) : ViewModel() {

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private val displayedMonthFlow = MutableStateFlow(YearMonth.now())
    private val viewSpanFlow = MutableStateFlow(CalendarViewSpan.MONTH)
    private val selectedPetUuidFlow = MutableStateFlow<String?>(null)
    private val selectedCategoryFlow = MutableStateFlow(CalendarEventCategory.ALL)
    private val preventativePendingCompleteFlow = MutableStateFlow<PreventativeRecord?>(null)

    private data class CareSnapshot(
        val schedules: List<MedicationSchedule>,
        val preventatives: List<PreventativeRecord>,
        val foods: List<FoodProfile>,
        val transitions: List<FoodTransition>,
        val logs: List<TaskActionLog>
    )

    private data class VitalsSnapshot(
        val weights: List<WeightRecord>,
        val temps: List<TemperatureRecord>,
        val breathings: List<BreathingRecord>,
        val symptoms: List<SymptomLog>
    )

    private data class FilterState(
        val selectedDate: LocalDate,
        val month: YearMonth,
        val span: CalendarViewSpan,
        val petUuid: String?,
        val category: CalendarEventCategory
    )

    private val careFlow = combine(
        careRepository.observeAllMedicationSchedules(),
        careRepository.observeAllPreventatives(),
        careRepository.observeAllFoodProfiles(),
        careRepository.observeAllFoodTransitions(),
        careRepository.observeAllTaskActionLogs()
    ) { s, p, f, t, l -> CareSnapshot(s, p, f, t, l) }

    private val vitalsFlow = combine(
        vitalsRepository.observeAllWeights(),
        vitalsRepository.observeAllTemperatures(),
        vitalsRepository.observeAllBreathings(),
        vitalsRepository.observeAllSymptoms()
    ) { w, t, b, s -> VitalsSnapshot(w, t, b, s) }

    private val filtersFlow = combine(
        selectedDateFlow,
        displayedMonthFlow,
        viewSpanFlow,
        selectedPetUuidFlow,
        selectedCategoryFlow
    ) { d, m, sp, pet, cat -> FilterState(d, m, sp, pet, cat) }

    val uiState: StateFlow<CalendarUiState> = combine(
        petRepository.observeActivePets(),
        careFlow,
        clinicRepository.observeAllVisits(),
        vitalsFlow,
        combine(filtersFlow, preventativePendingCompleteFlow) { f, p -> f to p }
    ) { pets, care, visits, vitals, filterPair ->
        val (filters, pendingPrev) = filterPair
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val activePets = pets.filter { !it.isDeleted && !it.isArchived }
        val petsById = activePets.associateBy { it.uuid }
        val filterPet = filters.petUuid

        fun matchesPet(pid: String): Boolean = (filterPet == null || pid == filterPet) && pid in petsById
        fun matchesCat(cat: CalendarEventCategory): Boolean =
            filters.category == CalendarEventCategory.ALL || filters.category == cat

        val markers = HashMap<LocalDate, MutableSet<CalendarEventCategory>>()
        fun addMarker(date: LocalDate, cat: CalendarEventCategory) {
            if (!matchesCat(cat)) return
            markers.getOrPut(date) { LinkedHashSet() }.add(cat)
        }

        val visibleStart = filters.month.atDay(1).minusDays(7)
        val visibleEnd = filters.month.atEndOfMonth().plusDays(7)

        // Build markers across the visible month range
        care.preventatives.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { rec ->
            val adminDate = Instant.ofEpochMilli(rec.administeredAt).atZone(zone).toLocalDate()
            if (!adminDate.isBefore(visibleStart) && !adminDate.isAfter(visibleEnd)) {
                addMarker(adminDate, CalendarEventCategory.PREVENTATIVE)
            }
            rec.nextDueDateEpochDay?.let { due ->
                val d = LocalDate.ofEpochDay(due)
                if (!d.isBefore(visibleStart) && !d.isAfter(visibleEnd)) {
                    addMarker(d, CalendarEventCategory.PREVENTATIVE)
                }
            }
        }
        visits.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { v ->
            val d = Instant.ofEpochMilli(v.visitedAt).atZone(zone).toLocalDate()
            if (!d.isBefore(visibleStart) && !d.isAfter(visibleEnd)) {
                addMarker(d, CalendarEventCategory.VISIT)
            }
        }
        care.schedules.filter { !it.isDeleted && it.isActive && matchesPet(it.petUuid) }.forEach { sch ->
            val sDate = maxOf(LocalDate.ofEpochDay(sch.startDateEpochDay), visibleStart)
            val eDate = sch.endDateEpochDay?.let { minOf(LocalDate.ofEpochDay(it), visibleEnd) } ?: visibleEnd
            val intervalDays = (sch.intervalDays ?: 1).coerceAtLeast(1).toLong()
            var cursor = sDate
            var guard = 0
            while (!cursor.isAfter(eDate) && guard < 46) {
                val matchesPattern = sch.pattern != com.petpulse.tracker.core.model.SchedulePattern.EVERY_N_DAYS ||
                    ((cursor.toEpochDay() - sch.startDateEpochDay) >= 0L &&
                        (cursor.toEpochDay() - sch.startDateEpochDay) % intervalDays == 0L)
                if (matchesPattern) {
                    addMarker(cursor, CalendarEventCategory.MEDICATION)
                }
                cursor = cursor.plusDays(1)
                guard++
            }
        }
        vitals.weights.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach {
            val d = Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate()
            if (!d.isBefore(visibleStart) && !d.isAfter(visibleEnd)) addMarker(d, CalendarEventCategory.VITALS)
        }
        vitals.temps.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach {
            val d = Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate()
            if (!d.isBefore(visibleStart) && !d.isAfter(visibleEnd)) addMarker(d, CalendarEventCategory.VITALS)
        }
        vitals.breathings.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach {
            val d = Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate()
            if (!d.isBefore(visibleStart) && !d.isAfter(visibleEnd)) addMarker(d, CalendarEventCategory.VITALS)
        }
        vitals.symptoms.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach {
            val d = Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate()
            if (!d.isBefore(visibleStart) && !d.isAfter(visibleEnd)) addMarker(d, CalendarEventCategory.VITALS)
        }

        // Build selected day's detailed items
        val selectedDay = filters.selectedDate
        val selectedEpochDay = selectedDay.toEpochDay()
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

        val dayFeed = TodayTaskGenerator.generateForToday(
            todayEpochDay = selectedEpochDay,
            nowMillis = nowMs,
            zoneId = zone,
            pets = if (filterPet != null) activePets.filter { it.uuid == filterPet } else activePets,
            medicationSchedules = care.schedules,
            preventatives = care.preventatives,
            foodProfiles = care.foods,
            foodTransitions = care.transitions,
            actionLogs = care.logs,
            vetVisits = visits,
            includeOverdueCarryOver = false
        )

        val items = ArrayList<CalendarDayItem>()
        val prevById = care.preventatives.associateBy { it.uuid }

        dayFeed.allTasks.forEach { task ->
            val cat = when (task.sourceType) {
                TaskSourceType.MEDICATION -> CalendarEventCategory.MEDICATION
                TaskSourceType.VACCINATION,
                TaskSourceType.DEWORMING_AUTO,
                TaskSourceType.CLINIC_BOOKING_AUTO,
                TaskSourceType.PREVENTATIVE -> CalendarEventCategory.PREVENTATIVE
                TaskSourceType.VET_VISIT -> CalendarEventCategory.VISIT
                TaskSourceType.FOOD_FEEDING,
                TaskSourceType.FOOD_TRANSITION -> CalendarEventCategory.FOOD
            }
            if (!matchesCat(cat)) return@forEach
            val prevRecord = if (task.sourceType == TaskSourceType.VACCINATION || task.sourceType == TaskSourceType.PREVENTATIVE) {
                prevById[task.sourceUuid]
            } else null

            items.add(
                CalendarDayItem(
                    id = "task_${task.occurrenceKey}",
                    petName = task.petName,
                    title = task.title,
                    subtitle = task.subtitle,
                    timeText = task.timeBadge,
                    category = cat,
                    isDone = task.isCompleted || task.isSkipped,
                    isOverdue = task.isOverdue,
                    canToggleComplete = true,
                    sourceTask = task,
                    sourcePreventative = prevRecord
                )
            )
        }

        // Historical preventative administrations on this day
        care.preventatives.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { rec ->
            val adminDate = Instant.ofEpochMilli(rec.administeredAt).atZone(zone).toLocalDate()
            if (adminDate == selectedDay && matchesCat(CalendarEventCategory.PREVENTATIVE)) {
                val petName = petsById[rec.petUuid]?.name.orEmpty()
                val t = Instant.ofEpochMilli(rec.administeredAt).atZone(zone).toLocalTime().format(timeFmt)
                items.add(
                    CalendarDayItem(
                        id = "prev_done_${rec.uuid}",
                        petName = petName,
                        title = "Выполнено: ${rec.title.ifBlank { rec.type.labelRu }}",
                        subtitle = listOfNotNull(petName, rec.brandOrVaccine, rec.batchNumber?.let { "серия $it" }).joinToString(" · "),
                        timeText = t,
                        category = CalendarEventCategory.PREVENTATIVE,
                        isDone = true,
                        isOverdue = false
                    )
                )
            }
        }

        // Vitals & symptoms recorded on this day
        if (matchesCat(CalendarEventCategory.VITALS)) {
            vitals.weights.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { w ->
                val zdt = Instant.ofEpochMilli(w.recordedAt).atZone(zone)
                if (zdt.toLocalDate() == selectedDay) {
                    val pet = petsById[w.petUuid]
                    val petName = pet?.name.orEmpty()
                    val weightText = if (pet != null) {
                        com.petpulse.tracker.core.model.WeightFormatter.formatFromGrams(w.weightGrams, pet.weightUnit)
                    } else {
                        "${formatRuNumber(w.weightGrams)} г"
                    }
                    items.add(
                        CalendarDayItem(
                            id = "w_${w.uuid}",
                            petName = petName,
                            title = "Вес: $weightText",
                            subtitle = listOfNotNull(petName, w.note).joinToString(" · "),
                            timeText = zdt.toLocalTime().format(timeFmt),
                            category = CalendarEventCategory.VITALS,
                            isDone = true,
                            isOverdue = false
                        )
                    )
                }
            }
            vitals.temps.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { t ->
                val zdt = Instant.ofEpochMilli(t.recordedAt).atZone(zone)
                if (zdt.toLocalDate() == selectedDay) {
                    val petName = petsById[t.petUuid]?.name.orEmpty()
                    items.add(
                        CalendarDayItem(
                            id = "t_${t.uuid}",
                            petName = petName,
                            title = "Температура: ${String.format(Locale.forLanguageTag("ru"), "%.1f °C", t.tempCelsius)}",
                            subtitle = listOfNotNull(petName, t.measurementSite.labelRu, t.note).joinToString(" · "),
                            timeText = zdt.toLocalTime().format(timeFmt),
                            category = CalendarEventCategory.VITALS,
                            isDone = true,
                            isOverdue = false
                        )
                    )
                }
            }
            vitals.breathings.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { b ->
                val zdt = Instant.ofEpochMilli(b.recordedAt).atZone(zone)
                if (zdt.toLocalDate() == selectedDay) {
                    val petName = petsById[b.petUuid]?.name.orEmpty()
                    val mode = if (b.isSleeping) "во сне" else "в покое"
                    items.add(
                        CalendarDayItem(
                            id = "b_${b.uuid}",
                            petName = petName,
                            title = "ЧДД: ${b.breathsPerMinute}/мин ($mode)",
                            subtitle = listOfNotNull(petName, b.note).joinToString(" · "),
                            timeText = zdt.toLocalTime().format(timeFmt),
                            category = CalendarEventCategory.VITALS,
                            isDone = true,
                            isOverdue = false
                        )
                    )
                }
            }
            vitals.symptoms.filter { !it.isDeleted && matchesPet(it.petUuid) }.forEach { s ->
                val zdt = Instant.ofEpochMilli(s.recordedAt).atZone(zone)
                if (zdt.toLocalDate() == selectedDay) {
                    val petName = petsById[s.petUuid]?.name.orEmpty()
                    val tags = s.tags.joinToString(", ") { it.labelRu }
                    items.add(
                        CalendarDayItem(
                            id = "s_${s.uuid}",
                            petName = petName,
                            title = "Симптомы: $tags",
                            subtitle = listOfNotNull(petName, s.severity.labelRu, s.description).joinToString(" · "),
                            timeText = zdt.toLocalTime().format(timeFmt),
                            category = CalendarEventCategory.VITALS,
                            isDone = true,
                            isOverdue = false
                        )
                    )
                }
            }
        }

        CalendarUiState(
            pets = activePets,
            selectedDate = selectedDay,
            displayedMonth = filters.month,
            viewSpan = filters.span,
            selectedPetUuid = filterPet,
            selectedCategory = filters.category,
            markersByDate = markers,
            plannedItems = items.filter { !it.isDone }.sortedBy { it.timeText.removePrefix("↪ ").trim() },
            doneItems = items.filter { it.isDone }.sortedBy { it.timeText.removePrefix("↪ ").trim() },
            preventativePendingComplete = pendingPrev
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState()
    )

    fun setInitialPetFilter(petUuid: String?) {
        if (!petUuid.isNullOrBlank()) {
            selectedPetUuidFlow.value = petUuid
        }
    }

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
        displayedMonthFlow.value = YearMonth.from(date)
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        selectedDateFlow.value = today
        displayedMonthFlow.value = YearMonth.from(today)
    }

    fun shiftPeriod(delta: Long) {
        if (viewSpanFlow.value == CalendarViewSpan.MONTH) {
            val next = displayedMonthFlow.value.plusMonths(delta)
            displayedMonthFlow.value = next
            selectedDateFlow.value = next.atDay(1)
        } else {
            val next = selectedDateFlow.value.plusWeeks(delta)
            selectedDateFlow.value = next
            displayedMonthFlow.value = YearMonth.from(next)
        }
    }

    fun selectSpan(span: CalendarViewSpan) {
        viewSpanFlow.value = span
    }

    fun selectPet(petUuid: String?) {
        selectedPetUuidFlow.value = petUuid
    }

    fun selectCategory(category: CalendarEventCategory) {
        selectedCategoryFlow.value = category
    }

    fun toggleTaskComplete(item: CalendarDayItem) {
        val task = item.sourceTask ?: return
        if (!task.isCompleted && item.sourcePreventative != null) {
            preventativePendingCompleteFlow.value = item.sourcePreventative
            return
        }
        viewModelScope.launch {
            if (task.isCompleted) {
                careRepository.undoTaskAction(task.occurrenceKey)
            } else {
                careRepository.markTaskCompleted(
                    petUuid = task.petUuid,
                    occurrenceKey = task.occurrenceKey,
                    sourceType = task.sourceType,
                    sourceUuid = task.sourceUuid,
                    scheduledAt = task.scheduledAtMillis
                )
            }
        }
    }

    fun dismissCompletePreventative() {
        preventativePendingCompleteFlow.value = null
    }

    fun confirmCompletePreventative(
        brandOrVaccine: String?,
        batchNumber: String?,
        nextDueDateEpochDay: Long?
    ) {
        val rec = preventativePendingCompleteFlow.value ?: return
        preventativePendingCompleteFlow.value = null
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            // Clear due date on the completed cycle so it moves cleanly into history and stops repeating forever
            careRepository.savePreventative(rec.copy(nextDueDateEpochDay = null, updatedAt = now))
            // Create the new completed record carrying the next scheduled due date
            careRepository.savePreventative(
                PreventativeRecord(
                    uuid = UUID.randomUUID().toString(),
                    petUuid = rec.petUuid,
                    type = rec.type,
                    title = rec.title,
                    brandOrVaccine = brandOrVaccine ?: rec.brandOrVaccine,
                    batchNumber = batchNumber,
                    isRabies = rec.isRabies,
                    administeredAt = now,
                    nextDueDateEpochDay = nextDueDateEpochDay,
                    autoDewormingDaysBefore = rec.autoDewormingDaysBefore,
                    reminderLeadDaysCsv = rec.reminderLeadDaysCsv,
                    reminderTimeMinutes = rec.reminderTimeMinutes,
                    clinicBookingEnabled = rec.clinicBookingEnabled,
                    note = rec.note,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }
}

private val RuMonths = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)
private val RuWeekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenNotifications: () -> Unit,
    initialPetUuid: String? = null,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val today = remember { LocalDate.now() }
    val selectedTitleFmt = remember { DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale.forLanguageTag("ru")) }

    androidx.compose.runtime.LaunchedEffect(initialPetUuid) {
        if (!initialPetUuid.isNullOrBlank()) {
            viewModel.setInitialPetFilter(initialPetUuid)
        }
    }

    OrganicMeshBackground(accentColorIndex = null) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        size = 48.dp,
                        onClick = onBack
                    )
                    Text(
                        text = "Календарь",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Today,
                        contentDescription = "Сегодня",
                        size = 48.dp,
                        tint = colors.primary,
                        onClick = {
                            haptics.tick()
                            viewModel.jumpToToday()
                        }
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Notifications,
                        contentDescription = "Настройки уведомлений",
                        size = 48.dp,
                        onClick = {
                            haptics.tick()
                            onOpenNotifications()
                        }
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PetSegmentedControl(
                            items = CalendarViewSpan.entries,
                            selectedItem = state.viewSpan,
                            labelProvider = { it.labelRu },
                            onItemSelected = {
                                haptics.tick()
                                viewModel.selectSpan(it)
                            }
                        )
                    }

                    // Pet filter
                    if (state.pets.size > 1) {
                        item {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SelectablePillChip(
                                    label = "Все питомцы",
                                    selected = state.selectedPetUuid == null,
                                    onClick = { viewModel.selectPet(null) }
                                )
                                state.pets.forEach { p ->
                                    SelectablePillChip(
                                        label = p.name,
                                        selected = state.selectedPetUuid == p.uuid,
                                        onClick = { viewModel.selectPet(p.uuid) }
                                    )
                                }
                            }
                        }
                    }

                    // Category filter
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CalendarEventCategory.entries.forEach { cat ->
                                SelectablePillChip(
                                    label = cat.labelRu,
                                    selected = state.selectedCategory == cat,
                                    onClick = { viewModel.selectCategory(cat) }
                                )
                            }
                        }
                    }

                    // Calendar grid card
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Card))
                                .background(colors.glassSurfaceFallback)
                                .border(0.75.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                GlassIconButton(
                                    icon = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Предыдущий период",
                                    size = 44.dp,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.shiftPeriod(-1)
                                    }
                                )
                                Text(
                                    text = "${RuMonths[state.displayedMonth.monthValue - 1]} ${state.displayedMonth.year}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.ChevronRight,
                                    contentDescription = "Следующий период",
                                    size = 44.dp,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.shiftPeriod(1)
                                    }
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth()) {
                                RuWeekdays.forEachIndexed { idx, dayName ->
                                    Text(
                                        text = dayName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (idx >= 5) colors.honeyText else colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            val datesToShow: List<LocalDate?> = if (state.viewSpan == CalendarViewSpan.WEEK) {
                                val monday = state.selectedDate.minusDays((state.selectedDate.dayOfWeek.value - 1).toLong())
                                (0..6).map { monday.plusDays(it.toLong()) }
                            } else {
                                val first = state.displayedMonth.atDay(1)
                                val leadingBlanks = first.dayOfWeek.value - 1
                                val totalDays = state.displayedMonth.lengthOfMonth()
                                buildList {
                                    repeat(leadingBlanks) { add(null) }
                                    for (d in 1..totalDays) add(state.displayedMonth.atDay(d))
                                    while (size % 7 != 0) add(null)
                                }
                            }

                            datesToShow.chunked(7).forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    week.forEach { date ->
                                        if (date == null) {
                                            Spacer(modifier = Modifier.weight(1f).height(46.dp))
                                        } else {
                                            val isSelected = date == state.selectedDate
                                            val isToday = date == today
                                            val cats = state.markersByDate[date].orEmpty()
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        when {
                                                            isSelected -> colors.primary
                                                            isToday -> colors.primary.copy(alpha = if (colors.isDark) 0.2f else 0.12f)
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                                    .clickable {
                                                        haptics.tick()
                                                        viewModel.selectDate(date)
                                                    },
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = date.dayOfMonth.toString(),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = if (isSelected) colors.onPrimary else colors.textPrimary
                                                )
                                                if (cats.isNotEmpty()) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                        modifier = Modifier.padding(top = 2.dp)
                                                    ) {
                                                        cats.take(4).forEach { cat ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(
                                                                        if (isSelected) colors.onPrimary
                                                                        else markerColor(cat, colors.primary, colors.terracotta, colors.honey)
                                                                    )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Selected date heading
                    item {
                        Text(
                            text = state.selectedDate.format(selectedTitleFmt).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (state.plannedItems.isEmpty() && state.doneItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                                    .background(colors.secondarySurface)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "На эту дату событий нет",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    if (state.plannedItems.isNotEmpty()) {
                        item {
                            Text(
                                text = "Запланировано (${state.plannedItems.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary
                            )
                        }
                        items(state.plannedItems, key = { it.id }) { item ->
                            CalendarEventRow(
                                item = item,
                                onToggle = {
                                    haptics.confirm()
                                    viewModel.toggleTaskComplete(item)
                                }
                            )
                        }
                    }

                    if (state.doneItems.isNotEmpty()) {
                        item {
                            Text(
                                text = "Выполнено / Факт (${state.doneItems.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(state.doneItems, key = { it.id }) { item ->
                            CalendarEventRow(
                                item = item,
                                onToggle = {
                                    if (item.canToggleComplete) {
                                        haptics.tick()
                                        viewModel.toggleTaskComplete(item)
                                    }
                                }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }

            CompletePreventativeSheet(
                record = state.preventativePendingComplete,
                onDismiss = viewModel::dismissCompletePreventative,
                onConfirm = viewModel::confirmCompletePreventative
            )
        }
    }
}

@Composable
private fun CalendarEventRow(
    item: CalendarDayItem,
    onToggle: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val tint = markerColor(item.category, colors.primary, colors.terracotta, colors.honey)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.glassSurfaceFallback)
            .border(
                width = 0.75.dp,
                color = if (item.isOverdue) colors.terracotta.copy(alpha = 0.55f) else colors.glassBorder,
                shape = RoundedCornerShape(PetPulseRadii.Medium)
            )
            .clickable(enabled = item.canToggleComplete, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (item.isDone) Icons.Rounded.CheckCircle else categoryIcon(item.category),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (item.isDone) colors.textSecondary else colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = item.timeText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (item.isOverdue) colors.terracotta else colors.textSecondary
        )
    }
}

private fun categoryIcon(cat: CalendarEventCategory): ImageVector = when (cat) {
    CalendarEventCategory.MEDICATION -> Icons.Rounded.Medication
    CalendarEventCategory.PREVENTATIVE -> Icons.Rounded.Vaccines
    CalendarEventCategory.VISIT -> Icons.Rounded.LocalHospital
    CalendarEventCategory.FOOD -> Icons.Rounded.Restaurant
    CalendarEventCategory.VITALS -> Icons.Rounded.MonitorHeart
    CalendarEventCategory.ALL -> Icons.Rounded.Today
}

private fun markerColor(
    cat: CalendarEventCategory,
    primary: Color,
    terracotta: Color,
    honey: Color
): Color = when (cat) {
    CalendarEventCategory.MEDICATION -> terracotta
    CalendarEventCategory.PREVENTATIVE -> primary
    CalendarEventCategory.VISIT -> honey
    CalendarEventCategory.FOOD -> primary.copy(alpha = 0.72f)
    CalendarEventCategory.VITALS -> honey.copy(alpha = 0.85f)
    CalendarEventCategory.ALL -> primary
}

private fun formatRuNumber(value: Float): String {
    val intVal = value.toInt()
    return if (value == intVal.toFloat()) intVal.toString()
    else String.format(Locale.forLanguageTag("ru"), "%.1f", value)
}
