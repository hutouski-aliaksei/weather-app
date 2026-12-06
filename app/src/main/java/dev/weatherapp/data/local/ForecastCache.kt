package dev.weatherapp.data.local

import dev.weatherapp.data.remote.AirQualityDto
import dev.weatherapp.data.remote.ForecastDto
import dev.weatherapp.data.remote.OpenMeteoClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest

/** Last successful response per place, kept as files so the app and widget work offline. */
@Serializable
data class CachedForecast(
    val placeId: String,
    val fetchedAtEpochMs: Long,
    val forecast: ForecastDto,
    val air: AirQualityDto? = null,
)

class ForecastCache(private val dir: File) {

    suspend fun read(placeId: String): CachedForecast? = withContext(Dispatchers.IO) {
        val file = fileFor(placeId)
        if (!file.exists()) return@withContext null
        runCatching { OpenMeteoClient.JSON.decodeFromString<CachedForecast>(file.readText()) }
            .getOrElse { file.delete(); null } // corrupt or from an older format: drop it
    }

    suspend fun write(entry: CachedForecast) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val target = fileFor(entry.placeId)
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeText(OpenMeteoClient.JSON.encodeToString(CachedForecast.serializer(), entry))
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    suspend fun remove(placeId: String) = withContext(Dispatchers.IO) { fileFor(placeId).delete() }

    private fun fileFor(placeId: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(placeId.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16)
        return File(dir, "forecast-$hash.json")
    }
}
