package com.petpulse.tracker.feature.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.notifications.ReminderScheduler
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val sessionStore: AccountSessionStore
) : ViewModel() {

    val isPremium: StateFlow<Boolean> = sessionStore.session
        .map { it.isPremium }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private fun updateAndReschedule(block: suspend UserPreferencesRepository.() -> Unit) {
        viewModelScope.launch {
            preferencesRepository.block()
            reminderScheduler.rescheduleAll()
        }
    }

    fun setAiRepliesNotify(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.setAiRepliesNotifyEnabled(enabled)
    }

    fun setAiRepliesShowPreview(show: Boolean) = viewModelScope.launch {
        preferencesRepository.setAiRepliesShowPreview(show)
    }

    fun setAdvanceNotifyTime(minutes: Int) = updateAndReschedule { setAdvanceNotifyTimeMinutes(minutes) }
    fun setQuietHoursEnabled(enabled: Boolean) = updateAndReschedule { setQuietHoursEnabled(enabled) }
    fun setQuietHoursStart(minutes: Int) = updateAndReschedule { setQuietHoursStartMinutes(minutes) }
    fun setQuietHoursEnd(minutes: Int) = updateAndReschedule { setQuietHoursEndMinutes(minutes) }
    fun setSnoozeMinutes(minutes: Int) = updateAndReschedule { setSnoozeMinutes(minutes) }

    fun setMedicationsEnabled(enabled: Boolean) = updateAndReschedule { setNotifyMedicationsEnabled(enabled) }
    fun setFeedingsEnabled(enabled: Boolean) = updateAndReschedule { setNotifyFeedingsEnabled(enabled) }

    fun setVaccinationsEnabled(enabled: Boolean) = updateAndReschedule { setNotifyVaccinationsEnabled(enabled) }
    fun setVaccinationLeadDays(days: Set<Int>) = updateAndReschedule { setVaccinationLeadDaysCsv(ReminderLeadDaysCodec.format(days)) }
    fun setClinicBookingEnabled(enabled: Boolean) = updateAndReschedule { setVaccinationClinicBookingEnabled(enabled) }
    fun setClinicBookingDays(days: Int) = updateAndReschedule { setVaccinationClinicBookingDays(days) }

    fun setDewormingEnabled(enabled: Boolean) = updateAndReschedule { setNotifyDewormingEnabled(enabled) }
    fun setDewormingLeadDays(days: Set<Int>) = updateAndReschedule { setDewormingLeadDaysCsv(ReminderLeadDaysCodec.format(days)) }

    fun setFleaTickEnabled(enabled: Boolean) = updateAndReschedule { setNotifyFleaTickEnabled(enabled) }
    fun setFleaTickLeadDays(days: Set<Int>) = updateAndReschedule { setFleaTickLeadDaysCsv(ReminderLeadDaysCodec.format(days)) }

    fun setCareEventsEnabled(enabled: Boolean) = updateAndReschedule { setNotifyCareEventsEnabled(enabled) }
    fun setCareEventsLeadDays(days: Set<Int>) = updateAndReschedule { setCareEventsLeadDaysCsv(ReminderLeadDaysCodec.format(days)) }

    fun setVetVisitsEnabled(enabled: Boolean) = updateAndReschedule { setNotifyVetVisitsEnabled(enabled) }
    fun setVetVisitLeadDays(days: Set<Int>) = updateAndReschedule { setVetVisitLeadDaysCsv(ReminderLeadDaysCodec.format(days)) }

    fun setLowFoodEnabled(enabled: Boolean) = updateAndReschedule { setNotifyLowFoodEnabled(enabled) }
    fun setLowFoodThreshold(days: Int) = updateAndReschedule { setLowFoodDaysThreshold(days) }
}

private enum class TimePickerTarget {
    ADVANCE_TIME,
    QUIET_START,
    QUIET_END
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember { mutableStateOf(ReminderScheduler.canPostNotifications(context)) }
    var timePickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = ReminderScheduler.canPostNotifications(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        size = 48.dp,
                        onClick = onBack
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Уведомления",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Сроки заранее, время и ответы ИИ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // System permission warning
                    if (!hasPermission) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Card))
                                .background(colors.honeyBg)
                                .border(1.dp, colors.honey.copy(alpha = 0.5f), RoundedCornerShape(PetPulseRadii.Card))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = colors.honeyText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Уведомления отключены в системе",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.honeyText
                                )
                            }
                            GlassSecondaryButton(
                                text = "Открыть настройки Android",
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Free tier notice banner
                    if (!isPremium) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Card))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.10f))
                                .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(PetPulseRadii.Card))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Базовый тариф Free",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary
                            )
                            Text(
                                text = "Доступны напоминания о лекарствах и прививках (за 1 день и в день события). Остальные типы, гибкие сроки, тихие часы, откладывание и уведомления об ИИ — в Premium.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }

                    // 1. AI Chat replies (Premium)
                    NotificationSectionCard(
                        title = if (isPremium) "ИИ-чат" else "ИИ-чат · Premium",
                        locked = !isPremium
                    ) {
                        GlassSwitchRow(
                            title = "Уведомлять об ответе ИИ",
                            subtitle = "Придёт пуш, если уйти из чата или свернуть приложение",
                            checked = prefs.aiRepliesNotifyEnabled,
                            onCheckedChange = {
                                haptics.tick()
                                viewModel.setAiRepliesNotify(it)
                            }
                        )
                        if (prefs.aiRepliesNotifyEnabled) {
                            GlassSwitchRow(
                                title = "Показывать текст ответа",
                                subtitle = "Краткий фрагмент сообщения в уведомлении",
                                checked = prefs.aiRepliesShowPreview,
                                onCheckedChange = {
                                    haptics.tick()
                                    viewModel.setAiRepliesShowPreview(it)
                                }
                            )
                        }
                    }

                    // 2. General schedule (Premium)
                    NotificationSectionCard(
                        title = if (isPremium) "Общее расписание" else "Общее расписание · Premium",
                        locked = !isPremium
                    ) {
                        TimeSettingRow(
                            title = "Время утренних напоминаний",
                            subtitle = "Прививки, глистогонка, визиты и корм",
                            minutes = prefs.advanceNotifyTimeMinutes,
                            onClick = {
                                haptics.tick()
                                timePickerTarget = TimePickerTarget.ADVANCE_TIME
                            }
                        )
                        GlassSwitchRow(
                            title = "Тихие часы",
                            subtitle = "Обычные уведомления приходят без звука",
                            checked = prefs.quietHoursEnabled,
                            onCheckedChange = {
                                haptics.tick()
                                viewModel.setQuietHoursEnabled(it)
                            }
                        )
                        if (prefs.quietHoursEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TimePillButton(
                                    label = "С ${formatMinutes(prefs.quietHoursStartMinutes)}",
                                    onClick = { timePickerTarget = TimePickerTarget.QUIET_START },
                                    modifier = Modifier.weight(1f)
                                )
                                TimePillButton(
                                    label = "До ${formatMinutes(prefs.quietHoursEndMinutes)}",
                                    onClick = { timePickerTarget = TimePickerTarget.QUIET_END },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = "Отложить напоминание (snooze)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15 to "15 мин", 30 to "30 мин", 60 to "1 час", 120 to "2 часа").forEach { (mins, label) ->
                                SelectablePillChip(
                                    label = label,
                                    selected = prefs.snoozeMinutes == mins,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.setSnoozeMinutes(mins)
                                    }
                                )
                            }
                        }
                    }

                    // 3. Medications & Feedings
                    NotificationSectionCard(title = "Ежедневный уход") {
                        GlassSwitchRow(
                            title = "Лекарства",
                            subtitle = "Точные напоминания о приёме препаратов",
                            checked = prefs.notifyMedicationsEnabled,
                            onCheckedChange = {
                                haptics.tick()
                                viewModel.setMedicationsEnabled(it)
                            }
                        )
                        GlassSwitchRow(
                            title = if (isPremium) "Кормления и переход корма" else "Кормления и переход корма · Premium",
                            checked = isPremium && prefs.notifyFeedingsEnabled,
                            onCheckedChange = {
                                if (!isPremium) return@GlassSwitchRow
                                haptics.tick()
                                viewModel.setFeedingsEnabled(it)
                            }
                        )
                        GlassSwitchRow(
                            title = if (isPremium) "Заканчивающийся корм" else "Заканчивающийся корм · Premium",
                            checked = isPremium && prefs.notifyLowFoodEnabled,
                            onCheckedChange = {
                                if (!isPremium) return@GlassSwitchRow
                                haptics.tick()
                                viewModel.setLowFoodEnabled(it)
                            }
                        )
                        if (isPremium && prefs.notifyLowFoodEnabled) {
                            Text(
                                text = "Предупреждать за сколько дней до конца пачки",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 5, 7, 10).forEach { days ->
                                    SelectablePillChip(
                                        label = "$days дн.",
                                        selected = prefs.lowFoodDaysThreshold == days,
                                        onClick = {
                                            haptics.tick()
                                            viewModel.setLowFoodThreshold(days)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Preventatives & Visits lead times
                    NotificationSectionCard(title = "Прививки и профилактика") {
                        LeadDaysEditor(
                            title = if (isPremium) "Прививки" else "Прививки (в Free: за 1 дн. и в день)",
                            enabled = prefs.notifyVaccinationsEnabled,
                            onEnabledChange = viewModel::setVaccinationsEnabled,
                            selectedDays = if (isPremium) {
                                ReminderLeadDaysCodec.parse(prefs.vaccinationLeadDaysCsv).toSet()
                            } else {
                                ReminderLeadDaysCodec.parse(PremiumPolicy.FREE_VACCINATION_LEAD_DAYS_CSV).toSet()
                            },
                            options = listOf(30, 14, 7, 3, 1, 0),
                            onSelectionChange = { days ->
                                if (isPremium) viewModel.setVaccinationLeadDays(days)
                            }
                        )
                        if (isPremium && prefs.notifyVaccinationsEnabled) {
                            GlassSwitchRow(
                                title = "Напоминать записаться в клинику",
                                subtitle = "Отдельное уведомление перед прививкой",
                                checked = prefs.vaccinationClinicBookingEnabled,
                                onCheckedChange = viewModel::setClinicBookingEnabled
                            )
                            if (prefs.vaccinationClinicBookingEnabled) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(3, 7, 14).forEach { days ->
                                        SelectablePillChip(
                                            label = "за $days дн.",
                                            selected = prefs.vaccinationClinicBookingDays == days,
                                            onClick = {
                                                haptics.tick()
                                                viewModel.setClinicBookingDays(days)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isPremium) 1f else 0.48f)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                LeadDaysEditor(
                                    title = if (isPremium) "Глистогонка" else "Глистогонка · Premium",
                                    enabled = isPremium && prefs.notifyDewormingEnabled,
                                    onEnabledChange = { if (isPremium) viewModel.setDewormingEnabled(it) },
                                    selectedDays = ReminderLeadDaysCodec.parse(prefs.dewormingLeadDaysCsv).toSet(),
                                    options = listOf(14, 7, 3, 1, 0),
                                    onSelectionChange = { if (isPremium) viewModel.setDewormingLeadDays(it) }
                                )

                                LeadDaysEditor(
                                    title = if (isPremium) "Блохи и клещи" else "Блохи и клещи · Premium",
                                    enabled = isPremium && prefs.notifyFleaTickEnabled,
                                    onEnabledChange = { if (isPremium) viewModel.setFleaTickEnabled(it) },
                                    selectedDays = ReminderLeadDaysCodec.parse(prefs.fleaTickLeadDaysCsv).toSet(),
                                    options = listOf(7, 3, 1, 0),
                                    onSelectionChange = { if (isPremium) viewModel.setFleaTickLeadDays(it) }
                                )

                                LeadDaysEditor(
                                    title = if (isPremium) "Груминг, когти, уши, зубы, осмотры" else "Груминг, когти, уши, зубы, осмотры · Premium",
                                    enabled = isPremium && prefs.notifyCareEventsEnabled,
                                    onEnabledChange = { if (isPremium) viewModel.setCareEventsEnabled(it) },
                                    selectedDays = ReminderLeadDaysCodec.parse(prefs.careEventsLeadDaysCsv).toSet(),
                                    options = listOf(7, 3, 1, 0),
                                    onSelectionChange = { if (isPremium) viewModel.setCareEventsLeadDays(it) }
                                )

                                LeadDaysEditor(
                                    title = if (isPremium) "Запланированные визиты в клинику" else "Запланированные визиты в клинику · Premium",
                                    enabled = isPremium && prefs.notifyVetVisitsEnabled,
                                    onEnabledChange = { if (isPremium) viewModel.setVetVisitsEnabled(it) },
                                    selectedDays = ReminderLeadDaysCodec.parse(prefs.vetVisitLeadDaysCsv).toSet(),
                                    options = listOf(14, 7, 3, 1, 0),
                                    onSelectionChange = { if (isPremium) viewModel.setVetVisitLeadDays(it) }
                                )
                            }
                            if (!isPremium) {
                                Box(modifier = Modifier.matchParentSize().clickable { })
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Сроки можно дополнительно переопределить в каждой отдельной прививке, процедуре или визите.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            val activeTarget = timePickerTarget
            val initialLocalTime = when (activeTarget) {
                TimePickerTarget.ADVANCE_TIME -> LocalTime.of(prefs.advanceNotifyTimeMinutes / 60, prefs.advanceNotifyTimeMinutes % 60)
                TimePickerTarget.QUIET_START -> LocalTime.of(prefs.quietHoursStartMinutes / 60, prefs.quietHoursStartMinutes % 60)
                TimePickerTarget.QUIET_END -> LocalTime.of(prefs.quietHoursEndMinutes / 60, prefs.quietHoursEndMinutes % 60)
                null -> LocalTime.of(10, 0)
            }
            WheelTimePickerSheet(
                visible = activeTarget != null,
                initialTime = initialLocalTime,
                title = when (activeTarget) {
                    TimePickerTarget.ADVANCE_TIME -> "Утренние напоминания"
                    TimePickerTarget.QUIET_START -> "Начало тихих часов"
                    TimePickerTarget.QUIET_END -> "Конец тихих часов"
                    null -> "Время"
                },
                onDismiss = { timePickerTarget = null },
                onConfirm = { picked ->
                    val mins = picked.hour * 60 + picked.minute
                    when (activeTarget) {
                        TimePickerTarget.ADVANCE_TIME -> viewModel.setAdvanceNotifyTime(mins)
                        TimePickerTarget.QUIET_START -> viewModel.setQuietHoursStart(mins)
                        TimePickerTarget.QUIET_END -> viewModel.setQuietHoursEnd(mins)
                        null -> Unit
                    }
                    timePickerTarget = null
                }
            )
        }
    }
}

@Composable
private fun NotificationSectionCard(
    title: String,
    locked: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = PetPulseTheme.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PetPulseRadii.Card))
                .background(colors.glassSurfaceFallback)
                .border(0.75.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                .alpha(if (locked) 0.5f else 1f)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (locked) colors.textSecondary else colors.primary
            )
            content()
        }
        if (locked) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable { }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeadDaysEditor(
    title: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    selectedDays: Set<Int>,
    options: List<Int>,
    onSelectionChange: (Set<Int>) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSwitchRow(
            title = title,
            subtitle = if (enabled) ReminderLeadDaysCodec.labelRu(selectedDays) else "Выключено",
            checked = enabled,
            onCheckedChange = {
                haptics.tick()
                onEnabledChange(it)
            }
        )
        if (enabled) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { day ->
                    val isSelected = day in selectedDays
                    val label = if (day == 0) "В день" else "за $day дн."
                    SelectablePillChip(
                        label = label,
                        selected = isSelected,
                        onClick = {
                            haptics.tick()
                            val next = if (isSelected) selectedDays - day else selectedDays + day
                            onSelectionChange(next)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeSettingRow(
    title: String,
    subtitle: String,
    minutes: Int,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = formatMinutes(minutes),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = colors.primary
            )
        }
    }
}

@Composable
private fun TimePillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.secondarySurface)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = colors.primary
        )
    }
}

private fun formatMinutes(minutes: Int): String =
    String.format(Locale.US, "%02d:%02d", (minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
