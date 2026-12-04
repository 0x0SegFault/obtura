package app.obtura.data

import app.obtura.camera.Body
import app.obtura.camera.Lens
import app.obtura.exposure.Exposure
import kotlin.math.abs
import kotlin.math.round

/** Advice after the user rated the developed photos of a roll. */
data class Advice(
    /** Change for the meter correction in Settings, in stops (positive = more light), or null. */
    val meterChange: Double?,
    val tips: List<Tip>,
    val rated: Int,
    val good: Int,
)

enum class Tip {
    /** Most photos metered with the phone were too dark: add a meter correction. */
    METER_MORE_LIGHT,
    METER_LESS_LIGHT,
    /** Sunny 16 photos too dark or too light: choose the next darker or brighter light. */
    SUNNY_DARKER,
    SUNNY_BRIGHTER,
    /** Blur at speeds slower than twice the focal length: use a faster speed or a support. */
    SLOW_SPEED,
    /** Blur at fast speeds: hold still, press the release gently. */
    HOLD_STILL,
    /** Out of focus at wide apertures: focus with care or close the aperture. */
    FOCUS_WIDE,
    /** Out of focus at small apertures too: check the rangefinder and the distance. */
    FOCUS_CHECK,
    /** Most photos too dark (or too light), whatever the light source: one stop more (or less) next time. */
    MORE_LIGHT,
    LESS_LIGHT,
    ALL_GOOD,
    /** Some photos have problems, but no clear pattern: look at the change shown for each photo. */
    NO_PATTERN,
}

/** One frame's change for next time: same light, one stop more (or less). */
data class Fix(val seconds: Double, val aperture: Double)

object Review {
    /** The roll that waits for a review: finished, not reviewed, with frames. */
    fun pending(rolls: List<Roll>): Roll? = rolls.firstOrNull { it.finished && !it.reviewed && it.frames.isNotEmpty() }

    fun advise(frames: List<Frame>, focalMm: Double): Advice {
        val rated = frames.filter { it.result != null && !it.intended }
        val tips = mutableListOf<Tip>()
        var change: Double? = null

        val metered = rated.filter { it.source == LightSource.METER && it.result in EXPOSURE }
        if (metered.size >= 2) {
            val dark = metered.count { it.result == Result.TOO_DARK }.toDouble() / metered.size
            val light = metered.count { it.result == Result.TOO_LIGHT }.toDouble() / metered.size
            change = when {
                dark >= 0.75 -> 2.0 / 3
                dark >= 0.5 -> 1.0 / 3
                light >= 0.75 -> -2.0 / 3
                light >= 0.5 -> -1.0 / 3
                else -> null
            }
            if (change != null) tips += if (change > 0) Tip.METER_MORE_LIGHT else Tip.METER_LESS_LIGHT
        }
        val sunny = rated.filter { it.source == LightSource.SUNNY && it.result in EXPOSURE }
        if (sunny.isNotEmpty()) {
            if (sunny.count { it.result == Result.TOO_DARK } * 2 > sunny.size) tips += Tip.SUNNY_DARKER
            if (sunny.count { it.result == Result.TOO_LIGHT } * 2 > sunny.size) tips += Tip.SUNNY_BRIGHTER
        }
        val exposure = rated.filter { it.result in EXPOSURE }
        if (exposure.isNotEmpty() && Tip.METER_MORE_LIGHT !in tips && Tip.SUNNY_DARKER !in tips &&
            exposure.count { it.result == Result.TOO_DARK } * 2 > exposure.size) tips += Tip.MORE_LIGHT
        if (exposure.isNotEmpty() && Tip.METER_LESS_LIGHT !in tips && Tip.SUNNY_BRIGHTER !in tips &&
            exposure.count { it.result == Result.TOO_LIGHT } * 2 > exposure.size) tips += Tip.LESS_LIGHT
        val blurry = rated.filter { it.result == Result.BLURRY }
        if (blurry.isNotEmpty()) {
            tips += if (blurry.any { (it.seconds ?: 0.0) > 1.0 / (2 * focalMm) }) Tip.SLOW_SPEED else Tip.HOLD_STILL
        }
        val unsharp = rated.filter { it.result == Result.OUT_OF_FOCUS }
        if (unsharp.isNotEmpty()) {
            tips += if (unsharp.all { (it.aperture ?: 99.0) <= 5.6 }) Tip.FOCUS_WIDE else Tip.FOCUS_CHECK
        }
        val good = rated.count { it.result == Result.GOOD }
        if (rated.isNotEmpty() && tips.isEmpty()) tips += if (good * 4 >= rated.size * 3) Tip.ALL_GOOD else Tip.NO_PATTERN
        return Advice(change, tips.distinct(), rated.size, good)
    }

    /**
     * Next time, for a frame that was too dark (+1 stop) or too light (−1 stop): keep the speed and
     * change the aperture when the lens allows it, else change the speed. Null when no setting exists.
     */
    fun fix(frame: Frame, body: Body, lens: Lens): Fix? {
        val sec = frame.seconds ?: return null
        val ap = frame.aperture ?: return null
        val stops = when (frame.result) { Result.TOO_DARK -> 1.0; Result.TOO_LIGHT -> -1.0; else -> return null }
        // More light: open the aperture (smaller number) by one stop, or use a slower speed.
        val targetAp = ap / Exposure.sqrt2Pow(stops)
        lens.apertures.firstOrNull { abs(Exposure.log2(it / targetAp)) < 0.2 }?.let { return Fix(sec, it) }
        val targetSec = sec * Exposure.pow2(stops)
        body.speeds.firstOrNull { abs(Exposure.log2(it.seconds / targetSec)) < 0.35 }?.let { return Fix(it.seconds, ap) }
        return null
    }

    /** Meter correction rounded to thirds and kept within ±2 stops. */
    fun applyChange(current: Double, change: Double): Double = (round((current + change) * 3) / 3).coerceIn(-2.0, 2.0)

    private val EXPOSURE = setOf(Result.GOOD, Result.TOO_DARK, Result.TOO_LIGHT)
}
