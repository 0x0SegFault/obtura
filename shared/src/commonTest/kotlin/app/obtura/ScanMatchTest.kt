package app.obtura

import app.obtura.data.ScanFlag
import app.obtura.scan.Grid
import app.obtura.scan.ScanMatch
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScanMatchTest {
    /** A random "scene" of blocks, so different seeds give different pictures. */
    private fun scene(seed: Int, w: Int = 48, h: Int = 32): Grid {
        val r = Random(seed)
        val blocks = FloatArray(6 * 4) { r.nextFloat() * 255 }
        return Grid(w, h, FloatArray(w * h) { i -> blocks[(i % w) * 6 / w + ((i / w) * 4 / h) * 6] })
    }

    /** The same scene as a lab scan: other size, brighter, a bit of noise. */
    private fun scanOf(g: Grid, seed: Int): Grid {
        val r = Random(seed)
        val w = g.w * 2; val h = g.h * 2
        return Grid(w, h, FloatArray(w * h) { i ->
            (g[(i % w) / 2, (i / w) / 2] * 0.8f + 30 + r.nextFloat() * 10).coerceIn(0f, 255f)
        })
    }

    private val frames = (1..6).map { scene(it) }
    private val samples = frames.map(ScanMatch::signature)

    @Test
    fun sameOrderPairsEachScanWithItsFrame() {
        val scans = frames.mapIndexed { k, g -> ScanMatch.signature(scanOf(g, k)) }
        val m = ScanMatch.match(samples, scans)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), m.frameForScan)
        assertFalse(m.reversed)
        assertTrue(m.doubtful.isEmpty())
    }

    @Test
    fun reverseOrderIsFound() {
        val scans = frames.reversed().mapIndexed { k, g -> ScanMatch.signature(scanOf(g, k)) }
        val m = ScanMatch.match(samples, scans)
        assertTrue(m.reversed)
        assertEquals(listOf(5, 4, 3, 2, 1, 0), m.frameForScan)
    }

    @Test
    fun extraScanAndMissingScanAreLeftAlone() {
        // The lab added a frame 0 and did not scan frame 3 (index 2).
        val scanGrids = listOf(scene(99)) + frames.filterIndexed { k, _ -> k != 2 }
        val scans = scanGrids.mapIndexed { k, g -> ScanMatch.signature(scanOf(g, k)) }
        val m = ScanMatch.match(samples, scans)
        assertEquals(listOf(null, 0, 1, 3, 4, 5), m.frameForScan)
    }

    @Test
    fun withoutSamplePhotosTheOrderDecides() {
        val scans = frames.mapIndexed { k, g -> ScanMatch.signature(scanOf(g, k)) }
        val m = ScanMatch.match(List(6) { null }, scans)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), m.frameForScan)
        // More scans than notes: the scans left without a note are at the end.
        val more = ScanMatch.match(List(4) { null }, scans)
        assertEquals(listOf(0, 1, 2, 3, null, null), more.frameForScan)
    }

    @Test
    fun aWrongNoteIsDoubtful() {
        // Frame 2's sample shows another scene than its scan.
        val wrong = samples.toMutableList().also { it[1] = ScanMatch.signature(scene(77)) }
        val scans = frames.mapIndexed { k, g -> ScanMatch.signature(scanOf(g, k)) }
        val m = ScanMatch.match(wrong, scans)
        assertEquals(1, m.frameForScan[1])
        assertEquals(setOf(1), m.doubtful)
    }

    @Test
    fun turnedScanStillMatches() {
        val g = scanOf(frames[0], 1)
        val turned = Grid(g.h, g.w, FloatArray(g.w * g.h) { i -> val x = i % g.h; val y = i / g.h; g[y, g.h - 1 - x] })
        assertTrue(ScanMatch.similarity(samples[0], ScanMatch.signature(turned)) > 0.8)
    }

    @Test
    fun flagsDarkLightAndSoft() {
        val sharp = frames.take(4)
        val soft = sharp[0].let { g ->
            // Box blur, three times.
            var v = g.v
            repeat(3) {
                v = FloatArray(v.size) { i ->
                    val x = i % g.w; val y = i / g.w; var s = 0f; var n = 0
                    for (dy in -2..2) for (dx in -2..2) {
                        val xx = x + dx; val yy = y + dy
                        if (xx in 0 until g.w && yy in 0 until g.h) { s += v[yy * g.w + xx]; n++ }
                    }
                    s / n
                }
            }
            Grid(g.w, g.h, v)
        }
        val dark = Grid(48, 32, FloatArray(48 * 32) { if (it % 7 == 0) 60f else 20f })
        val light = Grid(48, 32, FloatArray(48 * 32) { if (it % 7 == 0) 200f else 240f })
        val f = ScanMatch.flags(sharp + soft + dark + light)
        assertTrue(f.take(4).all { ScanFlag.SOFT !in it })
        assertTrue(ScanFlag.SOFT in f[4])
        assertTrue(ScanFlag.VERY_DARK in f[5])
        assertTrue(ScanFlag.VERY_LIGHT in f[6])
    }
}
