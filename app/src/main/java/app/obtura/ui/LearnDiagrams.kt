package app.obtura.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.obtura.R
import app.obtura.exposure.Exposure
import app.obtura.ui.theme.LocalSignal
import app.obtura.ui.theme.Oswald
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

@Composable
private fun Diagram(description: String, ratio: Float, modifier: Modifier = Modifier, draw: DrawScope.(DiagramScope) -> Unit) {
    val measurer = rememberTextMeasurer()
    val c = MaterialTheme.colorScheme
    val s = LocalSignal.current
    val scope = DiagramScope(measurer, c.onSurface, c.onSurfaceVariant, c.outline, c.primary, c.surfaceContainer, s.good, s.warn, s.bad)
    Canvas(modifier.fillMaxWidth().aspectRatio(ratio).semantics { contentDescription = description }) { draw(scope) }
}

/**
 * A diagram with a slider. Drag the slider, or slide a finger across the drawing. The drawing gets the
 * position as a float that moves smoothly between steps, so shapes animate from one value to the next.
 */
@Composable
private fun SliderDiagram(
    description: String,
    ratio: Float,
    count: Int,
    start: Int,
    label: (Int) -> String,
    draw: DrawScope.(DiagramScope, Float) -> Unit,
) {
    var index by rememberSaveable { mutableIntStateOf(start) }
    val t by animateFloatAsState(index.toFloat(), tween(350), label = "diagram")
    val drag = remember { floatArrayOf(0f) }
    Column {
        Diagram(description, ratio, Modifier.pointerInput(count) {
            val step = size.width / (count + 2f)
            detectHorizontalDragGestures(onDragStart = { drag[0] = 0f }) { change, dx ->
                change.consume()
                drag[0] += dx
                while (drag[0] > step) { index = (index + 1).coerceAtMost(count - 1); drag[0] -= step }
                while (drag[0] < -step) { index = (index - 1).coerceAtLeast(0); drag[0] += step }
            }
        }) { k -> draw(k, t) }
        Text(label(index), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Slider(
            value = index.toFloat(),
            onValueChange = { index = it.roundToInt().coerceIn(0, count - 1) },
            valueRange = 0f..(count - 1).toFloat(),
            steps = count - 2,
        )
    }
}

/** Value at a fractional position between list items. */
private fun List<Float>.at(t: Float): Float {
    val i = t.toInt().coerceIn(0, lastIndex)
    val j = (i + 1).coerceAtMost(lastIndex)
    val f = (t - i).coerceIn(0f, 1f)
    return this[i] + (this[j] - this[i]) * f
}

private fun fNumber(n: Float) = Exposure.apertureLabel(n.toDouble())

/** What each diagram can use: theme colours and a text helper. */
class DiagramScope(
    private val measurer: TextMeasurer,
    val fg: Color, val muted: Color, val line: Color, val accent: Color, val panel: Color,
    val good: Color, val warn: Color, val bad: Color,
) {
    /** Text centred on (x, y) by default; [align] 0 = left edge, 1 = right edge. */
    fun DrawScope.text(s: String, x: Float, y: Float, color: Color = fg, size: Int = 11, bold: Boolean = false, align: Float = 0.5f) {
        val t = measurer.measure(s, TextStyle(color = color, fontSize = (size + 1).sp, fontFamily = Oswald,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, letterSpacing = 0.02.em))
        drawText(t, topLeft = Offset(x - t.size.width * align, y - t.size.height / 2f))
    }

    /** A small person, feet at (x, feet), [h] tall. Used to show scale. */
    fun DrawScope.person(x: Float, feet: Float, h: Float, color: Color = fg) {
        val w = (h * 0.035f).coerceIn(1.5f, 10f)
        drawCircle(color, h * 0.12f, Offset(x, feet - h + h * 0.12f))
        drawLine(color, Offset(x, feet - h * 0.76f), Offset(x, feet - h * 0.35f), w * 1.6f, StrokeCap.Round)
        drawLine(color, Offset(x, feet - h * 0.35f), Offset(x - h * 0.12f, feet), w, StrokeCap.Round)
        drawLine(color, Offset(x, feet - h * 0.35f), Offset(x + h * 0.12f, feet), w, StrokeCap.Round)
        drawLine(color, Offset(x - h * 0.16f, feet - h * 0.62f), Offset(x + h * 0.16f, feet - h * 0.62f), w, StrokeCap.Round)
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

// 1. Same light: opening × time = light on the film. Slide to trade one for the other.
private val PAIR_SPEEDS = listOf("1/30", "1/60", "1/125", "1/250", "1/500", "1/1000")
private val PAIR_APERTURES = listOf(16f, 11f, 8f, 5.6f, 4f, 2.8f)

@Composable
private fun SameLight() {
    val same = stringResource(R.string.d_same_light)
    val opening = stringResource(R.string.d_opening)
    val time = stringResource(R.string.d_time)
    val onFilm = stringResource(R.string.d_on_film)
    SliderDiagram(stringResource(R.string.d_same_light_desc), 2.2f, PAIR_SPEEDS.size, 2,
        label = { "${PAIR_SPEEDS[it]} · ${fNumber(PAIR_APERTURES[it])}" }) { k, t ->
        with(k) {
            val h = size.height
            val cy = h * 0.47f
            val c1 = size.width * 0.17f
            val c2 = size.width * 0.5f
            val c3 = size.width * 0.83f
            // Opening: the disc area halves with each stop.
            val rMax = h * 0.27f
            drawCircle(line, rMax, Offset(c1, cy), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
            drawCircle(accent, rMax * 2.8f / PAIR_APERTURES.at(t), Offset(c1, cy))
            // Time: the bar halves with each step.
            val maxLen = size.width * 0.24f
            val barH = h * 0.12f
            drawRect(panel, Offset(c2 - maxLen / 2, cy - barH / 2), Size(maxLen, barH))
            drawRect(accent, Offset(c2 - maxLen / 2, cy - barH / 2), Size((maxLen / 2f.pow(t)).coerceAtLeast(2f), barH))
            drawRect(line, Offset(c2 - maxLen / 2, cy - barH / 2), Size(maxLen, barH), style = Stroke(1.dp.toPx()))
            // Light on the film: always the same.
            val sq = h * 0.36f
            drawRect(accent, Offset(c3 - sq / 2, cy - sq / 2), Size(sq, sq))
            drawRect(fg, Offset(c3 - sq / 2, cy - sq / 2), Size(sq, sq), style = Stroke(1.5.dp.toPx()))
            text("×", (c1 + c2) / 2 + size.width * 0.02f, cy, color = muted, size = 20, bold = true)
            text("=", (c2 + c3) / 2, cy, color = muted, size = 20, bold = true)
            text(opening, c1, h * 0.88f, color = muted, size = 10)
            text(time, c2, h * 0.88f, color = muted, size = 10)
            text(onFilm, c3, h * 0.88f, color = muted, size = 10)
            text(same, size.width / 2, h * 0.06f, color = muted, size = 10)
        }
    }
}

// 2. Aperture: the iris closes; each step halves the light.
private val STOPS = listOf(2f, 2.8f, 4f, 5.6f, 8f, 11f, 16f)
private val SHARE = listOf("1", "½", "¼", "⅛", "1/16", "1/32", "1/64")

@Composable
private fun Apertures() {
    val light = stringResource(R.string.d_light)
    SliderDiagram(stringResource(R.string.d_apertures_desc), 2.2f, STOPS.size, 4,
        label = { "${fNumber(STOPS[it])} · ${SHARE[it]}" }) { k, t ->
        with(k) {
            val h = size.height
            // The iris: six blades leave a hexagon. Its width is focal length ÷ f-number.
            val ic = Offset(size.width * 0.15f, h * 0.42f)
            val big = minOf(size.width * 0.13f, h * 0.36f)
            drawCircle(fg, big * 1.12f, ic)
            drawCircle(panel, big, ic)
            val r = big * 2f / STOPS.at(t)
            val hex = Path().apply {
                for (i in 0..5) {
                    val a = Math.toRadians(30.0 + 60.0 * i)
                    val p = Offset(ic.x + r * cos(a).toFloat(), ic.y + r * sin(a).toFloat())
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(hex, accent)
            // The row of stops, the chosen one framed.
            val l = size.width * 0.33f
            val w = (size.width - l) / STOPS.size
            val rMax = minOf(w * 0.42f, h * 0.2f)
            val sel = t.roundToInt()
            STOPS.forEachIndexed { i, n ->
                val cx = l + w * i + w / 2
                val cy = h * 0.3f
                drawCircle(panel, rMax, Offset(cx, cy))
                drawCircle(if (i == sel) accent else accent.copy(alpha = 0.4f), rMax * 2f / n, Offset(cx, cy))
                if (i == sel) drawCircle(fg, rMax + 3.dp.toPx(), Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                text(fNumber(n), cx, h * 0.6f, bold = i == sel, size = 10, color = if (i == sel) accent else fg)
                text(SHARE[i], cx, h * 0.74f, color = muted, size = 10)
            }
            text(light, l + (size.width - l) / 2, h * 0.92f, color = muted, size = 10)
        }
    }
}

// 3. Focal-plane shutter, animated. At fast speeds only a slit crosses the film.
private val SHUTTER = listOf(1 / 1000.0, 1 / 500.0, 1 / 250.0, 1 / 125.0, 1 / 60.0, 1 / 30.0)

@Composable
private fun Shutter() {
    val first = stringResource(R.string.d_curtain_first)
    val second = stringResource(R.string.d_curtain_second)
    val film = stringResource(R.string.d_film)
    val slow = stringResource(R.string.d_slow)
    val flashOk = stringResource(R.string.d_flash_ok)
    val flashBand = stringResource(R.string.d_flash_band)
    val phase by rememberInfiniteTransition(label = "shutter").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "phase",
    )
    SliderDiagram(stringResource(R.string.d_shutter_desc), 2.0f, SHUTTER.size, 2,
        label = { Exposure.speedLabel(SHUTTER[it]) }) { k, t ->
        with(k) {
            val l = size.width * 0.08f
            val r = size.width * 0.92f
            val top = size.height * 0.16f
            val b = size.height * 0.7f
            val w = r - l
            // The curtains cross the film in about 1/50 s. The slit is speed ÷ travel time wide.
            val slit = 0.05f * 2f.pow(t)
            val u = (phase / 0.8f).coerceAtMost(1f) * (1f + slit)
            val x1 = l + w * u.coerceIn(0f, 1f)
            val x2 = l + w * (u - slit).coerceIn(0f, 1f)
            drawRect(Color(0xFFFFF4D6), Offset(l, top), Size(w, b - top))
            val curtain = muted
            if (x2 > l) drawRect(curtain, Offset(l, top), Size(x2 - l, b - top))
            if (x1 < r) drawRect(curtain.copy(alpha = 0.85f), Offset(x1, top), Size(r - x1, b - top))
            drawRect(fg, Offset(l, top), Size(w, b - top), style = Stroke(2.dp.toPx()))
            if (x2 > l + 40f) text(second, (l + x2) / 2, (top + b) / 2, color = Color.White, size = 10)
            if (x1 < r - 40f) text(first, (x1 + r) / 2, (top + b) / 2, color = Color.White, size = 10)
            text(film, l, size.height * 0.07f, color = muted, size = 10, align = 0f)
            text(slow, r, size.height * 0.07f, color = muted, size = 10, align = 1f)
            val whole = slit >= 1f
            text(if (whole) flashOk else flashBand, size.width / 2, size.height * 0.85f,
                color = if (whole) good else warn, size = 10, bold = true)
        }
    }
}

// 4. Film speed: each doubling of ISO halves the light the film needs.
private val ISOS = listOf(100, 200, 400, 800)
private val SUN_SPEEDS = listOf("1/125", "1/250", "1/500", "1/1000")

@Composable
private fun FilmSpeed() {
    val needs = stringResource(R.string.d_light_needed)
    val sun = stringResource(R.string.d_iso_sun)
    SliderDiagram(stringResource(R.string.d_iso_desc), 2.4f, ISOS.size, 2,
        label = { "ISO ${ISOS[it]} · " + sun.format(SUN_SPEEDS[it]) }) { k, t ->
        with(k) {
            val rowH = size.height / (ISOS.size + 1)
            val sel = t.roundToInt()
            text(needs, size.width * 0.2f, rowH * 0.5f, color = muted, align = 0f)
            ISOS.forEachIndexed { i, iso ->
                val y = rowH * (i + 1.5f)
                text("ISO $iso", size.width * 0.17f, y, bold = i == sel, color = if (i == sel) accent else fg, align = 1f)
                val len = (size.width * 0.75f) / (1 shl i)
                drawRect(if (i == sel) accent else accent.copy(alpha = 0.3f), Offset(size.width * 0.2f, y - rowH * 0.25f), Size(len, rowH * 0.5f))
                if (i == sel) drawRect(fg, Offset(size.width * 0.2f, y - rowH * 0.25f), Size(len, rowH * 0.5f), style = Stroke(1.5.dp.toPx()))
            }
        }
    }
}

// 5. EV scale from a dark street to snow, with a setting for the chosen level.
private val STANDARD_SPEEDS = listOf(4.0, 2.0, 1.0, 1 / 2.0, 1 / 4.0, 1 / 8.0, 1 / 15.0, 1 / 30.0, 1 / 60.0, 1 / 125.0,
    1 / 250.0, 1 / 500.0, 1 / 1000.0)

/** A usual setting at ISO 100 for a light level: aperture, then the nearest marked speed. */
private fun evSetting(ev: Int): Pair<String, String> {
    val n = when { ev <= 8 -> 2.8; ev <= 13 -> 8.0; else -> 16.0 }
    val seconds = n * n / 2.0.pow(ev)
    val speed = STANDARD_SPEEDS.minBy { abs(ln(it / seconds)) }
    return Exposure.speedLabel(speed) to Exposure.apertureLabel(n)
}

@Composable
private fun EvScale() {
    val marks = listOf(
        5 to stringResource(R.string.d_ev_night), 8 to stringResource(R.string.d_ev_street),
        12 to stringResource(R.string.d_ev_shade), 15 to stringResource(R.string.d_ev_sun), 16 to stringResource(R.string.d_ev_snow),
    )
    val pair = stringResource(R.string.d_ev_pair)
    SliderDiagram(stringResource(R.string.d_ev_desc), 2.4f, 14, 11, label = {
        val ev = it + 4
        val (speed, aperture) = evSetting(ev)
        "EV $ev · " + pair.format(speed, aperture)
    }) { k, t ->
        with(k) {
            val l = size.width * 0.06f
            val r = size.width * 0.94f
            fun x(ev: Float) = l + (r - l) * (ev - 4) / 13f
            val top = size.height * 0.3f
            val barH = size.height * 0.16f
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF1C1B1A), Color(0xFF8A7F70), Color(0xFFFFF4D6)), l, r),
                Offset(l, top), Size(r - l, barH))
            drawRect(fg, Offset(l, top), Size(r - l, barH), style = Stroke(1.5.dp.toPx()))
            for (ev in 4..17) {
                drawLine(line, Offset(x(ev.toFloat()), top + barH), Offset(x(ev.toFloat()), top + size.height * 0.22f), 1.dp.toPx())
                if (ev % 2 == 1 || ev == 16) text(ev.toString(), x(ev.toFloat()), size.height * 0.15f, color = muted, size = 10)
            }
            marks.forEachIndexed { i, (ev, name) ->
                val y = size.height * (if (i % 2 == 0) 0.66f else 0.84f)
                drawLine(line, Offset(x(ev.toFloat()), top + size.height * 0.2f), Offset(x(ev.toFloat()), y - 8f), 1.dp.toPx())
                text(name, x(ev.toFloat()), y, size = 10, align = if (ev >= 15) 0.8f else 0.5f)
            }
            // The chosen level: a pointer over the scale.
            val px = x(t + 4)
            val tri = Path().apply {
                moveTo(px, top - 2f); lineTo(px - 9f, top - 16f); lineTo(px + 9f, top - 16f); close()
            }
            drawPath(tri, accent)
            drawLine(accent, Offset(px, top), Offset(px, top + barH), 3.dp.toPx())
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
                drawRect(fg, Offset(cx - s / 2, size.height * 0.3f - s / 2), Size(s, s), style = Stroke(1.dp.toPx()))
                drawRect(Color(0xFF8C8C8C), Offset(cx - s / 2, size.height * 0.62f - s / 2), Size(s, s))
                drawRect(fg, Offset(cx - s / 2, size.height * 0.62f - s / 2), Size(s, s), style = Stroke(1.dp.toPx()))
                drawLine(muted, Offset(cx, size.height * 0.44f), Offset(cx, size.height * 0.48f), 1.5.dp.toPx())
                text(fixes[i], cx, size.height * 0.9f, color = if (i == 1) good else warn, bold = true)
            }
        }
    }
}

// 7. Focal length: the angle of view, and what fits in the photo.
private val FOCALS = listOf(21f, 28f, 35f, 50f, 90f, 135f)

@Composable
private fun FocalLength() {
    val film = stringResource(R.string.d_film)
    val view = stringResource(R.string.d_view)
    SliderDiagram(stringResource(R.string.d_focal_desc), 2.0f, FOCALS.size, 3, label = {
        val f = FOCALS[it]
        "${f.toInt()} mm · ${Math.round(2 * atan(21.63 / f) * 180 / Math.PI)}°"
    }) { k, t ->
        with(k) {
            val h = size.height
            val f = FOCALS.at(t)
            // Left: the angle of view (diagonal of 24 × 36 mm film), with 50 mm dashed for comparison.
            val ox = size.width * 0.05f
            val oy = h * 0.5f
            drawLine(fg, Offset(ox, oy - h * 0.1f), Offset(ox, oy + h * 0.1f), 3.dp.toPx())
            text(film, ox, oy + h * 0.18f, color = muted, size = 10, align = 0f)
            val reach = minOf(size.width * 0.36f, (h * 0.44f) / tan(atan(21.63 / 21.0)).toFloat())
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            val d50 = reach * 21.63f / 50f
            drawLine(line, Offset(ox, oy), Offset(ox + reach, oy - d50), 1.dp.toPx(), pathEffect = dash)
            drawLine(line, Offset(ox, oy), Offset(ox + reach, oy + d50), 1.dp.toPx(), pathEffect = dash)
            val dy = reach * 21.63f / f
            val fan = Path().apply { moveTo(ox, oy); lineTo(ox + reach, oy - dy); lineTo(ox + reach, oy + dy); close() }
            drawPath(fan, accent.copy(alpha = 0.15f))
            drawPath(fan, accent, style = Stroke(1.5.dp.toPx()))
            // Right: the photo. The same scene, enlarged by focal length ÷ 50.
            val bw = size.width * 0.44f
            val bh = bw * 2f / 3f
            val cx = size.width * 0.73f
            val cy = h * 0.44f
            val box = Offset(cx - bw / 2, cy - bh / 2)
            val u = bh * f / 50f
            clipRect(box.x, box.y, box.x + bw, box.y + bh) {
                val horizon = cy + 0.12f * u
                drawRect(Color(0xFFDCE9F2), box, Size(bw, bh))
                drawRect(Color(0xFFBFD3A0), Offset(box.x, horizon), Size(bw, box.y + bh - horizon))
                drawCircle(Color(0xFFFFB23E), 0.07f * u, Offset(cx + 0.75f * u, cy - 0.3f * u))
                drawLine(Color(0xFF6B4A2B), Offset(cx - 0.5f * u, horizon), Offset(cx - 0.5f * u, horizon - 0.14f * u), 0.03f * u)
                drawCircle(Color(0xFF2E6B35), 0.13f * u, Offset(cx - 0.5f * u, horizon - 0.22f * u))
                drawRect(Color(0xFFC4211A), Offset(cx + 0.3f * u, horizon - 0.18f * u), Size(0.2f * u, 0.18f * u))
                person(cx, horizon + 0.2f * u, 0.36f * u, Color(0xFF141210))
            }
            drawRect(fg, box, Size(bw, bh), style = Stroke(2.dp.toPx()))
            text(view, cx, cy + bh / 2 + h * 0.1f, color = muted, size = 10)
        }
    }
}

// 8. Depth of field: a smaller opening makes a smaller blur disc on the film.
@Composable
private fun DepthCones() {
    val blur = stringResource(R.string.d_blur)
    val sharp = stringResource(R.string.d_sharp_limit)
    SliderDiagram(stringResource(R.string.d_dof_desc), 2.2f, STOPS.size, 0, label = { fNumber(STOPS[it]) }) { k, t ->
        with(k) {
            val h = size.height
            val n = STOPS.at(t)
            val y = h * 0.45f
            val lensX = size.width * 0.14f
            val filmX = size.width * 0.74f
            // The rays of an out-of-focus point meet before the film and spread again.
            val focusX = size.width * 0.62f
            val open = h * 0.8f * 2f / n
            drawLine(fg, Offset(lensX, y - h * 0.42f), Offset(lensX, y + h * 0.42f), 2.dp.toPx())
            drawLine(accent, Offset(lensX, y - open / 2), Offset(lensX, y + open / 2), 5.dp.toPx(), StrokeCap.Butt)
            val spread = open * (filmX - focusX) / (focusX - lensX)
            val rays = Path().apply {
                moveTo(lensX, y - open / 2); lineTo(focusX, y); lineTo(filmX, y + spread / 2)
                lineTo(filmX, y - spread / 2); lineTo(focusX, y); lineTo(lensX, y + open / 2); close()
            }
            drawPath(rays, accent.copy(alpha = 0.18f))
            drawPath(rays, accent, style = Stroke(1.dp.toPx()))
            drawLine(fg, Offset(filmX, y - h * 0.42f), Offset(filmX, y + h * 0.42f), 3.dp.toPx())
            // Sharp limit band (circle of confusion) and the blur disc.
            val limit = h * 0.05f
            val ok = spread <= limit * 1.02f
            drawRect(good.copy(alpha = 0.3f), Offset(filmX + 6f, y - limit / 2), Size(12f, limit))
            drawLine(if (ok) good else bad, Offset(filmX + 26f, y - spread / 2), Offset(filmX + 26f, y + spread / 2), 5.dp.toPx(), StrokeCap.Butt)
            text(fNumber(n), lensX - 8f, y, bold = true, align = 1f)
            text(blur, filmX + 36f, y, color = if (ok) good else bad, size = 10, bold = true, align = 0f)
            text(sharp, size.width * 0.5f, h * 0.95f, color = muted, size = 10)
        }
    }
}

// 9. Rangefinder: turn the ring until the two images meet. The subject is at 3 m.
private val RING_M = listOf(1f, 1.5f, 2f, 3f, 5f, 10f, Float.POSITIVE_INFINITY)
private val RING_LABEL = listOf("1 m", "1.5 m", "2 m", "3 m", "5 m", "10 m", "∞")
private const val SUBJECT_INDEX = 3

@Composable
private fun Rangefinder() {
    val base = stringResource(R.string.d_base)
    val mirror = stringResource(R.string.d_mirror)
    val subject = stringResource(R.string.d_subject)
    val ring = stringResource(R.string.d_ring)
    val two = stringResource(R.string.d_two_images)
    val one = stringResource(R.string.d_images_meet)
    val finder = stringResource(R.string.d_viewfinder)
    // Screen depth for a distance (infinity at the top), and 1/distance for the image shift.
    val depth = RING_M.map { if (it.isInfinite()) 1f else it / (it + 1.2f) }
    val inverse = RING_M.map { if (it.isInfinite()) 0f else 1f / it }
    SliderDiagram(stringResource(R.string.d_rangefinder_desc), 1.9f, RING_M.size, 1,
        label = { "$ring: ${RING_LABEL[it]}" }) { k, t ->
        with(k) {
            val h = size.height
            val by = h * 0.84f
            val ax = size.width * 0.12f
            val bx = size.width * 0.48f
            val far = h * 0.06f
            fun y(d: Float) = by - (by - far) * d
            val sy = y(depth[SUBJECT_INDEX])
            val ry = y(depth.at(t))
            drawRect(panel, Offset(size.width * 0.05f, by - 12f), Size(size.width * 0.5f, 24f))
            drawRect(fg, Offset(size.width * 0.05f, by - 12f), Size(size.width * 0.5f, 24f), style = Stroke(1.dp.toPx()))
            // Fixed window: looks straight at the subject.
            drawLine(good, Offset(ax, by), Offset(ax, sy), 1.5.dp.toPx())
            person(ax, sy + h * 0.06f, h * 0.12f)
            text(subject, ax + 14f, sy - h * 0.02f, size = 10, align = 0f)
            // Turning mirror: points where the ring says.
            drawLine(accent, Offset(bx, by), Offset(ax, ry), 1.5.dp.toPx())
            drawCircle(accent, 5f, Offset(ax, ry))
            drawCircle(good, 8f, Offset(ax, by))
            drawCircle(accent, 8f, Offset(bx, by))
            drawLine(muted, Offset(ax, by + 22f), Offset(bx, by + 22f), 1.dp.toPx())
            text(base, (ax + bx) / 2, by + 34f, color = muted, size = 10)
            text(mirror, bx + 12f, by - 22f, color = accent, size = 10, align = 0f)
            // The viewfinder patch: the second image shifts until it meets the first.
            val vl = size.width * 0.62f
            val vr = size.width * 0.97f
            val vt = h * 0.14f
            val vb = h * 0.62f
            text(finder, (vl + vr) / 2, h * 0.06f, color = muted, size = 10)
            drawRect(Color(0xFFE9E3D6), Offset(vl, vt), Size(vr - vl, vb - vt))
            val shift = (inverse.at(t) - inverse[SUBJECT_INDEX]) * (vr - vl) * 0.6f
            val cx = (vl + vr) / 2
            clipRect(vl, vt, vr, vb) {
                person(cx, vb - (vb - vt) * 0.1f, (vb - vt) * 0.7f, Color(0xFF141210))
                person(cx + shift, vb - (vb - vt) * 0.1f, (vb - vt) * 0.7f, Color(0xFFC4211A).copy(alpha = 0.55f))
            }
            drawRect(fg, Offset(vl, vt), Size(vr - vl, vb - vt), style = Stroke(2.dp.toPx()))
            val meet = abs(shift) < 2f
            text(if (meet) one else two, (vl + vr) / 2, h * 0.74f, color = if (meet) good else warn, size = 10, bold = true)
        }
    }
}

// 10. Latitude of negative and slide film. Slide the exposure error.
private val ERRORS = (-6..6).map { it / 2f }

@Composable
private fun Latitude() {
    val negative = stringResource(R.string.d_negative)
    val slideName = stringResource(R.string.d_slide)
    val less = stringResource(R.string.d_less_light)
    val more = stringResource(R.string.d_more_light)
    val stops = stringResource(R.string.stops_value)
    SliderDiagram(stringResource(R.string.d_latitude_desc), 2.3f, ERRORS.size, 6,
        label = { stops.format(Exposure.stopsLabel(ERRORS[it].toDouble())) }) { k, t ->
        with(k) {
            val l = size.width * 0.24f
            val r = size.width * 0.9f
            fun x(stops: Float) = l + (r - l) * (stops + 3f) / 6f
            for (s in -3..3) {
                drawLine(line, Offset(x(s.toFloat()), size.height * 0.16f), Offset(x(s.toFloat()), size.height * 0.74f), 1.dp.toPx(),
                    pathEffect = if (s == 0) null else PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
                text((if (s > 0) "+" else "") + s, x(s.toFloat()), size.height * 0.08f, color = muted, size = 10)
            }
            val e = ERRORS.at(t)
            val rows = listOf(Triple(negative, -1f, 3f), Triple(slideName, -0.5f, 0.5f))
            rows.forEachIndexed { i, (name, a, b) ->
                val y = size.height * (0.32f + i * 0.28f)
                text(name, l - 8f, y, bold = true, size = 10, align = 1f)
                drawRect(good.copy(alpha = 0.75f), Offset(x(a), y - size.height * 0.08f), Size(x(b) - x(a), size.height * 0.16f))
                val inside = e >= a - 0.01f && e <= b + 0.01f
                text(if (inside) "✓" else "✗", size.width * 0.96f, y, color = if (inside) good else bad, size = 14, bold = true)
            }
            drawLine(accent, Offset(x(e), size.height * 0.14f), Offset(x(e), size.height * 0.76f), 3.dp.toPx())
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
                drawRoundRect(fg, Offset(cx - fw / 2, size.height * 0.62f - fh / 2), Size(fw, fh), CornerRadius(4f), style = Stroke(1.dp.toPx()))
                text(label, cx, size.height * 0.88f, color = if (i == 1) good else warn, size = 10, bold = true)
            }
        }
    }
}
