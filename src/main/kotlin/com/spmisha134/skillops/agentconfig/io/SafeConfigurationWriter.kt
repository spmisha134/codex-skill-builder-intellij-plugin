package com.spmisha134.skillops.agentconfig.io

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.FileAttribute
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.time.Instant
import java.util.Properties
import java.util.UUID
import java.security.MessageDigest

data class RevertibleConfigurationOperation(val id: String, val targets: List<Path>, val appliedAt: Instant)

class SafeConfigurationWriter(private val backupRoot: Path) {
    fun write(target: Path, content: String, operationId: String = UUID.randomUUID().toString()) {
        require(!Files.isSymbolicLink(target)) { "SkillOps will not replace a symbolic-link configuration file." }
        Files.createDirectories(target.parent)
        val backupAttributes = prepareBackupDirectory()
        val originalBytes = if (Files.exists(target)) Files.readAllBytes(target) else null
        val backup = originalBytes?.let { bytes ->
            val safeName = target.fileName.toString().replace(Regex("[^A-Za-z0-9._-]"), "_")
            val file = Files.createTempFile(backupRoot, "original-", "-$safeName.bak", backupAttributes)
            try {
                Files.write(file, bytes)
            } catch (error: Exception) {
                runCatching { Files.deleteIfExists(file) }.onFailure(error::addSuppressed)
                throw error
            }
        }
        val temporary = Files.createTempFile(target.parent, ".skillops-", ".tmp")
        val manifestTarget = manifestPath(UUID.randomUUID().toString())
        var manifestTemporary: Path? = null
        var targetReplaced = false
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8)
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
            targetReplaced = true
            val manifest = Properties().apply {
                setProperty("target", target.toAbsolutePath().normalize().toString())
                setProperty("backup", backup?.toString().orEmpty())
                setProperty("before", originalBytes?.let(::fingerprint) ?: MISSING)
                setProperty("after", fingerprint(Files.readAllBytes(target)))
                setProperty("created", Instant.now().toEpochMilli().toString())
                setProperty("operation", operationId)
            }
            manifestTemporary = Files.createTempFile(backupRoot, ".change-", ".tmp", backupAttributes)
            Files.newOutputStream(manifestTemporary).use { manifest.store(it, "SkillOps managed configuration change") }
            try {
                Files.move(manifestTemporary, manifestTarget, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(manifestTemporary, manifestTarget)
            }
        } catch (error: Exception) {
            if (targetReplaced) runCatching { restore(target, originalBytes) }.onFailure(error::addSuppressed)
            throw error
        } finally {
            Files.deleteIfExists(temporary)
            manifestTemporary?.let(Files::deleteIfExists)
        }
    }

    private fun prepareBackupDirectory(): FileAttribute<*> {
        val root = backupRoot.toAbsolutePath().normalize()
        val parent = Files.createDirectories(root.parent)
        val store = Files.getFileStore(parent)
        if (store.supportsFileAttributeView(PosixFileAttributeView::class.java)) {
            val directoryPermissions = PosixFilePermissions.fromString("rwx------")
            Files.createDirectories(root, PosixFilePermissions.asFileAttribute(directoryPermissions))
            require(Files.isDirectory(root, NOFOLLOW_LINKS)) { "The SkillOps backup path must be a directory." }
            Files.getFileAttributeView(root, PosixFileAttributeView::class.java, NOFOLLOW_LINKS)
                .setPermissions(directoryPermissions)
            return PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
        }

        require(store.supportsFileAttributeView(AclFileAttributeView::class.java)) {
            "The SkillOps backup location cannot enforce private access."
        }
        val user = root.fileSystem.userPrincipalLookupService.lookupPrincipalByName(System.getProperty("user.name"))
        val ownerAccess = AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(user)
            .setPermissions(AclEntryPermission.values().toSet()).build()
        val attributes = object : FileAttribute<List<AclEntry>> {
            override fun name() = "acl:acl"
            override fun value() = listOf(ownerAccess)
        }
        Files.createDirectories(root, attributes)
        require(Files.isDirectory(root, NOFOLLOW_LINKS)) { "The SkillOps backup path must be a directory." }
        Files.getFileAttributeView(root, AclFileAttributeView::class.java, NOFOLLOW_LINKS).acl = attributes.value()
        return attributes
    }

    fun restore(target: Path, original: ByteArray?) {
        if (original == null) {
            Files.deleteIfExists(target)
            return
        }
        val temporary = Files.createTempFile(target.parent, ".skillops-rollback-", ".tmp")
        try {
            Files.write(temporary, original)
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    fun revertibleOperations(): List<RevertibleConfigurationOperation> {
        if (!Files.isDirectory(backupRoot)) return emptyList()
        val manifests = Files.list(backupRoot).use { files ->
            files.iterator().asSequence().filter { it.fileName.toString().startsWith("change-") && it.fileName.toString().endsWith(".properties") }
                .mapNotNull { path ->
                    runCatching {
                        val properties = Properties().apply { Files.newInputStream(path).use { load(it) } }
                        val target = Path.of(properties.getProperty("target"))
                        if (NativeFingerprint.read(target) != properties.getProperty("after")) return@runCatching null
                        Triple(properties.getProperty("operation"), target, Instant.ofEpochMilli(properties.getProperty("created").toLong()))
                    }.getOrNull()
                }.toList()
        }
        return manifests.groupBy { it.first }.mapNotNull { (id, records) ->
            val allForOperation = allOperationManifests(id)
            if (allForOperation.size != records.size) null
            else RevertibleConfigurationOperation(id, records.map { it.second }, records.maxOf { it.third })
        }.sortedByDescending { it.appliedAt }
    }

    fun revert(operation: RevertibleConfigurationOperation) {
        val records = allOperationManifests(operation.id)
        require(records.isNotEmpty()) { "The SkillOps change is no longer available to revert." }
        val originals = records.map { (_, properties) ->
            val target = Path.of(properties.getProperty("target"))
            require(NativeFingerprint.read(target) == properties.getProperty("after")) {
                "${target.fileName} changed since SkillOps updated it. Open the source and resolve it manually."
            }
            target to properties.getProperty("backup").takeIf(String::isNotBlank)?.let(Path::of)?.let(Files::readAllBytes)
        }
        val snapshots = originals.associate { (target, _) -> target to if (Files.exists(target)) Files.readAllBytes(target) else null }
        val restored = mutableListOf<Path>()
        try {
            originals.asReversed().forEach { (target, bytes) -> restore(target, bytes); restored.add(target) }
        } catch (error: Exception) {
            restored.asReversed().forEach { target -> runCatching { restore(target, snapshots[target]) }.onFailure(error::addSuppressed) }
            throw error
        }
        records.forEach { (manifestPath, _) -> Files.deleteIfExists(manifestPath) }
    }

    private fun allOperationManifests(operationId: String): List<Pair<Path, Properties>> {
        if (!Files.isDirectory(backupRoot)) return emptyList()
        return Files.list(backupRoot).use { files ->
            files.iterator().asSequence().filter { it.fileName.toString().startsWith("change-") && it.fileName.toString().endsWith(".properties") }
                .mapNotNull { path -> runCatching {
                    val properties = Properties().apply { Files.newInputStream(path).use { load(it) } }
                    (path to properties).takeIf { properties.getProperty("operation") == operationId }
                }.getOrNull() }.toList()
        }
    }

    private fun manifestPath(id: String): Path = backupRoot.resolve("change-$id.properties")

    private fun fingerprint(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    private object NativeFingerprint {
        fun read(path: Path): String {
            require(!Files.isSymbolicLink(path)) { "SkillOps will not revert a symbolic-link configuration file." }
            return if (Files.exists(path)) MessageDigest.getInstance("SHA-256")
            .digest(Files.readAllBytes(path)).joinToString("") { "%02x".format(it) } else MISSING
        }
    }

    private companion object { const val MISSING = "<missing>" }
}
