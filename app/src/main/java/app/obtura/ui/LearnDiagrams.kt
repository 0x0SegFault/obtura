package app.obtura.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.obtura.R
import app.obtura.ui.theme.LocalSignal
import kotlin.math.atan
import kotlin.math.tan

@Composable
private fun Diagram(description: String, ratio: Float, draw: DrawScope.(DiagramScope) -> Unit) {
    val measurer = rememberTextMeasurer()
    val c = MaterialTheme.colorScheme
    val s = LocalSignal.current
    val scope = DiagramScope(measurer, c.onSurface, c.onSurfaceVariant, c.outline, c.primary, c.surfaceContainer, s.good, s.warn, s.bad)
    Canvas(Modifier.fillMaxWidth().aspectRatio(ratio).semantics { contentDescription = description }) { draw(scope) }
}

/** What each diagram can use: theme colours and a text helper. */
class DiagramScope(
    private val measurer: TextMeasurer,
    val fg: Color, val muted: Color, val line: Color, val accent: Color, val panel: Color,
    val good: Color, val warn: Color, val bad: Color,
) {
    /** Text centred on (x, y) by default; [align] 0 = left edge, 1 = right edge. */
    fun DrawScope.text(s: String, x: Float, y: Float, color: Color = fg, size: Int = 11, bold: Boolean = false, align: Float = 0.5f) {
        val t = measurer.measure(s, TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
        drawText(t, topLeft = Offset(x - t.size.width * align, y - t.size.height / 2f))
    }
}

/** The diagram for a Learn topic, or nothing. */
@Composable
fun LearnDiagram(title: Int) {
    when (title) {
        R.string.l_exposure_title -> SameLight()
        R.string.l_aperture_title -> Apertures()
        R.string.l_shutter_title -> Shutter()
        R.string.l_iso_title -> FilmSpeed()
        R.string.l_ev_title -> EvScale()
        R.string.l_meter_title -> MeterGrey()
        R.string.l_focal_title -> FocalLength()
        R.string.l_dof_title -> DepthCones()
        R.string.l_rangefinder_title -> Rangefinder()
        R.string.l_film_title -> Latitude()
        R.string.l_compare_title -> Negatives()
        else -> Unit
    }
}

// 1. Same light: shorter time and larger opening.
@Composable
private fun SameLight() {
    val same = stringResource(R.string.d_same_light)
    Diagram(stringResource(R.string.d_same_light_desc), 2.2f) { k ->
        with(k) {
            val pairs = listOf(Triple("1/60", "f/11", 11f), Triple("1/125", "f/8", 8f), Triple("1/250", "f/5.6", 5.6f))
            val w = size.width / 3
            pairs.forEachIndexed { i, (t, f, n) ->
                val cx = w * i + w / 2
                val time = when (i) { 0 -> 1f; 1 -> 0.5f; else -> 0.25f }
                // Time: a bar; opening: a disc.
                val barW = w * 0.7f * time
                drawRoundRect(accent.copy(alpha = 0.35f), Offset(cx - w * 0.35f, size.height * 0.62f), Size(barW, size.height * 0.09f), CornerRadius(6f))
                drawCircle(accent, size.height * 0.16f * 5.6f / n, Offset(cx, size.height * 0.32f))
                drawCircle(line, size.height * 0.16f, Offset(cx, size.height * 0.32f), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
                text("$t · $f", cx, size.height * 0.84f, bold = true)
                if (i < 2) text("=", w * (i + 1), size.height * 0.32f, color = muted, size = 18, bold = true)
            }
            text(same, size.width / 2, size.height * 0.05f + 8f, color = muted)
        }
    }
}

// 2. Aperture openings: each step halves the light.
@Composable
private fun Apertures() {
    val light = stringResource(R.string.d_light)
    Diagram(stringResource(R.string.d_apertures_desc), 2.2f) { k ->
        with(k) {
            val stops = listOf(2f, 2.8f, 4f, 5.6f, 8f, 11f, 16f)
            val share = listOf("1", "½", "¼", "⅛", "1/16", "1/32", "1/64")
            val w = size.width / stops.size
            val rMax = minOf(w * 0.42f, size.height * 0.22f)
            stops.forEachIndexed { i, n ->
                val cx = w * i + w / 2
                val cy = size.height * 0.3f
                drawCircle(panel, rMax, Offset(cx, cy))
                drawCircle(accent, rMax * 2f / n, Offset(cx, cy))
                text("f/" + (if (n == n.toInt().toFloat()) n.toInt().toString() else n.toString()), cx, size.height * 0.64f, bold = true)
                text(share[i], cx, size.height * 0.78f, color = muted)
            }
            text(light, size.width / 2, size.height * 0.93f, color = muted, size = 10)
        }
    }
}

// 3. Focal-plane shutter: a slit between two curtains crosses the film.
@Composable
private fun Shutter() {
    val first = stringResource(R.string.d_curtain_first)
    val second = stringResource(R.string.d_curtain_second)
    val slit = stringResource(R.string.d_slit)
    val film = stringResource(R.string.d_film)
    Diagram(stringResource(R.string.d_shutter_desc), 2.2f) { k ->
        with(k) {
            val l = size.width * 0.12f
            val r = size.width * 0.88f
            val t = size.height * 0.18f
            val b = size.height * 0.72f
            drawRect(panel, Offset(l, t), Size(r - l, b - t))
            text(film, (l + r) / 2, size.height * 0.08f, color = muted)
            val slitX = l + (r - l) * 0.55f
            val slitW = (r - l) * 0.1f
            // Second curtain (left, closing) and first curtain (right, already open part).
            drawRect(muted.copy(alpha = 0.75f), Offset(l, t), Size(slitX - l, b - t))
            drawRect(accent.copy(alpha = 0.25f), Offset(slitX, t), Size(slitW, b - t))
            drawRect(muted.copy(alpha = 0.75f), Offset(slitX + slitW, t), Size(r - slitX - slitW, b - t))
            drawRect(line, Offset(l, t), Size(r - l, b - t), style = Stroke(1.dp.toPx()))
            val ay = size.height * 0.82f
            drawLine(accent, Offset(slitX - slitW, ay), Offset(slitX + slitW * 2.5f, ay), 2.dp.toPx(), StrokeCap.Round)
            drawLine(accent, Offset(slitX + slitW * 2.5f, ay), Offset(slitX + slitW * 1.8f, ay - 8f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(accent, Offset(slitX + slitW * 2.5f, ay), Offset(slitX + slitW * 1.8f, ay + 8f), 2.dp.toPx(), StrokeCap.Round)
            text(second, (l + slitX) / 2, (t + b) / 2, color = Color.White, size = 10)
            text(first, (slitX + slitW + r) / 2, (t + b) / 2, color = Color.White, size = 10)
            text(slit, slitX + slitW / 2, size.height * 0.93f, color = accent, bold = true)
        }
    }
}

// 4. Film speed: each doubling of ISO halves the light the film needs.
@Composable
private fun FilmSpeed() {
    val needs = stringResource(R.string.d_light_needed)
    Diagram(stringResource(R.string.d_iso_desc), 2.4f) { k ->
        with(k) {
            val isos = listOf(100, 200, 400, 800)
            val rowH = size.height / (isos.size + 1)
            text(needs, size.width * 0.2f, rowH * 0.5f, color = muted, align = 0f)
            isos.forEachIndexed { i, iso ->
                val y = rowH * (i + 1.5f)
                text("ISO $iso", size.width * 0.17f, y, bold = true, align = 1f)
                val len = (size.width * 0.75f) / (1 shl i)
                drawRoundRect(accent, Offset(size.width * 0.2f, y - rowH * 0.25f), Size(len, rowH * 0.5f), CornerRadius(6f))
            }
        }
    }
}

// 5. EV scale from a dark street to snow.
@Composable
private fun EvScale() {
    val marks = listOf(
        5 to stringResource(R.string.d_ev_night), 8 to stringResource(R.string.d_ev_street),
        12 to stringResource(R.string.d_ev_shade), 15 to stringResource(R.string.d_ev_sun), 16 to stringResource(R.string.d_ev_snow),
    )
    Diagram(stringResource(R.string.d_ev_desc), 2.4f) { k ->
        with(k) {
            val l = size.width * 0.06f
            val r = size.width * 0.94f
            fun x(ev: Int) = l + (r - l) * (ev - 4) / 13f
            val top = size.height * 0.3f
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF1C1B1A), Color(0xFF8A7F70), Color(0xFFFFF4D6)), l, r),
                Offset(l, top), Size(r - l, size.height * 0.16f), CornerRadius(8f))
            for (ev in 4..17) {
                drawLine(line, Offset(x(ev), top + size.height * 0.16f), Offset(x(ev), top + size.height * 0.22f), 1.dp.toPx())
                if (ev % 2 == 1 || ev == 16) text(ev.toString(), x(ev), size.height * 0.15f, color = muted, size = 10)
            }
            marks.forEachIndexed { i, (ev, name) ->
                val y = size.height * (if (i % 2 == 0) 0.66f else 0.84f)
                drawLine(accent, Offset(x(ev), top + size.height * 0.2f), Offset(x(ev), y - 8f), 1.dp.toPx())
                text(name, x(ev), y, size = 10, align = if (ev >= 15) 0.8f else 0.5f)
            }
        }
    }
}

// 6. A meter makes everything middle grey.
@Composable
private fun MeterGrey() {
    val scene = stringResource(R.string.d_scene)
    val result = stringResource(R.string.d_meter_result)
    val fix = stringResource(R.string.d_fix)
    Diagram(stringResource(R.string.d_meter_desc), 2.0f) { k ->
        with(k) {
            val tones = listOf(Color(0xFFF4F2EE), Color(0xFF8C8C8C), Color(0xFF1E1E1E))
            val fixes = listOf("+1…+2", "0", "−1")
            val w = size.width / 4
            text(scene, w * 0.5f, size.height * 0.3f, color = muted, size = 10)
            text(result, w * 0.5f, size.height * 0.62f, color = muted, size = 10)
            text(fix, w * 0.5f, size.height * 0.9f, color = muted, size = 10)
            tones.forEachIndexed { i, c ->
                val cx = w * (i + 1.5f)
                val s = size.height * 0.24f
                drawRect(c, Offset(cx - s / 2, size.height * 0.3f - s / 2), Size(s, s))
                drawRect(line, Offset(cx - s / 2, size.height * 0.3f - s / 2), Size(s, s), style = Stroke(1.dp.toPx()))
                drawRect(Color(0xFF8C8C8C), Offset(cx - s / 2, size.height * 0.62f - s / 2), Size(s, s))
                drawLine(muted, Offset(cx, size.height * 0.44f), Offset(cx, size.height * 0.48f), 1.5.dp.toPx())
                text(fixes[i], cx, size.height * 0.9f, color = if (i == 1) good else warn, bold = true)
            }
        }
    }
}

// 7. Focal length and angle of view on 35 mm film.
@Composable
private fun FocalLength() {
    val film = stringResource(R.string.d_film)
    Diagram(stringResource(R.string.d_focal_desc), 2.0f) { k ->
        with(k) {
            val ox = size.width * 0.1f
            val oy = size.height * 0.5f
            drawLine(fg, Offset(ox, oy - size.height * 0.12f), Offset(ox, oy + size.height * 0.12f), 3.dp.toPx())
            text(film, ox, oy + size.height * 0.2f, color = muted, size = 10)
            val lens = listOf(Triple(35f, warn, "35 mm"), Triple(50f, accent, "50 mm"), Triple(90f, good, "90 mm"))
            // The widest fan (35 mm) must fit the height; the others use the same length, so the angles compare.
            val widestHalf = atan(21.63f / 35f)
            val reach = minOf(size.width * 0.62f, (size.height * 0.46f) / tan(widestHalf.toDouble()).toFloat())
            lens.forEach { (f, c, name) ->
                val half = atan(21.63f / f) // half the diagonal angle of 24 × 36 mm
                val deg = Math.round(2 * half * 180 / Math.PI)
                val dy = (reach * tan(half.toDouble())).toFloat()
                val path = Path().apply { moveTo(ox, oy); lineTo(ox + reach, oy - dy); lineTo(ox + reach, oy + dy); close() }
                drawPath(path, c.copy(alpha = 0.10f))
                drawLine(c, Offset(ox, oy), Offset(ox + reach, oy - dy), 1.5.dp.toPx())
                drawLine(c, Offset(ox, oy), Offset(ox + reach, oy + dy), 1.5.dp.toPx())
                drawLine(c, Offset(ox + reach, oy - dy), Offset(ox + reach, oy + dy), 1.dp.toPx())
                text("$name · $deg°", ox + reach + 10f, oy - dy, color = c, bold = true, size = 10, align = 0f)
            }
        }
    }
}

// 8. Depth of field: a smaller opening makes a smaller blur disc on the film.
@Composable
private fun DepthCones() {
    val blur = stringResource(R.string.d_blur)
    val sharp = stringResource(R.string.d_sharp_limit)
    Diagram(stringResource(R.string.d_dof_desc), 1.9f) { k ->
        with(k) {
            listOf(2f, 8f).forEachIndexed { row, n ->
                val y = size.height * (0.27f + row * 0.47f)
                val lensX = size.width * 0.12f
                val filmX = size.width * 0.78f
                // The rays of an out-of-focus point meet before the film and spread again.
                val focusX = size.width * 0.66f
                val open = size.height * 0.36f / n * 2f
                // Lens and its opening.
                drawLine(line, Offset(lensX, y - size.height * 0.19f), Offset(lensX, y + size.height * 0.19f), 2.dp.toPx())
                drawLine(accent, Offset(lensX, y - open / 2), Offset(lensX, y + open / 2), 4.dp.toPx(), StrokeCap.Round)
                val spread = open * (filmX - focusX) / (focusX - lensX)
                val rays = Path().apply {
                    moveTo(lensX, y - open / 2); lineTo(focusX, y); lineTo(filmX, y + spread / 2)
                    lineTo(filmX, y - spread / 2); lineTo(focusX, y); lineTo(lensX, y + open / 2); close()
                }
                drawPath(rays, accent.copy(alpha = 0.18f))
                drawPath(rays, accent, style = Stroke(1.dp.toPx()))
                drawLine(fg, Offset(filmX, y - size.height * 0.19f), Offset(filmX, y + size.height * 0.19f), 2.dp.toPx())
                // Sharp limit band (circle of confusion) and the blur disc.
                val limit = size.height * 0.05f
                drawRect(good.copy(alpha = 0.25f), Offset(filmX + 4f, y - limit / 2), Size(10f, limit))
                drawLine(if (spread <= limit) good else bad, Offset(filmX + 22f, y - spread / 2), Offset(filmX + 22f, y + spread / 2), 4.dp.toPx(), StrokeCap.Round)
                text("f/" + n.toInt(), lensX - 8f, y, bold = true, align = 1f)
                text(blur, filmX + 32f, y, color = if (spread <= limit) good else bad, size = 10, align = 0f)
            }
            text(sharp, size.width * 0.5f, size.height * 0.97f, color = muted, size = 10)
        }
    }
}

// 9. Rangefinder triangulation.
@Composable
private fun Rangefinder() {
    val base = stringResource(R.string.d_base)
    val mirror = stringResource(R.string.d_mirror)
    val subject = stringResource(R.string.d_subject)
    Diagram(stringResource(R.string.d_rangefinder_desc), 1.9f) { k ->
        with(k) {
            val by = size.height * 0.82f
            val ax = size.width * 0.2f
            val bx = size.width * 0.72f
            val sx = size.width * 0.38f
            val sy = size.height * 0.14f
            drawRoundRect(panel, Offset(size.width * 0.1f, by - 14f), Size(size.width * 0.72f, 28f), CornerRadius(14f))
            drawCircle(accent, 9f, Offset(ax, by))
            drawCircle(warn, 9f, Offset(bx, by))
            drawLine(accent, Offset(ax, by), Offset(sx, sy), 1.5.dp.toPx())
            drawLine(warn, Offset(bx, by), Offset(sx, sy), 1.5.dp.toPx())
            drawCircle(fg, 7f, Offset(sx, sy))
            text(subject, sx + 14f, sy, align = 0f)
            drawLine(muted, Offset(ax, by + 24f), Offset(bx, by + 24f), 1.dp.toPx())
            text(base, (ax + bx) / 2, by + 36f, color = muted, size = 10)
            text(mirror, bx + 14f, by - 26f, color = warn, size = 10, align = 0f)
            // Angle arc at the mirror.
            val a0 = Math.toDegrees(kotlin.math.atan2((sy - by).toDouble(), (sx - bx).toDouble())).toFloat()
            drawArc(warn, a0, -180f - a0, false, Offset(bx - 30f, by - 30f), Size(60f, 60f), style = Stroke(1.5.dp.toPx()))
        }
    }
}

// 10. Latitude of negative and slide film.
@Composable
private fun Latitude() {
    val negative = stringResource(R.string.d_negative)
    val slideName = stringResource(R.string.d_slide)
    val less = stringResource(R.string.d_less_light)
    val more = stringResource(R.string.d_more_light)
    Diagram(stringResource(R.string.d_latitude_desc), 2.3f) { k ->
        with(k) {
            val l = size.width * 0.24f
            val r = size.width * 0.96f
            fun x(stops: Float) = l + (r - l) * (stops + 3f) / 6f
            for (s in -3..3) {
                drawLine(line, Offset(x(s.toFloat()), size.height * 0.16f), Offset(x(s.toFloat()), size.height * 0.74f), 1.dp.toPx(),
                    pathEffect = if (s == 0) null else PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
                text((if (s > 0) "+" else "") + s, x(s.toFloat()), size.height * 0.08f, color = muted, size = 10)
            }
            val rows = listOf(Triple(negative, -1f, 3f), Triple(slideName, -0.5f, 0.5f))
            rows.forEachIndexed { i, (name, a, b) ->
                val y = size.height * (0.32f + i * 0.28f)
                text(name, l - 8f, y, bold = true, size = 10, align = 1f)
                drawRoundRect(good.copy(alpha = 0.8f), Offset(x(a), y - size.height * 0.08f), Size(x(b) - x(a), size.height * 0.16f), CornerRadius(8f))
            }
            text(less, x(-3f), size.height * 0.88f, color = muted, size = 10, align = 0f)
            text(more, x(3f), size.height * 0.88f, color = muted, size = 10, align = 1f)
        }
    }
}

// 11. Thin, normal and dense negatives, and the print.
@Composable
private fun Negatives() {
    val labels = listOf(stringResource(R.string.d_too_little), stringResource(R.string.d_right), stringResource(R.string.d_too_much))
    val neg = stringResource(R.string.d_on_negative)
    val print = stringResource(R.string.d_on_print)
    Diagram(stringResource(R.string.d_negatives_desc), 1.8f) { k ->
        with(k) {
            val negTone = listOf(Color(0xFFD9D3C4), Color(0xFF8A7E6A), Color(0xFF2E2A24))
            val printTone = listOf(Color(0xFF2A2A2A), Color(0xFF9A9A9A), Color(0xFFF3F3F3))
            val w = size.width / 4
            text(neg, w * 0.5f, size.height * 0.3f, color = muted, size = 10)
            text(print, w * 0.5f, size.height * 0.62f, color = muted, size = 10)
            labels.forEachIndexed { i, label ->
                val cx = w * (i + 1.5f)
                val fw = w * 0.8f
                val fh = size.height * 0.22f
                drawRoundRect(negTone[i], Offset(cx - fw / 2, size.height * 0.3f - fh / 2), Size(fw, fh), CornerRadius(4f))
                drawRoundRect(printTone[i], Offset(cx - fw / 2, size.height * 0.62f - fh / 2), Size(fw, fh), CornerRadius(4f))
                drawRoundRect(line, Offset(cx - fw / 2, size.height * 0.62f - fh / 2), Size(fw, fh), CornerRadius(4f), style = Stroke(1.dp.toPx()))
                text(label, cx, size.height * 0.88f, color = if (i == 1) good else warn, size = 10, bold = true)
            }
        }
    }
}
