package com.landsofjail.assistant.data

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.math.BigDecimal
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.concurrent.locks.ReentrantLock

/** Reject duplicate JSON object keys before JSONObject can silently keep the last value. */
private fun isValidSnapshotJsonWithoutDuplicateKeys(raw: String): Boolean {
    var index = 0

    fun skipWhitespace() {
        while (index < raw.length && raw[index].isWhitespace()) index++
    }

    fun readString(): String? {
        if (index >= raw.length || raw[index] != '"') return null
        index++
        val result = StringBuilder()
        while (index < raw.length) {
            val character = raw[index++]
            when {
                character == '"' -> return result.toString()
                character == '\\' -> {
                    if (index >= raw.length) return null
                    when (val escaped = raw[index++]) {
                        '"', '\\', '/' -> result.append(escaped)
                        'b' -> result.append('\b')
                        'f' -> result.append('\u000c')
                        'n' -> result.append('\n')
                        'r' -> result.append('\r')
                        't' -> result.append('\t')
                        'u' -> {
                            if (index + 4 > raw.length) return null
                            val code = raw.substring(index, index + 4).toIntOrNull(16) ?: return null
                            result.append(code.toChar())
                            index += 4
                        }
                        else -> return null
                    }
                }
                character.code < 0x20 -> return null
                else -> result.append(character)
            }
        }
        return null
    }

    fun parseValue(depth: Int): Boolean {
        if (depth > 64 || index >= raw.length) return false
        skipWhitespace()
        if (index >= raw.length) return false
        return when (raw[index]) {
            '"' -> readString() != null
            '{' -> {
                index++
                skipWhitespace()
                val keys = mutableSetOf<String>()
                if (index < raw.length && raw[index] == '}') {
                    index++
                    true
                } else {
                    while (true) {
                        skipWhitespace()
                        val key = readString() ?: return false
                        if (!keys.add(key)) return false
                        skipWhitespace()
                        if (index >= raw.length || raw[index++] != ':') return false
                        if (!parseValue(depth + 1)) return false
                        skipWhitespace()
                        if (index >= raw.length) return false
                        when (raw[index++]) {
                            '}' -> return true
                            ',' -> Unit
                            else -> return false
                        }
                    }
                    false
                }
            }
            '[' -> {
                index++
                skipWhitespace()
                if (index < raw.length && raw[index] == ']') {
                    index++
                    true
                } else {
                    while (true) {
                        if (!parseValue(depth + 1)) return false
                        skipWhitespace()
                        if (index >= raw.length) return false
                        when (raw[index++]) {
                            ']' -> return true
                            ',' -> Unit
                            else -> return false
                        }
                    }
                    false
                }
            }
            else -> {
                val start = index
                while (index < raw.length && raw[index] !in charArrayOf(',', '}', ']', ' ', '\n', '\r', '\t')) index++
                index > start
            }
        }
    }

    return runCatching {
        skipWhitespace()
        val valid = parseValue(0)
        skipWhitespace()
        valid && index == raw.length
    }.getOrDefault(false)
}

/**
 * Durable, account-pinned immutable cloud snapshot waiting for a safe background handoff.
 *
 * The outbox contains profile data only (never credentials). It is deliberately separate
 * from the small status preferences and uses AtomicFile so a process death cannot expose
 * a half-written JSON document.
 */
internal class CloudProfilePendingSnapshotStore(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis
) {
    data class Snapshot(
        val profileId: String,
        val accountId: String,
        val generation: Long,
        val savedAtMs: Long,
        val payloadJson: String
    )

    private val directory = File(context.noBackupFilesDir, DIRECTORY_NAME).apply {
        if (!exists()) mkdirs()
    }

    private fun baseName(profileId: String, accountId: String): String {
        require(profileId.matches(Regex("^[A-Za-z0-9_-]{8,80}$"))) {
            "Identifiant de profil invalide pour la file cloud."
        }
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
        return "$accountId-$profileId"
    }

    private fun snapshotBaseFile(profileId: String, accountId: String): File =
        File(directory, "${baseName(profileId, accountId)}.json")

    private fun file(profileId: String, accountId: String): AtomicFile =
        AtomicFile(snapshotBaseFile(profileId, accountId))

    private fun hasSnapshotArtifact(profileId: String, accountId: String): Boolean {
        val base = snapshotBaseFile(profileId, accountId)
        return base.exists() || File(base.path + ".bak").exists()
    }

    // Keep the generation counter after acknowledging/deleting a pending snapshot.
    // Otherwise an old in-flight acknowledgement could match a later reused number.
    private fun generationFile(profileId: String, accountId: String): AtomicFile =
        AtomicFile(File(directory, "${baseName(profileId, accountId)}.generation"))

    // Durable acknowledgement ledger closes the crash window before payload deletion.
    private fun acknowledgedFile(profileId: String, accountId: String): AtomicFile =
        AtomicFile(File(directory, "${baseName(profileId, accountId)}.acknowledged"))

    /**
     * Bound the serialized envelope read before decoding/parsing it. The payload is
     * stored as a JSON string, so escaping can expand each input byte up to sixfold.
     * A streaming cap avoids unbounded allocation from an attacker-controlled file size.
     */
    internal fun readBoundedText(input: InputStream, maxBytes: Int): String? {
        require(maxBytes >= 0)
        val output = ByteArrayOutputStream(minOf(maxBytes, 8 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) {
                // A custom/non-blocking stream may report no bulk-read progress.
                // Fall back to one byte so recovery cannot spin forever.
                val single = input.read()
                if (single < 0) break
                if (total >= maxBytes) return null
                output.write(single)
                total++
                continue
            }
            if (count > maxBytes - total) return null
            output.write(buffer, 0, count)
            total += count
        }
        return Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(output.toByteArray()))
            .toString()
    }

    private fun JSONObject.getExactString(name: String): String {
        val value = get(name)
        require(value is String) { "Champ texte invalide : $name" }
        return value
    }

    private fun JSONObject.getExactLong(name: String): Long {
        val value = get(name)
        require(value is Number) { "Champ numérique invalide : $name" }
        return BigDecimal(value.toString()).longValueExact()
    }

    /**
     * Counter sidecars contain only a positive decimal Long. Read at most 20 bytes
     * (one beyond Long.MAX_VALUE's 19 digits) so a corrupt oversized file cannot
     * force an unbounded allocation in the outbox recovery path.
     */
    private fun readCounterFile(atomic: AtomicFile): Long? =
        atomic.openRead().use { input ->
            val bytes = ByteArray(MAX_COUNTER_DIGITS + 1)
            var count = 0
            while (count < bytes.size) {
                val next = input.read()
                if (next == -1) break
                bytes[count++] = next.toByte()
            }
            if (count !in 1..MAX_COUNTER_DIGITS) return@use null
            if (input.read() != -1) return@use null
            val raw = String(bytes, 0, count, Charsets.US_ASCII)
            if (raw.any { it !in '0'..'9' }) return@use null
            raw.toLongOrNull()?.takeIf { it > 0L }
        }

    private fun readGeneration(profileId: String, accountId: String): Long? {
        return try {
            readCounterFile(generationFile(profileId, accountId))
        } catch (_: FileNotFoundException) {
            0L
        } catch (_: Exception) {
            null
        }
    }

    private fun readAcknowledgedGeneration(profileId: String, accountId: String): Long? {
        return try {
            readCounterFile(acknowledgedFile(profileId, accountId))
        } catch (_: FileNotFoundException) {
            0L
        } catch (_: Exception) {
            null
        }
    }

    private fun persistAcknowledgedGeneration(profileId: String, accountId: String, generation: Long): Boolean {
        val atomic = acknowledgedFile(profileId, accountId)
        var stream: java.io.FileOutputStream? = null
        return try {
            stream = atomic.startWrite()
            stream.write(generation.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
            true
        } catch (_: IOException) {
            stream?.let(atomic::failWrite)
            false
        }
    }

    private fun persistGeneration(profileId: String, accountId: String, generation: Long): Boolean {
        val atomic = generationFile(profileId, accountId)
        var stream: java.io.FileOutputStream? = null
        return try {
            stream = atomic.startWrite()
            stream.write(generation.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
            true
        } catch (_: IOException) {
            stream?.let(atomic::failWrite)
            false
        }
    }

    /**
     * Allocate the next generation from the durable outbox itself. This survives process
     * recreation; an in-memory counter reset must never make a new snapshot look older.
     */
    fun writeNext(profileId: String, accountId: String, payloadJson: String): Snapshot? =
        withStoreLock(profileId, accountId) {
        val persisted = readGeneration(profileId, accountId) ?: return null
        val acknowledged = readAcknowledgedGeneration(profileId, accountId) ?: return null
        val existing = read(profileId, accountId)
        if (hasSnapshotArtifact(profileId, accountId) && existing == null) return null
        val pending = existing?.generation ?: 0L
        val previous = maxOf(persisted, acknowledged, pending)
        val next = try { Math.addExact(previous, 1L) } catch (_: ArithmeticException) { return null }
        return if (write(profileId, accountId, next, payloadJson)) read(profileId, accountId) else null
    }

    fun write(profileId: String, accountId: String, generation: Long, payloadJson: String): Boolean =
        withStoreLock(profileId, accountId) {
        require(generation > 0L) { "Génération de snapshot invalide." }
        require(payloadJson.toByteArray(Charsets.UTF_8).size in 1..MAX_PAYLOAD_BYTES) {
            "Snapshot cloud hors limite."
        }
        require(isValidSnapshotJsonWithoutDuplicateKeys(payloadJson) && runCatching { JSONObject(payloadJson) }.isSuccess) {
            "Le snapshot cloud doit être un objet JSON valide sans clés dupliquées."
        }
        // Reject stale or duplicate generations, including callers that survived a
        // process restart with a reset in-memory counter.
        val persistedGeneration = readGeneration(profileId, accountId) ?: return false
        val acknowledgedGeneration = readAcknowledgedGeneration(profileId, accountId) ?: return false
        val existing = read(profileId, accountId)
        if (hasSnapshotArtifact(profileId, accountId) && existing == null) return false
        val currentGeneration = maxOf(persistedGeneration, acknowledgedGeneration, existing?.generation ?: 0L)
        if (generation <= currentGeneration) return false
        // Advance the durable counter first. A failed payload write may skip a number,
        // but can never permit reuse of a generation after process death.
        if (!persistGeneration(profileId, accountId, generation)) return false
        val snapshot = JSONObject()
            .put("profileId", profileId)
            .put("accountId", accountId)
            .put("generation", generation)
            .put("savedAtMs", clock().coerceAtLeast(0L))
            .put("payloadJson", payloadJson)
            .toString()
        val atomic = file(profileId, accountId)
        var stream: java.io.FileOutputStream? = null
        return try {
            stream = atomic.startWrite()
            stream.write(snapshot.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
            true
        } catch (_: IOException) {
            stream?.let(atomic::failWrite)
            false
        }
    }

    fun read(profileId: String, accountId: String): Snapshot? =
        withStoreLock(profileId, accountId) {
        val atomic = file(profileId, accountId)
        return try {
            val raw = atomic.openRead().use { input -> readBoundedText(input, MAX_SNAPSHOT_FILE_BYTES) } ?: return null
            require(isValidSnapshotJsonWithoutDuplicateKeys(raw)) { "Le snapshot cloud est mal formé ou contient des clés JSON dupliquées." }
            val json = JSONObject(raw)
            val snapshot = Snapshot(
                profileId = json.getExactString("profileId"),
                accountId = json.getExactString("accountId"),
                generation = json.getExactLong("generation"),
                savedAtMs = json.getExactLong("savedAtMs"),
                payloadJson = json.getExactString("payloadJson")
            )
            // Validate the envelope before any cleanup decision. A tampered file must
            // never be deleted merely because its forged generation is below the ack ledger.
            val valid = snapshot.profileId == profileId &&
                snapshot.accountId == accountId &&
                isValidSupabaseUserId(snapshot.accountId) &&
                snapshot.generation > 0L &&
                snapshot.savedAtMs >= 0L &&
                snapshot.payloadJson.toByteArray(Charsets.UTF_8).size in 1..MAX_PAYLOAD_BYTES &&
                isValidSnapshotJsonWithoutDuplicateKeys(snapshot.payloadJson) &&
                runCatching { JSONObject(snapshot.payloadJson) }.isSuccess
            if (!valid) return null

            val acknowledged = readAcknowledgedGeneration(profileId, accountId) ?: return null
            if (snapshot.generation <= acknowledged) {
                // Ack is committed before deletion; finish cleanup after a process death.
                runCatching { atomic.delete() }
                return null
            }
            snapshot
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Persist remote acknowledgement before deleting the payload. If the process dies
     * between these operations, read() will finish cleanup without replaying the payload.
     */
    fun acknowledgeIfGeneration(profileId: String, accountId: String, generation: Long): Boolean =
        withStoreLock(profileId, accountId) {
        if (generation <= 0L) return false
        val current = read(profileId, accountId) ?: return false
        if (current.generation != generation) return false
        val acknowledged = readAcknowledgedGeneration(profileId, accountId) ?: return false
        if (generation <= acknowledged) return false
        if (!persistAcknowledgedGeneration(profileId, accountId, generation)) return false
        return try {
            file(profileId, accountId).delete()
            true
        } catch (_: RuntimeException) {
            // Durable ledger prevents replay even if physical cleanup must be retried.
            false
        }
    }

    /** Compatibility alias: clearing is an acknowledgement, never a bare deletion. */
    fun clearIfGeneration(profileId: String, accountId: String, generation: Long): Boolean =
        acknowledgeIfGeneration(profileId, accountId, generation)

    private fun lockFor(profileId: String, accountId: String): ReentrantLock {
        val key = "${directory.absolutePath}/${baseName(profileId, accountId)}"
        return synchronized(processLocks) { processLocks.getOrPut(key) { ReentrantLock(true) } }
    }

    /** Serialize local callers and coordinate other processes using an OS file lock. */
    private inline fun <T> withStoreLock(
        profileId: String,
        accountId: String,
        block: () -> T
    ): T {
        val processLock = lockFor(profileId, accountId)
        processLock.lock()
        try {
            // Nested store calls reuse the outer file lock; FileChannel.lock() is not re-entered.
            if (processLock.holdCount > 1) return block()
            val lockFile = File(directory, "${baseName(profileId, accountId)}.lock")
            FileChannel.open(
                lockFile.toPath(),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
            ).use { channel ->
                channel.lock().use { return block() }
            }
        } finally {
            processLock.unlock()
        }
    }

    companion object {
        // Fair, shared in-process locks avoid overlapping JVM FileLock attempts.
        private val processLocks = mutableMapOf<String, ReentrantLock>()
        private const val DIRECTORY_NAME = "cloud_profile_outbox_v1"
        private const val MAX_COUNTER_DIGITS = 19
        const val MAX_PAYLOAD_BYTES = 750_000
        // Worst-case JSON string escaping is six output bytes per payload byte.
        private const val MAX_SNAPSHOT_FILE_BYTES = MAX_PAYLOAD_BYTES * 6 + 4_096
    }
}
