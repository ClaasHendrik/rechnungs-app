package de.chc.rechnung.domain.backup

import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encryption for large backups („RAPPBAK2“, 0.9.54). One AES-GCM call over a whole file needs the whole file in memory
 * (Android's implementation collects everything until the end), so the file is cut into segments, each encrypted and
 * authenticated on its own. The usual construction for this (STREAM, as in Tink and age):
 *
 * header: magic "RAPPBAK2" | iterations (int) | salt (16) | nonce prefix (7) | segment size (int)
 * then per segment: ciphertext + tag (16), every segment but the last holds exactly „segment size“ plain bytes.
 * nonce of segment i: prefix (7) | i (int) | 1 for the last segment, else 0. The header is authenticated with every segment.
 *
 * A changed, moved, missing or cut-off segment is noticed, and nothing unchecked is ever passed on. Salt, and with it the
 * key, is new for every file, so no nonce is used twice with one key.
 */
internal object SegmentedCipher {
    val MAGIC = "RAPPBAK2".toByteArray(Charsets.US_ASCII)
    const val SEGMENT = 1024 * 1024
    private const val SALT_LEN = 16
    private const val PREFIX_LEN = 7
    private const val TAG_LEN = 16
    private const val HEADER_LEN = 8 + 4 + SALT_LEN + PREFIX_LEN + 4

    private fun nonce(prefix: ByteArray, index: Int, last: Boolean): GCMParameterSpec =
        GCMParameterSpec(128, ByteBuffer.allocate(12).put(prefix).putInt(index).put(if (last) 1.toByte() else 0.toByte()).array())

    private fun run(mode: Int, key: SecretKeySpec, header: ByteArray, prefix: ByteArray, index: Int, last: Boolean, data: ByteArray, len: Int): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(mode, key, nonce(prefix, index, last))
        c.updateAAD(header)
        return c.doFinal(data, 0, len)
    }

    /** Everything written to the result is encrypted into [out]. [close][OutputStream.close] writes the last segment: without it the file is invalid. */
    fun encrypting(out: OutputStream, password: String, segment: Int = SEGMENT): OutputStream {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val prefix = ByteArray(PREFIX_LEN).also { random.nextBytes(it) }
        val header = ByteBuffer.allocate(HEADER_LEN).put(MAGIC).putInt(BackupArchive.ITERATIONS).put(salt).put(prefix).putInt(segment).array()
        val key = BackupArchive.deriveKey(password, salt, BackupArchive.ITERATIONS)
        out.write(header)
        return object : OutputStream() {
            private val buf = ByteArray(segment)
            private var used = 0
            private var index = 0
            private var closed = false

            private fun flushSegment(last: Boolean) {
                out.write(run(Cipher.ENCRYPT_MODE, key, header, prefix, index, last, buf, used))
                index = Math.incrementExact(index)
                used = 0
            }

            override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

            override fun write(b: ByteArray, off: Int, len: Int) {
                var from = off
                var left = len
                while (left > 0) {
                    // A full buffer is only written once more data comes: the last segment must be marked as such.
                    if (used == segment) flushSegment(last = false)
                    val n = minOf(left, segment - used)
                    System.arraycopy(b, from, buf, used, n)
                    used += n; from += n; left -= n
                }
            }

            override fun flush() = out.flush()

            override fun close() {
                if (closed) return
                closed = true
                out.use { flushSegment(last = true) }
            }
        }
    }

    /** The plain content of [source], checked segment by segment. The caller must read to the end to notice a cut-off file. */
    fun decrypting(source: InputStream, password: String): InputStream {
        val header = ByteArray(HEADER_LEN)
        if (source.readFully(header) != HEADER_LEN || !header.copyOf(MAGIC.size).contentEquals(MAGIC)) throw damaged()
        val h = ByteBuffer.wrap(header, MAGIC.size, HEADER_LEN - MAGIC.size)
        val iterations = h.int
        val salt = ByteArray(SALT_LEN).also { h.get(it) }
        val prefix = ByteArray(PREFIX_LEN).also { h.get(it) }
        val segment = h.int
        // A crafted header must not cost minutes or gigabytes.
        if (iterations !in 10_000..2_000_000 || segment !in 16..(16 * 1024 * 1024)) throw damaged()
        val key = BackupArchive.deriveKey(password, salt, iterations)
        return object : InputStream() {
            private var current = ByteArray(segment + TAG_LEN)
            private var next = ByteArray(segment + TAG_LEN)
            private var nextLen = source.readFully(next)
            private var plain = ByteArray(0)
            private var pos = 0
            private var index = 0
            private var done = false

            /** One segment ahead, so the last one is known as the last. */
            private fun advance(): Boolean {
                if (done) return false
                val len = nextLen
                val swap = current; current = next; next = swap
                nextLen = if (len == current.size) source.readFully(next) else 0
                val last = nextLen == 0
                if (len < TAG_LEN) throw damaged()
                plain = try {
                    run(Cipher.DECRYPT_MODE, key, header, prefix, index, last, current, len)
                } catch (e: AEADBadTagException) {
                    // The first segment fails for a wrong password; once one was fine, the password is right.
                    if (index == 0) throw BackupArchive.WrongPasswordException() else throw damaged()
                }
                index = Math.incrementExact(index)
                pos = 0
                done = last
                return true
            }

            override fun read(): Int {
                val one = ByteArray(1)
                return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                while (pos == plain.size) if (!advance()) return -1
                val n = minOf(len, plain.size - pos)
                System.arraycopy(plain, pos, b, off, n)
                pos += n
                return n
            }

            override fun close() = source.close()
        }
    }

    private fun damaged() = BackupArchive.InvalidBackupException("Die Sicherung ist beschädigt oder unvollständig.")

    private fun InputStream.readFully(into: ByteArray): Int {
        var have = 0
        while (have < into.size) {
            val n = read(into, have, into.size - have)
            if (n < 0) break
            have += n
        }
        return have
    }
}
