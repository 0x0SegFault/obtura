package app.obtura.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.obtura.R
import app.obtura.camera.MeterCamera
import app.obtura.data.Frame
import app.obtura.data.Roll
import app.obtura.exposure.Exposure
import app.obtura.ui.MainViewModel.Companion.NEW_FRAME
import app.obtura.ui.MainViewModel.Companion.SKIP_SCAN
import app.obtura.ui.theme.BoxShape
import app.obtura.ui.theme.LocalSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Check the pairs found by the scan import: one row per scan, with the frame Obtura chose.
 * Tap the frame to change it. Shift and reverse fix the usual errors in one tap.
 */
@Composable
fun ScanMatchDialog(vm: MainViewModel, p: MainViewModel.PendingScans, roll: Roll, onSaved: () -> Unit, onDismiss: () -> Unit) {
    val frames = roll.frames.sortedBy { it.number }
    val targets = remember(p) {
        mutableStateListOf<Int>().apply { addAll(p.match.frameForScan.map { i -> i?.let { frames[it].number } ?: NEW_FRAME }) }
    }
    val doubtful = remember(p) { mutableStateOf(p.match.doubtful) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.scans_check_title), style = MaterialTheme.typography.headlineSmall)
                val paired = targets.filter { it > 0 }.toSet()
                val noScan = frames.count { it.number !in paired }
                val newOnes = targets.count { it == NEW_FRAME }
                Hint(buildString {
                    append(stringResource(R.string.scans_summary, p.jpegs.size, frames.size))
                    if (p.match.reversed) append(" ").append(stringResource(R.string.scans_reversed))
                    if (newOnes > 0) append(" ").append(stringResource(R.string.scans_without_note, newOnes))
                    if (noScan > 0) append(" ").append(stringResource(R.string.scans_notes_without_scan, noScan))
                    if (doubtful.value.isNotEmpty()) append(" ").append(stringResource(R.string.scans_doubtful))
                })
                val twice = targets.filter { it > 0 }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
                if (twice.isNotEmpty()) {
                    Text(stringResource(R.string.scans_twice), color = LocalSignal.current.bad, style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = BoxShape, onClick = { shift(targets, frames, -1); doubtful.value = emptySet() }) { Text("−1") }
                    OutlinedButton(shape = BoxShape, onClick = { shift(targets, frames, 1); doubtful.value = emptySet() }) { Text("+1") }
                    OutlinedButton(shape = BoxShape, onClick = { reverse(targets); doubtful.value = emptySet() }) {
                        Text(stringResource(R.string.scans_reverse))
                    }
                }
                Hint(stringResource(R.string.scans_tools_hint))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(p.jpegs) { k, jpeg ->
                        PairRow(vm, jpeg, p.names[k], targets[k], frames, k in doubtful.value, targets[k] in twice) { t ->
                            targets[k] = t
                            doubtful.value = doubtful.value - k
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Button(shape = BoxShape, onClick = { vm.applyScans(p, targets.toList()); onSaved() }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.scans_save))
                    }
                }
            }
        }
    }
}

/** Moves every pair by one frame: for a note missing at the start, or one too many. */
private fun shift(targets: MutableList<Int>, frames: List<Frame>, by: Int) {
    val numbers = frames.map { it.number }
    for (k in targets.indices) {
        val i = numbers.indexOf(targets[k])
        if (i < 0) continue
        val j = i + by
        targets[k] = if (j in numbers.indices) numbers[j] else NEW_FRAME
    }
}

/** The frames in the other order: for scans given from the last frame to the first. */
private fun reverse(targets: MutableList<Int>) {
    val copy = targets.toList()
    for (k in targets.indices) targets[k] = copy[copy.lastIndex - k]
}

@Composable
private fun PairRow(
    vm: MainViewModel, jpeg: ByteArray, name: String, target: Int, frames: List<Frame>,
    doubtful: Boolean, twice: Boolean, onChange: (Int) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val signal = LocalSignal.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilmFrame(null) { JpegThumb(jpeg, 64) }
            Hint(name.take(14))
        }
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = MaterialTheme.colorScheme.outline)
        Box(Modifier.weight(1f)) {
            val frame = frames.firstOrNull { it.number == target }
            Surface(
                onClick = { menu = true }, shape = BoxShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = androidx.compose.foundation.BorderStroke(if (doubtful || twice) 2.dp else 1.dp,
                    if (doubtful || twice) signal.bad else MaterialTheme.colorScheme.outline),
            ) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (frame != null) Thumbnail(vm, frame.photo, 48)
                    Column(Modifier.weight(1f)) {
                        Text(targetText(frame, target), style = MaterialTheme.typography.titleSmall)
                        if (doubtful) Text(stringResource(R.string.scans_looks_different), color = signal.bad, style = MaterialTheme.typography.bodySmall)
                        Hint(stringResource(R.string.scans_tap_change))
                    }
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                frames.forEach { f ->
                    DropdownMenuItem(text = { Text(targetText(f, f.number)) }, onClick = { onChange(f.number); menu = false })
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.scans_new_frame)) }, onClick = { onChange(NEW_FRAME); menu = false })
                DropdownMenuItem(text = { Text(stringResource(R.string.scans_skip)) }, onClick = { onChange(SKIP_SCAN); menu = false })
            }
        }
    }
}

@Composable
private fun targetText(frame: Frame?, target: Int): String = when {
    target == NEW_FRAME -> stringResource(R.string.scans_new_frame)
    target == SKIP_SCAN -> stringResource(R.string.scans_skip)
    frame == null -> "?"
    else -> stringResource(R.string.frame_number, frame.number) +
        listOfNotNull(frame.seconds?.let(Exposure::speedLabel), frame.aperture?.let(Exposure::apertureLabel))
            .joinToString("") { " · $it" }
}

/** Small picture from JPEG bytes held in memory (scans not saved yet). */
@Composable
fun JpegThumb(jpeg: ByteArray, sizeDp: Int) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, jpeg) {
        value = withContext(Dispatchers.Default) { MeterCamera.decode(jpeg, sizeDp * 3) }
    }
    Box(Modifier.size(sizeDp.dp).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Outlined.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
