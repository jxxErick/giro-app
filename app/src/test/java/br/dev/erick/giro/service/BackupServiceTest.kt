package br.dev.erick.giro.service

import br.dev.erick.giro.exception.BackupException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.Properties

class BackupServiceTest {

    @Test
    fun `only known entries and flat photo names are accepted`() {
        assertEquals("giro.db", BackupService.targetOf("giro.db"))
        assertEquals("manifest.properties", BackupService.targetOf("manifest.properties"))
        assertEquals("photos/bike-1.jpg", BackupService.targetOf("photos/bike-1.jpg"))

        // Zip slip and anything we never write
        assertNull(BackupService.targetOf("../giro.db"))
        assertNull(BackupService.targetOf("photos/../../shared_prefs/x.xml"))
        assertNull(BackupService.targetOf("photos/sub/bike.jpg"))
        assertNull(BackupService.targetOf("photos/.."))
        assertNull(BackupService.targetOf("photos/"))
        assertNull(BackupService.targetOf("/data/data/x"))
        assertNull(BackupService.targetOf("giro.db-wal"))
    }

    @Test
    fun `manifest from this version passes the check`() {
        BackupService.check(BackupService.manifest(BackupService.DB_VERSION, "1.0.0", 0))
    }

    @Test
    fun `newer database and unknown formats are refused`() {
        val newer = BackupService.manifest(BackupService.DB_VERSION + 1, "2.0.0", 0)
        val error = assertThrows(BackupException::class.java) { BackupService.check(newer) }
        assertEquals("Este backup é de uma versão mais nova do Giro. Atualize o app antes.", error.message)

        assertThrows(BackupException::class.java) { BackupService.check(Properties()) }
        val noDb = BackupService.manifest(1, "1.0.0", 0).apply { remove("db_version") }
        assertThrows(BackupException::class.java) { BackupService.check(noDb) }
    }

    @Test
    fun `backup file name carries the day`() {
        assertEquals("giro-backup-2026-12-13.zip", BackupService.fileName(1_797_202_978_000L))
    }
}
