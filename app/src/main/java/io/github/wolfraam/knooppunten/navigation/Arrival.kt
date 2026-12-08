package io.github.wolfraam.knooppunten.navigation

import io.github.wolfraam.knooppunten.Language
import kotlin.math.roundToInt

/** Zonder eigen gemiddelde rekenen we met deze snelheid (m/s, 17 km/u). */
private const val ASSUMED_SPEED = 17 / 3.6

/** De aangenomen snelheid weegt zo zwaar als zoveel gefietste meters; daarna wint je eigen gemiddelde. */
private const val ASSUMED_WEIGHT_M = 2_000.0

/**
 * Hoeveel seconden het nog fietsen is over [remaining] meter. In het begin zegt het gemiddelde nog
 * weinig (wegrijden, een stoplicht); daarom telt een gewone fietssnelheid mee, steeds minder naarmate
 * je verder bent. Pauzes die nog komen zitten er niet in.
 */
fun remainingSeconds(remaining: Double, trip: TripStats): Double {
    val average = trip.averageSpeed?.takeIf { it > 0.0 }
    val ridden = if (average != null) trip.distance else 0.0
    val riddenSeconds = if (average != null) ridden / average else 0.0
    val speed = (ridden + ASSUMED_WEIGHT_M) / (riddenSeconds + ASSUMED_WEIGHT_M / ASSUMED_SPEED)
    return remaining.coerceAtLeast(0.0) / speed
}

/** Duur in hele minuten, minstens 1: "29 min", "1 u", "2 u 5 min" (Engels: "2 h 5 min"). */
fun formatDuration(seconds: Double, language: Language = Language.current): String {
    val minutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
    val hour = if (language == Language.DUTCH) "u" else "h"
    return when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} $hour"
        else -> "${minutes / 60} $hour ${minutes % 60} min"
    }
}
