package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.CityReading
import com.islandsurvival.app.domain.TwCity
import com.islandsurvival.app.domain.Weather
import com.islandsurvival.app.domain.WeatherRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The weather now in a city (0.83.1): from our Supabase function `weather`
 * (docs/supabase/functions/weather), which reads the Central Weather Administration's forecast and
 * rain gauges for all 22 cities. The phone asks for all of them and picks its own, so the city
 * never leaves the phone. Never in unit tests (Robolectric), which have no network.
 */
object WeatherClient {
    private val disabled: Boolean get() = android.os.Build.FINGERPRINT == "robolectric"

    /** The weather now in [city], or null when it can't be read (offline, no function yet, a bad reply). */
    suspend fun current(city: TwCity): Weather? = withContext(Dispatchers.IO) {
        if (disabled || !CloudConfig.configured) return@withContext null
        runCatching {
            val conn = (URL(CloudConfig.url + "/functions/v1/weather").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("apikey", CloudConfig.anonKey)
                // A legacy (JWT) anon key also goes in Authorization; new sb_publishable_ keys must not.
                if (CloudConfig.anonKey.startsWith("eyJ")) setRequestProperty("Authorization", "Bearer ${CloudConfig.anonKey}")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                parse(conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }, city)?.let(WeatherRules::combine)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /** [city]'s reading in the function's reply ({"cities":{"臺北市":{"wx":…,"rain10":…,…}}}), or null. */
    fun parse(json: String, city: TwCity): CityReading? = runCatching {
        val c = JSONObject(json).getJSONObject("cities").optJSONObject(city.cwaName) ?: return@runCatching null
        fun num(key: String): Double? = if (c.isNull(key) || !c.has(key)) null else c.optDouble(key).takeIf { !it.isNaN() }
        CityReading(
            wx = if (c.isNull("wx")) null else c.optString("wx").takeIf { it.isNotBlank() },
            rain10 = num("rain10"),
            rain1h = num("rain1h"),
            gauges = c.optInt("gauges", 0),
        )
    }.getOrNull()
}
