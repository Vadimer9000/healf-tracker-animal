package com.petpulse.tracker.core.network.osm

import com.petpulse.tracker.core.database.CITY_CLINIC_CACHE_TTL_MILLIS
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.model.CachedCityClinic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface OsmSearchResult {
    data class Success(
        val clinics: List<CachedCityClinic>,
        val fromCache: Boolean,
        val fetchedAt: Long,
        val offlineFallback: Boolean = false
    ) : OsmSearchResult

    data class Error(val message: String) : OsmSearchResult
}

@Singleton
class OsmVetClinicService @Inject constructor(
    private val clinicRepository: ClinicRepository
) {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    suspend fun searchByCity(
        city: String,
        forceRefresh: Boolean = false
    ): OsmSearchResult = withContext(Dispatchers.IO) {
        val trimmedCity = city.trim()
        if (trimmedCity.isEmpty()) {
            return@withContext OsmSearchResult.Error("Выберите город для поиска клиник")
        }

        val cityKey = trimmedCity.lowercase()

        if (!forceRefresh) {
            val fresh = clinicRepository.getFreshCachedClinics(
                city = trimmedCity,
                ttlMillis = CITY_CLINIC_CACHE_TTL_MILLIS
            )
            if (!fresh.isNullOrEmpty()) {
                return@withContext OsmSearchResult.Success(
                    clinics = fresh,
                    fromCache = true,
                    fetchedAt = fresh.maxOf { it.fetchedAt },
                    offlineFallback = false
                )
            }
        }

        val query = buildOverpassQuery(trimmedCity)
        var lastError: Throwable? = null

        for (endpoint in OVERPASS_ENDPOINTS) {
            try {
                val rawJson = executeQuery(endpoint, query)
                val now = System.currentTimeMillis()
                val parsed = OsmResponseParser.parse(
                    rawJson = rawJson,
                    cityKey = cityKey,
                    fetchedAt = now
                )
                clinicRepository.replaceCityCache(trimmedCity, parsed)
                return@withContext OsmSearchResult.Success(
                    clinics = parsed,
                    fromCache = false,
                    fetchedAt = now,
                    offlineFallback = false
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
            }
        }

        // Offline / network fallback: quietly return cached directory if available
        val staleCache = clinicRepository.getCachedClinics(trimmedCity)
        if (staleCache.isNotEmpty()) {
            return@withContext OsmSearchResult.Success(
                clinics = staleCache,
                fromCache = true,
                fetchedAt = staleCache.maxOf { it.fetchedAt },
                offlineFallback = true
            )
        }

        val message = if (lastError is IOException) {
            "Нет подключения к сети. Локальный кэш для «$trimmedCity» пуст."
        } else {
            "Не удалось загрузить клиники для «$trimmedCity». Попробуйте позже."
        }
        OsmSearchResult.Error(message)
    }

    private fun executeQuery(endpoint: String, query: String): String {
        val body = FormBody.Builder()
            .add("data", query)
            .build()
        val request = Request.Builder()
            .url(endpoint)
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Overpass HTTP ${response.code}")
            }
            return response.body?.string() ?: throw IOException("Empty Overpass response")
        }
    }

    private fun buildOverpassQuery(city: String): String {
        val escaped = escapeOverpassRegex(city)
        return """
            [out:json][timeout:20];
            (
              area["name"~"^$escaped${'$'}",i];
              area["name:ru"~"^$escaped${'$'}",i];
            )->.searchArea;
            nwr["amenity"="veterinary"](area.searchArea);
            out center tags;
        """.trimIndent()
    }

    private fun escapeOverpassRegex(input: String): String {
        val sb = StringBuilder(input.length + 8)
        for (ch in input) {
            when (ch) {
                '\\', '.', '^', '$', '|', '?', '*', '+', '(', ')', '[', ']', '{', '}', '"' -> {
                    sb.append('\\').append(ch)
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    companion object {
        private const val USER_AGENT = "PetPulseAndroid/1.0"
        private const val TIMEOUT_SECONDS = 15L
        private val OVERPASS_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter"
        )
    }
}
