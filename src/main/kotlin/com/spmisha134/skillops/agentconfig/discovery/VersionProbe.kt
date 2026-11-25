package com.spmisha134.skillops.agentconfig.discovery

import java.util.concurrent.TimeUnit
import java.nio.file.Files
import java.nio.file.Path
import java.io.File

class VersionProbe(private val timeoutSeconds: Long = 3) {
    fun locate(command: String): Path? {
        val extensions = if (System.getProperty("os.name").startsWith("Windows", true)) {
            (System.getenv("PATHEXT") ?: ".EXE;.CMD;.BAT").split(';')
        } else listOf("")
        return (System.getenv("PATH") ?: "").split(File.pathSeparator).asSequence()
            .filter(String::isNotBlank)
            .flatMap { directory -> extensions.asSequence().map { Path.of(directory).resolve(command + it) } }
            .firstOrNull { Files.isRegularFile(it) && Files.isExecutable(it) }
    }

    fun probe(command: String): Pair<String?, String?> {
        return try {
            val process = ProcessBuilder(command, "--version").redirectErrorStream(true).start()
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                null to "Version check timed out"
            } else if (process.exitValue() == 0) {
                process.inputStream.bufferedReader().readText().trim().lineSequence().firstOrNull() to null
            } else null to "Version command exited with ${process.exitValue()}"
        } catch (_: java.io.IOException) {
            null to null
        }
    }
}
