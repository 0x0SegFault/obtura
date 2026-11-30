package app.obtura

import app.obtura.camera.Dial
import app.obtura.camera.Gear
import app.obtura.exposure.Exposure
import app.obtura.exposure.FilmKind
import app.obtura.exposure.Light
import app.obtura.exposure.Priority
import app.obtura.exposure.Warning
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExposureTest {
    private val body = Gear.IIIF_RED
    private val lens = Gear.ELMAR_16

    @Test
    fun sunnySixteenIsEv15() {
        // f/16 at 1/125 (ISO 125) is the textbook sunny 16 setting.
        assertEquals(15.0, Exposure.ev(16.0, 1.0 / 125), 0.05)
        assertEquals(15, Light.SUN.ev100)
    }

    @Test
    fun phoneReadingGivesEv100() {
        // A phone at f/1.8, 1/100 s, ISO 50 sees a bright scene.
        val ev = Exposure.ev100(1.8, 1.0 / 100, 50.0)
        assertEquals(Exposure.ev(1.8, 1.0 / 100) + 1, ev, 1e-9)
    }

    @Test
    fun fasterFilmNeedsLessLight() {
        assertEquals(17.0, Exposure.evForFilm(15.0, 400), 1e-9)
    }

    @Test
    fun brightSunOn400FilmUsesAFastSpeed() {
        val s = Exposure.suggest(15.0, 400, body, lens, FilmKind.COLOR_NEGATIVE, Priority.BALANCED)
        assertTrue(abs(s.best.over) <= 0.5, "error ${s.best.over}")
        assertTrue(s.best.speed.seconds <= 1.0 / 200)
        assertNull(s.warning)
    }

    @Test
    fun overcastOn400FilmIsHandHeld() {
        val s = Exposure.suggest(Light.OVERCAST.ev100.toDouble(), 400, body, lens, FilmKind.BW_NEGATIVE, Priority.BALANCED)
        assertTrue(abs(s.best.over) <= 0.5)
        assertTrue(s.best.speed.seconds <= 1.0 / 50)
        assertEquals(Dial.FAST, s.best.speed.dial)
    }

    @Test
    fun dimRoomAsksForSupport() {
        val s = Exposure.suggest(Light.INDOOR_HOME.ev100.toDouble(), 100, body, lens, FilmKind.COLOR_NEGATIVE, Priority.BALANCED)
        assertEquals(Warning.USE_SUPPORT, s.warning)
        assertTrue(abs(s.best.over) <= 0.5)
    }

    @Test
    fun tooDarkAndTooBright() {
        assertEquals(Warning.TOO_DARK, Exposure.suggest(-1.0, 100, body, lens, FilmKind.SLIDE, Priority.BALANCED).warning)
        assertEquals(Warning.TOO_BRIGHT, Exposure.suggest(18.0, 3200, body, lens, FilmKind.SLIDE, Priority.BALANCED).warning)
    }

    @Test
    fun prioritiesMoveTheSetting() {
        val depth = Exposure.suggest(14.0, 400, body, lens, FilmKind.COLOR_NEGATIVE, Priority.DEPTH).best
        val motion = Exposure.suggest(14.0, 400, body, lens, FilmKind.COLOR_NEGATIVE, Priority.MOTION).best
        assertTrue(depth.aperture.value > motion.aperture.value)
        assertTrue(motion.speed.seconds < depth.speed.seconds)
    }

    @Test
    fun halfStopsSitBetweenMarks() {
        val stops = Exposure.apertureStops(lens)
        val half = stops.first { it.half && it.between == (5.6 to 8.0) }
        assertEquals(6.69, half.value, 0.01)
        assertEquals(lens.apertures.size * 2 - 1, stops.size)
    }

    @Test
    fun labels() {
        assertEquals("1/1000", Exposure.speedLabel(0.001))
        assertEquals("1/2", Exposure.speedLabel(0.5))
        assertEquals("1 s", Exposure.speedLabel(1.0))
        assertEquals("f/5.6", Exposure.apertureLabel(5.6))
        assertEquals("f/16", Exposure.apertureLabel(16.0))
        assertEquals("f/12.5", Exposure.apertureLabel(12.5))
        assertEquals("+0.3", Exposure.stopsLabel(0.33))
        assertEquals("-1.0", Exposure.stopsLabel(-1.0))
        assertEquals("0", Exposure.stopsLabel(0.01))
    }
}
