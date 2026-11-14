package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.TwCity
import com.islandsurvival.app.domain.WeatherRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads the current weather of a city from Open-Meteo (競賽版 0.82.4). No key and no account; the
 * only thing sent is the chosen city's point. Never in unit tests (Robolectric), which have no network.
 */
object WeatherClient {
    private val disabled: Boolean get() = android.os.Build.FINGERPRINT == "robolectric"

    /** The WMO weather code now in [city], or null when it can't be read (offline, a bad reply). */
    suspend fun currentCode(city: TwCity): Int? = withContext(Dispatchers.IO) {
        if (disabled) return@withContext null
        runCatching {
            val conn = (URL(WeatherRules.url(city)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                WeatherRules.parseCode(conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
