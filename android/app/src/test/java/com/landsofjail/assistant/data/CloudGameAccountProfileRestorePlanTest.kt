package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionObjective
import com.landsofjail.assistant.model.ProgressionDomain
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
    fun rejectsEveryRowWhenCloudProfileIdIsDuplicatedAndRejectsPayloadIdMismatch() {
        val firstDuplicate = row("profile-cloud-03", "user-A", "First")
        val secondDuplicate = row("profile-cloud-03", "user-A", "Second")
        val mismatched = row("profile-cloud-04", "user-A", "Mismatch").copy(
            stateJson = json.encodeToString(
                CloudGameAccountProfilePayload(
                    playerProfile = SavedPlayerProfile(id = "different-id", name = "Mismatch")
                )
            )
        )
        val plan = planCloudProfileRestore(
            cloudRows = listOf(firstDuplicate, secondDuplicate, mismatched),
            localProfiles = emptyList(),
            expectedUserId = "user-A",
            json = json
        )

        // Do not choose a cloud row based on unspecified listing order.
        assertTrue(plan.profilesToAdd.isEmpty())
        assertEquals(3, plan.skippedCount)
    }

    @Test
    fun keepsCoachProgressionWithItsMatchingPlayerProfile() {
        val profile = SavedPlayerProfile(id = "profile-cloud-05", name = "Coach save")
        val progression = ProgressionPlayerProfile(
            profileId = profile.id,
            objectives = listOf(
                ProgressionObjective(
                    id = "objective-1",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "wardens_office",
                    targetLevel = 4,
                    isPrimary = true
                )
            ),
            updatedAtEpochMillis = 1234L
        )
        val payload = CloudGameAccountProfilePayload(
            playerProfile = profile,
            progressionProfile = progression
        )
        val cloudRow = SupabaseAuthRepository.GameAccountProfileCloud(
            profileId = profile.id,
            profileName = profile.name,
            stateJson = json.encodeToString(payload),
            updatedAt = "2026-12-15T00:00:00Z",
            ownerUserId = "user-A"
        )

        val plan = planCloudProfileRestore(
            cloudRows = listOf(cloudRow),
            localProfiles = emptyList(),
            expectedUserId = "user-A",
            json = json
        )

        assertEquals(1, plan.profilesToAdd.size)
        assertEquals(profile.id, plan.profilesToAdd.single().progressionProfile?.profileId)
        assertEquals(4, plan.profilesToAdd.single().progressionProfile?.primaryObjective?.targetLevel)
    }

    @Test
    fun skipsCloudRowWhenDisplayedNameDoesNotMatchPayload() {
        val row = row("profile-cloud-06", "user-A", "Displayed name").copy(
            stateJson = json.encodeToString(
                CloudGameAccountProfilePayload(
                    playerProfile = SavedPlayerProfile(id = "profile-cloud-06", name = "Different name")
                )
            )
        )
        val plan = planCloudProfileRestore(
            cloudRows = listOf(row),
            localProfiles = emptyList(),
            expectedUserId = "user-A",
            json = json
        )

        assertTrue(plan.profilesToAdd.isEmpty())
        assertEquals(1, plan.skippedCount)
    }

    @Test
    fun skipsCloudRowWhenCoachProgressionContainsInvalidTimestamp() {
        val profile = SavedPlayerProfile(id = "profile-cloud-07", name = "Invalid Coach")
        // The model constructor correctly rejects negative timestamps. Simulate a
        // corrupt cloud payload at the serialization boundary instead of constructing
        // an invalid in-memory model.
        val validPayload = CloudGameAccountProfilePayload(
            playerProfile = profile,
            progressionProfile = ProgressionPlayerProfile(
                profileId = profile.id,
                updatedAtEpochMillis = 1L
            )
        )
        val invalidPayloadJson = json.encodeToString(validPayload)
            .replace("\"updatedAtEpochMillis\":1", "\"updatedAtEpochMillis\":-1")
        val cloudRow = SupabaseAuthRepository.GameAccountProfileCloud(
            profileId = profile.id,
            profileName = profile.name,
            stateJson = invalidPayloadJson,
            updatedAt = "2026-12-16T00:00:00Z",
            ownerUserId = "user-A"
        )

        val plan = planCloudProfileRestore(
            cloudRows = listOf(cloudRow),
            localProfiles = emptyList(),
            expectedUserId = "user-A",
            json = json
        )

        assertTrue(plan.profilesToAdd.isEmpty())
        assertEquals(1, plan.skippedCount)
    }


    @Test
    fun skipsCloudRowsWithoutAUsableRemoteRevision() {
        val invalidRevision = row("profile-cloud-08", "user-A", "Missing revision").copy(updatedAt = "")
        val plan = planCloudProfileRestore(
            cloudRows = listOf(invalidRevision),
            localProfiles = emptyList(),
            expectedUserId = "user-A",
            json = json
        )
        assertTrue(plan.profilesToAdd.isEmpty())
        assertEquals(1, plan.skippedCount)
    }

}
