package com.landsofjail.assistant.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalProfileBackupTest {
    private val json = Json { encodeDefaults = true }

    private fun profiles() = listOf(
        LocalGameAccountProfile(
            id = "profile-alpha-123",
            name = "Main",
            stateJson = """{"heroes":[{"name":"Ada"}]}""",
            updatedAtIso = "2026-12-09T08:00:00Z"
        ),
        LocalGameAccountProfile(
            id = "profile-beta-456",
            name = "Second",
            stateJson = """{"resources":[{"name":"Food","amount":42}]}""",
            updatedAtIso = "2026-12-09T08:01:00Z"
        )
    )

    @Test
    fun verifiedBackupRestoresExactProfilePayloadAndOrder() {
        val original = profiles()
        val envelope = LocalProfileBackup.create(
            profiles = original,
            targetUserId = "account-user-uuid",
            createdAtIso = "2026-12-09T08:02:00Z",
            json = json
        )

        val persisted = json.encodeToString(envelope)
        val reread = json.decodeFromString<LocalProfileBackupEnvelope>(persisted)

        assertEquals(original, LocalProfileBackup.verify(reread, "account-user-uuid", json))
        assertEquals(original.map { it.id }, reread.profileIds)
    }

    @Test
    fun rejectsBackupForAnotherAccount() {
        val envelope = LocalProfileBackup.create(profiles(), "account-A", "2026-12-09T08:00:00Z", json)
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.verify(envelope, "account-B", json)
        }
    }

    @Test
    fun rejectsModifiedPayload() {
        val envelope = LocalProfileBackup.create(profiles(), "account-A", "2026-12-09T08:00:00Z", json)
        val tampered = envelope.copy(payloadJson = envelope.payloadJson + " ")
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.verify(tampered, "account-A", json)
        }
    }

    @Test
    fun rejectsDuplicateProfileIdsBeforeCreatingBackup() {
        val duplicate = profiles().let { listOf(it.first(), it.first().copy(name = "Duplicate")) }
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.create(duplicate, "account-A", "2026-12-09T08:00:00Z", json)
        }
    }

    @Test
    fun rejectsEmptyOrUnownedBackup() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.create(emptyList(), "account-A", "2026-12-09T08:00:00Z", json)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.create(profiles(), " ", "2026-12-09T08:00:00Z", json)
        }
    }
}
