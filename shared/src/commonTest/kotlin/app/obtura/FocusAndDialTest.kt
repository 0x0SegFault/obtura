package app.obtura

import app.obtura.camera.DialSteps
import app.obtura.camera.Gear
import app.obtura.camera.StepKind
import app.obtura.data.AppData
import app.obtura.data.AppDataJson
import app.obtura.data.Frame
import app.obtura.data.Roll
import app.obtura.exposure.FilmKind
import app.obtura.focus.DepthOfField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FocusAndDialTest {
    @Test
    fun hyperfocalForElmarAtF8() {
        // 50^2 / (8 * 0.03) + 50 mm = 10.47 m
        assertEquals(10.47, DepthOfField.hyperfocalM(50.0, 8.0), 0.01)
    }

    @Test
    fun zoneAtThreeMetres() {
        val z = DepthOfField.zone(50.0, 8.0, 3.0)
        assertEquals(2.34, z.nearM, 0.01)
        assertEquals(4.19, z.farM!!, 0.01)
    }

    @Test
    fun focusAtHyperfocalReachesInfinity() {
        val h = DepthOfField.hyperfocalM(50.0, 11.0)
        val z = DepthOfField.zone(50.0, 11.0, h)
        assertNull(z.farM)
        assertEquals(h / 2, z.nearM, 0.05)
    }

    @Test
    fun matchesTheLeitzManualExample() {
        // IIIf instructions, page 15: 50 mm at f/11 focused at 25 ft, "all objects beyond 12 feet will be in focus".
        val foot = 0.3048
        val z = DepthOfField.zone(50.0, 11.0, 25 * foot)
        assertTrue(z.farM == null || z.farM!! > 1000.0, "far limit ${z.farM}")
        assertEquals(12.0, z.nearM / foot, 0.6)
        // Same page: at f/3.5, 25 ft gives about 20 to 40 ft (the engraved scale is rounded).
        val wide = DepthOfField.zone(50.0, 3.5, 25 * foot)
        assertEquals(20.0, wide.nearM / foot, 1.5)
        assertEquals(40.0, wide.farM!! / foot, 4.0)
    }

    @Test
    fun fastSpeedOnRedDial() {
        val speed = Gear.IIIF_RED.speeds.first { it.mark == "200" }
        val steps = DialSteps.forSpeed(Gear.IIIF_RED, speed, 1.0 / 50)
        assertEquals(listOf(StepKind.FRONT_ON_REST, StepKind.WIND, StepKind.TOP_TO), steps.map { it.kind })
        assertEquals("25", steps[0].mark)
        assertEquals("200", steps[2].mark)
    }

    @Test
    fun slowSpeedUsesTheIndex() {
        val speed = Gear.IIIF_RED.speeds.first { it.mark == "5" }
        val steps = DialSteps.forSpeed(Gear.IIIF_RED, speed, 1.0 / 50)
        assertEquals(StepKind.WIND, steps.first().kind)
        assertEquals("25-1", steps.first { it.kind == StepKind.TOP_TO }.mark)
        assertEquals("5", steps.first { it.kind == StepKind.FRONT_TO }.mark)
        assertTrue(steps.any { it.kind == StepKind.SUPPORT })
    }

    @Test
    fun speedsAreUniqueAndSorted() {
        Gear.bodies.forEach { b ->
            val s = b.speeds.map { it.seconds }
            assertEquals(s.sorted(), s, b.id)
            assertEquals(s.size, s.toSet().size, b.id)
        }
    }

    @Test
    fun dataRoundTripAndOldFiles() {
        val data = AppData(rolls = listOf(Roll("r1", "HP5", 400, FilmKind.BW_NEGATIVE, 36, "2026-11-30",
            frames = listOf(Frame(1, 1.0 / 125, 8.0, "Bridge", "2026-11-30T10:00")))))
        assertEquals(data, AppDataJson.decode(AppDataJson.encode(data)))
        val old = """{"version":1,"settings":{"iso":200,"later":true},"rolls":[],"extra":1}"""
        assertEquals(200, AppDataJson.decode(old.encodeToByteArray()).settings.iso)
        assertEquals(2, data.rolls[0].nextFrame)
    }
}
