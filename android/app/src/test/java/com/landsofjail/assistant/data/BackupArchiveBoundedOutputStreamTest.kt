package com.landsofjail.assistant.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream

class BackupArchiveBoundedOutputStreamTest {
    @Test
    fun acceptsWritesUpToExactLimitAcrossBothWriteOverloads() {
        val destination = ByteArrayOutputStream()
        val output = BackupArchiveBoundedOutputStream(destination, 5)

        output.write(0x41)
        output.write(byteArrayOf(0x42, 0x43, 0x44, 0x45), 1, 3)

        assertEquals(4L, output.bytesWritten)
        output.write(0x46)
        assertEquals(5L, output.bytesWritten)
        assertArrayEquals(byteArrayOf(0x41, 0x43, 0x44, 0x45, 0x46), destination.toByteArray())
    }

    @Test
    fun rejectsSingleByteBeyondLimitWithoutForwardingIt() {
        val destination = ByteArrayOutputStream()
        val output = BackupArchiveBoundedOutputStream(destination, 1)
        output.write(0x41)

        assertThrows(BackupArchiveSizeLimitException::class.java) {
            output.write(0x42)
        }

        assertEquals(1L, output.bytesWritten)
        assertArrayEquals(byteArrayOf(0x41), destination.toByteArray())
    }

    @Test
    fun rejectsWholeArrayWriteBeforeAnyPartReachesDestination() {
        val destination = ByteArrayOutputStream()
        val output = BackupArchiveBoundedOutputStream(destination, 3)
        output.write(byteArrayOf(1, 2))

        assertThrows(BackupArchiveSizeLimitException::class.java) {
            output.write(byteArrayOf(3, 4), 0, 2)
        }

        assertEquals(2L, output.bytesWritten)
        assertArrayEquals(byteArrayOf(1, 2), destination.toByteArray())
    }

    @Test
    fun rejectsNegativeLimitAndInvalidArrayRange() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveBoundedOutputStream(ByteArrayOutputStream(), -1)
        }

        val output = BackupArchiveBoundedOutputStream(ByteArrayOutputStream(), 8)
        assertThrows(IndexOutOfBoundsException::class.java) {
            output.write(byteArrayOf(1, 2), 1, 2)
        }
        assertEquals(0L, output.bytesWritten)
    }
}
