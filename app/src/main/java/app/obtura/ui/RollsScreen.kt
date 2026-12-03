package app.obtura.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraRoll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.obtura.R
import androidx.compose.foundation.BorderStroke
import app.obtura.ui.theme.LocalPrint
import app.obtura.ui.theme.BoxShape
import app.obtura.camera.Gear
import app.obtura.camera.MeterCamera
import app.obtura.data.AppData
import app.obtura.data.Frame
import app.obtura.data.Roll
import app.obtura.exposure.Exposure
import app.obtura.exposure.FilmKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun dateText(iso: String): String = runCatching {
    LocalDate.parse(iso).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}.getOrDefault(iso)

private fun dateTimeText(iso: String): String = runCatching {
    LocalDateTime.parse(iso).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT))
}.getOrDefault(iso)

@Composable
fun RollsScreen(vm: MainViewModel, data: AppData) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var newRoll by remember { mutableStateOf(false) }
    val reviewingId by vm.reviewing.collectAsState()
    val open = data.rolls.firstOrNull { it.id == openId }
    val reviewRoll = data.rolls.firstOrNull { it.id == reviewingId }
    if (reviewRoll != null) {
        BackHandler { vm.reviewing.value = null }
        ReviewScreen(vm, data, reviewRoll) { vm.reviewing.value = null }
    } else if (open != null) {
        BackHandler { openId = null }
        RollDetail(vm, data, open) { openId = null }
    } else {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReviewReminder(data, vm) {}
            SectionCard(title = stringResource(R.string.rolls_title), icon = Icons.Outlined.CameraRoll) {
                Hint(stringResource(R.string.rolls_intro))
                Button(shape = BoxShape, onClick = { newRoll = true }) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.load_roll))
                }
            }
            data.rolls.forEach { r -> RollCard(r) { openId = r.id } }
        }
    }
    if (newRoll) NewRollDialog(data.settings.iso, data.settings.filmKind, onDismiss = { newRoll = false }) { film, iso, kind, n ->
        vm.newRoll(film, iso, kind, n)
    }
}

@Composable
private fun RollCard(r: Roll, onClick: () -> Unit) {
    val print = LocalPrint.current
    Surface(onClick = onClick, shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(2.dp, print.ink),
        modifier = Modifier.fillMaxWidth().inkShadow(print.shadow).padding(end = 5.dp, bottom = 5.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(r.film.ifBlank { stringResource(R.string.film_unnamed) }, style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(R.string.roll_line, r.iso, stringResource(filmKindName(r.kind)), dateText(r.loadedOn)))
            if (r.camera.isNotBlank()) Hint(r.camera)
            Text(
                stringResource(if (r.finished) R.string.roll_finished else R.string.roll_in_camera, r.frames.size, r.exposures),
                style = MaterialTheme.typography.labelLarge,
                color = if (r.finished) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun RollDetail(vm: MainViewModel, data: AppData, roll: Roll, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Frame?>(null) }
    var viewing by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(roll.film.ifBlank { stringResource(R.string.film_unnamed) }, style = MaterialTheme.typography.titleLarge)
                Hint(stringResource(R.string.roll_line, roll.iso, stringResource(filmKindName(roll.kind)), dateText(roll.loadedOn)))
            }
        }
        Hint(stringResource(R.string.roll_compare_hint))
        if (roll.frames.isNotEmpty() && (roll.finished || roll.frames.size >= roll.exposures)) {
            Button(shape = BoxShape, onClick = { vm.reviewing.value = roll.id }) {
                Text(stringResource(if (roll.reviewed) R.string.review_again else R.string.review_start))
            }
        }
        roll.frames.forEach { f ->
            FrameRow(vm, f, onClick = { editing = f }, onPhoto = { f.photo?.let { viewing = it } })
        }
        if (roll.frames.isEmpty()) Hint(stringResource(R.string.no_frames))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(shape = BoxShape, onClick = { editing = Frame(roll.nextFrame, takenAt = MainViewModel.now()) }) {
                Text(stringResource(R.string.add_frame))
            }
            OutlinedButton(shape = BoxShape, onClick = { vm.setFinished(roll.id, !roll.finished) }) {
                Text(stringResource(if (roll.finished) R.string.roll_reopen else R.string.roll_finish))
            }
        }
        TextButton(onClick = { confirmDelete = true }) {
            Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.roll_delete), color = MaterialTheme.colorScheme.error)
        }
    }
    editing?.let { f ->
        FrameDialog(f, data, onDismiss = { editing = null }, onDelete = { vm.deleteFrame(roll.id, f.number) }) { vm.saveFrame(roll.id, it) }
    }
    viewing?.let { id -> PhotoViewer(vm, id) { viewing = null } }
    if (confirmDelete) {
        ConfirmDialog(stringResource(R.string.roll_delete), stringResource(R.string.roll_delete_confirm), stringResource(R.string.delete),
            onConfirm = { vm.deleteRoll(roll.id); onBack() }, onDismiss = { confirmDelete = false })
    }
}

@Composable
internal fun Thumbnail(vm: MainViewModel, id: String?, sizeDp: Int) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, id) {
        value = id?.let { pid -> vm.photo(pid)?.let { withContext(Dispatchers.Default) { MeterCamera.decode(it, sizeDp * 3) } } }
    }
    Box(
        Modifier.size(sizeDp.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) {
            Image(b.asImageBitmap(), stringResource(R.string.sample_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Outlined.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FrameRow(vm: MainViewModel, f: Frame, onClick: () -> Unit, onPhoto: () -> Unit) {
    Surface(onClick = onClick, shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilmFrame(f.number) { Box(Modifier.clickable(enabled = f.photo != null, onClick = onPhoto)) { Thumbnail(vm, f.photo, 64) } }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.frame_number, f.number) + " · " +
                    listOfNotNull(f.seconds?.let(Exposure::speedLabel), f.aperture?.let(Exposure::apertureLabel)).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall)
                if (f.note.isNotBlank()) Text(f.note, style = MaterialTheme.typography.bodyMedium)
                if (f.takenAt.isNotBlank()) Hint(dateTimeText(f.takenAt))
                ResultStamp(f)
            }
        }
    }
}

@Composable
internal fun PhotoViewer(vm: MainViewModel, id: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val bitmap by produceState<android.graphics.Bitmap?>(null, id) {
            value = vm.photo(id)?.let { withContext(Dispatchers.Default) { MeterCamera.decode(it, MeterCamera.MAX_SIDE) } }
        }
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center) {
            bitmap?.let { Image(it.asImageBitmap(), stringResource(R.string.sample_photo), Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) }
        }
    }
}

@Composable
private fun FrameDialog(frame: Frame, data: AppData, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Frame) -> Unit) {
    val body = data.body()
    val lens = data.lens()
    val speeds = body.speeds.map { it.seconds }
    var s by remember { mutableIntStateOf(speeds.indexOfFirst { v -> frame.seconds?.let { kotlin.math.abs(v - it) < 1e-6 } == true }.let { if (it < 0) speeds.indexOfFirst { v -> v >= 1.0 / 125 } else it }) }
    var a by remember { mutableIntStateOf(lens.apertures.indexOfFirst { v -> frame.aperture?.let { kotlin.math.abs(v - it) < 0.05 } == true }.let { if (it < 0) lens.apertures.indexOf(8.0).coerceAtLeast(0) else it }) }
    var note by remember { mutableStateOf(frame.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.frame_number, frame.number)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.label_speed), style = MaterialTheme.typography.labelLarge)
                Stepper(Exposure.speedLabel(speeds[s]), s > 0, s < speeds.lastIndex, { s-- }, { s++ })
                Text(stringResource(R.string.label_aperture), style = MaterialTheme.typography.labelLarge)
                ChoiceChips(lens.apertures.map(Exposure::apertureLabel), a) { a = it }
                OutlinedTextField(note, { note = it.take(500) }, label = { Text(stringResource(R.string.frame_note)) },
                    placeholder = { Text(stringResource(R.string.frame_note_hint)) })
                if (frame.photo == null) Hint(stringResource(R.string.frame_photo_hint))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(frame.copy(seconds = speeds[s], aperture = lens.apertures[a], note = note.trim()))
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onDelete(); onDismiss() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

private val suggestions = listOf(
    Triple("Ilford HP5 Plus", 400, FilmKind.BW_NEGATIVE),
    Triple("Ilford FP4 Plus", 125, FilmKind.BW_NEGATIVE),
    Triple("Kodak Tri-X 400", 400, FilmKind.BW_NEGATIVE),
    Triple("Kodak Gold 200", 200, FilmKind.COLOR_NEGATIVE),
    Triple("Kodak Portra 400", 400, FilmKind.COLOR_NEGATIVE),
    Triple("Fujifilm Velvia 50", 50, FilmKind.SLIDE),
)

@Composable
private fun NewRollDialog(iso0: Int, kind0: FilmKind, onDismiss: () -> Unit, onDone: (String, Int, FilmKind, Int) -> Unit) {
    var film by remember { mutableStateOf("") }
    var i by remember { mutableIntStateOf(Exposure.isoSteps.indexOf(iso0).coerceAtLeast(0)) }
    var kind by remember { mutableStateOf(kind0) }
    var n by remember { mutableIntStateOf(1) }
    val counts = listOf(24, 36)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.load_roll)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(film, { film = it.take(80) }, label = { Text(stringResource(R.string.film_name)) }, singleLine = true)
                ChoiceChips(suggestions.map { it.first }, suggestions.indexOfFirst { it.first == film }) { k ->
                    val (name, iso, kd) = suggestions[k]
                    film = name; i = Exposure.isoSteps.indexOf(iso); kind = kd
                }
                Stepper("ISO ${Exposure.isoSteps[i]}", i > 0, i < Exposure.isoSteps.lastIndex, { i-- }, { i++ })
                ChoiceChips(FilmKind.entries.map { stringResource(filmKindName(it)) }, kind.ordinal) { kind = FilmKind.entries[it] }
                Text(stringResource(R.string.exposures), style = MaterialTheme.typography.labelLarge)
                ChoiceChips(counts.map { it.toString() }, n) { n = it }
                Hint(stringResource(R.string.load_roll_hint))
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(film, Exposure.isoSteps[i], kind, counts[n]); onDismiss() }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
