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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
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

/** Reminder for a finished roll, as a slim banner: review it when the photos are back from the lab. */
@Composable
fun ReviewReminder(data: AppData, vm: MainViewModel, onOpen: () -> Unit) {
    val snoozed by vm.reviewSnoozed.collectAsState()
    val roll = Review.pending(data.rolls.filter { it.id !in snoozed }) ?: return
    val print = LocalPrint.current
    Surface(
        onClick = { vm.reviewing.value = roll.id; onOpen() },
        shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Science, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.review_banner_title, roll.film.ifBlank { stringResource(R.string.film_unnamed) }),
                    style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(stringResource(R.string.review_banner_text), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { vm.reviewSnoozed.value += roll.id }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.review_skip), tint = print.ink)
            }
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

private enum class Step { CHOOSE, SCANS, RATE, SUMMARY }

/**
 * Review of a developed roll, one step at a time:
 * 1. choose how (with the lab scans, or by hand), 2. import and check the scans,
 * 3. rate each photo, one per page, 4. the advice. A roll already reviewed opens on the advice.
 */
@Composable
fun ReviewScreen(vm: MainViewModel, data: AppData, roll: Roll, onBack: () -> Unit) {
    // Rated before: the advice. Scans but no ratings yet: the first photo to rate. Else: how to review.
    val started = roll.reviewed || roll.frames.any { it.result != null }
    val scanned = roll.frames.any { it.scan != null }
    var step by rememberSaveable { mutableStateOf(when { started -> Step.SUMMARY; scanned -> Step.RATE; else -> Step.CHOOSE }) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var viewing by remember { mutableStateOf<String?>(null) }
    val frames = roll.frames.sortedBy { it.number }
    BackHandler(enabled = step != Step.CHOOSE && !(started && step == Step.SUMMARY)) {
        step = when (step) {
            Step.SCANS -> Step.CHOOSE
            Step.RATE -> if (index > 0) { index--; Step.RATE } else Step.CHOOSE
            else -> Step.CHOOSE
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleLarge)
                Text(roll.film.ifBlank { stringResource(R.string.film_unnamed) } + " · ISO ${roll.iso}" +
                    if (roll.camera.isNotBlank()) " · " + roll.camera else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        when (step) {
            Step.CHOOSE -> ChooseStep(
                onScans = { step = Step.SCANS },
                onHand = { index = 0; step = Step.RATE },
            )
            Step.SCANS -> ScansStep(vm, roll, onDone = { index = 0; step = Step.RATE }, onSkip = { index = 0; step = Step.RATE })
            Step.RATE -> if (frames.isEmpty()) {
                LaunchedEffect(Unit) { step = Step.SUMMARY }
            } else {
                val i = index.coerceIn(0, frames.lastIndex)
                RateStep(vm, data, roll, frames[i], i, frames.size,
                    onView = { viewing = it },
                    onPrev = { if (i > 0) index = i - 1 },
                    onNext = { if (i < frames.lastIndex) index = i + 1 else step = Step.SUMMARY })
            }
            Step.SUMMARY -> SummaryStep(vm, data, roll, frames,
                onFrame = { index = it; step = Step.RATE },
                onScans = { step = Step.SCANS },
                onDone = { vm.markReviewed(roll.id); onBack() })
        }
    }
    viewing?.let { id -> PhotoViewer(vm, id) { viewing = null } }
}

/** A numbered step title, typed like a form: "STEP 1 OF 3". */
@Composable
private fun StepTitle(n: Int, title: String) {
    Text(stringResource(R.string.review_step, n).uppercase(), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary)
    Text(title, style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun ChooseStep(onScans: () -> Unit, onHand: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StepTitle(1, stringResource(R.string.review_choose_title))
        OptionCard(Icons.Outlined.PhotoLibrary, stringResource(R.string.review_with_scans), stringResource(R.string.review_with_scans_text), onScans)
        OptionCard(Icons.Outlined.Visibility, stringResource(R.string.review_by_hand), stringResource(R.string.review_by_hand_text), onHand)
        Hint(stringResource(R.string.review_choose_hint))
    }
}

/** A big choice: icon, title, one or two lines, the whole box is the button. */
@Composable
private fun OptionCard(icon: ImageVector, title: String, text: String, onClick: () -> Unit) {
    val print = LocalPrint.current
    Surface(onClick = onClick, shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(2.dp, print.ink), modifier = Modifier.fillMaxWidth().inkShadow(print.shadow).padding(end = 5.dp, bottom = 5.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, MaterialTheme.colorScheme.primary, 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title.uppercase(), style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
        }
    }
}

@Composable
private fun ScansStep(vm: MainViewModel, roll: Roll, onDone: () -> Unit, onSkip: () -> Unit) {
    val busy by vm.busy.collectAsState()
    val pending by vm.pendingScans.collectAsState()
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(80)) { uris ->
        if (uris.isNotEmpty()) vm.importScans(roll.id, uris)
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importScans(roll.id, uris)
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StepTitle(2, stringResource(R.string.scans_title))
        Text(stringResource(R.string.scans_intro), style = MaterialTheme.typography.bodyMedium)
        Button(shape = BoxShape, enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            LockGate.skipNextLock()
            pickFiles.launch(arrayOf("image/*"))
        }) { Text(stringResource(R.string.scans_from_files)) }
        OutlinedButton(shape = BoxShape, enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            LockGate.skipNextLock()
            pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text(stringResource(R.string.scans_from_photos)) }
        Hint(stringResource(R.string.scans_files_hint))
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Hint(stringResource(R.string.scans_reading))
        }
        if (roll.frames.any { it.scan != null }) {
            TextButton(onClick = onDone) { Text(stringResource(R.string.scans_keep)) }
        }
        TextButton(onClick = onSkip) { Text(stringResource(R.string.scans_skip_step)) }
    }
    pending?.takeIf { it.rollId == roll.id }?.let { p ->
        ScanMatchDialog(vm, p, roll, onSaved = onDone) { vm.pendingScans.value = null }
    }
}

/** One photo per page: the picture large, its settings, and big rating buttons. */
@Composable
private fun RateStep(
    vm: MainViewModel, data: AppData, roll: Roll, f: Frame, i: Int, count: Int,
    onView: (String) -> Unit, onPrev: () -> Unit, onNext: () -> Unit,
) {
    val body = data.body()
    val lens = data.lens()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        LinearProgressIndicator(progress = { (i + 1f) / count }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.review_photo_of, i + 1, count).uppercase(), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary)
            val big = f.scan ?: f.photo
            FilmFrame(f.number) {
                Box(Modifier.fillMaxWidth().aspectRatio(3f / 2f).clickable(enabled = big != null) { big?.let(onView) }) {
                    WidePhoto(vm, big)
                    val phone = f.photo
                    if (f.scan != null && phone != null) {
                        Box(Modifier.align(Alignment.BottomEnd).padding(6.dp).border(2.dp, Color.White)
                            .clickable { onView(phone) }) { Thumbnail(vm, phone, 56) }
                    }
                }
            }
            if (f.scan != null && f.photo != null) Hint(stringResource(R.string.review_scan_and_phone))
            Text(stringResource(R.string.frame_number, f.number) + " · " +
                (listOfNotNull(f.seconds?.let(Exposure::speedLabel), f.aperture?.let(Exposure::apertureLabel)).joinToString(" · ")
                    .ifBlank { stringResource(R.string.frame_not_noted) }),
                style = MaterialTheme.typography.titleMedium)
            if (f.note.isNotBlank()) Text(f.note, style = MaterialTheme.typography.bodyMedium)
            if (f.seconds != null) Hint(stringResource(when (f.source) {
                LightSource.METER -> R.string.source_was_meter
                LightSource.SUNNY -> R.string.source_was_sunny
                LightSource.MANUAL -> R.string.source_was_manual
            }) + (f.ev100?.let { " · EV " + Exposure.stopsLabel(Exposure.thirds(it)).removePrefix("+") } ?: ""))
            if (f.scanFlags.isNotEmpty()) {
                val flags = f.scanFlags.map { flagText(it) }.joinToString(" ")
                Text(stringResource(R.string.scans_flags, flags), color = LocalSignal.current.warn, style = MaterialTheme.typography.bodySmall)
            }
            Text(stringResource(R.string.review_how_is_it), style = MaterialTheme.typography.titleSmall)
            // Big buttons, two per row. Tapping one goes to the next photo.
            RESULTS.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (r, label) ->
                        val on = f.result == r
                        val color = if (r == Result.GOOD) LocalSignal.current.good else MaterialTheme.colorScheme.primary
                        OutlinedButton(
                            shape = BoxShape, modifier = Modifier.weight(1f).height(52.dp),
                            border = BorderStroke(if (on) 2.dp else 1.dp, if (on) color else MaterialTheme.colorScheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (on) color else Color.Transparent,
                                contentColor = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface),
                            onClick = {
                                vm.rateFrame(roll.id, f.number, if (on) null else r)
                                if (!on) scope.launch { kotlinx.coroutines.delay(250); onNext() }
                            },
                        ) { Text(stringResource(label)) }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = f.intended, onClick = { vm.setIntended(roll.id, f.number, !f.intended) }, shape = BoxShape,
                    label = { Text(stringResource(R.string.on_purpose)) })
                Spacer(Modifier.width(8.dp))
                Hint(stringResource(R.string.on_purpose_hint), Modifier.weight(1f))
            }
            Review.fix(f, body, lens)?.takeIf { !f.intended }?.let { fix ->
                Text(stringResource(R.string.review_fix, Exposure.speedLabel(fix.seconds), Exposure.apertureLabel(fix.aperture)),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        HorizontalDivider(color = LocalPrint.current.ink)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onPrev, enabled = i > 0) { Text("← " + stringResource(R.string.previous)) }
            Spacer(Modifier.weight(1f))
            Text("${i + 1} / $count", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onNext) {
                Text(stringResource(if (i == count - 1) R.string.review_see_advice else R.string.next) + " →")
            }
        }
    }
}

/** The advice, then all frames as a contact sheet with their stamps. Tap a frame to change its rating. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryStep(
    vm: MainViewModel, data: AppData, roll: Roll, frames: List<Frame>,
    onFrame: (Int) -> Unit, onScans: () -> Unit, onDone: () -> Unit,
) {
    val lens = data.lens()
    val advice = Review.advise(roll.frames, lens.focalMm)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Button(shape = BoxShape, onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.review_done)) }
        }
        Text(stringResource(R.string.review_sheet).uppercase(), style = MaterialTheme.typography.titleMedium)
        Hint(stringResource(R.string.review_sheet_hint))
        // Three frames per row, as wide as the screen allows.
        BoxWithConstraints {
            val cell = (maxWidth - 16.dp) / 3
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            frames.forEachIndexed { i, f ->
                Column(Modifier.width(cell).clickable { onFrame(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    FilmFrame(f.number) { Thumbnail(vm, f.scan ?: f.photo, (cell.value - 12).toInt()) }
                    Spacer(Modifier.height(4.dp))
                    if (f.result != null) ResultStamp(f) else Hint(stringResource(R.string.review_not_rated))
                }
            }
            }
        }
        OutlinedButton(shape = BoxShape, onClick = onScans) {
            Text(stringResource(if (roll.frames.any { it.scan != null }) R.string.scans_import_again else R.string.review_with_scans))
        }
    }
}

/** A photo from encrypted storage, filling its box. */
@Composable
private fun WidePhoto(vm: MainViewModel, id: String?) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, id) {
        value = id?.let { pid -> vm.photo(pid)?.let { withContext(Dispatchers.Default) { app.obtura.camera.MeterCamera.decode(it, 1200) } } }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) Image(b.asImageBitmap(), stringResource(R.string.sample_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Icon(Icons.Outlined.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
    Tip.NO_PATTERN -> R.string.tip_no_pattern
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
