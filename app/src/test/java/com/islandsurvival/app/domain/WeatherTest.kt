package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    @Test
    fun `WMO codes map to our kinds of weather`() {
        assertEquals(Weather.CLEAR, WeatherRules.fromWmo(0))
        assertEquals(Weather.CLEAR, WeatherRules.fromWmo(1))
        assertEquals(Weather.CLOUDY, WeatherRules.fromWmo(2))
        assertEquals(Weather.OVERCAST, WeatherRules.fromWmo(3))
        assertEquals(Weather.FOG, WeatherRules.fromWmo(45))
        assertEquals(Weather.DRIZZLE, WeatherRules.fromWmo(53))
        assertEquals(Weather.RAIN, WeatherRules.fromWmo(63))
        assertEquals(Weather.RAIN, WeatherRules.fromWmo(81))
        assertEquals(Weather.SNOW, WeatherRules.fromWmo(73))
        assertEquals(Weather.THUNDER, WeatherRules.fromWmo(95))
        assertNull(WeatherRules.fromWmo(42))
    }

    @Test
    fun `the reply is read for its weather code, and nonsense is not`() {
        assertEquals(61, WeatherRules.parseCode("""{"latitude":25.0,"current_units":{"weather_code":"wmo code"},"current":{"time":"2026-11-14T17:00","interval":900,"weather_code":61}}"""))
        assertNull(WeatherRules.parseCode("""{"current":{}}"""))
        assertNull(WeatherRules.parseCode("""{"error":true,"reason":"bad"}"""))
        assertNull(WeatherRules.parseCode("not json"))
    }

    @Test
    fun `all 22 cities are in Taiwan and the request carries only the city's point`() {
        assertEquals(22, TwCity.entries.size)
        assertTrue(TwCity.entries.all { it.lat in 21.8..26.5 && it.lon in 118.0..122.1 })
        assertEquals(TwCity.TAIPEI, TwCity.from("TAIPEI"))
        assertNull(TwCity.from(""))
        val url = WeatherRules.url(TwCity.TAIPEI)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?"))
        assertTrue("latitude=25.0375" in url && "longitude=121.5637" in url && "current=weather_code" in url)
    }

    @Test
    fun `a reading goes stale after three hours`() {
        val t = 1_000_000_000L
        assertTrue(WeatherRules.fresh(t, t + 60_000))
        assertFalse(WeatherRules.fresh(t, t + WeatherRules.STALE_MS))
        assertFalse(WeatherRules.fresh(0, t))
    }
}
