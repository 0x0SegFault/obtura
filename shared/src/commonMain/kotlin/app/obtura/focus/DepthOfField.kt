package app.obtura.focus

/**
 * Depth of field with the thin-lens formulas. All distances in metres from the film plane.
 * The circle of confusion is 0.03 mm for 35 mm film (the value Leitz used, 1/30 mm) and 0.05 mm for 6 × 6.
 */
object DepthOfField {
    const val CIRCLE_MM = 0.03

    /** Focus here and everything from half this distance to infinity is sharp. */
    fun hyperfocalM(focalMm: Double, aperture: Double, circleMm: Double = CIRCLE_MM): Double =
        (focalMm * focalMm / (aperture * circleMm) + focalMm) / 1000.0

    /** Near and far sharp limits. [Zone.farM] is null for infinity. */
    fun zone(focalMm: Double, aperture: Double, focusM: Double, circleMm: Double = CIRCLE_MM): Zone {
        val h = hyperfocalM(focalMm, aperture, circleMm)
        val f = focalMm / 1000.0
        val s = focusM
        val near = s * (h - f) / (h + s - 2 * f)
        val far = if (s >= h) null else s * (h - f) / (h - s)
        return Zone(near, far)
    }
}

data class Zone(val nearM: Double, val farM: Double?)
