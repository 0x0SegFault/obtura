package app.obtura.data

import android.content.Context
import androidx.core.util.AtomicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

sealed interface LoadState {
    data object Loading : LoadState
    data class Ready(val data: AppData) : LoadState
    data class Failed(val error: Throwable) : LoadState
}

/**
 * All data lives in app-private storage that Android never backs up (noBackupFilesDir):
 * one encrypted data file and one encrypted file per sample photo. Writes are atomic.
 */
class EncryptedStore(context: Context) {
    private val dir = context.noBackupFilesDir
    private val file = AtomicFile(File(dir, "obtura.dat"))
    private val photos = File(dir, "photos")
    private val cipher = KeystoreCipher()

    fun read(): ByteArray? {
        if (!file.baseFile.exists()) return null
        return cipher.decrypt(file.readFully())
    }

    fun write(plain: ByteArray) = writeAtomic(file, cipher.encrypt(plain))

    fun readPhoto(id: String): ByteArray? {
        val f = photoFile(id) ?: return null
        if (!f.baseFile.exists()) return null
        return cipher.decrypt(f.readFully())
    }

    fun writePhoto(id: String, jpeg: ByteArray) {
        photos.mkdirs()
        writeAtomic(photoFile(id) ?: throw IllegalArgumentException("Bad photo id"), cipher.encrypt(jpeg))
    }

    fun deletePhoto(id: String) {
        photoFile(id)?.delete()
    }

    fun photoIds(): List<String> = photos.listFiles().orEmpty().map { it.name.removeSuffix(PHOTO_EXT) }

    fun wipe() {
        file.delete()
        photos.deleteRecursively()
        cipher.deleteKey()
    }

    /** Ids are random UUIDs made by the app; anything else (for example from a backup) is refused. */
    private fun photoFile(id: String): AtomicFile? =
        if (ID.matches(id)) AtomicFile(File(photos, id + PHOTO_EXT)) else null

    private fun writeAtomic(target: AtomicFile, bytes: ByteArray) {
        val out = target.startWrite()
        try {
            out.write(bytes)
            target.finishWrite(out)
        } catch (e: Exception) {
            target.failWrite(out)
            throw e
        }
    }

    companion object {
        private const val PHOTO_EXT = ".jpg.enc"
        val ID = Regex("[0-9a-f-]{36}")
        fun newPhotoId(): String = UUID.randomUUID().toString()
    }
}

class Repository(private val store: EncryptedStore, private val scope: CoroutineScope) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow<LoadState>(LoadState.Loading)
    val state: StateFlow<LoadState> = _state.asStateFlow()

    fun load() {
        scope.launch(Dispatchers.IO) {
            mutex.withLock {
                _state.value = try {
                    LoadState.Ready(store.read()?.let(AppDataJson::decode) ?: AppData())
                } catch (e: Exception) {
                    LoadState.Failed(e)
                }
            }
        }
    }

    suspend fun update(transform: (AppData) -> AppData) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = (_state.value as? LoadState.Ready)?.data ?: return@withLock
            val next = transform(current)
            if (next != current) {
                store.write(AppDataJson.encode(next))
                _state.value = LoadState.Ready(next)
                removeUnusedPhotos(next)
            }
        }
    }

    suspend fun savePhoto(jpeg: ByteArray): String = withContext(Dispatchers.IO) {
        EncryptedStore.newPhotoId().also { fresh += it; store.writePhoto(it, jpeg) }
    }

    suspend fun photo(id: String): ByteArray? = withContext(Dispatchers.IO) { runCatching { store.readPhoto(id) }.getOrNull() }

    suspend fun wipe() = withContext(Dispatchers.IO) {
        mutex.withLock {
            store.wipe()
            fresh.clear()
            _state.value = LoadState.Ready(AppData())
        }
    }

    /** Password-encrypted zip: data.json, the sample photos and the scans. */
    suspend fun exportBackup(password: CharArray): ByteArray = withContext(Dispatchers.IO) {
        val data = (_state.value as? LoadState.Ready)?.data ?: AppData()
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { out ->
            out.putNextEntry(ZipEntry(DATA_ENTRY))
            out.write(AppDataJson.encode(data))
            out.closeEntry()
            usedPhotos(data).forEach { id ->
                val jpeg = store.readPhoto(id) ?: return@forEach
                out.putNextEntry(ZipEntry("photos/$id.jpg"))
                out.write(jpeg)
                out.closeEntry()
            }
        }
        BackupCrypto.encrypt(zip.toByteArray(), password)
    }

    /** Replaces everything with a decoded backup. */
    suspend fun restore(backup: Backup) = withContext(Dispatchers.IO) {
        mutex.withLock {
            backup.photos.forEach { (id, jpeg) -> store.writePhoto(id, jpeg) }
            store.write(AppDataJson.encode(backup.data))
            _state.value = LoadState.Ready(backup.data)
            removeUnusedPhotos(backup.data)
        }
    }

    /** Sample photos and scans the data points to. */
    private fun usedPhotos(data: AppData): Set<String> =
        data.rolls.flatMap { r -> r.frames.flatMap { listOfNotNull(it.photo, it.scan) } }.toSet()

    /** Photos saved in this session but not yet in the data (the save of the frame comes just after). */
    private val fresh = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun removeUnusedPhotos(data: AppData) {
        val used = usedPhotos(data)
        fresh.removeAll(used)
        store.photoIds().filter { it !in used && it !in fresh }.forEach(store::deletePhoto)
    }

    class Backup(val data: AppData, val photos: Map<String, ByteArray>)

    companion object {
        private const val DATA_ENTRY = "data.json"
        private const val MAX_BYTES = 500L * 1024 * 1024

        /** @throws WrongPasswordException, NotABackupException */
        fun decodeBackup(blob: ByteArray, password: CharArray): Backup {
            val zip = BackupCrypto.decrypt(blob, password)
            var data: AppData? = null
            val photos = mutableMapOf<String, ByteArray>()
            var total = 0L
            ZipInputStream(zip.inputStream()).use { input ->
                while (true) {
                    val e = input.nextEntry ?: break
                    val bytes = input.readBytes()
                    total += bytes.size
                    if (total > MAX_BYTES) throw NotABackupException()
                    when {
                        e.name == DATA_ENTRY -> data = AppDataJson.decode(bytes)
                        e.name.startsWith("photos/") -> {
                            val id = e.name.removePrefix("photos/").removeSuffix(".jpg")
                            if (EncryptedStore.ID.matches(id)) photos[id] = bytes
                        }
                    }
                }
            }
            return Backup(data ?: throw NotABackupException(), photos)
        }
    }
}
