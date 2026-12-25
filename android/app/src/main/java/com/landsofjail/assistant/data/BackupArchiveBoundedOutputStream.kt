package com.landsofjail.assistant.data

import java.io.FilterOutputStream
import java.io.OutputStream

/**
 * Enforces an archive-entry byte limit while data is being produced.
 *
 * The limit is checked before forwarding each write, so a rejected write never
 * partially reaches the destination stream.
 */
internal class BackupArchiveBoundedOutputStream(
    output: OutputStream,
    private val maxBytes: Long
) : FilterOutputStream(output) {
    var bytesWritten: Long = 0
        private set

    init {
        require(maxBytes >= 0) { "La limite de taille doit être positive ou nulle." }
    }

    override fun write(value: Int) {
        ensureCapacity(1)
        out.write(value)
        bytesWritten += 1
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        if (offset < 0 || length < 0 || length > buffer.size - offset) {
            throw IndexOutOfBoundsException("Plage d'écriture invalide.")
        }
        ensureCapacity(length.toLong())
        out.write(buffer, offset, length)
        bytesWritten += length
    }

    private fun ensureCapacity(length: Long) {
        if (length > maxBytes - bytesWritten) {
            throw BackupArchiveSizeLimitException(maxBytes)
        }
    }
}

internal class BackupArchiveSizeLimitException(maxBytes: Long) :
    java.io.IOException("Les données de sauvegarde dépassent la limite de $maxBytes octets.")
