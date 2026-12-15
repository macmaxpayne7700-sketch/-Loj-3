package com.landsofjail.assistant.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AllianceProfileSyncWiringTest {
    private fun readProjectFile(relativePath: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        return roots.map { File(it, relativePath) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $relativePath for alliance profile sync audit")
    }

    @Test
    fun allianceProfileFormCanExplicitlySyncTheCurrentPlayerToRosterCloud() {
        val screen = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt"
        )
        assertTrue(screen.contains("cloud.syncPlayerProfile(own, heroes)"))
        assertTrue(screen.contains("Synchroniser mon profil avec le roster cloud"))
        assertTrue(screen.contains("cloud.fetchAllianceRoster(requestAllianceId)"))
        assertTrue(screen.contains("Enregistrer mon profil Alliance (local)"))
    }

    @Test
    fun legacyRosterSyncWritesOnlyTheAuthenticatedUsersOwnPlayerProfile() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        assertTrue(repository.contains("suspend fun syncPlayerProfile("))
        assertTrue(repository.contains("val active = refreshSession().getOrThrow()"))
        assertTrue(repository.contains("put(\"user_id\", active.user_id)"))
        assertTrue(repository.contains("/rest/v1/player_profiles?on_conflict=user_id"))
        assertTrue(repository.contains("put(\"hero_data\""))
        assertTrue(repository.contains("put(\"robot_data\""))
        assertTrue(!repository.contains("put(\"troop_data\", buildJsonObject { put(\"status\", \"not_provided\")"))
    }

    @Test
    fun fullGameProfileBackupRemainsSeparateFromAllianceRosterProfileSync() {
        val backupCard = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        assertTrue(backupCard.contains("auth.syncGameAccountProfile("))
        assertTrue(repository.contains("/rest/v1/game_account_profiles?"))
    }
}
