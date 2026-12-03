package app.obtura.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.obtura.R
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import app.obtura.camera.Gear
import app.obtura.data.AppData
import app.obtura.data.Units
import app.obtura.exposure.Exposure
import app.obtura.focus.DepthOfField
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln

private val METRES = listOf(1.0, 1.2, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 7.0, 10.0, 15.0, 20.0)
private const val FOOT = 0.3048
private val FEET = listOf(3.5, 4.0, 5.0, 6.0, 7.0, 8.0, 10.0, 12.0, 15.0, 20.0, 25.0, 30.0, 50.0, 100.0)

fun distanceText(m: Double?, units: Units, infinity: String): String = when {
    m == null || m > 1000 -> infinity
    units == Units.FEET -> String.format(Locale.getDefault(), "%.0f ft", m / FOOT)
    m < 10 -> String.format(Locale.getDefault(), "%.1f m", m)
    else -> String.format(Locale.getDefault(), "%.0f m", m)
}

@Composable
fun FocusScreen(data: AppData) {
    val lens = data.lens()
    val circle = data.body().format.circleMm
    val units = data.settings.units
    val marks = if (units == Units.FEET) FEET.map { it * FOOT } else METRES
    var a by remember { mutableIntStateOf(lens.apertures.indexOf(8.0).coerceAtLeast(0).coerceAtMost(lens.apertures.lastIndex)) }
    var d by remember { mutableIntStateOf(marks.indexOfFirst { it >= 3.0 }) }
    val aperture = lens.apertures[a.coerceAtMost(lens.apertures.lastIndex)]
    val focus = marks[d]
    val zone = DepthOfField.zone(lens.focalMm, aperture, focus, circle)
    val inf = stringResource(R.string.infinity)
    val h = DepthOfField.hyperfocalM(lens.focalMm, aperture, circle)
    val hZone = DepthOfField.zone(lens.focalMm, aperture, h, circle)

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionCard(title = stringResource(R.string.focus_title), icon = Icons.Outlined.CenterFocusStrong) {
            Hint(stringResource(R.string.focus_intro))
            Text(stringResource(R.string.label_aperture), style = MaterialTheme.typography.labelLarge)
            ChoiceChips(lens.apertures.map { Exposure.apertureLabel(it) }, a) { a = it }
            Text(stringResource(R.string.focus_distance), style = MaterialTheme.typography.labelLarge)
            Stepper(distanceText(focus, units, inf), d > 0, d < marks.lastIndex, { d-- }, { d++ })
            val range = stringResource(R.string.sharp_from_to, distanceText(zone.nearM, units, inf), distanceText(zone.farM, units, inf))
            Text(range, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            ZoneBar(zone.nearM, zone.farM, focus, range) { m ->
                d = marks.indices.minBy { kotlin.math.abs(ln(marks[it]) - ln(m)) }
            }
            Hint(stringResource(R.string.focus_drag))
            Hint(stringResource(R.string.focus_rule))
        }
        SectionCard(title = stringResource(R.string.hyperfocal_title)) {
            Text(stringResource(R.string.hyperfocal_text, Exposure.apertureLabel(aperture), distanceText(h, units, inf),
                distanceText(hZone.nearM, units, inf)))
            Hint(stringResource(R.string.hyperfocal_scale, Exposure.apertureLabel(aperture)))
        }
        SectionCard(title = stringResource(R.string.zone_title), icon = Icons.Outlined.DirectionsWalk) {
            Hint(stringResource(R.string.zone_intro))
            listOf(8.0 to 3.0, 11.0 to 4.0, 16.0 to 5.0).filter { it.first in lens.apertures }.forEach { (n, s) ->
                val z = DepthOfField.zone(lens.focalMm, n, s, circle)
                Text(stringResource(R.string.zone_line, Exposure.apertureLabel(n), distanceText(s, units, inf),
                    distanceText(z.nearM, units, inf), distanceText(z.farM, units, inf)))
            }
        }
        Hint(stringResource(R.string.focus_footer, lens.focalMm.toInt(), circle.toString()))
    }
}

/**
 * Distance line from 0.7 m to 60 m on a log scale: the sharp zone in colour, the focus point as a tick.
 * Tap or drag on it to choose the focus distance ([onPick] gets metres).
 */
@Composable
private fun ZoneBar(near: Double, far: Double?, focus: Double, description: String, onPick: (Double) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val tick = MaterialTheme.colorScheme.onSurface
    val lo = ln(0.7)
    val hi = ln(60.0)
    val pick by rememberUpdatedState(onPick)
    fun metres(x: Float, width: Int) = exp(lo + (x / width).coerceIn(0f, 1f) * (hi - lo))
    Canvas(Modifier.fillMaxWidth().height(40.dp).semantics { contentDescription = description }
        .pointerInput(Unit) { detectTapGestures { pick(metres(it.x, size.width)) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume(); pick(metres(change.position.x, size.width)) } }) {
        fun x(m: Double) = (((ln(m.coerceIn(0.7, 60.0)) - lo) / (hi - lo)) * size.width).toFloat()
        val y = size.height / 2 - 8.dp.toPx()
        val bar = 16.dp.toPx()
        drawRoundRect(track, Offset(0f, y), Size(size.width, bar), CornerRadius(bar / 2))
        val x0 = x(near)
        val x1 = if (far == null) size.width else x(far)
        drawRoundRect(accent, Offset(x0, y), Size((x1 - x0).coerceAtLeast(4f), bar), CornerRadius(bar / 2))
        val xf = x(focus)
        drawLine(tick, Offset(xf, 0f), Offset(xf, size.height), strokeWidth = 3.dp.toPx())
        drawCircle(tick, 6.dp.toPx(), Offset(xf, size.height / 2))
    }
}
