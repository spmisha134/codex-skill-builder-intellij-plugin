package com.spmisha134.skillops.agentconfig.io

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

object NativeFileFingerprint {
    const val MISSING = "<missing>"

    fun read(path: Path): String {
        require(!Files.isSymbolicLink(path)) { "SkillOps will not manage a symbolic-link configuration file." }
        if (!Files.exists(path)) return MISSING
        return ofBytes(Files.readAllBytes(path))
    }

    fun ofBytes(bytes: ByteArray?): String {
        if (bytes == null) return MISSING
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
