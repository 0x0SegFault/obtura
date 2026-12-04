package app.obtura.ui

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.obtura.R
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import app.obtura.ui.theme.LocalPrint
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.BorderStroke
import app.obtura.ui.theme.BoxShape
import app.obtura.model3d.Part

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
const val MANUALS_URL = "https://www.cameramanuals.org"

private val generalTopics = listOf(
    Topic(R.string.ga_drill_title, R.string.ga_drill_body),
    Topic(R.string.ga_dials_title, R.string.ga_dials_body),
    Topic(R.string.ga_load_title, R.string.ga_load_body),
    Topic(R.string.ga_unload_title, R.string.ga_unload_body),
    Topic(R.string.ga_care_title, R.string.ga_care_body),
)

@Composable
fun GuideScreen(data: app.obtura.data.AppData, onCameras: () -> Unit) {
    val context = LocalContext.current
    val body = data.body()
    val iiif = body.guide == app.obtura.camera.Guide.LEICA_IIIF
    var selected by rememberSaveable { mutableStateOf<Part?>(null) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (iiif) {
            SectionCard(title = stringResource(R.string.g_map_title)) {
                Hint(stringResource(R.string.g_map3d_intro))
                val red = body.id == app.obtura.camera.Gear.IIIF_RED.id
                Model3dView(selected, stringResource(R.string.g_map_desc), onSelect = { selected = it },
                    marks = if (red) androidx.compose.ui.graphics.Color(0xFFC4211A) else androidx.compose.ui.graphics.Color(0xFF1C1B1A))
                Hint(stringResource(if (red) R.string.g_dial_red else R.string.g_dial_black))
                val sel = selected
                if (sel != null) {
                    val (name, what) = controls[sel.ordinal]
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("${sel.ordinal + 1}. " + stringResource(name), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(what), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                controls.forEachIndexed { i, (name, what) ->
                    val part = Part.entries[i]
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { selected = part; scope.launch { scroll.animateScrollTo(0) } }.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("${i + 1}", style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 20.dp))
                        Column {
                            Text(stringResource(name), style = MaterialTheme.typography.bodyLarge,
                                color = if (part == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Hint(stringResource(what))
                        }
                    }
                }
            }
            TopicList(cameraTopics)
            SectionCard(title = stringResource(R.string.g_manual_title), icon = Icons.AutoMirrored.Outlined.MenuBook) {
                Text(stringResource(R.string.g_manual_text))
                OutlinedButton(shape = BoxShape, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, MANUAL_URL.toUri())) }
                }) { Text(stringResource(R.string.g_manual_open)) }
                Hint(MANUAL_URL)
            }
        } else {
            SectionCard(title = body.name.substringBefore(":")) {
                Text(stringResource(R.string.ga_intro))
                OutlinedButton(shape = BoxShape, onClick = onCameras) { Text(stringResource(R.string.camera_change)) }
            }
            TopicList(generalTopics)
            SectionCard(title = stringResource(R.string.ga_manual_title), icon = Icons.AutoMirrored.Outlined.MenuBook) {
                Text(stringResource(R.string.ga_manual_text))
                OutlinedButton(shape = BoxShape, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, MANUALS_URL.toUri())) }
                }) { Text(stringResource(R.string.g_manual_open)) }
                Hint(MANUALS_URL)
            }
        }
    }
}

/**
 * Topics as one compact list, like the index of a booklet: a numbered line per topic.
 * Tap a line to open it under its title; the others stay closed.
 */
@Composable
fun TopicList(topics: List<Topic>, openFirst: Boolean = false) {
    val print = LocalPrint.current
    Surface(
        shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest, border = BorderStroke(2.dp, print.ink),
        modifier = Modifier.fillMaxWidth().inkShadow(print.shadow).padding(end = 5.dp, bottom = 5.dp),
    ) {
        Column {
            topics.forEachIndexed { i, t ->
                if (i > 0) HorizontalDivider(color = print.ink.copy(alpha = 0.25f))
                TopicRow(t, i + 1, startOpen = openFirst && i == 0)
            }
        }
    }
}

@Composable
private fun TopicRow(topic: Topic, number: Int, startOpen: Boolean) {
    var open by rememberSaveable(topic.title) { mutableStateOf(startOpen) }
    Column(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) { open = !open }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(String.format(java.util.Locale.ROOT, "%02d", number), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 30.dp))
            Text(stringResource(topic.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                stringResource(if (open) R.string.collapse else R.string.expand))
        }
        if (open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LearnDiagram(topic.title)
                TopicBody(topic)
            }
        }
    }
}

/** The body lines are split on new lines: numbered steps, bullets, or paragraphs. */
@Composable
private fun TopicBody(topic: Topic) {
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
