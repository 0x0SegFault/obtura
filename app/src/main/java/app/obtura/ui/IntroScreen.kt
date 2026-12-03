package app.obtura.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CameraRoll
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.obtura.R
import app.obtura.ui.theme.BoxShape
import app.obtura.camera.Gear
import app.obtura.data.Settings

private data class Page(val icon: ImageVector, val title: Int, val body: Int)

private val pages = listOf(
    Page(Icons.Outlined.CameraAlt, R.string.intro1_title, R.string.intro1_body),
    Page(Icons.Outlined.WbSunny, R.string.intro2_title, R.string.intro2_body),
    Page(Icons.Outlined.CameraRoll, R.string.intro3_title, R.string.intro3_body),
    Page(Icons.Outlined.School, R.string.intro4_title, R.string.intro4_body),
    Page(Icons.Outlined.Lock, R.string.intro5_title, R.string.intro5_body),
)

/** Short tour. The last page asks which dial the camera has; it can be changed in Settings. */
@Composable
fun IntroScreen(settings: Settings, onBody: (String) -> Unit, onDone: (openCameras: Boolean) -> Unit) {
    var other by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val last = pages.size
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.padding(top = 24.dp))
            if (page < last) {
                val p = pages[page]
                IconBadge(p.icon, MaterialTheme.colorScheme.primary, 72.dp)
                Text(stringResource(p.title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(p.body), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(stringResource(R.string.intro_dial_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.intro_dial_body), style = MaterialTheme.typography.bodyLarge)
                val known = Gear.bodies.filter { !it.id.startsWith("any_") }.map { it.name.substringBefore(" (") }.distinct()
                Hint(stringResource(R.string.intro_known, known.joinToString(", ")))
                val ids = listOf(Gear.IIIF_RED.id, Gear.IIIF_BLACK.id, "other", "any_1000")
                val current = if (other) 2 else ids.indexOf(settings.bodyId).let { if (it < 0) 2 else it }
                ChoiceChips(listOf(stringResource(R.string.body_red), stringResource(R.string.body_black),
                    stringResource(R.string.body_other), stringResource(R.string.body_none)), current) { i ->
                    other = i == 2
                    if (i != 2) onBody(ids[i])
                }
                Hint(stringResource(when (current) {
                    2 -> R.string.intro_dial_other
                    3 -> R.string.intro_no_model
                    else -> R.string.body_which
                }))
            }
        }
        Text(stringResource(R.string.intro_page, page + 1, last + 1), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) TextButton(onClick = { page-- }) { Text(stringResource(R.string.back)) }
            Spacer(Modifier.weight(1f))
            if (page < last) {
                TextButton(onClick = { onDone(false) }) { Text(stringResource(R.string.skip)) }
                Button(shape = BoxShape, onClick = { page++ }) { Text(stringResource(R.string.next)) }
            } else {
                Button(shape = BoxShape, onClick = { onDone(other) }) { Text(stringResource(R.string.start)) }
            }
        }
    }
}
