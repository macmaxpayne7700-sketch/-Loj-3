package com.landsofjail.assistant.data

import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Serializes durable player-data writes with backup export/import.
 * Generation counters prevent an older queued autosave from writing after a newer state.
 */
object BackupStorageCoordinator {
    private val lock = ReentrantLock()
    private val profileGeneration = AtomicLong(0L)
    private val routineGeneration = AtomicLong(0L)

    fun <T> withExclusive(action: () -> T): T = lock.withLock(action)

    fun nextProfileGeneration(): Long = profileGeneration.incrementAndGet()
    fun nextRoutineGeneration(): Long = routineGeneration.incrementAndGet()

    fun isLatestProfileGeneration(generation: Long): Boolean =
        profileGeneration.get() == generation

    fun isLatestRoutineGeneration(generation: Long): Boolean =
        routineGeneration.get() == generation

    /** Invalidate queued writes before an import obtains the exclusive storage lock. */
    fun invalidatePendingAutosaves() {
        profileGeneration.incrementAndGet()
        routineGeneration.incrementAndGet()
    }
}
