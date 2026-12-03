package app.obtura.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

private val TIPS = listOf(
    R.string.tip1, R.string.tip2, R.string.tip3, R.string.tip4,
    R.string.tip5, R.string.tip6, R.string.tip7, R.string.tip8,
)

/**
 * Newspaper masthead: the name, a thick and a thin rule, a typed dateline (today and the loaded film),
 * and a red ticker with photo tips. Tap the ticker to stop it.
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
            R.string.dateline_roll, roll.film.ifBlank { stringResource(R.string.film_unnamed) }, roll.iso,
            roll.nextFrame.coerceAtMost(roll.exposures), roll.exposures,
        )
        Text(
            "$date · $film".uppercase(),
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            fontFamily = Typewriter, fontSize = 11.sp, letterSpacing = 0.04.em, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        HorizontalDivider(thickness = 1.dp, color = ink)
        Spacer(Modifier.height(6.dp))
        Ticker()
    }
}

@Composable
private fun Ticker() {
    var running by rememberSaveable { mutableStateOf(true) }
    val text = TIPS.map { stringResource(it).uppercase() }.joinToString("   ▲   ", prefix = "▲   ")
    Box(
        Modifier.fillMaxWidth().background(Color(0xFFC4211A))
            .clickable(onClickLabel = stringResource(R.string.ticker_pause)) { running = !running }
            .padding(vertical = 5.dp),
    ) {
        Text(
            text,
            if (running) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 800, velocity = 34.dp) else Modifier.padding(horizontal = 8.dp),
            color = Color.White, fontFamily = Typewriter, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1,
            overflow = if (running) TextOverflow.Clip else TextOverflow.Ellipsis,
        )
    }
}
