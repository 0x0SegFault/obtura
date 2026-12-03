package app.obtura.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.obtura.R
import app.obtura.data.AppData
import app.obtura.ui.theme.LocalPrint
import app.obtura.ui.theme.Typewriter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Newspaper masthead: the name, a thick and a thin rule, and a typed dateline (today and the loaded film).
 */
@Composable
fun Masthead(data: AppData, onSettings: () -> Unit) {
    val ink = LocalPrint.current.ink
    Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp)) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(
                stringResource(R.string.app_name).uppercase(),
                Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.displaySmall, letterSpacing = 0.18.em,
            )
            IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(Icons.Outlined.Settings, stringResource(R.string.settings))
            }
        }
        HorizontalDivider(thickness = 3.dp, color = ink)
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(thickness = 1.dp, color = ink)
        val date = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())) }
        val roll = data.rolls.firstOrNull { !it.finished }
        val film = if (roll == null) stringResource(R.string.dateline_none) else stringResource(
            R.string.dateline_roll, roll.film.ifBlank { "ISO ${roll.iso}" },
            roll.nextFrame.coerceAtMost(roll.exposures), roll.exposures,
        )
        Text(
            "$date · $film".uppercase(),
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            fontFamily = Typewriter, fontSize = 11.sp, letterSpacing = 0.04.em, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        HorizontalDivider(thickness = 1.dp, color = ink)
    }
}
