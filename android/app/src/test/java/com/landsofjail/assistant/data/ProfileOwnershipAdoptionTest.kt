package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileOwnershipAdoptionTest {
    private lateinit var context: Context
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val userId = "123e4567-e89b-12d3-a456-426614174000"

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun prepareBackup(): Triple<SavedPlayerProfile, File, PlayerProfileBackupArchive.Report> {
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil principal")
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit()
        val file = File(context.cacheDir, "adoption-${System.nanoTime()}.zip")
        val report = PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(file))
        return Triple(profile, file, report)
    }

    @Test
    fun verifiedUnclaimedProfileIsAdoptedForCurrentAccountAtomically() {
        val (profile, file, report) = prepareBackup()

        val result = ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
            context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
            report.profileFingerprints.getValue(profile.id), explicitlyConfirmed = true
        ) { userId }

        assertTrue(result is AdoptionResult.Accepted)
        assertEquals(
            PlayerProfileOwnership.Account(userId),
            ProfileOwnershipStore(context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE))
                .read().ownerOf(profile.id)
        )
        assertEquals(
            "Adoption must durably queue the first cloud sync before WorkManager runs.",
            CloudProfileSyncStatusStore.State.QUEUED,
            CloudProfileSyncStatusStore(
                context.getSharedPreferences(
                    CloudProfileSyncStatusStore.PREFERENCES_NAME,
                    Context.MODE_PRIVATE
                )
            ).read(profile.id, userId)?.state
        )
    }

    @Test
    fun changedArchiveIsRejectedWithoutChangingOwnership() {
        val (profile, file, report) = prepareBackup()
        file.appendBytes(byteArrayOf(0x33))

        val result = ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
            context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
            report.profileFingerprints.getValue(profile.id), explicitlyConfirmed = true
        ) { userId }

        assertEquals(AdoptionBlock.BACKUP_NOT_VERIFIED, (result as AdoptionResult.Blocked).reason)
        assertEquals(
            PlayerProfileOwnership.UnclaimedLegacy,
            ProfileOwnershipStore(context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE))
                .read().ownerOf(profile.id)
        )
    }

    @Test
    fun changedProfileSnapshotIsRejected() {
        val (profile, file, report) = prepareBackup()
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        prefs.edit().putString(
            "player_profiles_v1",
            json.encodeToString(listOf(profile.copy(name = "Profil modifié")))
        ).commit()

        val result = ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
            context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
            report.profileFingerprints.getValue(profile.id), explicitlyConfirmed = true
        ) { userId }

        assertEquals(AdoptionBlock.SNAPSHOT_CHANGED, (result as AdoptionResult.Blocked).reason)
    }

    @Test
    fun missingSessionAndMissingConfirmationAreRejected() {
        val (profile, file, report) = prepareBackup()
        val fingerprint = report.profileFingerprints.getValue(profile.id)
        val noConfirmation = ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
            context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
            fingerprint, explicitlyConfirmed = false
        ) { userId }
        assertEquals(AdoptionBlock.CONFIRMATION_REQUIRED, (noConfirmation as AdoptionResult.Blocked).reason)

        val noSession = ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
            context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
            fingerprint, explicitlyConfirmed = true
        ) { null }
        assertEquals(AdoptionBlock.SESSION_UNAVAILABLE, (noSession as AdoptionResult.Blocked).reason)
        assertFalse(
            ProfileOwnershipStore(context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE))
                .read().canSync(profile.id, userId)
        )
    }

    @Test
    fun accountSwitchDuringBackupVerificationBlocksOwnershipCommit() {
        val (profile, file, report) = prepareBackup()
        val otherUserId = "223e4567-e89b-12d3-a456-426614174000"
        var sessionReads = 0

        val result = ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
            context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
            report.profileFingerprints.getValue(profile.id), explicitlyConfirmed = true
        ) {
            sessionReads++
            if (sessionReads == 1) userId else otherUserId
        }

        assertEquals(AdoptionBlock.SESSION_MISMATCH, (result as AdoptionResult.Blocked).reason)
        assertTrue("The session must be rechecked immediately before the ownership write.", sessionReads >= 2)
        assertEquals(
            PlayerProfileOwnership.UnclaimedLegacy,
            ProfileOwnershipStore(context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE))
                .read().ownerOf(profile.id)
        )
    }

    @Test
    fun fatalSessionProviderFailureIsRethrown() {
        val (profile, file, report) = prepareBackup()
        val fatal = OutOfMemoryError("session provider failed")
        try {
            ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
                context, profile.id, Uri.fromFile(file), report.verifiedArchiveSha256,
                report.profileFingerprints.getValue(profile.id), explicitlyConfirmed = true
            ) { throw fatal }
            throw AssertionError("Fatal session-provider failure was swallowed.")
        } catch (actual: Throwable) {
            assertTrue(actual === fatal)
        }
    }

}
