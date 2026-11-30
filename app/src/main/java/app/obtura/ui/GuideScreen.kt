package app.obtura.ui

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.compose.ui.unit.sp
import app.obtura.R

/** A topic: a title and a body. Bodies use one line per step or fact. */
data class Topic(@StringRes val title: Int, @StringRes val body: Int)

private val cameraTopics = listOf(
    Topic(R.string.g_drill_title, R.string.g_drill_body),
    Topic(R.string.g_dials_title, R.string.g_dials_body),
    Topic(R.string.g_lens_title, R.string.g_lens_body),
    Topic(R.string.g_rangefinder_title, R.string.g_rangefinder_body),
    Topic(R.string.g_load_title, R.string.g_load_body),
    Topic(R.string.g_unload_title, R.string.g_unload_body),
    Topic(R.string.g_flash_title, R.string.g_flash_body),
    Topic(R.string.g_care_title, R.string.g_care_body),
)

const val MANUAL_URL = "https://www.cameramanuals.org/leica_pdf/leica_if_iif_iiif.pdf"

@Composable
fun GuideScreen() {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(title = stringResource(R.string.g_map_title)) {
            Hint(stringResource(R.string.g_map_intro))
            TopPlate()
            controls.forEachIndexed { i, (name, what) ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.widthIn(min = 20.dp))
                    Column {
                        Text(stringResource(name), style = MaterialTheme.typography.bodyLarge)
                        Hint(stringResource(what))
                    }
                }
            }
        }
        cameraTopics.forEach { TopicCard(it) }
        SectionCard(title = stringResource(R.string.g_manual_title), icon = Icons.AutoMirrored.Outlined.MenuBook) {
            Text(stringResource(R.string.g_manual_text))
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, MANUAL_URL.toUri())) }
            }) { Text(stringResource(R.string.g_manual_open)) }
            Hint(MANUAL_URL)
        }
    }
}

/** Expandable card; the body lines are split on new lines and shown as a list. */
@Composable
fun TopicCard(topic: Topic, startOpen: Boolean = false) {
    var open by rememberSaveable(topic.title) { mutableStateOf(startOpen) }
    SectionCard(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(role = Role.Button) { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(topic.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                stringResource(if (open) R.string.collapse else R.string.expand))
        }
        if (open) {
            stringResource(topic.body).split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                val numbered = Regex("^(\\d+)\\. (.*)").find(line)
                if (numbered != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(numbered.groupValues[1], style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 20.dp))
                        Text(numbered.groupValues[2], style = MaterialTheme.typography.bodyMedium)
                    }
                } else if (line.startsWith("• ")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 20.dp))
                        Text(line.removePrefix("• "), style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Controls in the order of the numbers on the drawing. */
private val controls = listOf(
    R.string.c_rewind to R.string.c_rewind_what,
    R.string.c_eyepiece to R.string.c_eyepiece_what,
    R.string.c_shoe to R.string.c_shoe_what,
    R.string.c_fast_dial to R.string.c_fast_dial_what,
    R.string.c_ar_lever to R.string.c_ar_lever_what,
    R.string.c_release to R.string.c_release_what,
    R.string.c_wind to R.string.c_wind_what,
    R.string.c_slow_dial to R.string.c_slow_dial_what,
    R.string.c_lens to R.string.c_lens_what,
    R.string.c_windows to R.string.c_windows_what,
    R.string.c_base to R.string.c_base_what,
)

/**
 * The IIIf seen from above, back towards you, lens away from you. Own simple drawing (not a copy of
 * the manual); positions follow the Leitz instructions, pages 2-3 and 16.
 */
@Composable
private fun TopPlate() {
    val body = MaterialTheme.colorScheme.surfaceVariant
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val measurer = rememberTextMeasurer()
    val desc = stringResource(R.string.g_map_desc)
    val back = stringResource(R.string.g_map_back)
    val front = stringResource(R.string.g_map_front)
    Canvas(Modifier.fillMaxWidth().aspectRatio(2.1f).semantics { contentDescription = desc }) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(1.5.dp.toPx())
        // Body (top plate) from 10% to 90% of the width; back edge at the bottom.
        val top = h * 0.36f
        val bottom = h * 0.80f
        drawRoundRect(body, Offset(w * 0.06f, top), Size(w * 0.88f, bottom - top), CornerRadius((bottom - top) / 2))
        drawRoundRect(line, Offset(w * 0.06f, top), Size(w * 0.88f, bottom - top), CornerRadius((bottom - top) / 2), style = stroke)
        // Lens, pointing away (up in the drawing), slightly right of centre.
        val lensW = w * 0.17f
        val lensX = w * 0.50f - lensW / 2
        drawRect(body, Offset(lensX, h * 0.08f), Size(lensW, top - h * 0.08f))
        drawRect(line, Offset(lensX, h * 0.08f), Size(lensW, top - h * 0.08f), style = stroke)
        fun knob(cx: Float, r: Float) {
            drawCircle(body, r, Offset(cx, (top + bottom) / 2))
            drawCircle(line, r, Offset(cx, (top + bottom) / 2), style = stroke)
        }
        knob(w * 0.15f, h * 0.15f) // rewind
        knob(w * 0.85f, h * 0.15f) // wind
        knob(w * 0.66f, h * 0.11f) // fast dial
        // Twin eyepiece on the back edge, shoe in the middle.
        drawRect(line, Offset(w * 0.26f, bottom - h * 0.07f), Size(w * 0.14f, h * 0.07f), style = stroke)
        drawRect(line, Offset(w * 0.44f, top + h * 0.12f), Size(w * 0.12f, h * 0.18f), style = stroke)
        // Release button, front right.
        drawCircle(line, h * 0.04f, Offset(w * 0.77f, top + h * 0.07f), style = stroke)

        fun label(n: Int, x: Float, y: Float) {
            val r = 10.dp.toPx()
            drawCircle(accent, r, Offset(x, y))
            val t = measurer.measure(n.toString(), TextStyle(color = onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            drawText(t, topLeft = Offset(x - t.size.width / 2f, y - t.size.height / 2f))
        }
        label(1, w * 0.15f, top - h * 0.08f)
        label(2, w * 0.33f, bottom + h * 0.08f)
        label(3, w * 0.50f, (top + bottom) / 2 + h * 0.02f)
        label(4, w * 0.66f, bottom + h * 0.02f)
        label(5, w * 0.71f, top - h * 0.10f)
        label(6, w * 0.81f, top - h * 0.08f)
        label(7, w * 0.85f, bottom + h * 0.08f)
        label(8, w * 0.61f, top - h * 0.10f)
        label(9, w * 0.50f, h * 0.05f + 12.dp.toPx())
        label(10, w * 0.24f, top - h * 0.18f)
        label(11, w * 0.94f, bottom + h * 0.12f)
        drawCaption(measurer, back, w / 2, h - 2.dp.toPx(), line)
        drawCaption(measurer, front, w * 0.06f, 2.dp.toPx(), line, left = true)
    }
}

private fun DrawScope.drawCaption(
    measurer: androidx.compose.ui.text.TextMeasurer, text: String, x: Float, y: Float, color: Color, left: Boolean = false,
) {
    val t = measurer.measure(text, TextStyle(color = color, fontSize = 11.sp))
    val dx = if (left) 0f else t.size.width / 2f
    val dy = if (y < 10f) 0f else t.size.height.toFloat()
    drawText(t, topLeft = Offset(x - dx, y - dy))
}
