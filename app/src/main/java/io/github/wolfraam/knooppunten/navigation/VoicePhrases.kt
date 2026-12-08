package io.github.wolfraam.knooppunten.navigation

import io.github.wolfraam.knooppunten.Language
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** De kant die je op gaat bij een bocht. */
enum class Turn { STRAIGHT, SLIGHT, NORMAL, SHARP, AROUND }

/**
 * De zinnen die [VoiceGuide] uitspreekt, per taal. Hele zinnen in plaats van losse woorden, want de
 * woordvolgorde verschilt per taal.
 */
interface VoicePhrases {
    val almostThere: String
    val turnAround: String
    fun arrived(ridden: Double): String
    /** Het volgende doel, na een inleiding zoals [cycleTo] of [passed]. */
    fun aimAt(prefix: String, ref: String, distance: Double): String
    val cycleTo: String
    fun passed(ref: String): String
    fun onRoute(back: Boolean): String
    /** Inleiding als je net op de route bent: welke kant je op moet. */
    fun wayAlongRoute(turn: Turn, right: Boolean): String
    fun wayByCompass(bearing: Float): String
    val offRoute: String
    /** Waar de route (of het [start] ervan) ligt; [direction] is null als dat onbekend is. */
    fun whereIsTheRoute(start: Boolean, distance: Double, direction: String?): String
    /** Vooraankondiging; [afterRef] is null bij het eindpunt, [turn] null als de richting onbekend is. */
    fun warning(distance: Double, ref: String, afterRef: String?, turn: Float?): String
    fun cue(ref: String, turn: Float): String
    fun remaining(distance: Double): String
    fun turn(degrees: Float): String
    fun relativeDirection(sector: Int): String
    fun compassDirection(sector: Int): String
    fun distance(meters: Double): String

    companion object {
        fun of(language: Language): VoicePhrases = when (language) {
            Language.DUTCH -> DutchPhrases
            Language.ENGLISH -> EnglishPhrases
        }
    }
}

/** Soort bocht bij een knooppunt, [degrees] positief naar rechts. */
internal fun turnKind(degrees: Float): Turn {
    val a = abs(degrees)
    return when {
        a <= VoiceGuide.STRAIGHT_DEG -> Turn.STRAIGHT
        a <= VoiceGuide.OBLIQUE_DEG -> Turn.SLIGHT
        a <= VoiceGuide.TURN_DEG -> Turn.NORMAL
        a <= VoiceGuide.SHARP_DEG -> Turn.SHARP
        else -> Turn.AROUND
    }
}

/** Een van de acht windstreken of richtingen, met de klok mee vanaf noord of recht vooruit. */
internal fun sector(degrees: Float): Int = Math.floorMod(Math.round(degrees / 45f), 8)

/** Afgerond op 50 m, en vanaf 950 m in kilometers met hooguit één cijfer achter de komma. */
private fun roundDistance(meters: Double, language: Language, unit: (km: Boolean, one: Boolean) -> String): String {
    if (meters < 950.0) return "${max(50, (meters / 50.0).roundToInt() * 50)} ${unit(false, false)}"
    if (meters >= 9_950.0) return "${(meters / 1000.0).roundToInt()} ${unit(true, false)}"
    val tenths = (meters / 100.0).roundToInt()
    val number = if (tenths % 10 == 0) "${tenths / 10}" else String.format(language.locale, "%.1f", tenths / 10.0)
    return "$number ${unit(true, tenths == 10)}"
}

/** Hele kilometers voor de resterende afstand; daaronder zoals [VoicePhrases.distance]. */
private fun VoicePhrases.wholeKilometres(meters: Double): String =
    distance(if (meters >= 950.0) (meters / 1000.0).roundToInt() * 1000.0 else meters)

private object DutchPhrases : VoicePhrases {
    override val almostThere = "Je bent er bijna."
    override val turnAround = "Keer om, je fietst de verkeerde kant op."
    override fun arrived(ridden: Double) = "Je bent er! Je hebt ${distance(ridden)} gefietst."
    override fun aimAt(prefix: String, ref: String, distance: Double) = "$prefix knooppunt $ref, ${distance(distance)}."
    override val cycleTo = "Fiets naar"
    override fun passed(ref: String) = "Knooppunt $ref. Nu naar"
    override fun onRoute(back: Boolean) = if (back) "Je bent terug op de route." else "Je bent op de route."

    override fun wayAlongRoute(turn: Turn, right: Boolean): String {
        val side = if (right) "rechtsaf" else "linksaf"
        return when (turn) {
            Turn.STRAIGHT -> "Fiets rechtdoor naar"
            Turn.SLIGHT -> "Ga hier schuin $side, naar"
            Turn.NORMAL -> "Sla hier $side, naar"
            Turn.SHARP, Turn.AROUND -> "Keer om, naar"
        }
    }

    override fun wayByCompass(bearing: Float): String {
        val adjective = listOf(
            "noordelijke", "noordoostelijke", "oostelijke", "zuidoostelijke",
            "zuidelijke", "zuidwestelijke", "westelijke", "noordwestelijke",
        )[sector(bearing)]
        return "Fiets in $adjective richting naar"
    }

    override val offRoute = "Je bent van de route af."
    override fun whereIsTheRoute(start: Boolean, distance: Double, direction: String?) =
        "${if (start) "Het begin van de route" else "De route"} ligt ${distance(distance)} ${direction ?: "hiervandaan"}."

    override fun warning(distance: Double, ref: String, afterRef: String?, turn: Float?): String {
        val then = when {
            afterRef == null -> "het eindpunt"
            turn != null -> "daar ${turn(turn)} naar $afterRef"
            else -> "daarna naar $afterRef"
        }
        return "Over ${distance(distance)} knooppunt $ref, $then."
    }

    override fun cue(ref: String, turn: Float) =
        "Bij knooppunt $ref ${if (turnKind(turn) == Turn.AROUND) "keer je om" else turn(turn)}."

    override fun remaining(distance: Double) = "Nog ${wholeKilometres(distance)}."

    override fun turn(degrees: Float): String {
        val side = if (degrees > 0) "rechtsaf" else "linksaf"
        return when (turnKind(degrees)) {
            Turn.STRAIGHT -> "rechtdoor"
            Turn.SLIGHT -> "schuin $side"
            Turn.NORMAL -> side
            Turn.SHARP -> "scherp $side"
            Turn.AROUND -> "omkeren"
        }
    }

    override fun relativeDirection(sector: Int) = listOf(
        "recht voor je", "rechtsvoor je", "rechts van je", "rechtsachter je",
        "achter je", "linksachter je", "links van je", "linksvoor je",
    )[sector]

    override fun compassDirection(sector: Int): String {
        val name = listOf("noorden", "noordoosten", "oosten", "zuidoosten", "zuiden", "zuidwesten", "westen", "noordwesten")[sector]
        return "ten $name van je"
    }

    override fun distance(meters: Double) =
        roundDistance(meters, Language.DUTCH) { km, _ -> if (km) "kilometer" else "meter" }
}

private object EnglishPhrases : VoicePhrases {
    private val compass = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")

    override val almostThere = "You're almost there."
    override val turnAround = "Turn around, you're cycling the wrong way."
    override fun arrived(ridden: Double) = "You've arrived! You cycled ${distance(ridden)}."
    override fun aimAt(prefix: String, ref: String, distance: Double) = "$prefix junction $ref, ${distance(distance)}."
    override val cycleTo = "Cycle to"
    override fun passed(ref: String) = "Junction $ref. Now to"
    override fun onRoute(back: Boolean) = if (back) "You're back on the route." else "You're on the route."

    override fun wayAlongRoute(turn: Turn, right: Boolean): String {
        val side = if (right) "right" else "left"
        return when (turn) {
            Turn.STRAIGHT -> "Go straight on to"
            Turn.SLIGHT -> "Bear $side here, to"
            Turn.NORMAL -> "Turn $side here, to"
            Turn.SHARP, Turn.AROUND -> "Turn around, to"
        }
    }

    override fun wayByCompass(bearing: Float) = "Cycle ${compass[sector(bearing)]} to"

    override val offRoute = "You've left the route."
    override fun whereIsTheRoute(start: Boolean, distance: Double, direction: String?) =
        "The ${if (start) "start of the route" else "route"} is ${distance(distance)} ${direction ?: "from here"}."

    override fun warning(distance: Double, ref: String, afterRef: String?, turn: Float?): String {
        val then = when {
            afterRef == null -> "the end of the route"
            turn != null -> "${turn(turn)} there to $afterRef"
            else -> "then to $afterRef"
        }
        return "In ${distance(distance)}, junction $ref, $then."
    }

    override fun cue(ref: String, turn: Float) = "At junction $ref, ${turn(turn)}."

    override fun remaining(distance: Double) = "${wholeKilometres(distance)} to go."

    override fun turn(degrees: Float): String {
        val side = if (degrees > 0) "right" else "left"
        return when (turnKind(degrees)) {
            Turn.STRAIGHT -> "go straight on"
            Turn.SLIGHT -> "bear $side"
            Turn.NORMAL -> "turn $side"
            Turn.SHARP -> "turn sharp $side"
            Turn.AROUND -> "turn around"
        }
    }

    override fun relativeDirection(sector: Int) = listOf(
        "straight ahead", "ahead on your right", "to your right", "behind you on your right",
        "behind you", "behind you on your left", "to your left", "ahead on your left",
    )[sector]

    override fun compassDirection(sector: Int) = "to the ${compass[sector]}"

    override fun distance(meters: Double) = roundDistance(meters, Language.ENGLISH) { km, one ->
        when {
            !km -> "metres"
            one -> "kilometre"
            else -> "kilometres"
        }
    }
}
