package io.github.wolfraam.knooppunten

import io.github.wolfraam.knooppunten.navigation.TripStats
import io.github.wolfraam.knooppunten.navigation.formatDuration
import io.github.wolfraam.knooppunten.navigation.remainingSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrivalTest {
    @Test
    fun assumesNormalCyclingSpeedAtTheStart() {
        // 17 km op 17 km/u.
        assertEquals(3600.0, remainingSeconds(17_000.0, TripStats()), 1.0)
    }

    @Test
    fun movesTowardsYourOwnAverage() {
        val own = 25 / 3.6
        val assumed = remainingSeconds(10_000.0, TripStats())
        val early = remainingSeconds(10_000.0, TripStats(distance = 300.0, averageSpeed = own))
        val late = remainingSeconds(10_000.0, TripStats(distance = 40_000.0, averageSpeed = own))
        assertTrue(early < assumed && late < early)
        // Na een lange rit telt bijna alleen je eigen gemiddelde.
        assertEquals(10_000.0 / own, late, 45.0)
    }

    @Test
    fun formatsDuration() {
        assertEquals("1 min", formatDuration(0.0))
        assertEquals("29 min", formatDuration(29 * 60.0))
        assertEquals("1 u", formatDuration(3590.0))
        assertEquals("2 u 5 min", formatDuration(125 * 60.0))
        assertEquals("2 h 5 min", formatDuration(125 * 60.0, Language.ENGLISH))
    }
}
