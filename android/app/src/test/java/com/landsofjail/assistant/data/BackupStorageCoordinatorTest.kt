package com.landsofjail.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class BackupStorageCoordinatorTest {
    @Test
    fun newerProfileGenerationInvalidatesOlderQueuedSave() {
        val older = BackupStorageCoordinator.nextProfileGeneration()
        val newer = BackupStorageCoordinator.nextProfileGeneration()

        assertFalse(BackupStorageCoordinator.isLatestProfileGeneration(older))
        assertTrue(BackupStorageCoordinator.isLatestProfileGeneration(newer))
    }

    @Test
    fun importInvalidatesPendingProfileAndRoutineSaves() {
        val profile = BackupStorageCoordinator.nextProfileGeneration()
        val routine = BackupStorageCoordinator.nextRoutineGeneration()

        BackupStorageCoordinator.invalidatePendingAutosaves()

        assertFalse(BackupStorageCoordinator.isLatestProfileGeneration(profile))
        assertFalse(BackupStorageCoordinator.isLatestRoutineGeneration(routine))
    }

    @Test
    fun autosaveGenerationCannotBeAllocatedWhileImportHoldsStorageLock() {
        val attempting = CountDownLatch(1)
        val completed = CountDownLatch(1)
        var generated = 0L
        var worker: Thread? = null

        BackupStorageCoordinator.withExclusive {
            worker = thread(start = true) {
                attempting.countDown()
                generated = BackupStorageCoordinator.nextProfileGeneration()
                completed.countDown()
            }
            assertTrue(attempting.await(3, TimeUnit.SECONDS))
            // The generation request must wait until the import releases the shared lock.
            assertFalse(completed.await(100, TimeUnit.MILLISECONDS))
            BackupStorageCoordinator.invalidatePendingAutosaves()
        }

        assertTrue(completed.await(3, TimeUnit.SECONDS))
        worker?.join(3000)
        assertTrue(BackupStorageCoordinator.isLatestProfileGeneration(generated))
    }

    @Test
    fun autosaveInvalidationWaitsForExclusiveStorageLock() {
        val attempting = CountDownLatch(1)
        val completed = CountDownLatch(1)
        var worker: Thread? = null

        BackupStorageCoordinator.withExclusive {
            worker = thread(start = true) {
                attempting.countDown()
                BackupStorageCoordinator.invalidatePendingAutosaves()
                completed.countDown()
            }
            assertTrue(attempting.await(3, TimeUnit.SECONDS))
            // Invalidation must not race a generation allocated under this lock.
            assertFalse(completed.await(100, TimeUnit.MILLISECONDS))
        }

        assertTrue(completed.await(3, TimeUnit.SECONDS))
        worker?.join(3000)
        assertFalse(worker?.isAlive ?: true)
    }

    @Test
    fun exclusiveStorageOperationsAreSerialized() {
        val firstEntered = CountDownLatch(1)
        val secondAttempting = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val order = Collections.synchronizedList(mutableListOf<Int>())

        val first = thread(start = true) {
            BackupStorageCoordinator.withExclusive {
                order.add(1)
                firstEntered.countDown()
                check(releaseFirst.await(3, TimeUnit.SECONDS))
            }
        }

        assertTrue(firstEntered.await(3, TimeUnit.SECONDS))
        val second = thread(start = true) {
            secondAttempting.countDown()
            BackupStorageCoordinator.withExclusive { order.add(2) }
        }

        assertTrue(secondAttempting.await(3, TimeUnit.SECONDS))
        releaseFirst.countDown()
        first.join(3000)
        second.join(3000)

        assertFalse(first.isAlive)
        assertFalse(second.isAlive)
        assertEquals(listOf(1, 2), order.toList())
    }
}
