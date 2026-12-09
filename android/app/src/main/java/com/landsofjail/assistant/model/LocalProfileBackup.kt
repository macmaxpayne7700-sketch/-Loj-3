package com.landsofjail.assistant.model

import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Versioned, self-verifying local snapshot used before account adoption or cloud sync.
 * The payload remains an encoded profile list so existing profile serialization is preserved.
 */
@Serializable
data class LocalProfileBackupEnvelope(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val createdAtIso: String,
    val targetUserId: String,
    val profileIds: List<String>,
    val payloadJson: String,
    val payloadSha256: String
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object LocalProfileBackup {
    fun create(
        profiles: List<LocalGameAccountProfile>,
        targetUserId: String,
        createdAtIso: String,
        json: Json
    ): LocalProfileBackupEnvelope {
        val canonicalTargetUserId = LocalProfileOwnershipPolicy.accountMarker(targetUserId)
            ?.removePrefix("account:")
            ?: throw IllegalArgumentException("A backup must have a valid account UUID.")
        require(profiles.isNotEmpty()) { "A backup must contain at least one profile." }
        require(profiles.all { it.id.isNotBlank() }) { "Every backed-up profile must have an ID." }
        require(profiles.map { it.id }.distinct().size == profiles.size) {
            "Duplicate profile IDs cannot be backed up safely."
        }
        val payload = json.encodeToString(profiles)
        return LocalProfileBackupEnvelope(
            createdAtIso = createdAtIso,
            targetUserId = canonicalTargetUserId,
            profileIds = profiles.map { it.id },
            payloadJson = payload,
            payloadSha256 = sha256(payload)
        )
    }

    /** Returns the decoded profiles only when schema, checksum and ordered IDs all match. */
    fun verify(
        envelope: LocalProfileBackupEnvelope,
        expectedUserId: String,
        json: Json
    ): List<LocalGameAccountProfile> {
        require(envelope.schemaVersion == LocalProfileBackupEnvelope.CURRENT_SCHEMA_VERSION) {
            "Unsupported local backup version."
        }
        val canonicalExpectedUserId = LocalProfileOwnershipPolicy.accountMarker(expectedUserId)
            ?.removePrefix("account:")
            ?: throw IllegalArgumentException("The expected account UUID is invalid.")
        val canonicalBackupUserId = LocalProfileOwnershipPolicy.accountMarker(envelope.targetUserId)
            ?.removePrefix("account:")
            ?: throw IllegalArgumentException("The backup account UUID is invalid.")
        require(canonicalBackupUserId == canonicalExpectedUserId) {
            "The local backup belongs to a different account."
        }
        require(envelope.payloadSha256 == sha256(envelope.payloadJson)) {
            "The local backup checksum is invalid."
        }
        val profiles = json.decodeFromString<List<LocalGameAccountProfile>>(envelope.payloadJson)
        require(profiles.isNotEmpty() && profiles.map { it.id } == envelope.profileIds) {
            "The local backup profile list does not match its manifest."
        }
        require(profiles.map { it.id }.distinct().size == profiles.size) {
            "The local backup contains duplicate profile IDs."
        }
        return profiles
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}
