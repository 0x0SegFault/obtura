package app.obtura.scan

import app.obtura.data.ScanFlag
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A picture reduced to a small grid of grey values (0 to 255), row by row. */
class Grid(val w: Int, val h: Int, val v: FloatArray) {
    init { require(v.size == w * h && w > 0 && h > 0) }
    operator fun get(x: Int, y: Int) = v[y * w + x]
}

/** A 16 × 16 grey thumbnail with mean 0 and spread 1: it compares pictures, whatever their brightness and contrast. */
class Signature internal constructor(internal val v: FloatArray)

/** Settings found by [ScanMatch.match]: the frame for each scan, in the order the scans were given. */
data class Match(
    /** For each scan: the index of its frame in the frame list, or null (a scan with no note). */
    val frameForScan: List<Int?>,
    /** The scans were in the reverse order of the frames. */
    val reversed: Boolean,
    /** Scans whose picture does not look like the sample photo of their frame. */
    val doubtful: Set<Int>,
)

/**
 * Pairs the scans of a developed roll with the noted frames.
 *
 * Lab scans and notes do not always agree: a frame was not noted, the lab did not scan a blank frame,
 * added frame 0, or gave the files in the reverse order. Obtura aligns the two lists in order (with gaps,
 * like a text diff) and, where a frame has a sample photo, compares it with the scan. It tries both orders
 * and keeps the better one. The user can correct every pair.
 */
object ScanMatch {
    private const val SIDE = 16
    private const val PRIOR = 0.25      // score of a pair when the frame has no sample photo
    private const val GAP = -0.45       // score of a scan or a frame left alone
    private const val DOUBT = 0.35      // below this similarity, a pair is doubtful

    fun signature(g: Grid): Signature {
        // Centre square, averaged down to 16 × 16.
        val side = min(g.w, g.h)
        val x0 = (g.w - side) / 2
        val y0 = (g.h - side) / 2
        val out = FloatArray(SIDE * SIDE)
        for (j in 0 until SIDE) for (i in 0 until SIDE) {
            val xa = x0 + i * side / SIDE; val xb = max(xa + 1, x0 + (i + 1) * side / SIDE)
            val ya = y0 + j * side / SIDE; val yb = max(ya + 1, y0 + (j + 1) * side / SIDE)
            var sum = 0f
            for (y in ya until yb) for (x in xa until xb) sum += g[x, y]
            out[j * SIDE + i] = sum / ((xb - xa) * (yb - ya))
        }
        return Signature(normalise(out))
    }

    private fun normalise(a: FloatArray): FloatArray {
        val mean = a.average().toFloat()
        val sd = sqrt(a.fold(0f) { s, x -> s + (x - mean) * (x - mean) } / a.size).coerceAtLeast(1f)
        return FloatArray(a.size) { (a[it] - mean) / sd }
    }

    /** −1 to 1. Tries the picture turned and mirrored (scans can be turned, negatives scanned the wrong side up). */
    fun similarity(a: Signature, b: Signature): Double {
        var best = -1.0
        for (t in 0 until 8) {
            var dot = 0.0
            for (y in 0 until SIDE) for (x in 0 until SIDE) {
                val (u, w) = transform(t, x, y)
                dot += a.v[y * SIDE + x] * b.v[w * SIDE + u]
            }
            best = max(best, dot / (SIDE * SIDE))
        }
        return best
    }

    private fun transform(t: Int, x: Int, y: Int): Pair<Int, Int> {
        val n = SIDE - 1
        val (u, v) = when (t % 4) { 0 -> x to y; 1 -> n - y to x; 2 -> n - x to n - y; else -> y to n - x }
        return if (t >= 4) (n - u) to v else u to v
    }

    fun match(frames: List<Signature?>, scans: List<Signature>): Match {
        val forward = align(frames, scans)
        val backward = align(frames, scans.reversed())
        // The reverse order wins only when the pictures clearly say so.
        return if (backward.first > forward.first + 0.5) {
            val m = scans.size
            val pairs = List(m) { backward.second[m - 1 - it] }
            Match(pairs, reversed = true, doubtful = doubtful(frames, scans, pairs))
        } else {
            Match(forward.second, reversed = false, doubtful = doubtful(frames, scans, forward.second))
        }
    }

    private fun score(f: Signature?, s: Signature) = if (f == null) PRIOR else (similarity(f, s) - 0.3) * 2

    /** Needleman–Wunsch alignment. Returns the total score and the frame index for each scan. */
    private fun align(frames: List<Signature?>, scans: List<Signature>): Pair<Double, List<Int?>> {
        val n = frames.size
        val m = scans.size
        val sc = Array(n) { i -> DoubleArray(m) { j -> score(frames[i], scans[j]) } }
        val d = Array(n + 1) { DoubleArray(m + 1) }
        for (i in 1..n) d[i][0] = i * GAP
        for (j in 1..m) d[0][j] = j * GAP
        for (i in 1..n) for (j in 1..m) {
            d[i][j] = maxOf(d[i - 1][j - 1] + sc[i - 1][j - 1], d[i - 1][j] + GAP, d[i][j - 1] + GAP)
        }
        val pairs = MutableList<Int?>(m) { null }
        var i = n
        var j = m
        // Trace back from the end. On a tie, leave the item alone first: unpaired items then go to the end of the roll.
        while (i > 0 && j > 0) {
            when {
                same(d[i][j], d[i][j - 1] + GAP) -> j--
                same(d[i][j], d[i - 1][j] + GAP) -> i--
                else -> { pairs[j - 1] = i - 1; i--; j-- }
            }
        }
        return d[n][m] to pairs
    }

    private fun same(a: Double, b: Double) = abs(a - b) < 1e-9

    private fun doubtful(frames: List<Signature?>, scans: List<Signature>, pairs: List<Int?>): Set<Int> =
        pairs.indices.filter { j ->
            val f = pairs[j]?.let { frames[it] } ?: return@filter false
            similarity(f, scans[j]) < DOUBT
        }.toSet()

    /**
     * Remarks on each scan. Labs correct brightness, so only clear cases count: a very dark or very light picture.
     * Sharpness is compared with the other scans of the same roll (needs 4 or more).
     */
    fun flags(scans: List<Grid>): List<List<ScanFlag>> {
        val sharp = scans.map(::sharpness)
        val median = sharp.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
        return scans.mapIndexed { k, g ->
            val mean = g.v.average()
            buildList {
                if (mean < 55) add(ScanFlag.VERY_DARK)
                if (mean > 215) add(ScanFlag.VERY_LIGHT)
                if (scans.size >= 4 && median > 0 && sharp[k] < median * 0.45) add(ScanFlag.SOFT)
            }
        }
    }

    /** Mean edge strength (absolute Laplacian), divided by the contrast so dark and light pictures compare. */
    fun sharpness(g: Grid): Double {
        if (g.w < 3 || g.h < 3) return 0.0
        var sum = 0.0
        for (y in 1 until g.h - 1) for (x in 1 until g.w - 1) {
            sum += abs(4 * g[x, y] - g[x - 1, y] - g[x + 1, y] - g[x, y - 1] - g[x, y + 1])
        }
        val mean = g.v.average()
        val sd = sqrt(g.v.fold(0.0) { s, v -> s + (v - mean) * (v - mean) } / g.v.size).coerceAtLeast(1.0)
        return sum / ((g.w - 2) * (g.h - 2)) / sd
    }
}
