package app.obtura.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraRoll
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.obtura.LockGate
import app.obtura.R
import androidx.compose.ui.unit.em
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.HorizontalDivider
import app.obtura.ui.theme.LocalPrint
import app.obtura.ui.theme.BoxShape

private enum class Tab(val label: Int, val icon: ImageVector) {
    METER(R.string.tab_meter, Icons.Outlined.WbSunny),
    FOCUS(R.string.tab_focus, Icons.Outlined.CenterFocusStrong),
    GUIDE(R.string.tab_guide, Icons.Outlined.MenuBook),
    LEARN(R.string.tab_learn, Icons.Outlined.School),
    ROLLS(R.string.tab_rolls, Icons.Outlined.CameraRoll),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(vm: MainViewModel, unlocked: Boolean, onUnlock: () -> Unit, canUseLock: () -> Boolean) {
    val state by vm.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(context.getString(it)) } }

    when (val s = state) {
        UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        UiState.Failed -> LoadFailed(vm)
        is UiState.Ready -> {
            val data = s.data
            if (data.settings.appLock && !unlocked) {
                Locked(onUnlock)
                return
            }
            var intro by rememberSaveable { mutableStateOf(false) }
            var afterIntroCameras by rememberSaveable { mutableStateOf(false) }
            if (!data.settings.introSeen || intro) {
                IntroScreen(data.settings, onBody = { id -> vm.selectCamera(id) }) { openCameras ->
                    intro = false
                    afterIntroCameras = openCameras
                    vm.updateSettings { it.copy(introSeen = true) }
                }
                return
            }
            var tab by rememberSaveable { mutableIntStateOf(0) }
            var settings by rememberSaveable { mutableStateOf(false) }
            var cameras by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(afterIntroCameras) { if (afterIntroCameras) { cameras = true; afterIntroCameras = false } }
            val overlay = settings || cameras
            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    // Masthead: the name in capitals over a thick and a thin rule, like an old newspaper.
                    if (!overlay) Column {
                        TopAppBar(
                            title = {
                                Text(stringResource(R.string.app_name).uppercase(), style = MaterialTheme.typography.headlineSmall,
                                    letterSpacing = 0.12.em)
                            },
                            actions = { IconButton(onClick = { settings = true }) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) } },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                        )
                        val ink = LocalPrint.current.ink
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 3.dp, color = ink)
                        Spacer(Modifier.height(2.dp))
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = ink)
                    }
                },
                bottomBar = {
                    if (!overlay) Column {
                        HorizontalDivider(thickness = 2.dp, color = LocalPrint.current.ink)
                        NavigationBar {
                        Tab.entries.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) },
                            )
                        }
                    }
                    }
                },
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    if (cameras) {
                        CamerasScreen(vm, data) { cameras = false }
                    } else if (settings) {
                        SettingsScreen(vm, data, canUseLock, onIntro = { settings = false; intro = true },
                            onCameras = { cameras = true }) { settings = false }
                    } else when (Tab.entries[tab]) {
                        Tab.METER -> MeterScreen(vm, data, onOpenRolls = { tab = Tab.ROLLS.ordinal }, onOpenGuide = { tab = Tab.GUIDE.ordinal },
                            onOpenCameras = { cameras = true }, onReview = { tab = Tab.ROLLS.ordinal })
                        Tab.FOCUS -> FocusScreen(data)
                        Tab.GUIDE -> GuideScreen(data) { cameras = true }
                        Tab.LEARN -> LearnScreen()
                        Tab.ROLLS -> RollsScreen(vm, data)
                    }
                }
            }
        }
    }
}

@Composable
private fun Locked(onUnlock: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        IconBadge(Icons.Outlined.Lock, MaterialTheme.colorScheme.primary, 72.dp)
        Text(stringResource(R.string.locked), style = MaterialTheme.typography.titleLarge)
        Button(shape = BoxShape, onClick = onUnlock) { Text(stringResource(R.string.unlock)) }
    }
}

/** The data file could not be read: offer a restore or a fresh start, never a stack trace. */
@Composable
private fun LoadFailed(vm: MainViewModel) {
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    val pending by vm.pendingImport.collectAsState()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreUri = uri }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Text(stringResource(R.string.load_failed_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.load_failed_text))
        Button(shape = BoxShape, onClick = { LockGate.skipNextLock(); open.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.restore_backup))
        }
        OutlinedButton(shape = BoxShape, onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.wipe)) }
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
}
