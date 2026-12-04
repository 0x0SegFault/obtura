package app.obtura

import app.obtura.camera.Gear
import app.obtura.data.Frame
import app.obtura.data.LightSource
import app.obtura.data.Result
import app.obtura.data.Review
import app.obtura.data.Roll
import app.obtura.data.Tip
import app.obtura.exposure.FilmKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewTest {
    private fun f(n: Int, r: Result?, s: Double = 1.0 / 125, a: Double = 8.0, src: LightSource = LightSource.METER) =
        Frame(n, s, a, source = src, result = r)

    @Test
    fun mostlyDarkMeterPhotosAskForMoreLight() {
        val a = Review.advise(listOf(f(1, Result.TOO_DARK), f(2, Result.TOO_DARK), f(3, Result.TOO_DARK), f(4, Result.GOOD)), 50.0)
        assertEquals(2.0 / 3, a.meterChange!!, 1e-9)
        assertTrue(Tip.METER_MORE_LIGHT in a.tips)
    }

    @Test
    fun halfLightPhotosAskForAThirdLess() {
        val a = Review.advise(listOf(f(1, Result.TOO_LIGHT), f(2, Result.GOOD)), 50.0)
        assertEquals(-1.0 / 3, a.meterChange!!, 1e-9)
    }

    @Test
    fun goodRollNeedsNoChange() {
        val a = Review.advise(listOf(f(1, Result.GOOD), f(2, Result.GOOD), f(3, Result.GOOD), f(4, null)), 50.0)
        assertNull(a.meterChange)
        assertEquals(listOf(Tip.ALL_GOOD), a.tips)
        assertEquals(3, a.rated)
    }

    @Test
    fun sunnyAndBlurAndFocusTips() {
        val a = Review.advise(listOf(
            f(1, Result.TOO_DARK, src = LightSource.SUNNY),
            f(2, Result.BLURRY, s = 1.0 / 15),
            f(3, Result.OUT_OF_FOCUS, a = 3.5),
        ), 50.0)
        assertTrue(Tip.SUNNY_DARKER in a.tips)
        assertTrue(Tip.SLOW_SPEED in a.tips)
        assertTrue(Tip.FOCUS_WIDE in a.tips)
        assertNull(a.meterChange, "Sunny 16 frames do not change the phone meter")
    }

    @Test
    fun handSetPhotosTooDarkGetAGeneralTip() {
        val a = Review.advise(listOf(f(1, Result.TOO_DARK, src = LightSource.MANUAL), f(2, Result.TOO_DARK, src = LightSource.MANUAL),
            f(3, Result.GOOD, src = LightSource.MANUAL)), 50.0)
        assertEquals(listOf(Tip.MORE_LIGHT), a.tips)
        assertNull(a.meterChange)
    }

    @Test
    fun blurAtFastSpeedMeansHoldStill() {
        assertEquals(listOf(Tip.HOLD_STILL), Review.advise(listOf(f(1, Result.BLURRY, s = 1.0 / 500)), 50.0).tips)
    }

    @Test
    fun fixOpensTheApertureOrSlowsTheSpeed() {
        val body = Gear.IIIF_RED
        val lens = Gear.ELMAR_16
        assertEquals(5.6, Review.fix(f(1, Result.TOO_DARK, a = 8.0), body, lens)!!.aperture, 1e-9)
        assertEquals(11.0, Review.fix(f(1, Result.TOO_LIGHT, a = 8.0), body, lens)!!.aperture, 1e-9)
        // Already wide open at f/3.5: use a slower speed (1/100 -> 1/50).
        val slower = Review.fix(f(1, Result.TOO_DARK, s = 1.0 / 100, a = 3.5), body, lens)!!
        assertEquals(1.0 / 50, slower.seconds, 1e-9)
        assertNull(Review.fix(f(1, Result.GOOD), body, lens))
    }

    @Test
    fun pendingRollAndCorrectionLimits() {
        val done = Roll("a", "HP5", 400, FilmKind.BW_NEGATIVE, loadedOn = "2026-11-01", finished = true, frames = listOf(f(1, null)))
        assertEquals("a", Review.pending(listOf(done))!!.id)
        assertNull(Review.pending(listOf(done.copy(reviewed = true))))
        assertNull(Review.pending(listOf(done.copy(finished = false))))
        assertEquals(2.0, Review.applyChange(1.8, 2.0 / 3), 1e-9)
        assertEquals(1.0 / 3, Review.applyChange(0.0, 1.0 / 3), 1e-9)
    }

    @Test
    fun onPurposePhotosAreLeftOutOfTheAdvice() {
        // Three wanted dark (night mood) photos and one good one: no "more light" advice.
        val frames = (1..3).map { f(it, Result.TOO_DARK).copy(intended = true) } + f(4, Result.GOOD)
        val a = Review.advise(frames, 50.0)
        assertEquals(1, a.rated)
        assertEquals(null, a.meterChange)
    }

    @Test
    fun halfDarkWithoutPatternPointsToEachPhoto() {
        val frames = listOf(f(1, Result.GOOD), f(2, Result.TOO_DARK, src = LightSource.MANUAL),
            f(3, Result.TOO_DARK, src = LightSource.MANUAL), f(4, Result.GOOD, src = LightSource.MANUAL))
        assertEquals(listOf(Tip.NO_PATTERN), Review.advise(frames, 50.0).tips)
    }
}
