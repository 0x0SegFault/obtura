package app.obtura.model3d

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = Vec(x * k, y * k, z * k)
    infix fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
    fun norm(): Vec {
        val l = sqrt(this dot this)
        return if (l == 0.0) this else Vec(x / l, y / l, z / l)
    }
}

/** [MARK]: the flash synchro ring, red or black depending on the IIIf version. */
enum class Material { CHROME, LEATHER, GLASS, BLACK, MARK }

/**
 * The controls the user can tap, in the order of the numbers in the camera guide (1 to 11).
 * [yaw] and [pitch] (degrees) turn the model so the part faces the viewer.
 */
enum class Part(val yaw: Double, val pitch: Double) {
    REWIND(200.0, 40.0),
    EYEPIECE(180.0, 12.0),
    SHOE(185.0, 55.0),
    FAST_DIAL(165.0, 45.0),
    AR_LEVER(25.0, 45.0),
    RELEASE(160.0, 45.0),
    WIND(150.0, 35.0),
    SLOW_DIAL(35.0, 12.0),
    LENS(20.0, 12.0),
    WINDOWS(-15.0, 15.0),
    BASE(180.0, -60.0),
}

/** One flat polygon with its outward normal. [part] is null for the plain body. */
class Face(val points: List<Vec>, val normal: Vec, val material: Material, val part: Part?) {
    val centre: Vec = points.reduce { a, b -> a + b } * (1.0 / points.size)
}

/** Where to draw the number of a part, and which way it faces. */
data class Anchor(val part: Part, val point: Vec, val normal: Vec)

/**
 * A simple model of a Leica IIIf in millimetres. Own drawing from the published dimensions
 * (about 133 × 67 × 33 mm) and the control positions in the Leitz instructions (pages 2-3).
 * Axes: x to the right as seen from the back, y up, z towards the front (the lens).
 */
object LeicaModel {
    private const val SEG = 24
    private const val TILE = 10.0

    val faces: List<Face>
    val anchors: List<Anchor>

    init {
        val f = mutableListOf<Face>()
        val a = mutableListOf<Anchor>()

        // Body: a box with half-round ends. Leather front and back, chrome caps, base plate below.
        box(f, -51.0, 51.0, 0.0, 56.0, -15.0, 15.0, Material.LEATHER, null,
            top = Material.CHROME, bottom = Material.CHROME, bottomPart = Part.BASE)
        halfCylinder(f, -51.0, 15.0, 0.0, 56.0, left = true)
        halfCylinder(f, 51.0, 15.0, 0.0, 56.0, left = false)
        // Rangefinder housing (raised part of the top plate).
        box(f, -44.0, 10.0, 56.0, 66.0, -12.0, 12.0, Material.CHROME, null)
        // 10: windows on the front of the housing (rangefinder at both ends, viewfinder in the middle).
        for ((x0, x1) in listOf(-42.0 to -36.0, -24.0 to -16.0, 2.0 to 8.0)) {
            f += Face(listOf(Vec(x0, 58.0, 12.2), Vec(x1, 58.0, 12.2), Vec(x1, 64.0, 12.2), Vec(x0, 64.0, 12.2)),
                Vec(0.0, 0.0, 1.0), Material.GLASS, Part.WINDOWS)
        }
        a += Anchor(Part.WINDOWS, Vec(-20.0, 61.0, 12.5), Vec(0.0, 0.0, 1.0))
        // 2: twin eyepiece on the back: a black frame with the rangefinder (left) and the viewfinder (right).
        f += Face(listOf(Vec(-23.0, 57.0, -12.1), Vec(-42.0, 57.0, -12.1), Vec(-42.0, 65.5, -12.1), Vec(-23.0, 65.5, -12.1)),
            Vec(0.0, 0.0, -1.0), Material.BLACK, Part.EYEPIECE)
        for ((x0, x1) in listOf(-40.0 to -34.0, -31.0 to -25.0)) {
            f += Face(listOf(Vec(x1, 58.5, -12.2), Vec(x0, 58.5, -12.2), Vec(x0, 64.0, -12.2), Vec(x1, 64.0, -12.2)),
                Vec(0.0, 0.0, -1.0), Material.GLASS, Part.EYEPIECE)
        }
        a += Anchor(Part.EYEPIECE, Vec(-32.5, 61.0, -12.5), Vec(0.0, 0.0, -1.0))
        // 3: accessory shoe on the housing.
        box(f, -26.0, -6.0, 66.0, 68.0, -8.0, 8.0, Material.BLACK, Part.SHOE)
        a += Anchor(Part.SHOE, Vec(-16.0, 68.2, 0.0), Vec(0.0, 1.0, 0.0))
        // 1: rewind knob, left end.
        cylinderY(f, -54.0, 0.0, 10.0, 56.0, 68.0, Material.CHROME, Part.REWIND)
        a += Anchor(Part.REWIND, Vec(-54.0, 68.2, 0.0), Vec(0.0, 1.0, 0.0))
        // 4: top speed dial with the flash synchro ring under it.
        cylinderY(f, 24.0, 0.0, 10.0, 56.0, 58.5, Material.MARK, Part.FAST_DIAL)
        cylinderY(f, 24.0, 0.0, 8.5, 58.0, 63.0, Material.CHROME, Part.FAST_DIAL)
        a += Anchor(Part.FAST_DIAL, Vec(24.0, 63.2, 0.0), Vec(0.0, 1.0, 0.0))
        // 5: A/R lever, on the front edge next to the top dial.
        box(f, 31.0, 35.0, 56.0, 58.5, 9.0, 16.0, Material.BLACK, Part.AR_LEVER)
        a += Anchor(Part.AR_LEVER, Vec(33.0, 58.7, 14.0), Vec(0.0, 0.6, 0.8).norm())
        // 6: shutter release.
        cylinderY(f, 39.0, 4.0, 4.0, 56.0, 61.0, Material.CHROME, Part.RELEASE)
        a += Anchor(Part.RELEASE, Vec(39.0, 61.2, 4.0), Vec(0.0, 1.0, 0.0))
        // 7: winding knob, right end.
        cylinderY(f, 54.0, 0.0, 12.0, 56.0, 66.0, Material.CHROME, Part.WIND)
        a += Anchor(Part.WIND, Vec(54.0, 66.2, 0.0), Vec(0.0, 1.0, 0.0))
        // 8: slow speed dial on the front, under the top dial.
        cylinderZ(f, 30.0, 40.0, 7.0, 15.0, 19.0, Material.CHROME, Part.SLOW_DIAL)
        a += Anchor(Part.SLOW_DIAL, Vec(30.0, 40.0, 19.2), Vec(0.0, 0.0, 1.0))
        // 9: Elmar, pulled out: mount, barrel, aperture ring, glass, focusing lever.
        cylinderZ(f, 4.0, 28.0, 18.0, 15.0, 18.0, Material.CHROME, Part.LENS)
        cylinderZ(f, 4.0, 28.0, 11.0, 18.0, 42.0, Material.CHROME, Part.LENS)
        cylinderZ(f, 4.0, 28.0, 13.5, 42.0, 48.0, Material.BLACK, Part.LENS)
        disc(f, 4.0, 28.0, 9.0, 48.2, Material.GLASS, Part.LENS)
        box(f, 1.0, 7.0, 6.0, 11.0, 18.0, 24.0, Material.CHROME, Part.LENS)
        a += Anchor(Part.LENS, Vec(4.0, 28.0 + 13.5, 45.0), Vec(0.0, 0.5, 0.87))
        // 11: base plate key, underneath.
        box(f, 34.0, 46.0, -2.0, 0.0, -6.0, 6.0, Material.CHROME, Part.BASE)
        a += Anchor(Part.BASE, Vec(40.0, -2.2, 0.0), Vec(0.0, -1.0, 0.0))

        faces = f
        anchors = a
    }

    /** Box with outward faces; big faces are split into tiles so they sort well against small parts. */
    private fun box(
        f: MutableList<Face>, x0: Double, x1: Double, y0: Double, y1: Double, z0: Double, z1: Double,
        side: Material, part: Part?, top: Material = side, bottom: Material = side, bottomPart: Part? = part,
    ) {
        quad(f, Vec(x0, y1, z0), Vec(x1 - x0, 0.0, 0.0), Vec(0.0, 0.0, z1 - z0), Vec(0.0, 1.0, 0.0), top, part)
        quad(f, Vec(x0, y0, z1), Vec(x1 - x0, 0.0, 0.0), Vec(0.0, 0.0, z0 - z1), Vec(0.0, -1.0, 0.0), bottom, bottomPart)
        quad(f, Vec(x0, y0, z1), Vec(x1 - x0, 0.0, 0.0), Vec(0.0, y1 - y0, 0.0), Vec(0.0, 0.0, 1.0), side, part)
        quad(f, Vec(x1, y0, z0), Vec(x0 - x1, 0.0, 0.0), Vec(0.0, y1 - y0, 0.0), Vec(0.0, 0.0, -1.0), side, part)
        quad(f, Vec(x0, y0, z0), Vec(0.0, 0.0, z1 - z0), Vec(0.0, y1 - y0, 0.0), Vec(-1.0, 0.0, 0.0), side, part)
        quad(f, Vec(x1, y0, z1), Vec(0.0, 0.0, z0 - z1), Vec(0.0, y1 - y0, 0.0), Vec(1.0, 0.0, 0.0), side, part)
    }

    private fun quad(f: MutableList<Face>, o: Vec, u: Vec, v: Vec, n: Vec, m: Material, part: Part?) {
        val nu = max(1, ceil(sqrt(u dot u) / TILE).toInt())
        val nv = max(1, ceil(sqrt(v dot v) / TILE).toInt())
        for (i in 0 until nu) for (j in 0 until nv) {
            val p = o + u * (i.toDouble() / nu) + v * (j.toDouble() / nv)
            val du = u * (1.0 / nu)
            val dv = v * (1.0 / nv)
            f += Face(listOf(p, p + du, p + du + dv, p + dv), n, m, part)
        }
    }

    /** Vertical half cylinder closing one end of the body (leather side, chrome top and bottom). */
    private fun halfCylinder(f: MutableList<Face>, cx: Double, r: Double, y0: Double, y1: Double, left: Boolean) {
        val (a0, a1) = if (left) 90.0 to 270.0 else -90.0 to 90.0
        cylinderY(f, cx, 0.0, r, y0, y1, Material.LEATHER, null, from = a0, to = a1, capMaterial = Material.CHROME, bottomPart = Part.BASE)
    }

    /** Cylinder with a vertical axis. Angles in degrees, 0 = +x, 90 = +z. */
    private fun cylinderY(
        f: MutableList<Face>, cx: Double, cz: Double, r: Double, y0: Double, y1: Double, m: Material, part: Part?,
        from: Double = 0.0, to: Double = 360.0, capMaterial: Material = m, bottomPart: Part? = part,
    ) {
        val n = max(4, (SEG * (to - from) / 360.0).toInt())
        val pts = (0..n).map { i ->
            val t = (from + (to - from) * i / n) * PI / 180
            Triple(cx + r * cos(t), cz + r * sin(t), t)
        }
        for (i in 0 until n) {
            val (xa, za, ta) = pts[i]
            val (xb, zb, tb) = pts[i + 1]
            val tm = (ta + tb) / 2
            f += Face(listOf(Vec(xa, y0, za), Vec(xb, y0, zb), Vec(xb, y1, zb), Vec(xa, y1, za)),
                Vec(cos(tm), 0.0, sin(tm)), m, part)
        }
        val ring = pts.map { (x, z, _) -> Pair(x, z) }
        val closed = if (to - from < 360.0) ring + Pair(cx, cz) else ring.dropLast(1)
        f += Face(closed.map { (x, z) -> Vec(x, y1, z) }, Vec(0.0, 1.0, 0.0), capMaterial, part)
        f += Face(closed.reversed().map { (x, z) -> Vec(x, y0, z) }, Vec(0.0, -1.0, 0.0), capMaterial, bottomPart)
    }

    /** Cylinder with its axis along z (towards the front). */
    private fun cylinderZ(f: MutableList<Face>, cx: Double, cy: Double, r: Double, z0: Double, z1: Double, m: Material, part: Part?) {
        val pts = (0..SEG).map { i -> val t = 2 * PI * i / SEG; Triple(cx + r * cos(t), cy + r * sin(t), t) }
        for (i in 0 until SEG) {
            val (xa, ya, ta) = pts[i]
            val (xb, yb, tb) = pts[i + 1]
            val tm = (ta + tb) / 2
            f += Face(listOf(Vec(xa, ya, z0), Vec(xb, yb, z0), Vec(xb, yb, z1), Vec(xa, ya, z1)),
                Vec(cos(tm), sin(tm), 0.0), m, part)
        }
        disc(f, cx, cy, r, z1, m, part)
    }

    private fun disc(f: MutableList<Face>, cx: Double, cy: Double, r: Double, z: Double, m: Material, part: Part?) {
        val ring = (0 until SEG).map { i -> val t = 2 * PI * i / SEG; Vec(cx + r * cos(t), cy + r * sin(t), z) }
        f += Face(ring, Vec(0.0, 0.0, 1.0), m, part)
    }
}

/** A face after projection: screen points, light, and depth for drawing back to front. */
class Projected(val xs: FloatArray, val ys: FloatArray, val depth: Double, val light: Double, val material: Material, val part: Part?)

/** A visible part number on screen. */
data class Label(val part: Part, val x: Float, val y: Float)

/**
 * Turns the model ([yaw] around the vertical axis, then [pitch]; degrees) and projects it with a
 * simple perspective. Faces that look away are dropped; the rest are sorted far to near (painter's
 * algorithm). Light comes from the upper left of the viewer.
 */
object Renderer3d {
    private val CENTRE = Vec(0.0, 32.0, 8.0)
    private const val EYE = 420.0
    private val LIGHT = Vec(-0.4, 0.7, 0.6).norm()
    private const val PART_BIAS = 6.0

    private fun rotate(p: Vec, yaw: Double, pitch: Double): Vec {
        val b = yaw * PI / 180
        val a = pitch * PI / 180
        val x1 = p.x * cos(b) + p.z * sin(b)
        val z1 = -p.x * sin(b) + p.z * cos(b)
        val y2 = p.y * cos(a) - z1 * sin(a)
        val z2 = p.y * sin(a) + z1 * cos(a)
        return Vec(x1, y2, z2)
    }

    fun project(faces: List<Face>, yaw: Double, pitch: Double, width: Float, height: Float): List<Projected> {
        val scale = minOf(width / 150.0, height / 105.0) * EYE / (EYE - 40.0) * 0.92
        val out = ArrayList<Projected>(faces.size)
        for (face in faces) {
            val n = rotate(face.normal, yaw, pitch)
            val c = rotate(face.centre - CENTRE, yaw, pitch)
            val toEye = Vec(-c.x, -c.y, EYE - c.z)
            if ((n dot toEye) <= 0.0) continue
            val xs = FloatArray(face.points.size)
            val ys = FloatArray(face.points.size)
            face.points.forEachIndexed { i, p ->
                val r = rotate(p - CENTRE, yaw, pitch)
                val k = EYE / (EYE - r.z) * scale
                // Screen x is mirrored: seen from the back, +x (the photographer's right) is on the right.
                xs[i] = (width / 2 - r.x * k).toFloat()
                ys[i] = (height / 2 - r.y * k).toFloat()
            }
            // Parts sit on the body surface: a small bias draws them after the body face under them.
            val depth = c.z + if (face.part != null) PART_BIAS else 0.0
            out += Projected(xs, ys, depth, 0.35 + 0.65 * max(0.0, n dot LIGHT), face.material, face.part)
        }
        out.sortBy { it.depth }
        return out
    }

    /** Numbers for parts whose anchor faces the viewer. */
    fun labels(anchors: List<Anchor>, yaw: Double, pitch: Double, width: Float, height: Float): List<Label> {
        val scale = minOf(width / 150.0, height / 105.0) * EYE / (EYE - 40.0) * 0.92
        return anchors.mapNotNull { a ->
            val n = rotate(a.normal, yaw, pitch)
            val r = rotate(a.point - CENTRE, yaw, pitch)
            if ((n dot Vec(-r.x, -r.y, EYE - r.z)) <= 0.0) return@mapNotNull null
            val k = EYE / (EYE - r.z) * scale
            Label(a.part, (width / 2 - r.x * k).toFloat(), (height / 2 - r.y * k).toFloat())
        }
    }

    /** The part under a screen point (nearest face first), or null. */
    fun hit(projected: List<Projected>, x: Float, y: Float): Part? {
        for (i in projected.indices.reversed()) {
            val p = projected[i]
            if (inside(p.xs, p.ys, x, y)) return p.part
        }
        return null
    }

    private fun inside(xs: FloatArray, ys: FloatArray, x: Float, y: Float): Boolean {
        var c = false
        var j = xs.size - 1
        for (i in xs.indices) {
            if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i] + 1e-9f) + xs[i]) c = !c
            j = i
        }
        return c
    }

    /** Shortest turn from [from] to [to] degrees. */
    fun nearestAngle(from: Double, to: Double): Double {
        var d = (to - from) % 360.0
        if (d > 180) d -= 360.0
        if (d < -180) d += 360.0
        return from + d
    }
}
