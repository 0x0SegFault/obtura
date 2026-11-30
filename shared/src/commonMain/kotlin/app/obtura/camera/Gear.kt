package app.obtura.camera

import kotlinx.serialization.Serializable

/**
 * Where a shutter speed is set. Most cameras have one dial ([FAST]).
 * Leica screw-mount bodies set slow speeds on a second, front dial ([SLOW]).
 */
enum class Dial { FAST, SLOW }

/** Film format. The circle of confusion sets the depth of field (0.03 mm for 35 mm, 0.05 mm for 6 × 6). */
enum class Format(val circleMm: Double) { FILM_35(0.03), MEDIUM_6X6(0.05) }

/** Which guide the app shows: the full IIIf guide with the 3D model, or general advice for any camera. */
enum class Guide { LEICA_IIIF, GENERAL }

/** One shutter speed. [seconds] is the exposure time; [mark] is the figure on the dial. */
@Serializable
data class Speed(val seconds: Double, val mark: String, val dial: Dial = Dial.FAST)

@Serializable
data class Body(
    val id: String,
    val name: String,
    val speeds: List<Speed>,
    /** Two-dial bodies: top-dial mark that hands over to the front dial ("25-1"). */
    val slowIndex: String = "",
    /** Two-dial bodies: front-dial mark to use with all fast speeds ("25"). */
    val slowRest: String = "",
    /** Fastest speed for electronic flash, in seconds, if known. */
    val flashSync: Double? = null,
    /** Synchro-dial number for electronic flash, if the camera has one. */
    val flashDial: String = "",
    /** True when the speeds come from the original manual. Otherwise the user must compare them with the camera. */
    val checked: Boolean = false,
    val format: Format = Format.FILM_35,
    val guide: Guide = Guide.GENERAL,
    /** Lenses usually sold with this camera (ids in [Gear.lenses]). */
    val lensIds: List<String> = emptyList(),
    /** Made by the user on this phone. */
    val custom: Boolean = false,
) {
    val fastest: Speed get() = speeds.minBy { it.seconds }
    val slowest: Speed get() = speeds.maxBy { it.seconds }
    val twoDials: Boolean get() = speeds.any { it.dial == Dial.SLOW }
}

/** A lens with its marked apertures, from widest to smallest. */
@Serializable
data class Lens(
    val id: String,
    val name: String,
    val focalMm: Double,
    val apertures: List<Double>,
    val minFocusM: Double = 1.0,
    /** The lens slides into the body: pull it out and lock it before you shoot. */
    val collapsible: Boolean = false,
    val custom: Boolean = false,
) {
    val widest: Double get() = apertures.first()
    val smallest: Double get() = apertures.last()
}

/** The built-in catalogue. Sources: docs/SOURCES.md. */
object Gear {
    private fun fast(den: Int, mark: String = den.toString()) = Speed(1.0 / den, mark, Dial.FAST)
    private fun slow(seconds: Double, mark: String) = Speed(seconds, mark, Dial.SLOW)

    /** Full-second marks shown on most dials ("1", "2"). */
    private fun secs(vararg s: Int) = s.map { Speed(it.toDouble(), it.toString()) }

    /** One-dial speeds from 1/denominators, slowest first. */
    private fun dial(vararg den: Int) = den.map { fast(it) }

    /** Marked full stops on most lenses. */
    val FULL_STOPS = listOf(1.0, 1.4, 2.0, 2.8, 4.0, 5.6, 8.0, 11.0, 16.0, 22.0, 32.0, 45.0, 64.0)

    /** The widest aperture, then the full stops down to [smallest]. */
    fun apertures(widest: Double, smallest: Double): List<Double> =
        listOf(widest) + FULL_STOPS.filter { it > widest * 1.15 && it <= smallest * 1.01 }

    /** The usual speed marks, for a new camera: 8 s to 1/8000. */
    val SPEED_CHOICES: List<Speed> = secs(8, 4, 2, 1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000, 2000, 4000, 8000)

    // ---- Leica screw mount ----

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
        guide = Guide.LEICA_IIIF,
        lensIds = listOf("elmar_16", "elmar_22", "elmar_old"),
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
        guide = Guide.LEICA_IIIF,
        lensIds = listOf("elmar_16", "elmar_22", "elmar_old"),
    )

    /** Elmar 5 cm f/3.5, international aperture scale (from about 1946). Closest focus 1 m (3.5 ft). */
    val ELMAR_16 = Lens("elmar_16", "Elmar 50 mm f/3.5 (to f/16)", 50.0, listOf(3.5, 4.0, 5.6, 8.0, 11.0, 16.0), 1.0, true)
    val ELMAR_22 = Lens("elmar_22", "Elmar 50 mm f/3.5 (to f/22)", 50.0, listOf(3.5, 4.0, 5.6, 8.0, 11.0, 16.0, 22.0), 1.0, true)

    /** Older European scale (before about 1946). */
    val ELMAR_OLD = Lens("elmar_old", "Elmar 50 mm f/3.5 (old scale, to f/18)", 50.0, listOf(3.5, 4.5, 6.3, 9.0, 12.5, 18.0), 1.0, true)

    private fun lens(id: String, name: String, focal: Double, widest: Double, smallest: Double, minFocus: Double = 0.45) =
        Lens(id, name, focal, apertures(widest, smallest), minFocus)

    val lenses: List<Lens> = listOf(
        ELMAR_16, ELMAR_22, ELMAR_OLD,
        lens("std_50_2", "50 mm f/2 (to f/16)", 50.0, 2.0, 16.0),
        lens("std_50_18", "50 mm f/1.8 (to f/22)", 50.0, 1.8, 22.0),
        lens("std_50_14", "50 mm f/1.4 (to f/16)", 50.0, 1.4, 16.0),
        lens("std_35_28", "35 mm f/2.8 (to f/22)", 35.0, 2.8, 22.0, 0.3),
        lens("std_135_35", "135 mm f/3.5 (to f/22)", 135.0, 3.5, 22.0, 1.5),
        lens("summicron_50", "Summicron 50 mm f/2", 50.0, 2.0, 16.0, 0.7),
        lens("summicron_35", "Summicron 35 mm f/2", 35.0, 2.0, 16.0, 0.7),
        lens("pentax_m_50_2", "SMC Pentax-M 50 mm f/2", 50.0, 2.0, 22.0),
        lens("canon_fd_50_18", "Canon FD 50 mm f/1.8", 50.0, 1.8, 22.0, 0.6),
        lens("nikkor_50_18", "Nikkor 50 mm f/1.8", 50.0, 1.8, 22.0),
        lens("nikkor_s_50_14", "Nikkor-S 50 mm f/1.4", 50.0, 1.4, 16.0, 0.6),
        lens("zuiko_50_18", "Zuiko 50 mm f/1.8", 50.0, 1.8, 16.0),
        lens("rokkor_50_17", "Rokkor 50 mm f/1.7", 50.0, 1.7, 16.0),
        lens("helios_44_2", "Helios-44-2 58 mm f/2", 58.0, 2.0, 16.0, 0.5),
        lens("industar_26m", "Industar-26M 50 mm f/2.8", 50.0, 2.8, 22.0, 1.0),
        lens("jupiter_8", "Jupiter-8 50 mm f/2", 50.0, 2.0, 22.0, 0.9),
        lens("canonet_40", "Canon 40 mm f/1.7 (Canonet)", 40.0, 1.7, 16.0, 0.8),
        lens("rollei_tessar_40", "Tessar 40 mm f/3.5 (Rollei 35)", 40.0, 3.5, 22.0, 0.9),
        lens("yashinon_80", "Yashinon 80 mm f/3.5 (Yashica Mat)", 80.0, 3.5, 32.0, 1.0),
        lens("planar_80", "Planar 80 mm f/2.8", 80.0, 2.8, 22.0, 0.9),
    )

    private val any35 = listOf("std_50_2", "std_50_18", "std_50_14", "std_35_28", "std_135_35")

    private fun body(
        id: String, name: String, speeds: List<Speed>, flash: Int? = null, lenses: List<String> = any35,
        format: Format = Format.FILM_35,
    ) = Body(id, name, speeds.sortedBy { it.seconds }, flashSync = flash?.let { 1.0 / it }, format = format, lensIds = lenses)

    val bodies: List<Body> = listOf(
        IIIF_RED,
        IIIF_BLACK,
        body("any_1000", "No camera model: 1 s to 1/1000", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000)),
        body("any_500", "No camera model: 1 s to 1/500", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500)),
        body("leica_m3", "Leica M3 (geometric speeds)", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 50,
            listOf("summicron_50", "summicron_35") + any35),
        body("leica_m6", "Leica M6", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 50,
            listOf("summicron_50", "summicron_35") + any35),
        body("pentax_k1000", "Pentax K1000", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 60,
            listOf("pentax_m_50_2") + any35),
        body("canon_ae1", "Canon AE-1 / AE-1 Program", secs(2, 1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 60,
            listOf("canon_fd_50_18") + any35),
        body("nikon_fm2n", "Nikon FM2n", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000, 2000, 4000), 250,
            listOf("nikkor_50_18") + any35),
        body("nikon_f", "Nikon F", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 60,
            listOf("nikkor_s_50_14") + any35),
        body("olympus_om1", "Olympus OM-1", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 60,
            listOf("zuiko_50_18") + any35),
        body("minolta_srt101", "Minolta SR-T 101", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500, 1000), 60,
            listOf("rokkor_50_17") + any35),
        body("zenit_e", "Zenit-E", dial(30, 60, 125, 250, 500), 30, listOf("helios_44_2") + any35),
        body("fed_2", "FED-2 (1/25 to 1/500)", dial(25, 50, 100, 250, 500), null, listOf("industar_26m", "jupiter_8")),
        body("fed_2d", "FED-2 (1/30 to 1/500)", dial(30, 60, 125, 250, 500), null, listOf("industar_26m", "jupiter_8")),
        body("kiev_4", "Kiev 4", dial(2, 5, 10, 25, 50, 125, 250, 500, 1000), 25, listOf("jupiter_8")),
        body("canonet_giii", "Canon Canonet QL17 GIII", dial(4, 8, 15, 30, 60, 125, 250, 500), 500, listOf("canonet_40")),
        body("rollei_35", "Rollei 35", dial(2, 4, 8, 15, 30, 60, 125, 250, 500), null, listOf("rollei_tessar_40")),
        body("yashica_mat_124g", "Yashica Mat-124G (6 × 6)", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500), 500,
            listOf("yashinon_80"), Format.MEDIUM_6X6),
        body("hasselblad_500cm", "Hasselblad 500C/M (6 × 6)", secs(1) + dial(2, 4, 8, 15, 30, 60, 125, 250, 500), 500,
            listOf("planar_80"), Format.MEDIUM_6X6),
    )

    /** A body by id: built-in first, then the user's own. Unknown ids fall back to the IIIf. */
    fun findBody(id: String, own: List<Body> = emptyList()): Body =
        bodies.firstOrNull { it.id == id } ?: own.firstOrNull { it.id == id } ?: IIIF_RED

    fun findLens(id: String, own: List<Lens> = emptyList()): Lens =
        lenses.firstOrNull { it.id == id } ?: own.firstOrNull { it.id == id } ?: ELMAR_16

    /** Lenses to offer for a body: its usual lenses first, then the user's own, then the rest. */
    fun lensesFor(body: Body, own: List<Lens> = emptyList()): List<Lens> {
        val all = lenses + own
        val first = body.lensIds.mapNotNull { id -> all.firstOrNull { it.id == id } }
        return (first + own + all).distinctBy { it.id }
    }

    // Older call sites (IIIf only).
    fun body(id: String): Body = findBody(id)
    fun lens(id: String): Lens = findLens(id)
}
