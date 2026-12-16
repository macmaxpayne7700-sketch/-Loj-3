package com.landsofjail.assistant.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CloudProfileAutoSyncWorkerWiringTest {
    private fun readProjectFile(path: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        return roots.map { File(it, path) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $path")
    }

    @Test
    fun workerIsAccountPinnedAndWaitsForNetwork() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        assertTrue(worker.contains("KEY_ACCOUNT_ID"))
        assertTrue(worker.contains("auth.currentSession()?.user_id != expectedUserId"))
        assertTrue(worker.contains("NetworkType.CONNECTED"))
        assertTrue(worker.contains("BackoffPolicy.EXPONENTIAL"))
        assertTrue(worker.contains("ExistingWorkPolicy.KEEP"))
    }

    @Test
    fun workerNeverStoresTokensAndSkipsForegroundActiveProfile() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        assertTrue(worker.contains("putString(KEY_ACCOUNT_ID, accountId)"))
        assertTrue(!worker.contains("access_token"))
        assertTrue(!worker.contains("refresh_token"))
        assertTrue(worker.contains("profiles.filterNot { it.id == activeProfileId }"))
        assertTrue(worker.contains(".filter { ownership.canSync(it.id, expectedUserId) }"))
    }

    @Test
    fun successfulAuthenticationSchedulesPersistentSync() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        assertTrue(repository.contains("CloudProfileAutoSyncWorker.enqueue(appContext, authenticated.user_id)"))
    }
    @Test
    fun retryPolicyRetriesTransientFailuresButNotAccountOrRevisionConflicts() {
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("HTTP 503")))
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("Connection reset")))
        assertTrue(!isRetryableCloudSyncFailure(IllegalStateException("Conflit de sauvegarde : révision modifiée")))
        assertTrue(!isRetryableCloudSyncFailure(IllegalStateException("Le compte a changé pendant la synchronisation.")))
    }

}
