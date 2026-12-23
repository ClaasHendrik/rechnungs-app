package de.chc.rechnung.domain.backup

import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * One piece of a backup (the database, a photo, a PDF), read as a stream when it is needed. Backups used to be built in
 * memory; about 100 receipt photos were enough to crash that (C7, 23.12.2026), so files now stay on disk.
 */
abstract class BackupBlob {
    abstract val size: Long
    abstract fun open(): InputStream
    /** Everything at once: only for small pieces and tests. */
    fun bytes(): ByteArray = open().use { it.readBytes() }
}

class MemoryBlob(private val data: ByteArray) : BackupBlob() {
    override val size: Long get() = data.size.toLong()
    override fun open(): InputStream = ByteArrayInputStream(data)
}

class FileBlob(val file: File) : BackupBlob() {
    override val size: Long get() = file.length()
    override fun open(): InputStream = file.inputStream().buffered()
}

internal fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

/** Copies in small chunks; [each] sees every chunk (hash, size limit). */
internal inline fun InputStream.forEachChunk(each: (ByteArray, Int) -> Unit) {
    val chunk = ByteArray(64 * 1024)
    while (true) {
        val n = read(chunk)
        if (n < 0) break
        if (n > 0) each(chunk, n)
    }
}

internal fun InputStream.sha256Hex(): String {
    val md = MessageDigest.getInstance("SHA-256")
    forEachChunk { b, n -> md.update(b, 0, n) }
    return md.digest().hex()
}

fun sha256Of(file: File): String = file.inputStream().use { it.sha256Hex() }
