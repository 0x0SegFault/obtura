package app.obtura.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    private val plain = AppDataJson.encode(AppData(settings = Settings(iso = 200)))

    @Test
    fun roundTrip() {
        val blob = BackupCrypto.encrypt(plain, "correct horse".toCharArray(), iterations = 10_000)
        assertArrayEquals(plain, BackupCrypto.decrypt(blob, "correct horse".toCharArray()))
    }

    @Test
    fun wrongPasswordIsRefused() {
        val blob = BackupCrypto.encrypt(plain, "correct horse".toCharArray(), iterations = 10_000)
        assertTrue(runCatching { BackupCrypto.decrypt(blob, "wrong horse".toCharArray()) }.exceptionOrNull() is WrongPasswordException)
    }

    @Test
    fun otherFilesAreNotBackups() {
        assertTrue(runCatching { BackupCrypto.decrypt("hello".toByteArray(), "x".toCharArray()) }.exceptionOrNull() is NotABackupException)
    }

    @Test
    fun sameDataGivesDifferentFiles() {
        val a = BackupCrypto.encrypt(plain, "pw123456".toCharArray(), iterations = 10_000)
        val b = BackupCrypto.encrypt(plain, "pw123456".toCharArray(), iterations = 10_000)
        assertNotEquals(a.toList(), b.toList())
    }

    @Test
    fun tamperingIsDetected() {
        val blob = BackupCrypto.encrypt(plain, "pw123456".toCharArray(), iterations = 10_000)
        blob[blob.size - 1] = (blob[blob.size - 1].toInt() xor 1).toByte()
        assertTrue(runCatching { BackupCrypto.decrypt(blob, "pw123456".toCharArray()) }.exceptionOrNull() is WrongPasswordException)
    }
}
