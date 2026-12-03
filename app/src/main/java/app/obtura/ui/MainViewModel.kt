package app.obtura.ui

import android.app.Application
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.obtura.ObturaApp
import app.obtura.R
import app.obtura.camera.MeterCamera
import app.obtura.scan.ScanMatch
import app.obtura.scan.ScanImages
import app.obtura.scan.Match
import app.obtura.data.ScanFlag
import app.obtura.data.AppData
import app.obtura.data.Frame
import app.obtura.data.LightSource
import app.obtura.data.Result
import app.obtura.data.Review
import app.obtura.data.LoadState
import app.obtura.data.NotABackupException
import app.obtura.data.Repository
import app.obtura.data.Roll
import app.obtura.data.Settings
import app.obtura.data.WrongPasswordException
import app.obtura.camera.Body
import app.obtura.camera.CameraFiles
import app.obtura.camera.Gear
import app.obtura.camera.Lens
import app.obtura.exposure.FilmKind
import app.obtura.exposure.Light
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

sealed interface UiState {
    data object Loading : UiState
    data object Failed : UiState
    data class Ready(val data: AppData) : UiState
}

/** Where the light value comes from on the meter screen. */
enum class Source { CAMERA, SUNNY }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: Repository = (app as ObturaApp).repository

    /** Debug builds only: a sample roll shown instead of the stored data, never saved. */
    private val demo = MutableStateFlow<AppData?>(null)

    val state: StateFlow<UiState> = combine(repo.state, demo) { s, d ->
        when {
            d != null -> UiState.Ready(d)
            s is LoadState.Failed -> UiState.Failed
            s is LoadState.Ready -> UiState.Ready(s.data)
            else -> UiState.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages

    // Meter screen state, kept while the app runs (not saved).
    val source = MutableStateFlow(Source.CAMERA)
    val light = MutableStateFlow(Light.SUN)
    val held = MutableStateFlow<Double?>(null)

    /** Rolls whose review reminder was put off with "Not now". Only until the app restarts: the reminder comes back. */
    val reviewSnoozed = MutableStateFlow<Set<String>>(emptySet())

    val pendingImport = MutableStateFlow<Repository.Backup?>(null)
    val busy = MutableStateFlow(false)
    val shareBackupUri = MutableStateFlow<Uri?>(null)

    fun showDemoData() {
        val debuggable = getApplication<Application>().applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (!debuggable) return
        val day = LocalDate.now()
        demo.value = AppData(
            settings = Settings(introSeen = true, iso = 400),
            rolls = listOf(
                Roll("demo1", "Ilford HP5 Plus", 400, FilmKind.BW_NEGATIVE, 36, day.minusDays(3).toString(), frames = listOf(
                    Frame(1, 1.0 / 500, 11.0, "Harbour, bright sun", day.minusDays(3).atTime(10, 12).toString()),
                    Frame(2, 1.0 / 200, 8.0, "Market, open shade", day.minusDays(2).atTime(11, 40).toString()),
                    Frame(3, 1.0 / 50, 3.5, "Café window, inside", day.minusDays(1).atTime(17, 5).toString()),
                )),
                Roll("demo0", "Kodak Gold 200", 200, FilmKind.COLOR_NEGATIVE, 24, day.minusDays(40).toString(), finished = true),
            ),
        )
    }

    private fun say(@StringRes msg: Int) {
        _messages.tryEmit(msg)
    }

    private fun edit(@StringRes done: Int? = null, transform: (AppData) -> AppData) {
        demo.value?.let { demo.value = transform(it); done?.let(::say); return }
        viewModelScope.launch {
            try {
                repo.update(transform)
                done?.let(::say)
            } catch (_: Exception) {
                say(R.string.msg_save_failed)
            }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) = edit { it.copy(settings = transform(it.settings)) }

    /** Chooses a camera and a lens (the camera's first usual lens when [lensId] is null). */
    fun selectCamera(bodyId: String, lensId: String? = null) = edit { d ->
        val body = Gear.findBody(bodyId, d.cameras)
        val lens = lensId ?: Gear.lensesFor(body, d.lenses).first().id
        d.copy(settings = d.settings.copy(bodyId = body.id, lensId = lens))
    }

    /** Saves a camera made or edited on this phone, with its lens, and selects both. */
    fun saveCamera(body: Body, lens: Lens) = edit(R.string.msg_camera_saved) { d ->
        val b = body.copy(custom = true, lensIds = listOf(lens.id))
        d.copy(
            cameras = d.cameras.filter { it.id != b.id } + b,
            lenses = d.lenses.filter { it.id != lens.id } + lens.copy(custom = true),
            settings = d.settings.copy(bodyId = b.id, lensId = lens.id),
        )
    }

    fun deleteCamera(id: String) = edit { d ->
        val body = d.cameras.firstOrNull { it.id == id } ?: return@edit d
        val usedElsewhere = d.cameras.filter { it.id != id }.flatMap { it.lensIds }.toSet()
        val lenses = d.lenses.filter { it.id !in body.lensIds || it.id in usedElsewhere }
        val selected = d.settings.bodyId == id
        d.copy(
            cameras = d.cameras.filter { it.id != id },
            lenses = lenses,
            settings = if (selected) d.settings.copy(bodyId = Gear.IIIF_RED.id, lensId = Gear.ELMAR_16.id) else d.settings,
        )
    }

    fun importCamera(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                }.decodeToString()
                val file = CameraFiles.decode(text)
                edit(R.string.msg_camera_imported) { d ->
                    d.copy(
                        cameras = d.cameras + file.body,
                        lenses = d.lenses + file.lenses,
                        settings = d.settings.copy(bodyId = file.body.id, lensId = file.lenses.firstOrNull()?.id ?: d.settings.lensId),
                    )
                }
            } catch (_: Exception) {
                say(R.string.msg_not_a_camera)
            }
        }
    }

    /** A camera file ready to hand to another app. */
    val shareCameraUri = MutableStateFlow<Uri?>(null)

    fun shareCamera(body: Body) = withBusy {
        try {
            val app = getApplication<Application>()
            val data = (state.value as? UiState.Ready)?.data ?: return@withBusy
            val lenses = body.lensIds.mapNotNull { id -> (data.lenses + Gear.lenses).firstOrNull { it.id == id } }
            val file = withContext(Dispatchers.IO) {
                val dir = File(app.cacheDir, "cameras").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val name = body.name.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').lowercase().ifBlank { "camera" }
                File(dir, "$name.${CameraFiles.EXTENSION}").apply { writeText(CameraFiles.encode(body, lenses)) }
            }
            shareCameraUri.value = FileProvider.getUriForFile(app, "${app.packageName}.backups", file)
        } catch (_: Exception) {
            say(R.string.msg_save_failed)
        }
    }

    fun newRoll(film: String, iso: Int, kind: FilmKind, exposures: Int) = edit(R.string.msg_roll_added) { d ->
        val roll = Roll(UUID.randomUUID().toString(), film.trim(), iso, kind, exposures, LocalDate.now().toString(), camera = d.body().name)
        // The camera holds one film: loading a new roll finishes the others.
        d.copy(
            rolls = listOf(roll) + d.rolls.map { it.copy(finished = true) },
            settings = d.settings.copy(iso = iso, filmKind = kind),
        )
    }

    fun setFinished(rollId: String, finished: Boolean) = editRoll(rollId) { it.copy(finished = finished) }

    fun deleteRoll(rollId: String) = edit { d -> d.copy(rolls = d.rolls.filter { it.id != rollId }) }

    fun saveFrame(rollId: String, frame: Frame) = editRoll(rollId, R.string.msg_frame_saved) { r ->
        r.copy(frames = (r.frames.filter { it.number != frame.number } + frame).sortedBy { it.number })
    }

    fun deleteFrame(rollId: String, number: Int) = editRoll(rollId) { r -> r.copy(frames = r.frames.filter { it.number != number }) }

    /** The roll open in the review screen, if any. */
    val reviewing = MutableStateFlow<String?>(null)

    fun rateFrame(rollId: String, number: Int, result: Result?) = editRoll(rollId) { r ->
        r.copy(frames = r.frames.map { if (it.number == number) it.copy(result = result) else it })
    }

    fun markReviewed(rollId: String) = editRoll(rollId, R.string.msg_review_done) { it.copy(finished = true, reviewed = true) }

    /** Adds [change] stops to the meter correction (from a roll review). */
    fun applyMeterChange(change: Double) = edit(R.string.msg_correction_set) { d ->
        d.copy(settings = d.settings.copy(calibrationEv = Review.applyChange(d.settings.calibrationEv, change)))
    }

    /** Saves a frame on the active roll with an optional sample photo. */
    fun noteFrame(seconds: Double, aperture: Double, jpeg: ByteArray?, ev100: Double? = null, source: LightSource = LightSource.MANUAL, note: String = "") {
        val data = (state.value as? UiState.Ready)?.data ?: return
        val roll = data.rolls.firstOrNull { !it.finished } ?: return
        viewModelScope.launch {
            val photo = if (jpeg != null && demo.value == null) runCatching { repo.savePhoto(jpeg) }.getOrNull() else null
            saveFrame(roll.id, Frame(roll.nextFrame, seconds, aperture, note, now(), photo, ev100, source))
        }
    }

    suspend fun photo(id: String): ByteArray? = repo.photo(id)

    /** Adds [count] frames with no settings: photos taken without noting them in Obtura. */
    fun addUnnotedFrames(rollId: String, count: Int) = editRoll(rollId, R.string.msg_frames_added) { r ->
        val first = r.nextFrame
        r.copy(frames = r.frames + (first until first + count).map { Frame(it) })
    }

    fun setIntended(rollId: String, number: Int, intended: Boolean) = editRoll(rollId) { r ->
        r.copy(frames = r.frames.map { if (it.number == number) it.copy(intended = intended) else it })
    }

    /** Scans read from files, waiting for the user to check which frame each one belongs to. */
    class PendingScans(
        val rollId: String,
        val names: List<String>,
        val jpegs: List<ByteArray>,
        val flags: List<List<ScanFlag>>,
        val match: Match,
    )

    val pendingScans = MutableStateFlow<PendingScans?>(null)

    /** Reads the chosen scans, puts them in file-name order and pairs them with the frames of the roll. */
    fun importScans(rollId: String, uris: List<Uri>) = withBusy {
        val roll = (state.value as? UiState.Ready)?.data?.rolls?.firstOrNull { it.id == rollId } ?: return@withBusy
        val resolver = getApplication<Application>().contentResolver
        val read = withContext(Dispatchers.Default) {
            uris.take(MAX_SCANS)
                .map { ScanImages.name(resolver, it) to it }
                .sortedWith(compareBy(ScanImages.naturalOrder) { it.first })
                .mapNotNull { (name, uri) -> ScanImages.read(resolver, uri)?.let { b -> Triple(name, ScanImages.jpeg(b), ScanImages.grid(b)) } }
        }
        if (read.isEmpty()) {
            say(R.string.msg_scans_unreadable)
            return@withBusy
        }
        val samples = roll.frames.map { f ->
            f.photo?.let { id -> repo.photo(id) }?.let { MeterCamera.decode(it, 300) }?.let { ScanMatch.signature(ScanImages.grid(it)) }
        }
        val match = withContext(Dispatchers.Default) { ScanMatch.match(samples, read.map { ScanMatch.signature(it.third) }) }
        pendingScans.value = PendingScans(rollId, read.map { it.first }, read.map { it.second }, ScanMatch.flags(read.map { it.third }), match)
    }

    /**
     * Saves the scans the user checked. [targets] has, for each scan, a frame number, [NEW_FRAME] or [SKIP_SCAN].
     * The scans replace the ones imported before for this roll.
     */
    fun applyScans(p: PendingScans, targets: List<Int>) {
        viewModelScope.launch {
            val ids = targets.mapIndexed { k, t -> if (t != SKIP_SCAN && demo.value == null) runCatching { repo.savePhoto(p.jpegs[k]) }.getOrNull() else null }
            editRoll(p.rollId, R.string.msg_scans_saved) { r ->
                val frames = r.frames.associateBy { it.number }.mapValues { it.value.copy(scan = null, scanFlags = emptyList()) }.toMutableMap()
                var next = r.nextFrame
                targets.forEachIndexed { k, t ->
                    when {
                        t > 0 -> frames[t]?.let { frames[t] = it.copy(scan = ids[k], scanFlags = p.flags[k]) }
                        t == NEW_FRAME -> { frames[next] = Frame(next, scan = ids[k], scanFlags = p.flags[k]); next++ }
                    }
                }
                r.copy(frames = frames.values.sortedBy { it.number })
            }
            pendingScans.value = null
        }
    }

    private fun editRoll(id: String, @StringRes done: Int? = null, change: (Roll) -> Roll) = edit(done) { d ->
        d.copy(rolls = d.rolls.map { if (it.id == id) change(it) else it })
    }

    fun exportBackup(uri: Uri, password: CharArray) = withBusy {
        try {
            write(uri, repo.exportBackup(password))
            say(R.string.msg_backup_done)
        } catch (_: Exception) {
            say(R.string.msg_backup_failed)
        } finally {
            password.fill('\u0000')
        }
    }

    /** Encrypted backup file ready to hand to another app (cloud drive, email…). */
    fun shareBackup(password: CharArray) = withBusy {
        try {
            val app = getApplication<Application>()
            val blob = repo.exportBackup(password)
            val file = withContext(Dispatchers.IO) {
                val dir = File(app.cacheDir, "backups").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                File(dir, backupName()).apply { writeBytes(blob) }
            }
            shareBackupUri.value = FileProvider.getUriForFile(app, "${app.packageName}.backups", file)
        } catch (_: Exception) {
            say(R.string.msg_backup_failed)
        } finally {
            password.fill('\u0000')
        }
    }

    fun readBackup(uri: Uri, password: CharArray) = withBusy {
        try {
            val blob = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            }
            pendingImport.value = withContext(Dispatchers.Default) { Repository.decodeBackup(blob, password) }
        } catch (_: WrongPasswordException) {
            say(R.string.msg_wrong_password)
        } catch (_: NotABackupException) {
            say(R.string.msg_not_a_backup)
        } catch (_: Exception) {
            say(R.string.msg_restore_failed)
        } finally {
            password.fill('\u0000')
        }
    }

    fun confirmImport() {
        val backup = pendingImport.value ?: return
        pendingImport.value = null
        withBusy {
            try {
                repo.restore(backup)
                say(R.string.msg_restore_done)
            } catch (_: Exception) {
                say(R.string.msg_restore_failed)
            }
        }
    }

    fun wipe() = withBusy {
        demo.value = null
        repo.wipe()
        say(R.string.msg_wiped)
    }

    private suspend fun write(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
            ?: throw java.io.IOException("Cannot open the file")
    }

    private fun withBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                block()
            } finally {
                busy.value = false
            }
        }
    }

    companion object {
        const val NEW_FRAME = 0
        const val SKIP_SCAN = -1
        private const val MAX_SCANS = 80
        fun backupName() = "obtura-backup-${LocalDate.now()}.obtura"
        fun now(): String = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).toString()
    }
}
