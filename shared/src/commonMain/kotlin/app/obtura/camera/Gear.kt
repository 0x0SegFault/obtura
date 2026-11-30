package app.obtura.camera

import kotlinx.serialization.Serializable

/** Where a shutter speed is set on a Leica screw-mount body. */
enum class Dial { FAST, SLOW }

/** One shutter speed. [seconds] is the exposure time; [mark] is the figure engraved on the dial. */
@Serializable
data class Speed(val seconds: Double, val mark: String, val dial: Dial)

/**
 * A camera body with two shutter dials.
 *
 * Fast speeds are set on the top dial while the front dial rests on [slowRest].
 * Slow speeds are set on the front dial while the top dial is on [slowIndex].
 */
@Serializable
data class Body(
    val id: String,
    val name: String,
    val speeds: List<Speed>,
    /** Top-dial mark that hands over to the front dial ("25-1"). */
    val slowIndex: String,
    /** Front-dial mark to use with all fast speeds ("25"). */
    val slowRest: String,
    /** Fastest speed for electronic flash, in seconds. */
    val flashSync: Double,
    /** Synchro-dial number for electronic flash at [flashSync]. */
    val flashDial: String,
    /** True when the speed list comes from the original manual; false when the user must compare it with the dials. */
    val checked: Boolean,
) {
    val fastest: Speed get() = speeds.minBy { it.seconds }
    val slowest: Speed get() = speeds.maxBy { it.seconds }
}

/** A lens with its marked apertures, from widest to smallest. */
@Serializable
data class Lens(
    val id: String,
    val name: String,
    val focalMm: Double,
    val apertures: List<Double>,
    val minFocusM: Double,
    /** The lens slides into the body: pull it out and lock it before you shoot. */
    val collapsible: Boolean,
) {
    val widest: Double get() = apertures.first()
    val smallest: Double get() = apertures.last()
}

object Gear {
    private fun fast(den: Int, mark: String = den.toString()) = Speed(1.0 / den, mark, Dial.FAST)
    private fun slow(seconds: Double, mark: String) = Speed(seconds, mark, Dial.SLOW)

    /**
     * Leica IIIf "red dial" (about 1952-57). Speeds and the 25-1 rule come from the original
     * Leitz instructions for the IIIf (pages 6-8). Flash: 1/50 with the synchro dial on 20.
     */
    val IIIF_RED = Body(
        id = "iiif_red",
        name = "Leica IIIf (red dial)",
        speeds = listOf(
            fast(1000), fast(500), fast(200), fast(100), fast(75), fast(50), fast(25, "25-1"),
            slow(1.0 / 15, "15"), slow(1.0 / 10, "10"), slow(1.0 / 5, "5"), slow(1.0 / 2, "2"), slow(1.0, "1"),
        ),
        slowIndex = "25-1",
        slowRest = "25",
        flashSync = 1.0 / 50,
        flashDial = "20",
        checked = true,
    )

    /**
     * Leica IIIf "black dial" (about 1950-52): older, non-geometric speeds.
     * The fast speeds and 1/30 flash are confirmed by several sources; the slow-dial figures are not,
     * so the app asks the user to compare them with the camera.
     */
    val IIIF_BLACK = Body(
        id = "iiif_black",
        name = "Leica IIIf (black dial)",
        speeds = listOf(
            fast(1000), fast(500), fast(200), fast(100), fast(60), fast(40), fast(30, "30-1"),
            slow(1.0 / 15, "15"), slow(1.0 / 8, "8"), slow(1.0 / 4, "4"), slow(1.0 / 2, "2"), slow(1.0, "1"),
        ),
        slowIndex = "30-1",
        slowRest = "30",
        flashSync = 1.0 / 30,
        flashDial = "2",
        checked = false,
    )

    val bodies = listOf(IIIF_RED, IIIF_BLACK)

    /** Elmar 5 cm f/3.5, international aperture scale (from about 1946). Closest focus 1 m (3.5 ft). */
    val ELMAR_16 = Lens("elmar_16", "Elmar 50 mm f/3.5 (to f/16)", 50.0, listOf(3.5, 4.0, 5.6, 8.0, 11.0, 16.0), 1.0, true)
    val ELMAR_22 = Lens("elmar_22", "Elmar 50 mm f/3.5 (to f/22)", 50.0, listOf(3.5, 4.0, 5.6, 8.0, 11.0, 16.0, 22.0), 1.0, true)

    /** Older European scale (before about 1946). */
    val ELMAR_OLD = Lens("elmar_old", "Elmar 50 mm f/3.5 (old scale, to f/18)", 50.0, listOf(3.5, 4.5, 6.3, 9.0, 12.5, 18.0), 1.0, true)

    val lenses = listOf(ELMAR_16, ELMAR_22, ELMAR_OLD)

    fun body(id: String): Body = bodies.firstOrNull { it.id == id } ?: IIIF_RED
    fun lens(id: String): Lens = lenses.firstOrNull { it.id == id } ?: ELMAR_16
}
