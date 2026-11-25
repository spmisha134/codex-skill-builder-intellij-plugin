package com.spmisha134.skillops.agentconfig.io

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions

class SafeConfigurationWriterTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `backs up and restores original configuration with private backup permissions`() {
        val root = temporaryFolder.root.toPath()
        assumeTrue(Files.getFileStore(root).supportsFileAttributeView(PosixFileAttributeView::class.java))
        val backupRoot = Files.createDirectory(root.resolve("backups"))
        Files.setPosixFilePermissions(backupRoot, PosixFilePermissions.fromString("rwxr-xr-x"))
        val target = Files.createFile(root.resolve("settings.json"),
            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        Files.writeString(target, "original configuration\n")
        val writer = SafeConfigurationWriter(backupRoot)

        writer.write(target, "updated configuration\n")

        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(backupRoot)))
        val files = Files.list(backupRoot).use { it.toList() }
        val backup = files.single { it.fileName.toString().endsWith(".bak") }
        val manifest = files.single { it.fileName.toString().endsWith(".properties") }
        for (file in listOf(backup, manifest)) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        }
        assertEquals("original configuration\n", Files.readString(backup))
        assertEquals("updated configuration\n", Files.readString(target))

        writer.revert(writer.revertibleOperations().single())

        assertEquals("original configuration\n", Files.readString(target))
        assertEquals(emptyList<RevertibleConfigurationOperation>(), writer.revertibleOperations())
    }
}
