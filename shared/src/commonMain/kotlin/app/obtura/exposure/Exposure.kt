package app.obtura.exposure

import app.obtura.camera.Body
import app.obtura.camera.Lens
import app.obtura.camera.Speed
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

/** Film families. Negative film accepts too much light better than too little; slide film is the opposite. */
enum class FilmKind { COLOR_NEGATIVE, BW_NEGATIVE, SLIDE }

/** What the user wants to keep: sharp depth, frozen motion, or a balance (the default for beginners). */
enum class Priority { BALANCED, DEPTH, MOTION }

/**
 * Exposure value math. EV100 is the light level for ISO 100: EV = log2(N^2 / t).
 * Each +1 EV is twice the light.
 */
object Exposure {
    /** The film speed steps on most films and meters (1/3 stop). */
    val isoSteps = listOf(25, 32, 40, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 3200)

    fun ev(aperture: Double, seconds: Double): Double = log2(aperture * aperture / seconds)

    /** Light level (EV at ISO 100) from what a phone camera chose in automatic mode. */
    fun ev100(aperture: Double, seconds: Double, iso: Double): Double = ev(aperture, seconds) - log2(iso / 100.0)

    /** The EV the film needs for a light level: faster film needs less light. */
    fun evForFilm(ev100: Double, iso: Int): Double = ev100 + log2(iso / 100.0)

    /** Aperture that gives an exact exposure at [ev] with [seconds]. */
    fun apertureFor(ev: Double, seconds: Double): Double = sqrt(2.0.pow(ev) * seconds)

    /** The marked apertures and the points halfway between them. Old Leitz irises have no click stops. */
    fun apertureStops(lens: Lens): List<Aperture> {
        val out = mutableListOf<Aperture>()
        lens.apertures.forEachIndexed { i, n ->
            out += Aperture(n, half = false)
            lens.apertures.getOrNull(i + 1)?.let { next -> out += Aperture(sqrt(n * next), half = true, between = n to next) }
        }
        return out
    }

    /**
     * Every usable speed and aperture pair for this light, one per speed.
     * [over] is the error in stops: positive gives the film more light than it needs.
     */
    fun options(ev100: Double, iso: Int, body: Body, lens: Lens): List<Setting> {
        val target = evForFilm(ev100, iso)
        val stops = apertureStops(lens)
        return body.speeds.map { speed ->
            val best = stops.minBy { abs(target - ev(it.value, speed.seconds)) }
            Setting(speed, best, target - ev(best.value, speed.seconds))
        }
    }

    /**
     * The setting the app suggests. Rules, in order:
     * 1. The error must be small (within half a stop) when any setting allows it.
     * 2. Hand-held speeds first: not slower than 1 / focal length (the usual rule for 35 mm).
     * 3. Then the user's priority: f/8 for balance, small apertures for depth, fast speeds for motion.
     * 4. Ties: negative film takes the extra light; slide film takes less.
     */
    fun suggest(ev100: Double, iso: Int, body: Body, lens: Lens, kind: FilmKind, priority: Priority): Suggestion {
        val all = options(ev100, iso, body, lens)
        val handHeld = 1.0 / lens.focalMm
        fun score(s: Setting): Double {
            var p = abs(s.over) * 4
            if (s.speed.seconds > handHeld * 1.01) p += 6 + log2(s.speed.seconds / handHeld)
            p += when (priority) {
                Priority.BALANCED -> abs(log2(s.aperture.value / 8.0)) + abs(log2(s.speed.seconds * 125))
                Priority.DEPTH -> log2(lens.smallest / s.aperture.value) * 1.5
                Priority.MOTION -> log2(s.speed.seconds / body.fastest.seconds) * 1.5
            }
            if (s.aperture.half) p += 0.3
            p += if (kind == FilmKind.SLIDE) (if (s.over > 0) 0.2 else 0.0) else (if (s.over < 0) 0.2 else 0.0)
            return p
        }
        val best = all.minBy(::score)
        val warning = when {
            best.over < -0.75 -> Warning.TOO_DARK
            best.over > 0.75 -> Warning.TOO_BRIGHT
            best.speed.seconds > handHeld * 1.01 -> Warning.USE_SUPPORT
            else -> null
        }
        return Suggestion(best, all.sortedBy { it.speed.seconds }, warning)
    }

    /** "1/250", "1/2", "1 s", "2 s" */
    fun speedLabel(seconds: Double): String =
        if (seconds >= 0.95) "${round(seconds).toInt()} s" else "1/${round(1 / seconds).toInt()}"

    /** "f/8", "f/5.6", "f/12.5" */
    fun apertureLabel(n: Double): String {
        val r = round(n * 10) / 10
        return if (r == round(r)) "f/${r.toInt()}" else "f/$r"
    }

    /** One decimal: "+0.3", "-1.0", "0". */
    fun stopsLabel(stops: Double): String {
        val r = round(stops * 10) / 10
        if (abs(r) < 0.05) return "0"
        val text = (if (r > 0) "+" else "") + r.toString()
        return if ('.' in text) text else "$text.0"
    }

    fun log2(x: Double): Double = kotlin.math.log2(x)

    /** 2^stops, and √2^stops (one stop of aperture is a factor √2). */
    fun pow2(stops: Double): Double = 2.0.pow(stops)
    fun sqrt2Pow(stops: Double): Double = 2.0.pow(stops / 2)

    /** Round to 1/3 stop, as meters show. */
    fun thirds(ev: Double): Double = round(ev * 3) / 3
}

/** An aperture on the ring; [half] means "set it halfway between the two marks in [between]". */
data class Aperture(val value: Double, val half: Boolean, val between: Pair<Double, Double>? = null)

data class Setting(val speed: Speed, val aperture: Aperture, val over: Double)

enum class Warning { TOO_DARK, TOO_BRIGHT, USE_SUPPORT }

data class Suggestion(val best: Setting, val all: List<Setting>, val warning: Warning?)
