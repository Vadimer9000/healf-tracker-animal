package com.petpulse.tracker.feature.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.AiAnalysisRecordEntity
import com.petpulse.tracker.core.database.AiChatRepository
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChangeOperation
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.network.api.AccountSession
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.AiUploadFile
import com.petpulse.tracker.core.network.api.AnamnesisRequestDto
import com.petpulse.tracker.core.network.api.AnamnesisResponseDto
import com.petpulse.tracker.core.network.api.AnalyzeDocumentResponseDto
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.PetContextDto
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.ProposedMedicationDraftDto
import com.petpulse.tracker.core.sync.SyncPayloadHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class AiSegment(val labelRu: String) {
    DOCUMENT("Документ"),
    ANAMNESIS("Анамнез"),
    HISTORY("История")
}

@Immutable
data class AttachedAiFile(
    val id: String,
    val displayName: String,
    val file: File,
    val mimeType: String,
    val isPdf: Boolean,
    val sizeBytes: Long = file.length()
)

@Immutable
data class AiUiState(
    val session: AccountSession = AccountSession(),
    val segment: AiSegment = AiSegment.DOCUMENT,
    val attachedFiles: List<AttachedAiFile> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isPremiumLocked: Boolean = false,
    val documentResult: AnalyzeDocumentResponseDto? = null,
    val anamnesisResult: AnamnesisResponseDto? = null,
    val anamnesisPeriodDays: Int = 30,
    val history: List<AiAnalysisRecordEntity> = emptyList(),
    val activePetUuid: String? = null
)

@HiltViewModel
class AiAssistantViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: AccountSessionStore,
    private val apiClient: PetPulseApiClient,
    private val vitalsRepository: VitalsRepository,
    private val careRepository: CareRepository,
    private val clinicRepository: ClinicRepository,
    private val syncAndAiDao: SyncAndAiDao,
    private val aiChatRepository: AiChatRepository,
    private val photoStorage: PetPhotoStorage,
    private val rescheduler: ReminderRescheduler
) : ViewModel() {

    private val segment = MutableStateFlow(AiSegment.DOCUMENT)
    private val attachedFiles = MutableStateFlow<List<AttachedAiFile>>(emptyList())
    private val isLoading = MutableStateFlow(false)
    private val isApplyingMedications = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isPremiumLocked = MutableStateFlow(false)
    private val documentResult = MutableStateFlow<AnalyzeDocumentResponseDto?>(null)
    private val anamnesisResult = MutableStateFlow<AnamnesisResponseDto?>(null)
    private val anamnesisPeriodDays = MutableStateFlow(30)
    private val activePetUuid = MutableStateFlow<String?>(null)
    private val appliedDocumentSignatures = MutableStateFlow<Set<String>>(emptySet())
    private var activeRequestJob: Job? = null

    private data class ResultsBundle(
        val doc: AnalyzeDocumentResponseDto?,
        val anamnesis: AnamnesisResponseDto?,
        val periodDays: Int,
        val error: String?,
        val locked: Boolean
    )

    private val resultsFlow = combine(
        documentResult,
        anamnesisResult,
        anamnesisPeriodDays,
        errorMessage,
        isPremiumLocked
    ) { doc, anam, days, err, locked ->
        ResultsBundle(doc, anam, days, err, locked)
    }

    val uiState: StateFlow<AiUiState> = combine(
        sessionStore.session,
        segment,
        attachedFiles,
        isLoading,
        combine(resultsFlow, syncAndAiDao.observeAllAiRecords(), activePetUuid) { res, allHist, petId ->
            Triple(res, allHist, petId)
        }
    ) { session, seg, files, loading, triple ->
        val (res, allHistory, petId) = triple
        val filteredHistory = if (petId != null) {
            allHistory.filter { it.petUuid == petId }
        } else {
            allHistory
        }
        val isLockedByPlan = when (seg) {
            AiSegment.DOCUMENT -> !session.isAuthenticated || !session.isPremium
            AiSegment.ANAMNESIS -> !session.canUseAiChat
            AiSegment.HISTORY -> false
        }
        AiUiState(
            session = session,
            segment = seg,
            attachedFiles = files,
            isLoading = loading,
            errorMessage = res.error,
            isPremiumLocked = res.locked || isLockedByPlan,
            documentResult = res.doc,
            anamnesisResult = res.anamnesis,
            anamnesisPeriodDays = res.periodDays,
            history = filteredHistory,
            activePetUuid = petId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiUiState()
    )

    fun setActivePet(petUuid: String?) {
        if (activePetUuid.value != petUuid) {
            activeRequestJob?.cancel()
            activeRequestJob = null
            isLoading.value = false
            attachedFiles.value.forEach { runCatching { it.file.delete() } }
            attachedFiles.value = emptyList()
            activePetUuid.value = petUuid
            // Prevent cross-pet safety hazard: never leave Pet A's OCR/anamnesis drafts under Pet B
            documentResult.value = null
            anamnesisResult.value = null
            errorMessage.value = null
            isPremiumLocked.value = false
        }
    }

    fun selectSegment(newSegment: AiSegment) {
        segment.value = newSegment
        errorMessage.value = null
    }

    fun setAnamnesisPeriod(days: Int) {
        anamnesisPeriodDays.value = days
    }

    fun clearError() {
        errorMessage.value = null
    }

    fun clearDocumentResult() {
        documentResult.value = null
    }

    fun clearAnamnesisResult() {
        anamnesisResult.value = null
    }

    fun removeFile(id: String) {
        val current = attachedFiles.value
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { target.file.delete() }
        }
        attachedFiles.value = current.filterNot { it.id == id }
    }

    fun addImageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val remaining = MAX_FILES - attachedFiles.value.size
            if (remaining <= 0) {
                errorMessage.value = "Можно прикрепить не более $MAX_FILES файлов"
                return@launch
            }
            val added = withContext(Dispatchers.IO) {
                uris.take(remaining).mapNotNull { uri ->
                    val id = UUID.randomUUID().toString().take(8)
                    val path = photoStorage.saveAiDocumentScanToCache(uri, id) ?: return@mapNotNull null
                    val f = File(path)
                    AttachedAiFile(
                        id = id,
                        displayName = queryDisplayName(uri) ?: "photo_$id.jpg",
                        file = f,
                        mimeType = "image/jpeg",
                        isPdf = false,
                        sizeBytes = f.length()
                    )
                }
            }
            if (added.isNotEmpty()) {
                attachedFiles.value = attachedFiles.value + added
                errorMessage.value = null
            } else {
                errorMessage.value = "Не удалось подготовить изображение"
            }
        }
    }

    fun addPdfUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val remaining = MAX_FILES - attachedFiles.value.size
            if (remaining <= 0) {
                errorMessage.value = "Можно прикрепить не более $MAX_FILES файлов"
                return@launch
            }
            var skippedOversize = false
            val added = withContext(Dispatchers.IO) {
                uris.take(remaining).mapNotNull { uri ->
                    val copied = copyPdfToCache(uri)
                    if (copied != null && copied.sizeBytes > MAX_FILE_BYTES) {
                        runCatching { copied.file.delete() }
                        skippedOversize = true
                        null
                    } else {
                        copied
                    }
                }
            }
            if (added.isNotEmpty()) {
                attachedFiles.value = attachedFiles.value + added
                errorMessage.value = if (skippedOversize) "Файлы больше 10 МБ были пропущены" else null
            } else {
                errorMessage.value = if (skippedOversize) {
                    "Файл превышает лимит 10 МБ"
                } else {
                    "Не удалось прочитать PDF-файл"
                }
            }
        }
    }

    fun addPdfUri(uri: Uri) = addPdfUris(listOf(uri))

    fun analyzeDocuments(pet: Pet) {
        if (isLoading.value) return
        val files = attachedFiles.value
        if (files.isEmpty()) {
            errorMessage.value = "Прикрепите хотя бы 1 фото или PDF"
            return
        }
        activeRequestJob?.cancel()
        activeRequestJob = viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            isPremiumLocked.value = false

            val requestPetUuid = pet.uuid
            val petContext = buildPetContext(pet)
            val petContextJson = ApiJson.instance.encodeToString(PetContextDto.serializer(), petContext)
            val uploadFiles = files.map { AiUploadFile(it.file, it.mimeType, it.displayName) }

            when (val res = apiClient.analyzeDocument(petContextJson, uploadFiles)) {
                is ApiResult.Success -> {
                    if (activePetUuid.value != requestPetUuid) return@launch
                    val dto = res.data
                    documentResult.value = dto
                    saveHistoryRecord(
                        petUuid = pet.uuid,
                        kind = KIND_DOCUMENT,
                        title = dto.diagnosis?.takeIf { it.isNotBlank() } ?: documentTypeLabelRu(dto.documentType),
                        summary = dto.summary,
                        responseJson = ApiJson.instance.encodeToString(AnalyzeDocumentResponseDto.serializer(), dto)
                    )
                }
                is ApiResult.Error -> {
                    if (activePetUuid.value != requestPetUuid) return@launch
                    if (res.isPremiumRequired) {
                        isPremiumLocked.value = true
                    }
                    errorMessage.value = res.message
                }
            }
            isLoading.value = false
        }
    }

    fun generateAnamnesis(pet: Pet, ownerQuestion: String?) {
        if (isLoading.value) return
        activeRequestJob?.cancel()
        activeRequestJob = viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            isPremiumLocked.value = false

            val requestPetUuid = pet.uuid
            val days = anamnesisPeriodDays.value
            val request = buildAnamnesisRequest(pet, days, ownerQuestion?.trim()?.takeIf { it.isNotEmpty() })

            when (val res = apiClient.generateAnamnesis(request)) {
                is ApiResult.Success -> {
                    if (activePetUuid.value != requestPetUuid) return@launch
                    val dto = res.data
                    anamnesisResult.value = dto
                    saveHistoryRecord(
                        petUuid = pet.uuid,
                        kind = KIND_ANAMNESIS,
                        title = "Анамнез за $days дн",
                        summary = dto.clinicalSummary.take(180),
                        responseJson = ApiJson.instance.encodeToString(AnamnesisResponseDto.serializer(), dto)
                    )
                }
                is ApiResult.Error -> {
                    if (activePetUuid.value != requestPetUuid) return@launch
                    if (res.isPremiumRequired) {
                        isPremiumLocked.value = true
                    }
                    errorMessage.value = res.message
                }
            }
            isLoading.value = false
        }
    }

    fun applyProposedMedications(
        pet: Pet,
        diagnosisTitle: String?,
        summary: String,
        selectedDrafts: List<ProposedMedicationDraftDto>,
        onDone: (count: Int) -> Unit
    ) {
        if (selectedDrafts.isEmpty() || isApplyingMedications.value) return
        val signature = "${pet.uuid}|${diagnosisTitle.orEmpty()}|${summary.take(120)}|" +
            selectedDrafts.joinToString(",") { "${it.medicationName}:${it.dosageDisplay}:${it.durationDays}" }
        if (signature in appliedDocumentSignatures.value) {
            errorMessage.value = "Эти назначения уже добавлены в расписание"
            return
        }
        isApplyingMedications.value = true
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val todayEpochDay = LocalDate.now().toEpochDay()
                val session = sessionStore.session.first()
                val authorUserId = session.userId.takeIf { it.isNotBlank() }
                val authorName = session.displayName.takeIf { it.isNotBlank() }
                val episodeTitle = diagnosisTitle?.takeIf { it.isNotBlank() }
                    ?: "Курс из ИИ-разбора"
                val episode = careRepository.saveEpisode(
                    TreatmentEpisode(
                        uuid = UUID.randomUUID().toString(),
                        petUuid = pet.uuid,
                        title = episodeTitle,
                        diagnosisNote = summary.take(500).takeIf { it.isNotBlank() },
                        status = EpisodeStatus.ACTIVE,
                        startedAt = now,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                aiChatRepository.saveChangeLog(
                    AiChangeLogEntry(
                        uuid = UUID.randomUUID().toString(),
                        petUuid = pet.uuid,
                        petName = pet.name,
                        entityType = SyncPayloadHelper.ENTITY_TREATMENT_EPISODES,
                        recordUuid = episode.uuid,
                        operation = AiChangeOperation.CREATE,
                        title = episode.title,
                        summary = "Создано из ИИ-разбора документа",
                        previousPayloadJson = null,
                        appliedPayloadJson = ApiJson.instance.encodeToString(TreatmentEpisode.serializer(), episode),
                        authorUserId = authorUserId,
                        authorName = authorName,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                selectedDrafts.forEach { draft ->
                    val schedule = AiDraftMapper.toMedicationSchedule(
                        draft = draft,
                        petUuid = pet.uuid,
                        episodeUuid = episode.uuid,
                        startDateEpochDay = todayEpochDay,
                        uuid = UUID.randomUUID().toString(),
                        nowMillis = now
                    )
                    val saved = careRepository.saveMedicationSchedule(schedule)
                    aiChatRepository.saveChangeLog(
                        AiChangeLogEntry(
                            uuid = UUID.randomUUID().toString(),
                            petUuid = pet.uuid,
                            petName = pet.name,
                            entityType = SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES,
                            recordUuid = saved.uuid,
                            operation = AiChangeOperation.CREATE,
                            title = "${saved.medicationName} · ${saved.dosageDisplay}",
                            summary = "Добавлено из ИИ-разбора документа",
                            previousPayloadJson = null,
                            appliedPayloadJson = ApiJson.instance.encodeToString(
                                com.petpulse.tracker.core.model.MedicationSchedule.serializer(),
                                saved
                            ),
                            authorUserId = authorUserId,
                            authorName = authorName,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                rescheduler.rescheduleAll()
                appliedDocumentSignatures.value = appliedDocumentSignatures.value + signature
                onDone(selectedDrafts.size)
            } finally {
                isApplyingMedications.value = false
            }
        }
    }

    fun openHistoryRecord(record: AiAnalysisRecordEntity) {
        errorMessage.value = null
        if (record.kind == KIND_DOCUMENT) {
            runCatching { AiDraftMapper.decodeAnalyzeResponse(record.responseJson) }
                .onSuccess {
                    documentResult.value = it
                    segment.value = AiSegment.DOCUMENT
                }
                .onFailure {
                    errorMessage.value = "Не удалось открыть сохранённый разбор"
                }
        } else {
            runCatching { AiDraftMapper.decodeAnamnesisResponse(record.responseJson) }
                .onSuccess {
                    anamnesisResult.value = it
                    segment.value = AiSegment.ANAMNESIS
                }
                .onFailure {
                    errorMessage.value = "Не удалось открыть сохранённый анамнез"
                }
        }
    }

    fun deleteHistoryRecord(uuid: String) {
        viewModelScope.launch {
            syncAndAiDao.deleteAiRecord(uuid)
        }
    }

    private suspend fun saveHistoryRecord(
        petUuid: String,
        kind: String,
        title: String,
        summary: String,
        responseJson: String
    ) {
        syncAndAiDao.upsertAiRecord(
            AiAnalysisRecordEntity(
                uuid = UUID.randomUUID().toString(),
                petUuid = petUuid,
                kind = kind,
                title = title,
                summary = summary,
                responseJson = responseJson,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun buildPetContext(pet: Pet): PetContextDto {
        val activeMeds = careRepository.observeMedicationSchedulesForPet(pet.uuid).first()
            .filter { it.isActive && !it.isDeleted }
            .map { "${it.medicationName} (${it.dosageDisplay})" }
        return PetContextDto(
            name = pet.name,
            species = pet.species.name,
            customSpeciesName = pet.customSpeciesName,
            breed = pet.breed,
            sex = pet.sex.name,
            isNeutered = pet.isNeutered,
            ageText = PetAgeFormatter.format(pet.birthDateEpochDay, pet.isBirthDateApproximate),
            weightGrams = pet.latestWeightGrams,
            allergies = pet.allergies,
            chronicConditions = pet.chronicConditions,
            currentMedications = activeMeds,
            notes = pet.vetNotes
        )
    }

    private suspend fun buildAnamnesisRequest(
        pet: Pet,
        periodDays: Int,
        ownerQuestion: String?
    ): AnamnesisRequestDto {
        val cutoff = System.currentTimeMillis() - periodDays.toLong() * MILLIS_PER_DAY
        val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("ru"))
        val preset = SpeciesPresets.forSpecies(pet.species)

        val weights = vitalsRepository.observeWeightsForPet(pet.uuid).first()
            .filter { it.recordedAt >= cutoff }
            .sortedBy { it.recordedAt }
        val targetWeightNote = pet.effectiveWeightRangeGrams?.let { range ->
            " · целевой диапазон: ${"%.0f".format(Locale.US, range.start)}–${"%.0f".format(Locale.US, range.endInclusive)} г"
        }.orEmpty()
        val weightSummary = if (weights.isNotEmpty()) {
            val first = weights.first().weightGrams
            val last = weights.last().weightGrams
            val pct = if (first > 0f) ((last - first) / first) * 100f else 0f
            "Замеров: ${weights.size}, от ${"%.0f".format(Locale.US, first)} г до ${"%.0f".format(Locale.US, last)} г (${"%+.1f".format(Locale.US, pct)}%)$targetWeightNote"
        } else {
            pet.latestWeightGrams?.let { "Последний вес: ${"%.0f".format(Locale.US, it)} г$targetWeightNote" }
        }

        val temps = vitalsRepository.observeTemperaturesForPet(pet.uuid).first()
            .filter { it.recordedAt >= cutoff }
        val tempRange = pet.effectiveTempRange
        val tempSummary = if (temps.isNotEmpty()) {
            val minT = temps.minOf { it.tempCelsius }
            val maxT = temps.maxOf { it.tempCelsius }
            "${"%.1f".format(Locale.US, minT)}–${"%.1f".format(Locale.US, maxT)} °C (норма ${"%.1f".format(Locale.US, tempRange.start)}–${"%.1f".format(Locale.US, tempRange.endInclusive)} °C)"
        } else null

        val breathings = vitalsRepository.observeBreathingsForPet(pet.uuid).first()
            .filter { it.recordedAt >= cutoff }
        val breathingSummary = if (breathings.isNotEmpty()) {
            val minB = breathings.minOf { it.breathsPerMinute }
            val maxB = breathings.maxOf { it.breathsPerMinute }
            "ЧДД $minB–$maxB/мин (норма во сне ${preset.sleepingRrMin}–${preset.sleepingRrMax}/мин)"
        } else null

        val symptoms = vitalsRepository.observeSymptomsForPet(pet.uuid).first()
            .filter { it.recordedAt >= cutoff }
            .flatMap { log -> log.tags.map { it.labelRu } }
            .distinct()

        val schedules = careRepository.observeMedicationSchedulesForPet(pet.uuid).first()
            .filter { it.isActive && !it.isDeleted }
            .map { "${it.medicationName} ${it.dosageDisplay} (${it.route.labelRu})" }

        val currentFood = careRepository.observeFoodProfilesForPet(pet.uuid).first()
            .firstOrNull { it.isCurrent && !it.isDeleted }
        val foodSummary = currentFood?.let {
            "${it.brandName}, ${it.dailyAmount} ${it.amountUnit.symbolRu}/сут, реакция: ${it.reaction.labelRu}"
        }

        val visits = clinicRepository.observeVisitsForPet(pet.uuid).first()
            .filter { it.visitedAt >= cutoff }
            .take(5)
            .map { v ->
                val d = Instant.ofEpochMilli(v.visitedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                buildString {
                    append("$d: ${v.reason}")
                    if (!v.diagnosis.isNullOrBlank()) append(", диагноз: ${v.diagnosis}")
                }
            }

        return AnamnesisRequestDto(
            pet = buildPetContext(pet),
            periodDays = periodDays,
            weightSummary = weightSummary,
            temperatureSummary = tempSummary,
            breathingSummary = breathingSummary,
            symptoms = symptoms,
            medications = schedules,
            foodSummary = foodSummary,
            recentVisits = visits,
            ownerQuestion = ownerQuestion
        )
    }

    private fun aiCacheDir(): File = File(context.cacheDir, "ai_uploads").apply {
        if (!exists()) mkdirs()
    }

    private fun copyPdfToCache(uri: Uri): AttachedAiFile? = runCatching {
        val id = UUID.randomUUID().toString().take(8)
        val target = File(aiCacheDir(), "ai_doc_$id.pdf")
        val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
        input.use { src ->
            FileOutputStream(target).use { dst ->
                var total = 0L
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = src.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_FILE_BYTES) {
                        dst.close()
                        target.delete()
                        return@runCatching AttachedAiFile(
                            id = id,
                            displayName = queryDisplayName(uri) ?: "document_$id.pdf",
                            file = target,
                            mimeType = "application/pdf",
                            isPdf = true,
                            sizeBytes = total
                        )
                    }
                    dst.write(buf, 0, read)
                }
                dst.flush()
            }
        }
        if (target.length() <= 0L) {
            target.delete()
            return@runCatching null
        }
        AttachedAiFile(
            id = id,
            displayName = queryDisplayName(uri) ?: "document_$id.pdf",
            file = target,
            mimeType = "application/pdf",
            isPdf = true,
            sizeBytes = target.length()
        )
    }.getOrNull()

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    override fun onCleared() {
        attachedFiles.value.forEach { runCatching { it.file.delete() } }
        super.onCleared()
    }

    companion object {
        const val MAX_FILES = 5
        const val MAX_FILE_BYTES = 10L * 1024L * 1024L
        const val KIND_DOCUMENT = "DOCUMENT"
        const val KIND_ANAMNESIS = "ANAMNESIS"
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}

fun documentTypeLabelRu(code: String): String = when (code.uppercase()) {
    "LAB_RESULTS" -> "Анализы"
    "PRESCRIPTION" -> "Назначения"
    "CLINIC_SUMMARY" -> "Выписка клиники"
    "ULTRASOUND_XRAY" -> "УЗИ / Рентген"
    else -> "Документ"
}
