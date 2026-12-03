package app.obtura.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.obtura.LockGate
import app.obtura.R
import app.obtura.ui.theme.BoxShape
import app.obtura.camera.Body
import app.obtura.camera.CameraFiles
import app.obtura.camera.CameraSearch
import app.obtura.camera.Format
import app.obtura.camera.Gear
import app.obtura.camera.Lens
import app.obtura.camera.Speed
import app.obtura.data.AppData
import app.obtura.exposure.Exposure
import kotlin.math.abs

/** Speeds as "1 s to 1/1000". */
fun speedRange(b: Body): String = Exposure.speedLabel(b.slowest.seconds) + " – " + Exposure.speedLabel(b.fastest.seconds)

@Composable
fun CamerasScreen(vm: MainViewModel, data: AppData, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Pair<Body, Lens>?>(null) }
    var deleting by remember { mutableStateOf<Body?>(null) }
    var requesting by remember { mutableStateOf(false) }
    val current = data.body()
    val shareUri by vm.shareCameraUri.collectAsState()
    val shareTitle = stringResource(R.string.camera_share_title)
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importCamera) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.cameras_title), style = MaterialTheme.typography.titleLarge)
        }

        SectionCard(title = current.name) {
            Hint(speedRange(current) + " · " + stringResource(if (current.checked) R.string.body_checked else R.string.body_unchecked))
            Text(stringResource(R.string.lens), style = MaterialTheme.typography.labelLarge)
            val lenses = Gear.lensesFor(current, data.lenses)
            val suggested = lenses.take(maxOf(current.lensIds.size, 1))
            var showAll by rememberSaveable { mutableStateOf(false) }
            LensChips(if (showAll) lenses else suggested, data.settings.lensId) { vm.selectCamera(current.id, it.id) }
            if (!showAll && lenses.size > suggested.size) {
                TextButton(onClick = { showAll = true }) { Text(stringResource(R.string.lens_more)) }
            }
            if (current.custom) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = BoxShape, onClick = { editing = current to data.lens() }) {
                        Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.camera_edit))
                    }
                    IconButton(onClick = { vm.shareCamera(current) }) { Icon(Icons.Outlined.Share, stringResource(R.string.camera_share)) }
                    IconButton(onClick = { deleting = current }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error) }
                }
            } else {
                TextButton(onClick = {
                    editing = current.copy(id = CameraFiles.newId("cam"), name = current.name + " *", guide = app.obtura.camera.Guide.GENERAL, checked = false) to
                        data.lens().copy(id = CameraFiles.newId("lens"))
                }) { Text(stringResource(R.string.camera_copy)) }
            }
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it.take(60) },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            label = { Text(stringResource(R.string.camera_search)) },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(shape = BoxShape, onClick = { editing = newCamera() }) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.camera_add))
            }
            OutlinedButton(shape = BoxShape, onClick = { LockGate.skipNextLock(); import.launch(arrayOf("*/*")) }) {
                Icon(Icons.Outlined.FileOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.camera_import))
            }
        }

        val own = CameraSearch.search(query, data.cameras)
        if (own.isNotEmpty()) {
            Text(stringResource(R.string.cameras_own), style = MaterialTheme.typography.titleSmall)
            own.forEach { b -> CameraRow(b, b.id == current.id) { vm.selectCamera(b.id) } }
        }
        Text(stringResource(R.string.cameras_catalogue), style = MaterialTheme.typography.titleSmall)
        val found = CameraSearch.search(query, Gear.bodies)
        found.forEach { b -> CameraRow(b, b.id == current.id) { vm.selectCamera(b.id) } }
        if (found.isEmpty() && own.isEmpty()) Hint(stringResource(R.string.camera_not_found))
        Hint(stringResource(R.string.camera_request_hint))
        TextButton(onClick = { requesting = true }) { Text(stringResource(R.string.camera_request)) }
    }

    editing?.let { (b, l) ->
        CameraEditor(b, l, onDismiss = { editing = null }) { body, lens -> vm.saveCamera(body, lens) }
    }
    if (requesting) ReportSheet(app.obtura.feedback.Feedback.Kind.CAMERA, onSent = {}, onDismiss = { requesting = false })
    deleting?.let { b ->
        ConfirmDialog(stringResource(R.string.camera_delete), stringResource(R.string.camera_delete_confirm, b.name),
            stringResource(R.string.delete), onConfirm = { vm.deleteCamera(b.id) }, onDismiss = { deleting = null })
    }
    LaunchedEffect(shareUri) {
        val uri = shareUri ?: return@LaunchedEffect
        vm.shareCameraUri.value = null
        val send = Intent(Intent.ACTION_SEND).setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        LockGate.skipNextLock()
        context.startActivity(Intent.createChooser(send, shareTitle))
    }
}

private fun newCamera(): Pair<Body, Lens> {
    val speeds = Gear.SPEED_CHOICES.filter { it.seconds <= 1.0 && it.seconds >= 1.0 / 1000 }
    return Body(CameraFiles.newId("cam"), "", speeds.sortedBy { it.seconds }, custom = true) to
        Lens(CameraFiles.newId("lens"), "", 50.0, Gear.apertures(2.0, 16.0), custom = true)
}

@Composable
private fun CameraRow(b: Body, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(b.name, style = MaterialTheme.typography.bodyLarge)
                Hint(speedRange(b) + if (b.format == Format.MEDIUM_6X6) " · 6 × 6" else "")
            }
            if (b.checked) Icon(Icons.Outlined.Verified, stringResource(R.string.body_checked), tint = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LensChips(lenses: List<Lens>, selectedId: String, onSelect: (Lens) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        lenses.forEach { l ->
            val on = l.id == selectedId
            FilterChip(
                selected = on, onClick = { onSelect(l) }, label = { Text(l.name) }, shape = BoxShape,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            )
        }
    }
}

private val WIDEST = listOf(1.0, 1.2, 1.4, 1.7, 1.8, 2.0, 2.8, 3.5, 4.0, 4.5, 5.6)
private val SMALLEST = listOf(11.0, 16.0, 22.0, 32.0, 45.0)

/** Make or edit a camera: name, speeds on the dial, film format, lens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraEditor(body: Body, lens: Lens, onDismiss: () -> Unit, onSave: (Body, Lens) -> Unit) {
    var name by remember { mutableStateOf(body.name) }
    var speeds by remember { mutableStateOf(body.speeds.map { it.copy(dial = app.obtura.camera.Dial.FAST) }) }
    var other by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(body.format) }
    var lensName by remember { mutableStateOf(lens.name) }
    var focal by remember { mutableStateOf(lens.focalMm.toInt().toString()) }
    var widest by remember { mutableDoubleStateOf(lens.widest) }
    var smallest by remember { mutableDoubleStateOf(SMALLEST.minBy { abs(it - lens.smallest) }) }
    val focalValue = focal.toDoubleOrNull()
    val valid = name.isNotBlank() && speeds.isNotEmpty() && focalValue != null && focalValue in 4.0..2000.0
    val choices = (Gear.SPEED_CHOICES + speeds).distinctBy { it.seconds }.sortedByDescending { it.seconds }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (body.name.isBlank()) R.string.camera_add else R.string.camera_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.camera_name)) }, singleLine = true)
                Text(stringResource(R.string.camera_speeds), style = MaterialTheme.typography.labelLarge)
                Hint(stringResource(R.string.camera_speeds_hint))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    choices.forEach { sp ->
                        val on = speeds.any { abs(it.seconds - sp.seconds) < 1e-9 }
                        FilterChip(
                            selected = on, shape = BoxShape,
                            onClick = {
                                speeds = if (on) speeds.filter { abs(it.seconds - sp.seconds) > 1e-9 }
                                else (speeds + sp).sortedBy { it.seconds }
                            },
                            label = { Text(Exposure.speedLabel(sp.seconds)) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(other, { v -> other = v.filter(Char::isDigit).take(5) },
                        label = { Text(stringResource(R.string.camera_other_speed)) }, prefix = { Text("1/") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                        modifier = Modifier.weight(1f))
                    TextButton(enabled = (other.toIntOrNull() ?: 0) in 2..16000, onClick = {
                        val den = other.toInt()
                        speeds = (speeds + Speed(1.0 / den, den.toString())).distinctBy { it.seconds }.sortedBy { it.seconds }
                        other = ""
                    }) { Text(stringResource(R.string.camera_add_speed)) }
                }
                Text(stringResource(R.string.camera_format), style = MaterialTheme.typography.labelLarge)
                ChoiceChips(listOf("35 mm", "6 × 6"), format.ordinal) { format = Format.entries[it] }
                Divider()
                Text(stringResource(R.string.lens), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(lensName, { lensName = it.take(80) }, label = { Text(stringResource(R.string.lens_name)) },
                    placeholder = { Text("50 mm f/2") }, singleLine = true)
                OutlinedTextField(focal, { focal = it.filter(Char::isDigit).take(4) }, label = { Text(stringResource(R.string.lens_focal)) },
                    suffix = { Text("mm") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text(stringResource(R.string.lens_widest), style = MaterialTheme.typography.labelMedium)
                ChoiceChips(WIDEST.map(Exposure::apertureLabel), WIDEST.indexOfFirst { abs(it - widest) < 0.01 }) { widest = WIDEST[it] }
                Text(stringResource(R.string.lens_smallest), style = MaterialTheme.typography.labelMedium)
                ChoiceChips(SMALLEST.map(Exposure::apertureLabel), SMALLEST.indexOf(smallest)) { smallest = SMALLEST[it] }
                Hint(stringResource(R.string.lens_apertures, Gear.apertures(widest, smallest).joinToString("  ") { Exposure.apertureLabel(it).removePrefix("f/") }))
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val f = focalValue ?: 50.0
                val l = lens.copy(
                    name = lensName.trim().ifBlank { "${f.toInt()} mm f/" + Exposure.apertureLabel(widest).removePrefix("f/") },
                    focalMm = f, apertures = Gear.apertures(widest, smallest), collapsible = false, custom = true,
                )
                onSave(body.copy(name = name.trim(), speeds = speeds, format = format, slowIndex = "", slowRest = "", flashDial = ""), l)
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
