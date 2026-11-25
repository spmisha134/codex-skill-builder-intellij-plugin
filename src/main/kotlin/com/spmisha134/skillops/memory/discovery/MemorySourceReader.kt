package com.spmisha134.skillops.memory.discovery

import java.nio.charset.StandardCharsets
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

class MemorySourceReader(private val maximumBytes: Long = 2L * 1024 * 1024) {
    fun read(path: Path, root: Path): String {
        require(!Files.isSymbolicLink(root)) { "Symbolic-link memory roots are not followed." }
        val realRoot = root.toRealPath()
        val realPath = path.toRealPath()
        require(realPath.startsWith(realRoot)) { "Memory source escapes its recognized root." }
        require(!Files.isSymbolicLink(path)) { "Symbolic-link memory sources are not followed." }
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { "Memory source is not a regular file." }
        require(Files.size(realPath) <= maximumBytes) { "Memory source is larger than 2 MiB." }
        val bytes = Files.readAllBytes(realPath)
        require(bytes.size <= maximumBytes) { "Memory source is larger than 2 MiB." }
        require(bytes.none { it == 0.toByte() }) { "Binary memory sources are not supported." }
        return StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }
}
