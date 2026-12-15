package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudGameAccountProfileRestorePlanTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun row(id: String, owner: String, name: String): SupabaseAuthRepository.GameAccountProfileCloud {
        val profile = SavedPlayerProfile(id = id, name = name)
        val payload = CloudGameAccountProfilePayload(playerProfile = profile)
        return SupabaseAuthRepository.GameAccountProfileCloud(
            profileId = id,
            profileName = name,
            stateJson = json.encodeToString(payload),
            updatedAt = "2026-12-15T00:00:00Z",
            ownerUserId = owner
        )
    }

    @Test
    fun restoresOnlyValidProfilesNotAlreadyPresentLocally() {
        val plan = planCloudProfileRestore(
            cloudRows = listOf(
                row("profile-cloud-01", "user-A", "Cloud profile"),
                row("profile-local-01", "user-A", "Must not overwrite"),
                row("profile-cloud-02", "user-B", "Foreign account")
            ),
            localProfiles = listOf(SavedPlayerProfile(id = "profile-local-01", name = "Local edits")),
            expectedUserId = "user-A",
            json = json
        )

        assertEquals(listOf("profile-cloud-01"), plan.profilesToAdd.map { it.playerProfile.id })
        assertEquals(2, plan.skippedCount)
        assertEquals("Cloud profile", plan.profilesToAdd.single().playerProfile.name)
    }

    @Test
    fun skipsDuplicateCloudIdsAndRejectsPayloadIdMismatch() {
        val valid = row("profile-cloud-03", "user-A", "First")
        val duplicate = row("profile-cloud-03", "user-A", "Second")
        val mismatched = row("profile-cloud-04", "user-A", "Mismatch").copy(
            stateJson = json.encodeToString(
                CloudGameAccountProfilePayload(
                    playerProfile = SavedPlayerProfile(id = "different-id", name = "Mismatch")
                )
            )
        )
        val plan = planCloudProfileRestore(
            cloudRows = listOf(valid, duplicate, mismatched),
            localProfiles = emptyList(),
            expectedUserId = "user-A",
            json = json
        )

        assertEquals(1, plan.profilesToAdd.size)
        assertEquals("First", plan.profilesToAdd.single().playerProfile.name)
        assertEquals(2, plan.skippedCount)
        assertTrue(plan.profilesToAdd.single().progressionProfile == null)
    }
}
