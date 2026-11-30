package app.obtura.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupZipTest {
    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            entries.forEach { (name, bytes) -> z.putNextEntry(ZipEntry(name)); z.write(bytes); z.closeEntry() }
        }
        return out.toByteArray()
    }

    @Test
    fun readsDataAndPhotosAndRefusesBadNames() {
        val id = "0b6d3f3e-8f7a-4c1e-9a55-2f3b1c2d4e5f"
        val data = AppData(settings = Settings(iso = 125))
        val blob = BackupCrypto.encrypt(
            zip(
                "data.json" to AppDataJson.encode(data),
                "photos/$id.jpg" to byteArrayOf(1, 2, 3),
                "photos/../../evil.jpg" to byteArrayOf(9),
            ),
            "password1".toCharArray(), iterations = 10_000,
        )
        val backup = Repository.decodeBackup(blob, "password1".toCharArray())
        assertEquals(125, backup.data.settings.iso)
        assertEquals(setOf(id), backup.photos.keys)
        assertArrayEquals(byteArrayOf(1, 2, 3), backup.photos[id])
    }

    @Test
    fun zipWithoutDataIsNotABackup() {
        val blob = BackupCrypto.encrypt(zip("other.txt" to byteArrayOf(1)), "password1".toCharArray(), iterations = 10_000)
        val error = runCatching { Repository.decodeBackup(blob, "password1".toCharArray()) }.exceptionOrNull()
        assertTrue(error is NotABackupException)
    }
}
