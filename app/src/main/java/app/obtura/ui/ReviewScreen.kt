package app.obtura.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.obtura.R
import app.obtura.LockGate
import app.obtura.data.ScanFlag
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import app.obtura.ui.theme.LocalSignal
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.BorderStroke
import app.obtura.ui.theme.LocalPrint
import app.obtura.ui.theme.BoxShape
import app.obtura.data.AppData
import app.obtura.data.Frame
import app.obtura.data.LightSource
import app.obtura.data.Result
import app.obtura.data.Review
import app.obtura.data.Roll
import app.obtura.data.Tip
import app.obtura.exposure.Exposure

/** Reminder for a finished roll: when the photos are back from the lab, review them. */
@Composable
fun ReviewReminder(data: AppData, vm: MainViewModel, onOpen: () -> Unit) {
    val snoozed by vm.reviewSnoozed.collectAsState()
    val roll = Review.pending(data.rolls.filter { it.id !in snoozed }) ?: return
    SectionCard(title = stringResource(R.string.review_reminder_title), icon = Icons.Outlined.Science) {
        Text(stringResource(R.string.review_reminder_text, roll.film.ifBlank { stringResource(R.string.film_unnamed) }, roll.frames.size))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(shape = BoxShape, onClick = { vm.reviewing.value = roll.id; onOpen() }) { Text(stringResource(R.string.review_start)) }
            OutlinedButton(shape = BoxShape, onClick = { vm.reviewSnoozed.value += roll.id }) { Text(stringResource(R.string.review_skip)) }
        }
    }
}

internal val RESULTS = listOf(
    Result.GOOD to R.string.result_good,
    Result.TOO_DARK to R.string.result_dark,
    Result.TOO_LIGHT to R.string.result_light,
    Result.BLURRY to R.string.result_blurry,
    Result.OUT_OF_FOCUS to R.string.result_focus,
)

/** Rate each developed photo against its note; Obtura says what to change next time. */
@Composable
fun ReviewScreen(vm: MainViewModel, data: AppData, roll: Roll, onBack: () -> Unit) {
    var viewing by remember { mutableStateOf<String?>(null) }
    val busy by vm.busy.collectAsState()
    val pending by vm.pendingScans.collectAsState()
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(80)) { uris ->
        if (uris.isNotEmpty()) vm.importScans(roll.id, uris)
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importScans(roll.id, uris)
    }
    val body = data.body()
    val lens = data.lens()
    val advice = Review.advise(roll.frames, lens.focalMm)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleLarge)
                Hint(roll.film + " · ISO ${roll.iso}" + if (roll.camera.isNotBlank()) " · " + roll.camera else "")
            }
        }
        Hint(stringResource(R.string.review_intro))
        SectionCard(title = stringResource(R.string.scans_title), icon = Icons.Outlined.PhotoLibrary) {
            Hint(stringResource(R.string.scans_intro))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(shape = BoxShape, enabled = !busy, onClick = {
                    LockGate.skipNextLock()
                    pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(stringResource(R.string.scans_from_photos)) }
                OutlinedButton(shape = BoxShape, enabled = !busy, onClick = {
                    LockGate.skipNextLock()
                    pickFiles.launch(arrayOf("image/*"))
                }) { Text(stringResource(R.string.scans_from_files)) }
            }
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Hint(stringResource(R.string.scans_reading))
            }
        }
        roll.frames.forEach { f ->
            FrameReview(vm, f, onPhoto = { id -> viewing = id }, onRate = { r -> vm.rateFrame(roll.id, f.number, if (f.result == r) null else r) },
                onIntended = { vm.setIntended(roll.id, f.number, !f.intended) },
                fixText = Review.fix(f, body, lens)?.let { fix ->
                    stringResource(R.string.review_fix, Exposure.speedLabel(fix.seconds), Exposure.apertureLabel(fix.aperture))
                })
        }
        SectionCard(title = stringResource(R.string.review_advice_title)) {
            if (advice.rated == 0) {
                Hint(stringResource(R.string.review_none_rated))
            } else {
                Text(stringResource(R.string.review_score, advice.good, advice.rated), fontWeight = FontWeight.Bold)
                advice.tips.forEach { t -> Text("• " + stringResource(tipText(t)), style = MaterialTheme.typography.bodyMedium) }
                advice.meterChange?.let { change ->
                    val next = Review.applyChange(data.settings.calibrationEv, change)
                    Hint(stringResource(R.string.review_correction, Exposure.stopsLabel(data.settings.calibrationEv), Exposure.stopsLabel(next)))
                    Button(shape = BoxShape, onClick = { vm.applyMeterChange(change) }) { Text(stringResource(R.string.review_apply)) }
                }
            }
            OutlinedButton(shape = BoxShape, onClick = { vm.markReviewed(roll.id); onBack() }) { Text(stringResource(R.string.review_done)) }
        }
    }
    viewing?.let { id -> PhotoViewer(vm, id) { viewing = null } }
    pending?.takeIf { it.rollId == roll.id }?.let { p -> ScanMatchDialog(vm, p, roll) { vm.pendingScans.value = null } }
}

private fun tipText(t: Tip) = when (t) {
    Tip.METER_MORE_LIGHT -> R.string.tip_meter_more
    Tip.METER_LESS_LIGHT -> R.string.tip_meter_less
    Tip.SUNNY_DARKER -> R.string.tip_sunny_darker
    Tip.SUNNY_BRIGHTER -> R.string.tip_sunny_brighter
    Tip.SLOW_SPEED -> R.string.tip_slow_speed
    Tip.HOLD_STILL -> R.string.tip_hold_still
    Tip.FOCUS_WIDE -> R.string.tip_focus_wide
    Tip.FOCUS_CHECK -> R.string.tip_focus_check
    Tip.MORE_LIGHT -> R.string.tip_more_light
    Tip.LESS_LIGHT -> R.string.tip_less_light
    Tip.ALL_GOOD -> R.string.tip_all_good
}

@Composable
private fun FrameReview(
    vm: MainViewModel, f: Frame, onPhoto: (String) -> Unit, onRate: (Result) -> Unit, onIntended: () -> Unit, fixText: String?,
) {
    Surface(shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.5.dp, LocalPrint.current.ink), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The developed photo (scan) next to what the phone saw.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                f.scan?.let { id ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilmFrame(f.number) { Box(Modifier.clickable { onPhoto(id) }) { Thumbnail(vm, id, 104) } }
                        Hint(stringResource(R.string.scans_label_scan))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (f.scan == null) {
                        FilmFrame(f.number) { Box(Modifier.clickable(enabled = f.photo != null) { f.photo?.let(onPhoto) }) { Thumbnail(vm, f.photo, 80) } }
                    } else if (f.photo != null) {
                        Box(Modifier.padding(top = 12.dp).clickable { onPhoto(f.photo!!) }) { Thumbnail(vm, f.photo, 80) }
                        Hint(stringResource(R.string.scans_label_phone))
                    }
                }
            }
            Text(stringResource(R.string.frame_number, f.number) + " · " +
                (listOfNotNull(f.seconds?.let(Exposure::speedLabel), f.aperture?.let(Exposure::apertureLabel)).joinToString(" · ")
                    .ifBlank { stringResource(R.string.frame_not_noted) }),
                style = MaterialTheme.typography.titleSmall)
            if (f.note.isNotBlank()) Text(f.note, style = MaterialTheme.typography.bodyMedium)
            if (f.seconds != null) Hint(stringResource(when (f.source) {
                LightSource.METER -> R.string.source_was_meter
                LightSource.SUNNY -> R.string.source_was_sunny
                LightSource.MANUAL -> R.string.source_was_manual
            }) + (f.ev100?.let { " · EV " + Exposure.stopsLabel(Exposure.thirds(it)).removePrefix("+") } ?: ""))
            if (f.scanFlags.isNotEmpty()) {
                val flags = f.scanFlags.map { flagText(it) }.joinToString(" ")
                Text(stringResource(R.string.scans_flags, flags),
                    color = LocalSignal.current.warn, style = MaterialTheme.typography.bodySmall)
            }
            ResultStamp(f)
            ChoiceChips(RESULTS.map { stringResource(it.second) }, RESULTS.indexOfFirst { it.first == f.result }) { onRate(RESULTS[it].first) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = f.intended, onClick = onIntended, shape = BoxShape,
                    label = { Text(stringResource(R.string.on_purpose)) })
                Spacer(Modifier.width(8.dp))
                Hint(stringResource(R.string.on_purpose_hint), Modifier.weight(1f))
            }
            if (fixText != null && !f.intended) Text(fixText, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun flagText(flag: ScanFlag): String = stringResource(when (flag) {
    ScanFlag.VERY_DARK -> R.string.scan_flag_dark
    ScanFlag.VERY_LIGHT -> R.string.scan_flag_light
    ScanFlag.SOFT -> R.string.scan_flag_soft
})

/** The rating of a developed photo as a rubber stamp; nothing if not rated. */
@Composable
internal fun ResultStamp(f: Frame) {
    val r = f.result ?: return
    val label = RESULTS.firstOrNull { it.first == r }?.second ?: return
    val signal = LocalSignal.current
    Stamp(stringResource(label), if (r == Result.GOOD) signal.good else signal.bad, Modifier.padding(vertical = 4.dp))
}
