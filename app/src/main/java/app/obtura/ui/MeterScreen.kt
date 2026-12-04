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
import app.obtura.ui.theme.LocalPrint
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ColumnScope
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
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CrashBanner()
        ReviewReminder(data, vm, onReview)
        // What is in your hands: camera and film. Tap to change.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ContextChip(Icons.Outlined.CameraAlt, body.name.substringBefore(":"), lens.name, stringResource(R.string.camera_change),
                Modifier.weight(1.3f), onOpenCameras)
            ContextChip(Icons.Outlined.Tune, "ISO ${settings.iso}", stringResource(filmKindName(settings.filmKind)), stringResource(R.string.change_film),
                Modifier.weight(1f)) { filmDialog = true }
        }

        val toggleSource = { vm.source.value = if (source == Source.CAMERA) Source.SUNNY else Source.CAMERA }
        if (granted && !cameraFailed) {
            CameraBox(camera, ev = liveEv, held = held != null && source == Source.CAMERA, sunny = source == Source.SUNNY,
                onSource = toggleSource,
                onHold = { vm.held.value = if (held == null) liveEv else null }, canHold = held != null || liveEv != null,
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
        if (source == Source.SUNNY) SunnyPicker(light, showPhone = !(granted && !cameraFailed), onPhone = toggleSource) { vm.light.value = it }

        if (ev == null) {
            SectionCard { Hint(stringResource(R.string.meter_waiting)) }
        } else {
            val suggestion = Exposure.suggest(ev, settings.iso, body, lens, settings.filmKind, settings.priority)
            val shown = chosenSpeed?.let { s -> suggestion.all.firstOrNull { it.speed.seconds == s } } ?: suggestion.best
            val active = data.rolls.firstOrNull { !it.finished }
            ResultCard(shown, if (shown == suggestion.best) suggestion.warning else warningFor(shown, lens.focalMm), settings.filmKind, ev) {
                if (active == null) {
                    OutlinedButton(shape = BoxShape, onClick = onOpenRolls, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.load_roll_to_note))
                    }
                } else {
                    Button(shape = BoxShape,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth(),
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
                        Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.note_frame_of, active.nextFrame, active.exposures))
                    }
                }
            }
            PriorityChips(settings.priority) { p -> chosenSpeed = null; vm.updateSettings { it.copy(priority = p) } }
            StepsCard(shown, body, lens.focalMm, lens.collapsible, onOpenGuide)
            AlternativesCard(suggestion.all, shown) { chosenSpeed = it.speed.seconds }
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

/**
 * The phone camera view, 3:2. On it: the light level (top left), the switch to Sunny 16 (top right)
 * and Hold (bottom right). With Sunny 16 the view is smaller: the camera then only takes the sample photo.
 */
@Composable
private fun CameraBox(
    camera: MeterCamera, ev: Double?, held: Boolean, sunny: Boolean,
    onSource: () -> Unit, onHold: () -> Unit, canHold: Boolean, onError: () -> Unit,
) {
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
    val ratio = if (sunny) 3f else 3f / 2f
    val scrim = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    Box(
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.small)
            .border(2.dp, LocalPrint.current.ink, MaterialTheme.shapes.small)
            .semantics { contentDescription = desc }
            .pointerInput(sunny) {
                if (!sunny) detectTapGestures { p -> tap = p; camera.meterAt(view, p.x, p.y) }
            },
    ) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        tap?.takeIf { !sunny }?.let { p ->
            val r = 28.dp
            with(density) {
                Box(Modifier.offset(x = p.x.toDp() - r, y = p.y.toDp() - r).size(r * 2)
                    .border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), CircleShape))
            }
        }
        Surface(Modifier.align(Alignment.TopStart).padding(8.dp), shape = BoxShape, color = scrim) {
            val text = when {
                sunny -> stringResource(R.string.camera_sample_only)
                ev == null -> stringResource(R.string.meter_reading_wait)
                else -> stringResource(R.string.ev_value, Exposure.stopsLabel(Exposure.thirds(ev)).removePrefix("+"))
            }
            Text(text + if (held) " · " + stringResource(R.string.held) else "",
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
        }
        Surface(onClick = onSource, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp), shape = BoxShape, color = scrim) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (sunny) Icons.Outlined.CameraAlt else Icons.Outlined.WbSunny, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (sunny) R.string.source_camera else R.string.source_sunny), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (!sunny) {
            Surface(onClick = onHold, enabled = canHold, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp), shape = BoxShape,
                color = if (held) MaterialTheme.colorScheme.primary else scrim,
                contentColor = if (held) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (held) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (held) R.string.release_reading else R.string.hold_reading), style = MaterialTheme.typography.labelLarge)
                }
            }
            if (tap == null) {
                Text(stringResource(R.string.tap_to_meter_short), Modifier.align(Alignment.BottomStart).padding(8.dp)
                    .background(scrim, BoxShape).padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Camera or film in use, as a small tappable box. */
@Composable
private fun ContextChip(icon: ImageVector, title: String, detail: String, action: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = BoxShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp).semantics { contentDescription = "$action: $title, $detail" },
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Sunny 16: choose the light from short choices; the hint of the chosen one shows below. */
@Composable
private fun SunnyPicker(selected: Light, showPhone: Boolean, onPhone: () -> Unit, onSelect: (Light) -> Unit) {
    SectionCard(title = stringResource(R.string.sunny_title)) {
        ChoiceChips(Light.entries.map { stringResource(lightName(it)) }, selected.ordinal) { onSelect(Light.entries[it]) }
        Hint(stringResource(lightHint(selected)))
        if (showPhone) TextButton(onClick = onPhone) { Text(stringResource(R.string.source_camera)) }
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
private fun ResultCard(s: Setting, warning: Warning?, kind: FilmKind, ev: Double, action: @Composable ColumnScope.() -> Unit) {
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
        action()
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
        lines += stringResource(if (collapsible) R.string.step_lens_out else R.string.step_cap)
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
        lines += stringResource(if (elmar) R.string.step_focus else R.string.step_focus_any)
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
