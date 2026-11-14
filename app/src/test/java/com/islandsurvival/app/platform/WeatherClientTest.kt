package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.CityReading
import com.islandsurvival.app.domain.TwCity
import com.islandsurvival.app.domain.Weather
import com.islandsurvival.app.domain.WeatherRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeatherClientTest {
    /**
     * What docs/supabase/functions/weather returned for the real agency replies in its fixtures
     * (2026-11-14 22:15 Taiwan time), cut to three cities.
     */
    private val reply = """{"updatedAt":"2026-11-14T14:15:00.000Z","cities":{"臺北市":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":1},"基隆市":{"wx":null,"rain10":0,"rain1h":0,"gauges":1},"高雄市":{"wx":null,"rain10":null,"rain1h":null,"gauges":0}}}"""

    @Test
    fun `the function's reply is read for the player's city`() {
        assertEquals(CityReading("陰時多雲短暫陣雨", 0.0, 0.0, 1), WeatherClient.parse(reply, TwCity.TAIPEI))
        // Showers forecast, dry gauges: overcast.
        assertEquals(Weather.OVERCAST, WeatherClient.parse(reply, TwCity.TAIPEI)?.let(WeatherRules::combine))
        assertEquals(CityReading(null, 0.0, 0.0, 1), WeatherClient.parse(reply, TwCity.KEELUNG))
        assertEquals(CityReading(null, null, null, 0), WeatherClient.parse(reply, TwCity.KAOHSIUNG))
        assertNull(WeatherClient.parse(reply, TwCity.KAOHSIUNG)?.let(WeatherRules::combine))
        // Not in the reply, an error reply, or not JSON at all.
        assertNull(WeatherClient.parse(reply, TwCity.PENGHU))
        assertNull(WeatherClient.parse("""{"error":"cwa_unavailable"}""", TwCity.TAIPEI))
        assertNull(WeatherClient.parse("<html>502</html>", TwCity.TAIPEI))
    }
}
