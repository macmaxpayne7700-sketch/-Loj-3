package com.landsofjail.assistant.ui

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.landsofjail.assistant.data.CloudProfileSyncStatusStore
import com.landsofjail.assistant.data.LocalProfileRestoreImageInspector
import com.landsofjail.assistant.data.LocalProfileRestoreImageStore
import com.landsofjail.assistant.data.LocalProfileRestoreRecoveryStore
import com.landsofjail.assistant.model.SavedPlayerProfile
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class IndividualProfileRestoreRecoveryGateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun newlyPreparedJournalImmediatelyBlocksAlreadyMountedAuthenticatedContent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val accountId = "11111111-1111-4111-8111-111111111111"
        val profileId = "profile_12345678"
        val operationId = "restore_gate001"
        val profilePreferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val syncPreferences = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )
        profilePreferences.edit().clear().commit()
        syncPreferences.edit().clear().commit()
        File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").deleteRecursively()
        File(context.noBackupFilesDir, "local_profile_restore_images_v1").deleteRecursively()

        val previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.FRENCH)
        try {
            val refreshKey = mutableIntStateOf(0)
            composeRule.setContent {
                IndividualProfileRestoreRecoveryGate(
                    accountId = accountId,
                    refreshKey = refreshKey.intValue
                ) {
                    Text("CONTENU_AUTHENTIFIÉ")
                }
            }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("CONTENU_AUTHENTIFIÉ").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("CONTENU_AUTHENTIFIÉ").assertExists()

            // Simulate a restore that writes its durable PREPARED journal but
            // fails before the profile/operation-marker transaction commits.
            val profile = SavedPlayerProfile(id = profileId, name = "Profil test")
            val report = LocalProfileRestoreImageInspector.inspect(context, profile, 1_800_000_000_000L)
            val manifest = LocalProfileRestoreImageStore(context) { 1_800_000_000_000L }
                .prepare(profileId, accountId, operationId, report)
            assertTrue("Le manifeste vide d'images doit être préparé", manifest != null)

            val capturedPreferences = mapOf(
                "active_profile_id" to LocalProfileRestoreRecoveryStore.PreferenceValue.string(profileId),
                "gorilla_history_profile_migrated_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(true),
                "gorilla_damage_log_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
                "progression_profile_migrated_$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(false),
                "restore_operation_$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
                "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId:account:$accountId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
                "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent()
            )
            val snapshot = LocalProfileRestoreRecoveryStore(context).prepare(
                profileId = profileId,
                accountId = accountId,
                operationId = operationId,
                profileJson = "[]",
                progressionJson = null,
                ownershipRegistryJson = null,
                additionalPreferences = capturedPreferences,
                imageManifest = requireNotNull(manifest),
                cloudProfileJson = """{"id":"$profileId"}""",
                cloudProgressionJson = null,
                cloudOwnerUserId = accountId,
                cloudUpdatedAt = "revision-gate-test"
            )
            assertTrue("Le journal PREPARED doit être durable", snapshot != null)

            composeRule.runOnIdle { refreshKey.intValue += 1 }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Conserver la copie locale").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Récupération du profil").assertExists()
            composeRule.onNodeWithText("Conserver la copie locale").assertExists()
            composeRule.onNodeWithText("CONTENU_AUTHENTIFIÉ").assertDoesNotExist()
            composeRule.onNodeWithText("Conserver la copie cloud").assertDoesNotExist()
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun newlyCommittedJournalImmediatelyBlocksAlreadyMountedAuthenticatedContent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val accountId = "22222222-2222-4222-8222-222222222222"
        val profileId = "profile_87654321"
        val operationId = "restore_gate002"
        val profilePreferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val syncPreferences = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )
        profilePreferences.edit().clear().commit()
        syncPreferences.edit().clear().commit()
        File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").deleteRecursively()
        File(context.noBackupFilesDir, "local_profile_restore_images_v1").deleteRecursively()

        val previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.FRENCH)
        try {
            val refreshKey = mutableIntStateOf(0)
            composeRule.setContent {
                IndividualProfileRestoreRecoveryGate(
                    accountId = accountId,
                    refreshKey = refreshKey.intValue
                ) {
                    Text("CONTENU_AUTHENTIFIÉ")
                }
            }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("CONTENU_AUTHENTIFIÉ").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("CONTENU_AUTHENTIFIÉ").assertExists()

            val profile = SavedPlayerProfile(id = profileId, name = "Profil test")
            val report = LocalProfileRestoreImageInspector.inspect(context, profile, 1_800_000_000_000L)
            val manifest = LocalProfileRestoreImageStore(context) { 1_800_000_000_000L }
                .prepare(profileId, accountId, operationId, report)
            assertTrue("Le manifeste vide d'images doit être préparé", manifest != null)

            val capturedPreferences = mapOf(
                "active_profile_id" to LocalProfileRestoreRecoveryStore.PreferenceValue.string(profileId),
                "gorilla_history_profile_migrated_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(true),
                "gorilla_damage_log_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
                "progression_profile_migrated_$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(false),
                "restore_operation_$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
                "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId:account:$accountId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
                "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent()
            )
            val store = LocalProfileRestoreRecoveryStore(context)
            val snapshot = store.prepare(
                profileId = profileId,
                accountId = accountId,
                operationId = operationId,
                profileJson = "[]",
                progressionJson = null,
                ownershipRegistryJson = null,
                additionalPreferences = capturedPreferences,
                imageManifest = requireNotNull(manifest),
                cloudProfileJson = """{"id":"$profileId"}""",
                cloudProgressionJson = null,
                cloudOwnerUserId = accountId,
                cloudUpdatedAt = "revision-gate-committed-test"
            )
            assertTrue("Le journal PREPARED doit être durable", snapshot != null)

            val markerKey = store.operationMarkerPreferenceKey(profileId)
            val markerValue = store.operationMarkerValue(profileId, accountId, operationId)
            assertTrue("Le marqueur cloud doit être écrit", profilePreferences.edit()
                .putString(markerKey, markerValue).commit())
            assertTrue("Le journal doit passer à COMMITTED", store.markCommitted(profileId, accountId, operationId) != null)

            composeRule.runOnIdle { refreshKey.intValue += 1 }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Restaurer la copie locale").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Récupération du profil").assertExists()
            composeRule.onNodeWithText("Restaurer la copie locale").assertExists()
            composeRule.onNodeWithText("Conserver la copie cloud").assertExists()
            composeRule.onNodeWithText("Conserver la copie locale").assertDoesNotExist()
            composeRule.onNodeWithText("CONTENU_AUTHENTIFIÉ").assertDoesNotExist()
        } finally {
            Locale.setDefault(previousLocale)
        }
    }


    @Test
    fun foreignAccountRecoveryGateAllowsSigningOutToSwitchAccounts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val ownerAccountId = "33333333-3333-4333-8333-333333333333"
        val signedInAccountId = "44444444-4444-4444-8444-444444444444"
        val profileId = "profile_foreign01"
        val operationId = "restore_foreign01"
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME,
            Context.MODE_PRIVATE
        ).edit().clear().commit()
        File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").deleteRecursively()
        File(context.noBackupFilesDir, "local_profile_restore_images_v1").deleteRecursively()

        val profile = SavedPlayerProfile(id = profileId, name = "Profil autre compte")
        val report = LocalProfileRestoreImageInspector.inspect(context, profile, 1_800_000_000_000L)
        val manifest = LocalProfileRestoreImageStore(context) { 1_800_000_000_000L }
            .prepare(profileId, ownerAccountId, operationId, report)
        assertTrue("Le manifeste d'images doit être préparé", manifest != null)
        val capturedPreferences = mapOf(
            "active_profile_id" to LocalProfileRestoreRecoveryStore.PreferenceValue.string(profileId),
            "gorilla_history_profile_migrated_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(true),
            "gorilla_damage_log_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
            "progression_profile_migrated_$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(false),
            "restore_operation_$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
            "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId:account:$ownerAccountId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
            "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent()
        )
        val snapshot = LocalProfileRestoreRecoveryStore(context).prepare(
            profileId = profileId,
            accountId = ownerAccountId,
            operationId = operationId,
            profileJson = "[]",
            progressionJson = null,
            ownershipRegistryJson = null,
            additionalPreferences = capturedPreferences,
            imageManifest = requireNotNull(manifest),
            cloudProfileJson = """{"id":"$profileId"}""",
            cloudProgressionJson = null,
            cloudOwnerUserId = ownerAccountId,
            cloudUpdatedAt = "foreign-account-gate-test"
        )
        assertTrue("Le journal de l'autre compte doit être durable", snapshot != null)

        val previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.FRENCH)
        var signOutCalled = false
        try {
            composeRule.setContent {
                IndividualProfileRestoreRecoveryGate(
                    accountId = signedInAccountId,
                    onSignOut = {
                        signOutCalled = true
                        true
                    }
                ) {
                    Text("CONTENU_AUTHENTIFIÉ")
                }
            }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Se déconnecter pour changer de compte")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Récupération du profil").assertExists()
            composeRule.onNodeWithText("CONTENU_AUTHENTIFIÉ").assertDoesNotExist()
            composeRule.onNodeWithText("Se déconnecter pour changer de compte").performClick()
            composeRule.waitUntil(10_000) { signOutCalled }
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

}
