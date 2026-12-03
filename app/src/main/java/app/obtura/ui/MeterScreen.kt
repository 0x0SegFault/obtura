package app.obtura.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.obtura.LockGate
import app.obtura.R
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import app.obtura.ui.theme.BoxShape
import app.obtura.camera.DialSteps
import app.obtura.camera.Gear
import app.obtura.camera.MeterCamera
import app.obtura.camera.StepKind
import app.obtura.data.AppData
import app.obtura.exposure.Aperture
import app.obtura.exposure.Exposure
import app.obtura.exposure.FilmKind
import app.obtura.exposure.Light
import app.obtura.exposure.Priority
import app.obtura.exposure.Setting
import app.obtura.exposure.Warning
import app.obtura.ui.theme.LocalSignal
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MeterScreen(vm: MainViewModel, data: AppData, onOpenRolls: () -> Unit, onOpenGuide: () -> Unit, onOpenCameras: () -> Unit, onReview: () -> Unit) {
    val context = LocalContext.current
    val settings = data.settings
    val body = data.body()
    val lens = data.lens()
    val source by vm.source.collectAsState()
    val light by vm.light.collectAsState()
    val held by vm.held.collectAsState()
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var showPermissions by rememberSaveable { mutableStateOf(false) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val camera = remember { MeterCamera(context.applicationContext) }
    val reading by camera.reading.collectAsState()
    var cameraFailed by remember { mutableStateOf(false) }
    var filmDialog by remember { mutableStateOf(false) }
    var chosenSpeed by remember { mutableStateOf<Double?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val liveEv = reading?.ev100?.let { it - settings.calibrationEv }
    val ev: Double? = when (source) {
        Source.SUNNY -> light.ev100.toDouble()
        Source.CAMERA -> held ?: liveEv
    }
    LaunchedEffect(source, light, held == null) { chosenSpeed = null }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CrashBanner()
        ReviewReminder(data, vm, onReview)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Source.entries.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = source == s,
                    onClick = { vm.source.value = s },
                    shape = SegmentedButtonDefaults.itemShape(i, Source.entries.size, baseShape = BoxShape),
                ) { Text(stringResource(if (s == Source.CAMERA) R.string.source_camera else R.string.source_sunny)) }
            }
        }

        if (granted && !cameraFailed) {
            CameraBox(camera, ev = liveEv, held = held != null && source == Source.CAMERA, dim = source == Source.SUNNY,
                onError = { cameraFailed = true })
        } else if (source == Source.CAMERA) {
            SectionCard(title = stringResource(R.string.camera_needed_title), icon = Icons.Outlined.CameraAlt) {
                Text(stringResource(if (cameraFailed) R.string.camera_failed else R.string.camera_needed_text))
                if (!cameraFailed) {
                    Button(shape = BoxShape, onClick = { LockGate.skipNextLock(); askCamera.launch(Manifest.permission.CAMERA) }) {
                        Text(stringResource(R.string.camera_allow))
                    }
                }
                OutlinedButton(shape = BoxShape, onClick = { vm.source.value = Source.SUNNY }) { Text(stringResource(R.string.use_sunny)) }
                TextButton(onClick = { showPermissions = true }) { Text(stringResource(R.string.perms_title)) }
            }
        }
        if (showPermissions) PermissionsSheet(onDismiss = { showPermissions = false })

        if (source == Source.CAMERA && granted && !cameraFailed) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(shape = BoxShape, onClick = { vm.held.value = if (held == null) liveEv else null }, enabled = held != null || liveEv != null) {
                    Icon(if (held == null) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp)); Text(stringResource(if (held == null) R.string.hold_reading else R.string.release_reading))
                }
                Hint(stringResource(R.string.tap_to_meter), Modifier.weight(1f))
            }
        }
        if (source == Source.SUNNY) SunnyPicker(light) { vm.light.value = it }

        CameraLine(body.name, lens.name, onOpenCameras)
        FilmLine(settings.iso, settings.filmKind) { filmDialog = true }

        if (ev == null) {
            SectionCard { Hint(stringResource(R.string.meter_waiting)) }
        } else {
            val suggestion = Exposure.suggest(ev, settings.iso, body, lens, settings.filmKind, settings.priority)
            val shown = chosenSpeed?.let { s -> suggestion.all.firstOrNull { it.speed.seconds == s } } ?: suggestion.best
            ResultCard(shown, if (shown == suggestion.best) suggestion.warning else warningFor(shown, lens.focalMm), settings.filmKind, ev)
            PriorityChips(settings.priority) { p -> chosenSpeed = null; vm.updateSettings { it.copy(priority = p) } }
            StepsCard(shown, body, lens.focalMm, lens.collapsible, onOpenGuide)
            AlternativesCard(suggestion.all, shown) { chosenSpeed = it.speed.seconds }

            val active = data.rolls.firstOrNull { !it.finished }
            SectionCard {
                if (active == null) {
                    Hint(stringResource(R.string.no_active_roll))
                    OutlinedButton(shape = BoxShape, onClick = onOpenRolls) { Text(stringResource(R.string.load_roll)) }
                } else {
                    Hint(stringResource(R.string.note_frame_hint, active.nextFrame, active.film))
                    Button(shape = BoxShape, 
                        enabled = !saving,
                        onClick = {
                            saving = true
                            scope.launch {
                                val jpeg = if (granted && !cameraFailed) runCatching { camera.takeSample() }.getOrNull() else null
                                vm.noteFrame(shown.speed.seconds, shown.aperture.value, jpeg, ev,
                                    if (source == Source.CAMERA) app.obtura.data.LightSource.METER else app.obtura.data.LightSource.SUNNY)
                                saving = false
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.note_frame, active.nextFrame))
                    }
                }
            }
        }
        Hint(stringResource(R.string.meter_footer, Exposure.stopsLabel(settings.calibrationEv)))
    }

    if (filmDialog) {
        FilmDialog(settings.iso, settings.filmKind, onDismiss = { filmDialog = false }) { iso, kind ->
            vm.updateSettings { it.copy(iso = iso, filmKind = kind) }
        }
    }
}

private fun warningFor(s: Setting, focal: Double): Warning? = when {
    s.over < -0.75 -> Warning.TOO_DARK
    s.over > 0.75 -> Warning.TOO_BRIGHT
    s.speed.seconds > 1.01 / focal -> Warning.USE_SUPPORT
    else -> null
}

@Composable
private fun CameraBox(camera: MeterCamera, ev: Double?, held: Boolean, dim: Boolean, onError: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var tap by remember { mutableStateOf<Offset?>(null) }
    DisposableEffect(owner) {
        camera.bind(owner, view, onError)
        onDispose { camera.unbind() }
    }
    val density = LocalDensity.current
    val desc = stringResource(R.string.camera_view_desc)
    Box(
        Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.large)
            .semantics { contentDescription = desc }
            .pointerInput(Unit) {
                detectTapGestures { p -> tap = p; camera.meterAt(view, p.x, p.y) }
            },
    ) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f))
        tap?.let { p ->
            val r = 28.dp
            with(density) {
                Box(Modifier.offset(x = p.x.toDp() - r, y = p.y.toDp() - r).size(r * 2)
                    .border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), CircleShape))
            }
        }
        Surface(
            Modifier.align(Alignment.TopStart).padding(10.dp),
            shape = BoxShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        ) {
            val text = when {
                dim -> stringResource(R.string.camera_sample_only)
                ev == null -> stringResource(R.string.meter_reading_wait)
                else -> stringResource(R.string.ev_value, Exposure.stopsLabel(Exposure.thirds(ev)).removePrefix("+"))
            }
            Text(text + if (held) " · " + stringResource(R.string.held) else "",
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SunnyPicker(selected: Light, onSelect: (Light) -> Unit) {
    SectionCard(title = stringResource(R.string.sunny_title)) {
        Hint(stringResource(R.string.sunny_intro))
        Light.entries.forEach { l ->
            val on = l == selected
            Surface(
                onClick = { onSelect(l) },
                shape = MaterialTheme.shapes.medium,
                color = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (on) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(stringResource(lightName(l)), style = MaterialTheme.typography.bodyLarge)
                    Hint(stringResource(lightHint(l)))
                }
            }
        }
    }
}

fun lightName(l: Light) = when (l) {
    Light.SNOW_SAND -> R.string.light_snow
    Light.SUN -> R.string.light_sun
    Light.HAZY_SUN -> R.string.light_hazy
    Light.CLOUDY_BRIGHT -> R.string.light_cloudy_bright
    Light.OVERCAST -> R.string.light_overcast
    Light.SHADE -> R.string.light_shade
    Light.SUNSET -> R.string.light_sunset
    Light.BRIGHT_STREET -> R.string.light_bright_street
    Light.INDOOR_BRIGHT -> R.string.light_indoor_bright
    Light.INDOOR_HOME -> R.string.light_indoor_home
    Light.NIGHT_STREET -> R.string.light_night_street
}

private fun lightHint(l: Light) = when (l) {
    Light.SNOW_SAND -> R.string.light_snow_hint
    Light.SUN -> R.string.light_sun_hint
    Light.HAZY_SUN -> R.string.light_hazy_hint
    Light.CLOUDY_BRIGHT -> R.string.light_cloudy_bright_hint
    Light.OVERCAST -> R.string.light_overcast_hint
    Light.SHADE -> R.string.light_shade_hint
    Light.SUNSET -> R.string.light_sunset_hint
    Light.BRIGHT_STREET -> R.string.light_bright_street_hint
    Light.INDOOR_BRIGHT -> R.string.light_indoor_bright_hint
    Light.INDOOR_HOME -> R.string.light_indoor_home_hint
    Light.NIGHT_STREET -> R.string.light_night_street_hint
}

fun filmKindName(k: FilmKind) = when (k) {
    FilmKind.COLOR_NEGATIVE -> R.string.film_color_negative
    FilmKind.BW_NEGATIVE -> R.string.film_bw_negative
    FilmKind.SLIDE -> R.string.film_slide
}

@Composable
private fun CameraLine(body: String, lens: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(body, style = MaterialTheme.typography.bodyLarge)
                Hint(lens)
            }
            Icon(Icons.Outlined.CameraAlt, stringResource(R.string.camera_change))
        }
    }
}

@Composable
private fun FilmLine(iso: Int, kind: FilmKind, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.film_line, iso, stringResource(filmKindName(kind))), style = MaterialTheme.typography.bodyLarge)
                Hint(stringResource(R.string.film_line_hint))
            }
            Icon(Icons.Outlined.Tune, stringResource(R.string.change_film))
        }
    }
}

@Composable
private fun ResultCard(s: Setting, warning: Warning?, kind: FilmKind, ev: Double) {
    val signal = LocalSignal.current
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            BigValue(stringResource(R.string.label_speed), Exposure.speedLabel(s.speed.seconds))
            BigValue(stringResource(R.string.label_aperture), apertureText(s.aperture))
        }
        if (s.aperture.half) {
            val (a, b) = s.aperture.between!!
            Hint(stringResource(R.string.aperture_halfway, Exposure.apertureLabel(a), Exposure.apertureLabel(b)))
        }
        val (color, text) = when (warning) {
            Warning.TOO_DARK -> signal.bad to stringResource(R.string.warn_too_dark)
            Warning.TOO_BRIGHT -> signal.bad to stringResource(R.string.warn_too_bright)
            Warning.USE_SUPPORT -> signal.warn to stringResource(R.string.warn_support)
            null -> signal.good to stringResource(R.string.exposure_good)
        }
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        if (warning == null && abs(s.over) >= 0.15) {
            Hint(stringResource(
                if (s.over > 0) R.string.exposure_more else R.string.exposure_less,
                Exposure.stopsLabel(abs(s.over)),
            ) + " " + stringResource(
                if ((s.over > 0) == (kind != FilmKind.SLIDE)) R.string.exposure_fine_for_film else R.string.exposure_ok_small,
            ))
        }
        Hint(stringResource(R.string.light_level, Exposure.stopsLabel(Exposure.thirds(ev)).removePrefix("+")))
    }
}

@Composable
private fun BigValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** A halfway aperture shows its real value ("f/6.7"); the card says between which marks to set it. */
fun apertureText(a: Aperture): String = Exposure.apertureLabel(a.value)

@Composable
private fun PriorityChips(p: Priority, onSelect: (Priority) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ChoiceChips(
            listOf(stringResource(R.string.priority_balanced), stringResource(R.string.priority_depth), stringResource(R.string.priority_motion)),
            p.ordinal,
        ) { onSelect(Priority.entries[it]) }
        Hint(stringResource(when (p) {
            Priority.BALANCED -> R.string.priority_balanced_hint
            Priority.DEPTH -> R.string.priority_depth_hint
            Priority.MOTION -> R.string.priority_motion_hint
        }))
    }
}

@Composable
private fun StepsCard(s: Setting, body: app.obtura.camera.Body, focal: Double, collapsible: Boolean, onOpenGuide: () -> Unit) {
    SectionCard(title = stringResource(R.string.steps_title)) {
        val lines = mutableListOf<String>()
        if (collapsible) lines += stringResource(R.string.step_lens_out)
        DialSteps.forSpeed(body, s.speed, 1.0 / focal).forEach { st ->
            lines += when (st.kind) {
                StepKind.FRONT_ON_REST -> stringResource(R.string.step_front_rest, st.mark)
                StepKind.WIND -> stringResource(if (body.twoDials) R.string.step_wind else R.string.step_wind_any)
                StepKind.TOP_TO -> stringResource(R.string.step_top_to, st.mark)
                StepKind.FRONT_TO -> stringResource(R.string.step_front_to, st.mark)
                StepKind.SUPPORT -> stringResource(R.string.step_support)
                StepKind.FRONT_BACK -> stringResource(R.string.step_front_back, st.mark)
                StepKind.SET_SPEED -> stringResource(R.string.step_set_speed, st.mark, Exposure.speedLabel(s.speed.seconds))
            }
        }
        val elmar = body.guide == app.obtura.camera.Guide.LEICA_IIIF
        lines += if (s.aperture.half) {
            stringResource(if (elmar) R.string.step_aperture_half else R.string.step_aperture_half_any,
                Exposure.apertureLabel(s.aperture.between!!.first), Exposure.apertureLabel(s.aperture.between!!.second))
        } else {
            stringResource(if (elmar) R.string.step_aperture else R.string.step_aperture_any, Exposure.apertureLabel(s.aperture.value))
        }
        lines += stringResource(R.string.step_focus)
        lines.forEachIndexed { i, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.widthIn(min = 18.dp))
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(stringResource(if (body.guide == app.obtura.camera.Guide.LEICA_IIIF) R.string.where_are_controls else R.string.general_guide), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge, modifier = Modifier.clickable(onClick = onOpenGuide).padding(vertical = 6.dp))
    }
}

@Composable
private fun AlternativesCard(all: List<Setting>, shown: Setting, onPick: (Setting) -> Unit) {
    SectionCard(title = stringResource(R.string.same_light_title)) {
        Hint(stringResource(R.string.same_light_hint))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            all.filter { abs(it.over) <= 0.6 }.forEach { s ->
                val on = s.speed.seconds == shown.speed.seconds
                Surface(
                    onClick = { onPick(s) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                    border = if (on) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Exposure.speedLabel(s.speed.seconds), style = MaterialTheme.typography.titleSmall)
                        Text(apertureText(s.aperture), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun FilmDialog(iso: Int, kind: FilmKind, onDismiss: () -> Unit, onDone: (Int, FilmKind) -> Unit) {
    var i by remember { mutableIntStateOf(Exposure.isoSteps.indexOf(iso).coerceAtLeast(0)) }
    var k by remember { mutableStateOf(kind) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.film_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Hint(stringResource(R.string.film_iso_hint))
                Stepper("ISO ${Exposure.isoSteps[i]}", i > 0, i < Exposure.isoSteps.lastIndex, { i-- }, { i++ })
                ChoiceChips(FilmKind.entries.map { stringResource(filmKindName(it)) }, k.ordinal) { k = FilmKind.entries[it] }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onDone(Exposure.isoSteps[i], k); onDismiss() }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
