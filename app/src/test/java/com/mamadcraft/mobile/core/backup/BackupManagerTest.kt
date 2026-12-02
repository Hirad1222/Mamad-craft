package com.mamadcraft.mobile.core.backup

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupManagerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var backupsRoot: File
    private lateinit var serverDir: File
    private lateinit var manager: BackupManager

    @org.junit.Before
    fun setUp() {
        backupsRoot = temp.newFolder("backups")
        serverDir = temp.newFolder("server")
        manager = BackupManager(backupsRoot)
    }

    @Test
    fun `creates and lists a backup`() {
        File(serverDir, "server.properties").writeText("motd=Mamad\n")
        File(serverDir, "world").mkdirs()
        File(serverDir, "world/level.dat").writeBytes(byteArrayOf(1, 2, 3))
        File(serverDir, "world/region").mkdirs()
        File(serverDir, "world/region/r.0.0.mca").writeBytes(ByteArray(2048))

        val entry = manager.createBackup(serverDir, "srv1", listOf("world", "server.properties"), label = "before update")
        assertTrue(entry.fileName.startsWith("before-update"))
        assertTrue(entry.sizeBytes > 0)

        val listed = manager.listBackups("srv1")
        assertEquals(1, listed.size)
        assertEquals(entry.fileName, listed[0].fileName)
    }

    @Test
    fun `restore reproduces files byte for byte`() {
        File(serverDir, "server.properties").writeText("max-players=42\n")
        File(serverDir, "world").mkdirs()
        val level = File(serverDir, "world/level.dat")
        level.writeBytes(ByteArray(4096) { (it % 251).toByte() })

        val entry = manager.createBackup(serverDir, "srv1", listOf("world", "server.properties"))
        val checksum = BackupManager.sha256(level)

        level.delete()
        File(serverDir, "server.properties").writeText("max-players=1\n")

        manager.restore(File(entry.absolutePath), serverDir)
        assertEquals(checksum, BackupManager.sha256(level))
        assertEquals("max-players=42\n", File(serverDir, "server.properties").readText())
    }

    @Test
    fun `zip slip entries are rejected`() {
        // Craft an archive with a traversal entry.
        val malicious = temp.newFile("evil.zip")
        ZipOutputStream(malicious.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("../outside.txt"))
            zip.write("bad".toByteArray())
            zip.closeEntry()
        }
        try {
            manager.restore(malicious, serverDir)
            fail("Expected SecurityException for zip-slip entry")
        } catch (expected: SecurityException) {
            assertFalse(File(temp.root, "outside.txt").exists())
        }
    }

    @Test
    fun `deleting backups removes the file`() {
        File(serverDir, "server.properties").writeText("pvp=true\n")
        val entry = manager.createBackup(serverDir, "srv1", listOf("server.properties"))
        assertTrue(manager.delete(File(entry.absolutePath)))
        assertTrue(manager.listBackups("srv1").isEmpty())
    }
}
