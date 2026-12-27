package com.landsofjail.assistant.service

/**
 * Invalidates every callback belonging to a capture as soon as STOP or destruction
 * wins the race. The expected account is bound to the generation at begin time.
 */
internal class CaptureOperationGuard {
    private var generation: Long = 0L
    private var expectedUserId: String? = null
    private var stopped: Boolean = false

    @Synchronized
    fun begin(userId: String): Long? {
        if (userId.isBlank()) return null
        generation = Math.addExact(generation, 1L)
        expectedUserId = userId
        stopped = false
        return generation
    }

    @Synchronized
    fun isCurrent(token: Long, expectedUserId: String, currentUserId: String?, isStopping: Boolean): Boolean =
        !stopped &&
            !isStopping &&
            token == generation &&
            this.expectedUserId == expectedUserId &&
            currentUserId == expectedUserId

    @Synchronized
    fun invalidate() {
        generation = Math.addExact(generation, 1L)
        expectedUserId = null
        stopped = true
    }
}
