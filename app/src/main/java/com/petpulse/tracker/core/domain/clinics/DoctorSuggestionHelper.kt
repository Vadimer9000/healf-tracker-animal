package com.petpulse.tracker.core.domain.clinics

import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit

/**
 * Pure Kotlin helper for clinic/doctor history suggestions, deduplication,
 * schedule/phone auto-fill, and splitting legacy merged "ФИО. Комментарий" strings.
 * Zero Android dependencies so it can be thoroughly unit tested.
 */
object DoctorSuggestionHelper {

    data class DoctorSuggestion(
        val key: String,
        val fullName: String,
        val shortName: String,
        val doctorUuid: String? = null,
        val schedule: String? = null,
        val phone: String? = null,
        val lastVisitedAt: Long? = null,
        val lastClinicName: String? = null,
        val isFromCurrentPet: Boolean = false,
        val isFromLegacyDirectory: Boolean = false
    )

    data class DoctorSuggestionsResult(
        val inClinic: List<DoctorSuggestion> = emptyList(),
        val fromOtherClinics: List<DoctorSuggestion> = emptyList()
    )

    data class ResolvedVisitDoctor(
        val fullName: String? = null,
        val shortName: String? = null,
        val schedule: String? = null,
        val phone: String? = null,
        val extractedComment: String? = null
    )

    fun normalizeKey(raw: String?): String = raw
        ?.trim()
        ?.replace(Regex("\\s+"), " ")
        ?.lowercase()
        .orEmpty()

    /**
     * Converts "Малышева Елена Сергеевна" -> "Малышева Е. С."
     * Converts "Иванов Пётр" -> "Иванов П."
     * Leaves single-word or already abbreviated names clean.
     */
    fun shortDoctorName(rawFullName: String): String {
        val cleaned = rawFullName.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return ""
        val parts = cleaned.split(' ').filter { it.isNotBlank() }
        if (parts.size < 2) return cleaned
        val surname = parts[0]
        val initials = parts.drop(1).take(2).mapNotNull { part ->
            val trimmed = part.trimEnd('.')
            val ch = trimmed.firstOrNull() ?: return@mapNotNull null
            if (trimmed.length <= 2 && part.endsWith('.')) "$ch." else "${ch.uppercaseChar()}."
        }
        return if (initials.isEmpty()) surname else "$surname ${initials.joinToString(" ")}"
    }

    /**
     * Splits legacy strings where doctor name and visit recommendation were stored together, e.g.:
     * "Малышева Елена Сергеевна. По результатам коагулограммы возможна коррекция."
     * into ("Малышева Елена Сергеевна", "По результатам коагулограммы возможна коррекция.").
     * Does NOT split initials like "Малышева Е. С." or "Е.С. Малышева".
     */
    fun splitDoctorNameAndComment(rawText: String?): Pair<String, String?> {
        val cleaned = rawText?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
        if (cleaned.isEmpty()) return "" to null

        // Strip optional "Врач:" prefix
        val withoutPrefix = cleaned.replace(Regex("^врач\\s*:\\s*", RegexOption.IGNORE_CASE), "").trim()

        // Also handle explicit newline separation
        val rawOriginal = rawText?.trim().orEmpty()
        if (rawOriginal.contains('\n')) {
            val lines = rawOriginal.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size >= 2) {
                val first = lines.first().replace(Regex("^врач\\s*:\\s*", RegexOption.IGNORE_CASE), "").trim().trimEnd('.')
                val rest = lines.drop(1).joinToString("\n").trim().takeIf { it.isNotEmpty() }
                if (first.isNotEmpty()) return first to rest
            }
        }

        // Find a sentence boundary ". " where the token before "." is a word (>= 3 chars, not an initial)
        // and the remainder looks like a comment (>= 2 words or >= 12 chars).
        val match = Regex("^(.+?[А-Яа-яЁёA-Za-z]{3,})\\.\\s+(.+)$").find(withoutPrefix)
        if (match != null) {
            val namePart = match.groupValues[1].trim()
            val commentPart = match.groupValues[2].trim()
            val wordCountName = namePart.split(' ').count { it.isNotBlank() }
            val commentLooksLikeName = commentPart.matches(Regex("^[А-ЯЁA-Z]\\.\\s*([А-ЯЁA-Z]\\.)?$"))
            if (!commentLooksLikeName && wordCountName <= 4 && commentPart.length >= 6) {
                return namePart to commentPart
            }
        }

        return withoutPrefix to null
    }

    /**
     * Resolves clinic display name for a visit (prefers visit.clinicName, falls back to clinicUuid lookup).
     */
    fun resolveVisitClinicName(
        visit: VetVisit,
        clinicsById: Map<String, VetClinic>
    ): String? {
        val direct = visit.clinicName?.trim()?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct
        return visit.clinicUuid?.let { clinicsById[it]?.name?.trim()?.takeIf { n -> n.isNotEmpty() } }
    }

    /**
     * Resolves doctor details for a visit, cleanly separating any legacy merged comment.
     */
    fun resolveVisitDoctor(
        visit: VetVisit,
        doctorsById: Map<String, VetDoctor>
    ): ResolvedVisitDoctor {
        val legacyDoctor = visit.doctorUuid?.let { doctorsById[it] }
        val rawName = visit.doctorName?.trim()?.takeIf { it.isNotEmpty() }
            ?: legacyDoctor?.fullName?.trim()?.takeIf { it.isNotEmpty() }

        val (cleanName, extractedComment) = if (rawName != null) {
            splitDoctorNameAndComment(rawName)
        } else {
            "" to null
        }
        val finalName = cleanName.takeIf { it.isNotEmpty() }
        val schedule = visit.doctorSchedule?.trim()?.takeIf { it.isNotEmpty() }
            ?: legacyDoctor?.note?.trim()?.takeIf { it.isNotEmpty() }
        val phone = visit.doctorPhone?.trim()?.takeIf { it.isNotEmpty() }
            ?: legacyDoctor?.phone?.trim()?.takeIf { it.isNotEmpty() }

        return ResolvedVisitDoctor(
            fullName = finalName,
            shortName = finalName?.let(::shortDoctorName),
            schedule = schedule,
            phone = phone,
            extractedComment = extractedComment
        )
    }

    /**
     * Returns unique clinic names sorted by descending date of most recent visit
     * (tie-breaker: current pet first). Saved directory clinics without visits follow alphabetically.
     */
    fun suggestClinics(
        visits: List<VetVisit>,
        clinics: List<VetClinic>,
        currentPetUuid: String?
    ): List<String> {
        val clinicsById = clinics.associateBy { it.uuid }
        data class ClinicEntry(val name: String, val lastVisitedAt: Long, val isCurrentPet: Boolean)

        val byKey = LinkedHashMap<String, ClinicEntry>()
        visits.filter { !it.isDeleted }.forEach { visit ->
            val name = resolveVisitClinicName(visit, clinicsById) ?: return@forEach
            val key = normalizeKey(name)
            if (key.isEmpty()) return@forEach
            val isCurr = currentPetUuid != null && visit.petUuid == currentPetUuid
            val existing = byKey[key]
            if (existing == null ||
                visit.visitedAt > existing.lastVisitedAt ||
                (visit.visitedAt == existing.lastVisitedAt && isCurr && !existing.isCurrentPet)
            ) {
                byKey[key] = ClinicEntry(
                    name = name,
                    lastVisitedAt = visit.visitedAt,
                    isCurrentPet = isCurr || (existing?.isCurrentPet == true && visit.visitedAt == existing.lastVisitedAt)
                )
            }
        }

        val sortedFromVisits = byKey.values
            .sortedWith(
                compareByDescending<ClinicEntry> { it.lastVisitedAt }
                    .thenByDescending { it.isCurrentPet }
                    .thenBy { it.name.lowercase() }
            )
            .map { it.name }

        val fromDirectoryOnly = clinics
            .filter { !it.isDeleted }
            .filter { c -> normalizeKey(c.name) !in byKey && normalizeKey(c.name).isNotEmpty() }
            .sortedWith(compareByDescending<VetClinic> { it.isFavorite }.thenBy { it.name.lowercase() })
            .map { it.name.trim() }

        return sortedFromVisits + fromDirectoryOnly
    }

    /**
     * Suggests doctors based on selected/entered clinic name or UUID:
     * - In-clinic doctors: from past visits in this clinic (across all pets in family/household),
     *   plus legacy VetDoctor entries linked to this clinic. Sorted by lastVisitedAt desc,
     *   tie-breaker current pet first. Deduplicated by normalized fullName or doctorUuid.
     * - Schedule & phone auto-filled from the freshest visit with this doctor in this clinic
     *   (or freshest visit anywhere -> legacy VetDoctor fallback).
     * - If the clinic is new (no doctors found for it), populates `fromOtherClinics` with doctors
     *   from other clinics/legacy directory sorted by lastVisitedAt desc.
     */
    fun suggestDoctors(
        selectedClinicName: String?,
        selectedClinicUuid: String?,
        visits: List<VetVisit>,
        clinics: List<VetClinic>,
        doctors: List<VetDoctor>,
        currentPetUuid: String?
    ): DoctorSuggestionsResult {
        val activeClinics = clinics.filter { !it.isDeleted }
        val clinicsById = activeClinics.associateBy { it.uuid }
        val activeDoctors = doctors.filter { !it.isDeleted }
        val doctorsById = activeDoctors.associateBy { it.uuid }

        val targetClinicKey = normalizeKey(selectedClinicName)
            .ifEmpty { selectedClinicUuid?.let { normalizeKey(clinicsById[it]?.name) }.orEmpty() }
        val matchedClinicUuids = activeClinics
            .filter {
                (selectedClinicUuid != null && it.uuid == selectedClinicUuid) ||
                    (targetClinicKey.isNotEmpty() && normalizeKey(it.name) == targetClinicKey)
            }
            .map { it.uuid }
            .toSet()

        fun visitMatchesTargetClinic(visit: VetVisit): Boolean {
            if (targetClinicKey.isEmpty() && selectedClinicUuid == null) return false
            if (selectedClinicUuid != null && visit.clinicUuid == selectedClinicUuid) return true
            if (visit.clinicUuid != null && visit.clinicUuid in matchedClinicUuids) return true
            val vClinicName = resolveVisitClinicName(visit, clinicsById)
            return targetClinicKey.isNotEmpty() && normalizeKey(vClinicName) == targetClinicKey
        }

        // Build global latest schedule/phone fallback per normalized name and per doctorUuid
        val sortedVisits = visits
            .filter { !it.isDeleted }
            .sortedWith(
                compareByDescending<VetVisit> { it.visitedAt }
                    .thenByDescending { currentPetUuid != null && it.petUuid == currentPetUuid }
                    .thenByDescending { it.updatedAt }
            )

        val latestScheduleByKey = HashMap<String, String>()
        val latestPhoneByKey = HashMap<String, String>()
        val latestScheduleById = HashMap<String, String>()
        val latestPhoneById = HashMap<String, String>()

        sortedVisits.forEach { visit ->
            val resolved = resolveVisitDoctor(visit, doctorsById)
            val key = normalizeKey(resolved.fullName)
            val rawSchedule = visit.doctorSchedule?.trim()?.takeIf { it.isNotEmpty() }
            val rawPhone = visit.doctorPhone?.trim()?.takeIf { it.isNotEmpty() }
            if (rawSchedule != null) {
                if (key.isNotEmpty()) latestScheduleByKey.putIfAbsent(key, rawSchedule)
                visit.doctorUuid?.let { latestScheduleById.putIfAbsent(it, rawSchedule) }
            }
            if (rawPhone != null) {
                if (key.isNotEmpty()) latestPhoneByKey.putIfAbsent(key, rawPhone)
                visit.doctorUuid?.let { latestPhoneById.putIfAbsent(it, rawPhone) }
            }
        }

        val legacyDoctorByName = HashMap<String, VetDoctor>()
        activeDoctors.forEach { doc ->
            val (cleanName, _) = splitDoctorNameAndComment(doc.fullName)
            val key = normalizeKey(cleanName)
            if (key.isNotEmpty()) legacyDoctorByName.putIfAbsent(key, doc)
        }

        fun buildFromVisits(
            candidateVisits: List<VetVisit>,
            preferClinicSchedule: Boolean
        ): LinkedHashMap<String, DoctorSuggestion> {
            val map = LinkedHashMap<String, DoctorSuggestion>()
            val idToKey = HashMap<String, String>()
            val clinicScheduleByKey = HashMap<String, String>()
            val clinicPhoneByKey = HashMap<String, String>()

            if (preferClinicSchedule) {
                candidateVisits.forEach { visit ->
                    val rawDoc = visit.doctorName?.trim()?.takeIf { it.isNotEmpty() }
                        ?: visit.doctorUuid?.let { doctorsById[it]?.fullName }
                    val (cleanName, _) = splitDoctorNameAndComment(rawDoc)
                    val k = normalizeKey(cleanName)
                    if (k.isNotEmpty()) {
                        visit.doctorSchedule?.trim()?.takeIf { it.isNotEmpty() }?.let { clinicScheduleByKey.putIfAbsent(k, it) }
                        visit.doctorPhone?.trim()?.takeIf { it.isNotEmpty() }?.let { clinicPhoneByKey.putIfAbsent(k, it) }
                    }
                }
            }

            candidateVisits.forEach { visit ->
                val legacyDoc = visit.doctorUuid?.let { doctorsById[it] }
                val rawName = visit.doctorName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: legacyDoc?.fullName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@forEach
                val (cleanName, _) = splitDoctorNameAndComment(rawName)
                val nameKey = normalizeKey(cleanName)
                if (nameKey.isEmpty()) return@forEach

                // Deduplicate by doctorUuid or normalized name
                val existingKeyById = visit.doctorUuid?.let { idToKey[it] }
                val dedupKey = existingKeyById ?: nameKey
                if (dedupKey in map) return@forEach

                val matchingLegacy = legacyDoc ?: legacyDoctorByName[nameKey]
                val resolvedSchedule = (if (preferClinicSchedule) clinicScheduleByKey[nameKey] else null)
                    ?: latestScheduleByKey[nameKey]
                    ?: visit.doctorUuid?.let { latestScheduleById[it] }
                    ?: matchingLegacy?.note?.trim()?.takeIf { it.isNotEmpty() }
                val resolvedPhone = (if (preferClinicSchedule) clinicPhoneByKey[nameKey] else null)
                    ?: latestPhoneByKey[nameKey]
                    ?: visit.doctorUuid?.let { latestPhoneById[it] }
                    ?: matchingLegacy?.phone?.trim()?.takeIf { it.isNotEmpty() }

                val suggestion = DoctorSuggestion(
                    key = dedupKey,
                    fullName = cleanName,
                    shortName = shortDoctorName(cleanName),
                    doctorUuid = visit.doctorUuid ?: matchingLegacy?.uuid,
                    schedule = resolvedSchedule,
                    phone = resolvedPhone,
                    lastVisitedAt = visit.visitedAt,
                    lastClinicName = resolveVisitClinicName(visit, clinicsById),
                    isFromCurrentPet = currentPetUuid != null && visit.petUuid == currentPetUuid,
                    isFromLegacyDirectory = false
                )
                map[dedupKey] = suggestion
                visit.doctorUuid?.let { idToKey[it] = dedupKey }
            }
            return map
        }

        val hasClinicFilter = targetClinicKey.isNotEmpty() || selectedClinicUuid != null

        if (!hasClinicFilter) {
            val allMap = buildFromVisits(sortedVisits, preferClinicSchedule = false)
            activeDoctors.forEach { doc ->
                val (cleanName, _) = splitDoctorNameAndComment(doc.fullName)
                val key = normalizeKey(cleanName)
                if (key.isEmpty()) return@forEach
                val alreadyPresent = key in allMap || allMap.values.any { it.doctorUuid == doc.uuid }
                if (!alreadyPresent) {
                    allMap[key] = DoctorSuggestion(
                        key = key,
                        fullName = cleanName,
                        shortName = shortDoctorName(cleanName),
                        doctorUuid = doc.uuid,
                        schedule = latestScheduleByKey[key]
                            ?: latestScheduleById[doc.uuid]
                            ?: doc.note?.trim()?.takeIf { it.isNotEmpty() },
                        phone = latestPhoneByKey[key]
                            ?: latestPhoneById[doc.uuid]
                            ?: doc.phone?.trim()?.takeIf { it.isNotEmpty() },
                        lastVisitedAt = null,
                        lastClinicName = doc.clinicUuid?.let { clinicsById[it]?.name },
                        isFromLegacyDirectory = true
                    )
                }
            }
            return DoctorSuggestionsResult(
                inClinic = emptyList(),
                fromOtherClinics = allMap.values.toList()
            )
        }

        val matchingVisits = sortedVisits.filter(::visitMatchesTargetClinic)
        val inClinicMap = buildFromVisits(matchingVisits, preferClinicSchedule = true)

        // Add legacy doctors explicitly linked to this clinic if not already present from visits
        activeDoctors.filter { doc ->
            doc.clinicUuid != null && doc.clinicUuid in matchedClinicUuids
        }.forEach { doc ->
            val (cleanName, _) = splitDoctorNameAndComment(doc.fullName)
            val key = normalizeKey(cleanName)
            if (key.isEmpty()) return@forEach
            val alreadyPresent = key in inClinicMap || inClinicMap.values.any { it.doctorUuid == doc.uuid }
            if (!alreadyPresent) {
                inClinicMap[key] = DoctorSuggestion(
                    key = key,
                    fullName = cleanName,
                    shortName = shortDoctorName(cleanName),
                    doctorUuid = doc.uuid,
                    schedule = latestScheduleByKey[key]
                        ?: latestScheduleById[doc.uuid]
                        ?: doc.note?.trim()?.takeIf { it.isNotEmpty() },
                    phone = latestPhoneByKey[key]
                        ?: latestPhoneById[doc.uuid]
                        ?: doc.phone?.trim()?.takeIf { it.isNotEmpty() },
                    lastVisitedAt = null,
                    lastClinicName = doc.clinicUuid?.let { clinicsById[it]?.name },
                    isFromLegacyDirectory = true
                )
            }
        }

        val inClinicList = inClinicMap.values.toList()
        if (inClinicList.isNotEmpty()) {
            return DoctorSuggestionsResult(
                inClinic = inClinicList,
                fromOtherClinics = emptyList()
            )
        }

        // New clinic (no history with doctors) -> quietly offer doctors from other clinics
        val otherMap = buildFromVisits(sortedVisits, preferClinicSchedule = false)
        activeDoctors.forEach { doc ->
            val (cleanName, _) = splitDoctorNameAndComment(doc.fullName)
            val key = normalizeKey(cleanName)
            if (key.isEmpty()) return@forEach
            val alreadyPresent = key in otherMap || otherMap.values.any { it.doctorUuid == doc.uuid }
            if (!alreadyPresent) {
                otherMap[key] = DoctorSuggestion(
                    key = key,
                    fullName = cleanName,
                    shortName = shortDoctorName(cleanName),
                    doctorUuid = doc.uuid,
                    schedule = latestScheduleByKey[key]
                        ?: latestScheduleById[doc.uuid]
                        ?: doc.note?.trim()?.takeIf { it.isNotEmpty() },
                    phone = latestPhoneByKey[key]
                        ?: latestPhoneById[doc.uuid]
                        ?: doc.phone?.trim()?.takeIf { it.isNotEmpty() },
                    lastVisitedAt = null,
                    lastClinicName = doc.clinicUuid?.let { clinicsById[it]?.name },
                    isFromLegacyDirectory = true
                )
            }
        }

        return DoctorSuggestionsResult(
            inClinic = emptyList(),
            fromOtherClinics = otherMap.values.toList()
        )
    }
}
