package com.petpulse.tracker.core.network.osm

import com.petpulse.tracker.core.model.CachedCityClinic
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToLong

@Serializable
private data class OverpassResponse(
    val elements: List<OverpassElement> = emptyList()
)

@Serializable
private data class OverpassElement(
    val type: String = "",
    val id: Long = 0L,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenter? = null,
    val tags: Map<String, String> = emptyMap()
)

@Serializable
private data class OverpassCenter(
    val lat: Double? = null,
    val lon: Double? = null
)

object OsmResponseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(
        rawJson: String,
        cityKey: String,
        fetchedAt: Long
    ): List<CachedCityClinic> {
        val normalizedCity = cityKey.trim().lowercase()
        val parsed = json.decodeFromString(OverpassResponse.serializer(), rawJson)
        val seenOsmIds = HashSet<String>()
        val seenFingerprints = HashSet<String>()
        val results = ArrayList<CachedCityClinic>()

        parsed.elements.forEach { element ->
            val tags = element.tags
            val name = sequenceOf(
                tags["name"],
                tags["name:ru"],
                tags["official_name"]
            ).mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.firstOrNull()
                ?: return@forEach

            val osmId = "${element.type}/${element.id}"
            if (!seenOsmIds.add(osmId)) return@forEach

            val lat = element.lat ?: element.center?.lat
            val lon = element.lon ?: element.center?.lon
            val address = buildAddress(tags)
            val phone = sequenceOf(
                tags["phone"],
                tags["contact:phone"],
                tags["phone:mobile"]
            ).mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.firstOrNull()
            val workingHours = tags["opening_hours"]?.trim()?.takeIf { it.isNotEmpty() }
            val is24Hours = isOpen24Hours(workingHours)

            val fingerprint = buildFingerprint(name, address, lat, lon)
            if (!seenFingerprints.add(fingerprint)) return@forEach

            results.add(
                CachedCityClinic(
                    osmId = osmId,
                    cityKey = normalizedCity,
                    name = name,
                    address = address,
                    phone = phone,
                    workingHours = workingHours,
                    is24Hours = is24Hours,
                    latitude = lat,
                    longitude = lon,
                    fetchedAt = fetchedAt
                )
            )
        }

        return results.sortedWith(
            compareByDescending<CachedCityClinic> { it.is24Hours }
                .thenBy { it.name.lowercase() }
        )
    }

    fun isOpen24Hours(openingHours: String?): Boolean {
        if (openingHours.isNullOrBlank()) return false
        val normalized = openingHours.lowercase().replace(" ", "")
        return normalized.contains("24/7") || normalized.contains("00:00-24:00")
    }

    private fun buildAddress(tags: Map<String, String>): String? {
        val full = tags["addr:full"]?.trim()?.takeIf { it.isNotEmpty() }
        if (full != null) return full

        val street = tags["addr:street"]?.trim()?.takeIf { it.isNotEmpty() }
        val house = tags["addr:housenumber"]?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            street != null && house != null -> "$street, $house"
            street != null -> street
            else -> null
        }
    }

    private fun buildFingerprint(
        name: String,
        address: String?,
        lat: Double?,
        lon: Double?
    ): String {
        val normName = name.lowercase().replace(Regex("\\s+"), " ").trim()
        val normAddr = address?.lowercase()?.replace(Regex("[^\\p{L}\\p{Nd}]+"), "")?.takeIf { it.isNotEmpty() }
        val coordBucket = if (lat != null && lon != null) {
            val latR = (lat * 1000.0).roundToLong()
            val lonR = (lon * 1000.0).roundToLong()
            "$latR:$lonR"
        } else {
            ""
        }
        return "$normName|${normAddr ?: coordBucket}"
    }
}
