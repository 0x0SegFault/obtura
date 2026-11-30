package app.obtura.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.obtura.BuildConfig
import app.obtura.LockGate
import app.obtura.R
import app.obtura.camera.Gear
import app.obtura.data.AppData
import app.obtura.data.Units
import app.obtura.exposure.Exposure

const val SOURCE_URL = "https://github.com/0x0SegFault/obtura"

@Composable
fun SettingsScreen(vm: MainViewModel, data: AppData, canUseLock: () -> Boolean, onIntro: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val s = data.settings
    val context = LocalContext.current
    var chooseBackup by remember { mutableStateOf(false) }
    var shareBackup by remember { mutableStateOf(false) }
    var askExportPassword by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf<CharArray?>(null) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    var lockUnavailable by remember { mutableStateOf(false) }
    val pending by vm.pendingImport.collectAsState()
    val shareUri by vm.shareBackupUri.collectAsState()
    val shareTitle = stringResource(R.string.backup_share_title)

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = exportPassword
        exportPassword = null
        if (uri != null && pw != null) vm.exportBackup(uri, pw) else pw?.fill('\u0000')
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreUri = uri }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleLarge)
        }

        SectionCard(title = stringResource(R.string.section_camera), icon = Icons.Outlined.CameraAlt) {
            Text(stringResource(R.string.camera_body), style = MaterialTheme.typography.labelLarge)
            ChoiceChips(listOf(stringResource(R.string.body_red), stringResource(R.string.body_black)),
                Gear.bodies.indexOfFirst { it.id == s.bodyId }.coerceAtLeast(0)) { i ->
                vm.updateSettings { it.copy(bodyId = Gear.bodies[i].id) }
            }
            val body = Gear.body(s.bodyId)
            Hint(stringResource(R.string.body_speeds, body.speeds.joinToString("  ") { it.mark }))
            Hint(stringResource(if (body.checked) R.string.body_checked else R.string.body_unchecked))
            Hint(stringResource(R.string.body_which))
            Divider()
            Text(stringResource(R.string.lens), style = MaterialTheme.typography.labelLarge)
            ChoiceChips(listOf(stringResource(R.string.lens_16), stringResource(R.string.lens_22), stringResource(R.string.lens_old)),
                Gear.lenses.indexOfFirst { it.id == s.lensId }.coerceAtLeast(0)) { i ->
                vm.updateSettings { it.copy(lensId = Gear.lenses[i].id) }
            }
            Hint(stringResource(R.string.lens_which))
            Divider()
            Text(stringResource(R.string.units), style = MaterialTheme.typography.labelLarge)
            ChoiceChips(listOf(stringResource(R.string.units_metres), stringResource(R.string.units_feet)), s.units.ordinal) { i ->
                vm.updateSettings { it.copy(units = Units.entries[i]) }
            }
            Divider()
            Text(stringResource(R.string.calibration), style = MaterialTheme.typography.labelLarge)
            Stepper(stringResource(R.string.stops_value, Exposure.stopsLabel(s.calibrationEv)),
                s.calibrationEv > -2.0, s.calibrationEv < 2.0,
                { vm.updateSettings { it.copy(calibrationEv = Exposure.thirds(it.calibrationEv - 1.0 / 3)) } },
                { vm.updateSettings { it.copy(calibrationEv = Exposure.thirds(it.calibrationEv + 1.0 / 3)) } })
            Hint(stringResource(R.string.calibration_hint))
        }

        SectionCard(title = stringResource(R.string.section_privacy)) {
            SwitchRow(Icons.Outlined.Fingerprint, stringResource(R.string.app_lock), stringResource(R.string.app_lock_hint), s.appLock) { on ->
                if (on && !canUseLock()) lockUnavailable = true else vm.updateSettings { it.copy(appLock = on) }
            }
            SwitchRow(Icons.Outlined.VisibilityOff, stringResource(R.string.secure_screen), stringResource(R.string.secure_screen_hint), s.secureScreen) { on ->
                vm.updateSettings { it.copy(secureScreen = on) }
            }
            Hint(stringResource(R.string.privacy_summary))
        }

        SectionCard(title = stringResource(R.string.section_backup)) {
            Hint(stringResource(R.string.backup_explain))
            ClickRow(Icons.Outlined.Backup, stringResource(R.string.backup_create), stringResource(R.string.backup_create_hint)) { chooseBackup = true }
            ClickRow(Icons.Outlined.Restore, stringResource(R.string.restore_backup), stringResource(R.string.restore_backup_hint)) {
                LockGate.skipNextLock()
                openBackup.launch(arrayOf("*/*"))
            }
        }

        SectionCard(title = stringResource(R.string.section_about)) {
            ClickRow(Icons.Outlined.School, stringResource(R.string.intro_again), null, onClick = onIntro)
            ClickRow(Icons.Outlined.Code, stringResource(R.string.source_code), SOURCE_URL) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, SOURCE_URL.toUri())) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
            }
            Hint(stringResource(R.string.about_text))
            Divider()
            ClickRow(Icons.Outlined.DeleteForever, stringResource(R.string.wipe), stringResource(R.string.wipe_hint), danger = true) { confirmWipe = true }
        }
    }

    if (chooseBackup) {
        BackupChoiceSheet(
            onFile = { shareBackup = false; chooseBackup = false; askExportPassword = true },
            onApp = { shareBackup = true; chooseBackup = false; askExportPassword = true },
            onDismiss = { chooseBackup = false },
        )
    }
    if (askExportPassword) {
        PasswordDialog(stringResource(R.string.backup_create), confirmTwice = true, onDone = { pw ->
            if (shareBackup) vm.shareBackup(pw) else {
                exportPassword = pw
                LockGate.skipNextLock()
                createBackup.launch(MainViewModel.backupName())
            }
        }, onDismiss = { askExportPassword = false })
    }
    restoreUri?.let { uri ->
        PasswordDialog(stringResource(R.string.restore_backup), confirmTwice = false,
            onDone = { vm.readBackup(uri, it) }, onDismiss = { restoreUri = null })
    }
    if (pending != null) {
        ConfirmDialog(stringResource(R.string.restore_backup), stringResource(R.string.restore_confirm),
            stringResource(R.string.restore), onConfirm = vm::confirmImport, onDismiss = { vm.pendingImport.value = null })
    }
    if (confirmWipe) {
        ConfirmDialog(stringResource(R.string.wipe), stringResource(R.string.wipe_confirm), stringResource(R.string.wipe_yes),
            onConfirm = vm::wipe, onDismiss = { confirmWipe = false })
    }
    if (lockUnavailable) {
        ConfirmDialog(stringResource(R.string.app_lock), stringResource(R.string.app_lock_unavailable),
            stringResource(R.string.ok), onConfirm = {}, onDismiss = { lockUnavailable = false })
    }
    LaunchedEffect(shareUri) {
        val uri = shareUri ?: return@LaunchedEffect
        vm.shareBackupUri.value = null
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/octet-stream")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        LockGate.skipNextLock()
        context.startActivity(Intent.createChooser(send, shareTitle))
    }
}
