package app.obtura.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import app.obtura.model3d.LeicaModel
import app.obtura.model3d.Material
import app.obtura.model3d.Part
import app.obtura.model3d.Renderer3d
import kotlinx.coroutines.launch

/**
 * The IIIf in 3D. Drag to turn it; tap a part to select it. Selecting a part from outside turns the
 * camera so the part faces you. Drawn with the app's own simple renderer (no 3D library).
 */
@Composable
fun Model3dView(selected: Part?, description: String, onSelect: (Part?) -> Unit, modifier: Modifier = Modifier, marks: Color = Color(0xFF1C1B1A)) {
    val yaw = remember { Animatable(200f) }
    val pitch = remember { Animatable(30f) }
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val outline = MaterialTheme.colorScheme.outline
    val dark = isSystemInDarkTheme()
    val measurer = rememberTextMeasurer()
    // Last drawn faces, for tap tests. Kept outside the state system: drawing must not recompose.
    val last = remember { arrayOf<List<app.obtura.model3d.Projected>>(emptyList()) }

    LaunchedEffect(selected) {
        val p = selected ?: return@LaunchedEffect
        val target = Renderer3d.nearestAngle(yaw.value.toDouble(), p.yaw).toFloat()
        launch { yaw.animateTo(target, tween(700)) }
        launch { pitch.animateTo(p.pitch.toFloat(), tween(700)) }
    }

    Canvas(
        modifier.fillMaxWidth().aspectRatio(1.35f)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    scope.launch {
                        yaw.snapTo(yaw.value - drag.x * 0.4f)
                        pitch.snapTo((pitch.value + drag.y * 0.4f).coerceIn(-85f, 85f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { p -> onSelect(Renderer3d.hit(last[0], p.x, p.y)) }
            },
    ) {
        val faces = Renderer3d.project(LeicaModel.faces, yaw.value.toDouble(), pitch.value.toDouble(), size.width, size.height)
        last[0] = faces
        val edge = Stroke(0.6.dp.toPx())
        for (f in faces) {
            val base = if (f.material == Material.MARK) marks else colour(f.material, dark)
            val lit = lerp(Color.Black, base, f.light.toFloat().coerceIn(0f, 1.2f).coerceAtMost(1f))
            val fill = if (selected != null && f.part == selected) lerp(lit, accent, 0.65f) else lit
            val path = Path().apply {
                moveTo(f.xs[0], f.ys[0])
                for (i in 1 until f.xs.size) lineTo(f.xs[i], f.ys[i])
                close()
            }
            drawPath(path, fill)
            drawPath(path, fill, style = edge)
        }
        // Part numbers, as in the list below the model.
        val labels = Renderer3d.labels(LeicaModel.anchors, yaw.value.toDouble(), pitch.value.toDouble(), size.width, size.height)
        for (l in labels) {
            val on = l.part == selected
            val r = (if (on) 13 else 10).dp.toPx()
            drawCircle(if (on) accent else Color(0xCC1E1B18), r, Offset(l.x, l.y))
            drawCircle(outline, r, Offset(l.x, l.y), style = Stroke(1.dp.toPx()))
            val t = measurer.measure((l.part.ordinal + 1).toString(),
                TextStyle(color = if (on) onAccent else Color.White, fontSize = (if (on) 12 else 10).sp, fontWeight = FontWeight.Bold))
            drawText(t, topLeft = Offset(l.x - t.size.width / 2f, l.y - t.size.height / 2f))
        }
    }
}

private fun colour(m: Material, dark: Boolean): Color = when (m) {
    Material.CHROME -> if (dark) Color(0xFFB8B4AE) else Color(0xFFD9D5CF)
    Material.LEATHER -> Color(0xFF2C2926)
    Material.GLASS -> Color(0xFF4F6A7A)
    Material.BLACK -> Color(0xFF1C1B1A)
    Material.MARK -> Color(0xFF1C1B1A)
}
