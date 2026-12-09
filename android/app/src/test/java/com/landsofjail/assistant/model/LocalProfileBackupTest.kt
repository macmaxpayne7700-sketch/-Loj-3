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
            targetUserId = "11111111-1111-4111-8111-111111111111",
            createdAtIso = "2026-12-09T08:02:00Z",
            json = json
        )

        val persisted = json.encodeToString(envelope)
        val reread = json.decodeFromString<LocalProfileBackupEnvelope>(persisted)

        assertEquals(original, LocalProfileBackup.verify(reread, "11111111-1111-4111-8111-111111111111", json))
        assertEquals(original.map { it.id }, reread.profileIds)
    }

    @Test
    fun rejectsBackupForAnotherAccount() {
        val envelope = LocalProfileBackup.create(profiles(), "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", "2026-12-09T08:00:00Z", json)
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.verify(envelope, "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb", json)
        }
    }

    @Test
    fun rejectsModifiedPayload() {
        val envelope = LocalProfileBackup.create(profiles(), "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", "2026-12-09T08:00:00Z", json)
        val tampered = envelope.copy(payloadJson = envelope.payloadJson + " ")
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.verify(tampered, "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", json)
        }
    }

    @Test
    fun rejectsDuplicateProfileIdsBeforeCreatingBackup() {
        val duplicate = profiles().let { listOf(it.first(), it.first().copy(name = "Duplicate")) }
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.create(duplicate, "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", "2026-12-09T08:00:00Z", json)
        }
    }

    @Test
    fun rejectsEmptyOrUnownedBackup() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.create(emptyList(), "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", "2026-12-09T08:00:00Z", json)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalProfileBackup.create(profiles(), "not-a-uuid", "2026-12-09T08:00:00Z", json)
        }
    }
}
