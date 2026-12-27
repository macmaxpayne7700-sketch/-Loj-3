package com.landsofjail.assistant.data

import android.content.Context
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.os.Bundle
import android.provider.DocumentsContract
import org.robolectric.Robolectric
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.landsofjail.assistant.model.AlliancePlayerProfile
import com.landsofjail.assistant.model.AllianceRank
import com.landsofjail.assistant.model.AllianceWorkspace
import com.landsofjail.assistant.model.GorillaDamageRecord
import com.landsofjail.assistant.model.EventProgressRecord
import com.landsofjail.assistant.model.ForticladBuildingProgress
import com.landsofjail.assistant.model.ForticladLabProgress
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.FieldProvenance
import com.landsofjail.assistant.model.HeroSkill
import com.landsofjail.assistant.model.RobotSkill
import com.landsofjail.assistant.model.PowerMetric
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.ResourceOrigin
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.ScreenshotAnalysis
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerProfileBackupArchiveTest {
    private lateinit var context: Context
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("progression_profile_profile-main", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }


    @Test
    fun archiveImportDoesNotReuseDestinationAccountOwnershipMarkers() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val accountId = "11111111-2222-4333-8444-555555555555"
        prefs.edit().putString(
            ProfileOwnershipStore.KEY,
            """{"profile-main":"account:$accountId"}"""
        ).commit()

        PlayerProfileBackupArchive.clearProfileOwnershipForArchiveImport(prefs.edit()).commit()

        val ownership = ProfileOwnershipStore(prefs).read()
        assertEquals(
            PlayerProfileOwnership.UnclaimedLegacy,
            ownership.ownerOf("profile-main", hasLocalData = true)
        )
        assertFalse(ownership.canSync("profile-main", accountId))
    }

    @Test
    fun successfulZipRestoreLeavesDestinationAccountCredentialsUntouched() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val accountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        val sourceProfile = SavedPlayerProfile(id = "source0001", name = "Profil source")
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(sourceProfile)))
            .putString("active_profile_id", sourceProfile.id)
            .commit())
        assertTrue(accountPrefs.edit()
            .putString("auth_token", "source-auth-token")
            .putString("api_key", "source-api-key")
            .putString("session_cookie", "source-session-cookie")
            .commit())

        val archive = File(context.cacheDir, "account-isolation-success.zip")
        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

            val destinationProfile = SavedPlayerProfile(id = "tablet0001", name = "Profil tablette")
            assertTrue(prefs.edit()
                .putString("player_profiles_v1", json.encodeToString(listOf(destinationProfile)))
                .putString("active_profile_id", destinationProfile.id)
                .commit())
            assertTrue(accountPrefs.edit()
                .putString("auth_token", "destination-auth-token")
                .putString("api_key", "destination-api-key")
                .putString("session_cookie", "destination-session-cookie")
                .commit())
            val accountSnapshotBeforeRestore = accountPrefs.all.toMap()

            val restored = PlayerProfileBackupArchive.importFromInputLocked(
                context,
                { archive.inputStream() }
            )

            assertEquals(1, restored.profiles)
            assertEquals(accountSnapshotBeforeRestore, accountPrefs.all.toMap())
            // The archive restores the source profile while leaving the separate
            // destination authentication namespace unchanged.
            assertEquals(sourceProfile.id, prefs.getString("active_profile_id", null))
            val legacyAccount = prefs.getString("legacy_account_preferences_v1", "").orEmpty()
            listOf(
                "source-auth-token", "source-api-key", "source-session-cookie",
                "destination-auth-token", "destination-api-key", "destination-session-cookie"
            ).forEach { secret -> assertFalse(legacyAccount.contains(secret)) }
        } finally {
            archive.delete()
        }
    }

    @Test
    fun backupLongParserRejectsPreciseFractionsAndPreservesExactLongBounds() {
        assertEquals(0L, parseBackupNonNegativeLong(BigDecimal("0.000")))
        assertEquals(1L, parseBackupNonNegativeLong(BigDecimal("1.000")))
        assertEquals(Long.MAX_VALUE, parseBackupNonNegativeLong(BigDecimal(Long.MAX_VALUE)))
        assertEquals(0L, parseBackupNonNegativeLong(BigDecimal("0")))
        assertEquals(null, parseBackupNonNegativeLong(BigDecimal("1.00000000000000001")))
        assertEquals(null, parseBackupNonNegativeLong(BigDecimal("-0.0001")))
        assertEquals(null, parseBackupNonNegativeLong(BigDecimal("9223372036854775808")))
        assertEquals(null, parseBackupNonNegativeLong(Double.NaN))
        assertEquals(null, parseBackupNonNegativeLong(Double.POSITIVE_INFINITY))
    }

    @Test
    fun backupLongParserAcceptsExactIntegerNumbersWithoutDoubleRounding() {
        assertEquals(9_007_199_254_740_993L, parseBackupNonNegativeLong(9_007_199_254_740_993L))
        assertEquals(9_007_199_254_740_992L, parseBackupNonNegativeLong(BigDecimal("9007199254740992")))
    }

    @Test
    fun zipRoutineValidationRejectsPausedTimeBeyondConfiguredDuration() {
        PlayerProfileBackupArchive.validateRoutineItems(
            """[{"id":"g1","minutes":30,"enabled":false,"pausedRemainingMs":1800000}]"""
        )

        val excessive = runCatching {
            PlayerProfileBackupArchive.validateRoutineItems(
                """[{"id":"g1","minutes":30,"enabled":false,"pausedRemainingMs":1800001}]"""
            )
        }
        val overflowRisk = runCatching {
            PlayerProfileBackupArchive.validateRoutineItems(
                """[{"id":"g1","minutes":30,"enabled":false,"pausedRemainingMs":9223372036854775807}]"""
            )
        }

        assertTrue(excessive.isFailure)
        assertTrue(overflowRisk.isFailure)
    }

    @Test
    fun backupProfileJsonSizeGuardCountsUtf8WithoutAllocatingEncodedCopy() {
        PlayerProfileBackupArchive.validateBackupProfileJsonSize("abc", maxBytes = 3L)
        PlayerProfileBackupArchive.validateBackupProfileJsonSize("é", maxBytes = 2L)
        PlayerProfileBackupArchive.validateBackupProfileJsonSize("€", maxBytes = 3L)
        PlayerProfileBackupArchive.validateBackupProfileJsonSize("😀", maxBytes = 4L)

        assertTrue(runCatching {
            PlayerProfileBackupArchive.validateBackupProfileJsonSize("éé", maxBytes = 3L)
        }.isFailure)
        assertTrue(runCatching {
            PlayerProfileBackupArchive.validateBackupProfileJsonSize("€", maxBytes = 2L)
        }.isFailure)
        assertTrue(runCatching {
            PlayerProfileBackupArchive.validateBackupProfileJsonSize("😀", maxBytes = 3L)
        }.isFailure)
    }

    @Test
    fun presentBackupPreferenceWithUnexpectedTypeIsRejectedInsteadOfOmitted() {
        val malformed = mapOf<String, Any>("gorilla_damage_log_v1" to 17)

        val failure = runCatching {
            PlayerProfileBackupArchive.readOptionalPreferenceString(
                malformed, "gorilla_damage_log_v1"
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message.orEmpty().contains("mal typée"))
    }

    @Test
    fun presentBlankBackupPreferenceIsRejectedInsteadOfTreatedAsAbsent() {
        val malformed = mapOf<String, Any>("routine_items_v1" to " ")

        val failure = runCatching {
            PlayerProfileBackupArchive.readOptionalPreferenceString(malformed, "routine_items_v1")
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message.orEmpty().contains("vide"))
    }

    @Test
    fun absentBackupPreferenceRemainsDistinctFromMalformedPresentValue() {
        assertEquals(
            null,
            PlayerProfileBackupArchive.readOptionalPreferenceString(emptyMap<String, Any>(), "routine_items_v1")
        )
    }

    @Test
    fun malformedPresentActiveProfileIdIsRejectedInsteadOfFallingBack() {
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil")
        val malformed = mapOf<String, Any>("active_profile_id" to 42)

        val result = runCatching {
            PlayerProfileBackupArchive.resolveActiveProfileId(malformed, listOf(profile))
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("mal typé"))
    }

    @Test
    fun missingActiveProfileIdUsesLegacyDefaultOnlyWhenThatProfileExists() {
        val defaultProfile = SavedPlayerProfile(id = "profile-main", name = "Profil")

        assertEquals(
            "profile-main",
            PlayerProfileBackupArchive.resolveActiveProfileId(emptyMap<String, Any>(), listOf(defaultProfile))
        )
        assertTrue(runCatching {
            PlayerProfileBackupArchive.resolveActiveProfileId(
                emptyMap<String, Any>(), listOf(SavedPlayerProfile(id = "another-profile", name = "Autre"))
            )
        }.isFailure)
    }

    @Test
    fun verifiedExportCanBeRecheckedAndChangedArchiveIsRejected() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil")
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit()
        val archive = File(context.cacheDir, "verified-adoption.zip")
        val report = PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        assertTrue(PlayerProfileBackupArchive.verifyExportedArchive(
            context, Uri.fromFile(archive), report.verifiedArchiveSha256
        ))
        assertEquals(
            ProfileOwnershipRegistry.fingerprint(Json { encodeDefaults = true }.encodeToString(profile)),
            report.profileFingerprints[profile.id]
        )
        archive.appendBytes(byteArrayOf(0x55))
        assertFalse(PlayerProfileBackupArchive.verifyExportedArchive(
            context, Uri.fromFile(archive), report.verifiedArchiveSha256
        ))
    }

    @Test
    fun zipRoundTripPreservesPerFieldHeroAndRobotProvenance() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(
            id = "provenance01",
            name = "Provenance ZIP",
            resources = listOf(
                ResourceRecord("Food", "1.2B", 1_200_000_000.0, origin = ResourceOrigin.BAG),
                ResourceRecord("Food", "31.8", 31.8, origin = ResourceOrigin.MAIN_DISPLAY)
            ),
            heroes = listOf(
                HeroRecord(
                    nom = "ADA",
                    niveau = 50,
                    niveauTexte = "50",
                    incertain = false,
                    niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
                    competences = listOf(
                        HeroSkill(
                            nom = "War",
                            niveau = "10",
                            niveauProvenance = FieldProvenance.OCR_UNVERIFIED
                        )
                    )
                )
            ),
            robots = listOf(
                RobotRecord(
                    nom = "Hercules",
                    niveau = "20",
                    puissance = "1.2M",
                    incertain = true,
                    niveauProvenance = FieldProvenance.SERVER_UNVERIFIED,
                    puissanceProvenance = FieldProvenance.MANUAL_CONFIRMED,
                    competences = listOf(
                        com.landsofjail.assistant.model.RobotSkill(
                            nom = "Pilot",
                            niveau = "3",
                            niveauProvenance = FieldProvenance.LEGACY_UNVERIFIED
                        )
                    )
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit())

        val (archive, _) = PlayerProfileBackupArchive.exportToCacheFile(context)
        try {
            prefs.edit()
                .putString("player_profiles_v1", "[]")
                .remove("active_profile_id")
                .commit()

            assertEquals(1, PlayerProfileBackupArchive.importFromFile(context, archive).profiles)
            val restored = json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", "[]")!!
            ).single()

            assertEquals(profile, restored)
            assertEquals(
                setOf(ResourceOrigin.BAG, ResourceOrigin.MAIN_DISPLAY),
                restored.resources.map { it.origin }.toSet()
            )
            assertEquals(
                FieldProvenance.OCR_UNVERIFIED,
                restored.heroes.single().competences.single().niveauProvenance
            )
            assertEquals(
                FieldProvenance.SERVER_UNVERIFIED,
                restored.robots.single().niveauProvenance
            )
            assertEquals(
                FieldProvenance.MANUAL_CONFIRMED,
                restored.robots.single().puissanceProvenance
            )
            assertEquals(
                FieldProvenance.LEGACY_UNVERIFIED,
                restored.robots.single().competences.single().niveauProvenance
            )
        } finally {
            archive.delete()
        }
    }

    @Test
    fun appPrivateCloudArchiveExportAndImportUseDirectFileStreams() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "profile-main", name = "Cloud privé")
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit()

        val (archive, report) = PlayerProfileBackupArchive.exportToCacheFile(context)
        try {
            assertTrue(archive.isFile)
            assertTrue(archive.length() > 0L)
            assertTrue(PlayerProfileBackupArchive.verifyExportedArchive(
                context, Uri.fromFile(archive), report.verifiedArchiveSha256
            ))

            prefs.edit()
                .putString("player_profiles_v1", "[]")
                .remove("active_profile_id")
                .commit()
            val restored = PlayerProfileBackupArchive.importFromFile(context, archive)

            assertEquals(1, restored.profiles)
            assertEquals(listOf(profile), json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", "[]")!!
            ))
        } finally {
            archive.delete()
        }
    }

    @Test
    fun exportRefusesLegacyQuarantineInsteadOfCreatingIncompleteBackup() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacy = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil")
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit()
        legacy.edit().clear()
            .putString("legacy_corrupt_heroes_backup_v1", """{"original_type":"java.lang.Integer","original_value":"7"}""")
            .commit()

        val result = runCatching { PlayerProfileBackupArchive.exportToCacheFile(context) }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("quarantaine"))
        assertTrue(legacy.contains("legacy_corrupt_heroes_backup_v1"))
    }

    @Test
    fun exportedArchiveRecheckRejectsUnreadableUriAndMalformedDigest() {
        val missing = Uri.fromFile(File(context.cacheDir, "missing-adoption-backup.zip"))
        assertFalse(PlayerProfileBackupArchive.verifyExportedArchive(context, missing, "a".repeat(64)))
        assertFalse(PlayerProfileBackupArchive.verifyExportedArchive(context, missing, "not-a-sha256"))
    }

    @Test
    fun progressionCoachLegacyProfileIsMigratedAndTransferredByZip() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil")
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", "profile-main")
            .commit()
        val coach = ProgressionProfileCodec.encode(ProgressionPlayerProfile(profileId = "profile-main"))
        context.getSharedPreferences("progression_profile_profile-main", Context.MODE_PRIVATE)
            .edit().putString("profile", coach).commit()

        val archive = File(context.cacheDir, "coach-transfer.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        assertEquals(coach, prefs.getString("progression_profile_profile-main", null))
        assertTrue(prefs.getBoolean("progression_profile_migrated_profile-main", false))
        // Legacy source stores remain intact after migration so the export does not
        // destroy the only recoverable copy before the final device transfer is validated.
        assertEquals(coach, context.getSharedPreferences(
            "progression_profile_profile-main", Context.MODE_PRIVATE
        ).getString("profile", null))

        prefs.edit()
            .remove("progression_profile_profile-main")
            .remove("progression_profile_migrated_profile-main")
            .putString("player_profiles_v1", "[]")
            .remove("active_profile_id")
            .commit()
        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals(coach, prefs.getString("progression_profile_profile-main", null))
        assertTrue(prefs.getBoolean("progression_profile_migrated_profile-main", false))
    }

    @Test
    fun zipRoundTripRestoresTypedCoachProfileAndClearsDestinationCoachData() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val player = SavedPlayerProfile(id = "source0001", name = "Profil source")
        val coach = ProgressionPlayerProfile(
            profileId = player.id,
            updatedAtEpochMillis = 123456L,
            forticladCurrentLevel = 4,
            forticladTargetLevel = 8
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(player)))
            .putString("active_profile_id", player.id)
            .putString("progression_profile_${player.id}", ProgressionProfileCodec.encode(coach))
            .putBoolean("progression_profile_migrated_${player.id}", true)
            .commit()

        val archive = File(context.cacheDir, "typed-coach-round-trip.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        // Simulate a different destination device with unrelated Coach data.
        val staleDestination = ProgressionPlayerProfile(
            profileId = "otherprof",
            updatedAtEpochMillis = 999999L,
            forticladCurrentLevel = 99
        )
        prefs.edit()
            .remove("progression_profile_${player.id}")
            .remove("progression_profile_migrated_${player.id}")
            .putString("progression_profile_otherprof", ProgressionProfileCodec.encode(staleDestination))
            .putBoolean("progression_profile_migrated_otherprof", true)
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        val restored = ProgressionProfileCodec.decodeOrNull(
            prefs.getString("progression_profile_${player.id}", null),
            player.id
        )
        assertEquals(coach, restored)
        assertTrue(prefs.getBoolean("progression_profile_migrated_${player.id}", false))
        assertNull(prefs.getString("progression_profile_otherprof", null))
        assertFalse(prefs.getBoolean("progression_profile_migrated_otherprof", false))
        archive.delete()
    }

    @Test
    fun legacyCoachDataStoreIsMigratedAndIncludedInZipTransfer() = runBlocking {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profileId = "legacy-ds-01"
        val profile = SavedPlayerProfile(id = profileId, name = "Ancien Coach")
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profileId)
            .commit()

        val legacyCoach = ProgressionPlayerProfile(
            profileId = profileId,
            objectives = listOf(
                com.landsofjail.assistant.model.ProgressionObjective(
                    id = "legacy-primary-goal",
                    domain = com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                    targetId = "wardens_office",
                    targetLevel = 12,
                    isPrimary = true,
                    createdAtEpochMillis = 123000L
                ),
                com.landsofjail.assistant.model.ProgressionObjective(
                    id = "legacy-secondary-goal",
                    domain = com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                    targetId = "main_lab",
                    targetLevel = 9,
                    isPrimary = false,
                    createdAtEpochMillis = 123100L
                )
            ),
            levels = listOf(
                com.landsofjail.assistant.model.ProgressionLevelRecord(
                    itemId = "wardens_office",
                    level = 7,
                    confirmed = true,
                    updatedAtEpochMillis = 123456L
                )
            )
        )
        val legacyStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        legacyStore.edit { values ->
            values[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(legacyCoach)
        }
        // Match the historical preferencesDataStore("progression_profile_<id>") path.
        // This catches accidentally appending .preferences_pb twice in the migration helper.
        val expectedLegacyFile = File(
            context.filesDir,
            "datastore/progression_profile_$profileId.preferences_pb"
        )
        val doubleExtensionFile = File(
            context.filesDir,
            "datastore/progression_profile_$profileId.preferences_pb.preferences_pb"
        )
        assertTrue(expectedLegacyFile.isFile)
        assertFalse(doubleExtensionFile.exists())

        val archive = File(context.cacheDir, "legacy-coach-datastore.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        val targetKey = "progression_profile_$profileId"
        val migrationKey = "progression_profile_migrated_$profileId"
        val exportedCoach = prefs.getString(targetKey, null)
        val exportedDecoded = exportedCoach?.let {
            ProgressionProfileCodec.decodeOrNull(it, profileId)
        }
        assertNotNull(exportedDecoded)
        assertEquals(legacyCoach.profileId, exportedDecoded!!.profileId)
        assertEquals(legacyCoach.objectives, exportedDecoded.objectives)
        assertEquals(legacyCoach.primaryObjective, exportedDecoded.primaryObjective)
        assertEquals(legacyCoach.levels, exportedDecoded.levels)
        assertEquals(
            legacyCoach.confirmedLevel("wardens_office"),
            exportedDecoded.confirmedLevel("wardens_office")
        )
        assertTrue(exportedDecoded.calculatorObservations.isNotEmpty())
        assertTrue(prefs.getBoolean(migrationKey, false))

        prefs.edit()
            .remove(targetKey)
            .remove(migrationKey)
            .putString("player_profiles_v1", "[]")
            .remove("active_profile_id")
            .commit()
        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        val restoredCoach = prefs.getString(targetKey, null)
        val restoredDecoded = restoredCoach?.let {
            ProgressionProfileCodec.decodeOrNull(it, profileId)
        }
        assertNotNull(restoredDecoded)
        assertEquals(legacyCoach.profileId, restoredDecoded!!.profileId)
        assertEquals(legacyCoach.objectives, restoredDecoded.objectives)
        assertEquals(legacyCoach.primaryObjective, restoredDecoded.primaryObjective)
        assertEquals(legacyCoach.levels, restoredDecoded.levels)
        assertEquals(
            legacyCoach.confirmedLevel("wardens_office"),
            restoredDecoded.confirmedLevel("wardens_office")
        )
        assertTrue(restoredDecoded.calculatorObservations.any { observation ->
            observation.fieldKey == "progression:level:warden_office" &&
                observation.value == "7" &&
                observation.manualOverride
        })
        assertTrue(prefs.getBoolean(migrationKey, false))
    }

    @Test
    fun zipRestoreMarksCoachMigrationCompleteWhenSourceHasNoCoachData() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(
                listOf(SavedPlayerProfile(id = "profile-main", name = "Profil"))
            ))
            .putString("active_profile_id", "profile-main")
            .commit()
        val archive = File(context.cacheDir, "coach-empty-transfer.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        val stale = ProgressionProfileCodec.encode(ProgressionPlayerProfile(profileId = "profile-main"))
        context.getSharedPreferences("progression_profile_profile-main", Context.MODE_PRIVATE)
            .edit().putString("profile", stale).commit()
        prefs.edit()
            .remove("progression_profile_migrated_profile-main")
            .remove("progression_profile_profile-main")
            .putString("player_profiles_v1", "[]")
            .remove("active_profile_id")
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertTrue(prefs.getBoolean("progression_profile_migrated_profile-main", false))
        assertEquals(null, prefs.getString("progression_profile_profile-main", null))
        // The old per-profile file may still exist, but the migration marker prevents
        // stale destination Coach data from being re-imported on screen load.
        assertNotNull(context.getSharedPreferences(
            "progression_profile_profile-main", Context.MODE_PRIVATE
        ).getString("profile", null))
    }

    @Test
    fun profilesWrittenBeforeAllianceWorkspaceFieldStillDecode() {
        val legacyProfile = """{"id":"legacy","name":"Ancien profil","heroes":[],"robots":[],"resources":[]}"""
        val decoded = json.decodeFromString<SavedPlayerProfile>(legacyProfile)
        assertEquals("legacy", decoded.id)
        assertEquals(AllianceWorkspace(), decoded.allianceWorkspace)
    }

    @Test
    fun physicalArchiveStreamLimitRejectsTrailingPadding() {
        val limited = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5)), 4)
        val buffer = ByteArray(8)
        assertEquals(4, limited.read(buffer))
        val failure = runCatching { limited.read() }
        assertTrue(failure.exceptionOrNull() is IOException)
    }

    @Test
    fun zeroBytePhysicalArchiveLimitAcceptsOnlyAnEmptySource() {
        val empty = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf()), 0)
        assertEquals(-1, empty.read())

        val nonEmpty = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1)), 0)
        assertTrue(runCatching { nonEmpty.read() }.exceptionOrNull() is IOException)
    }

    @Test
    fun boundedArchiveStreamForcesProgressAfterZeroLengthBulkRead() {
        val source = object : InputStream() {
            private val bytes = byteArrayOf(7, 8, 9)
            private var position = 0
            private var firstBulkRead = true

            override fun read(): Int =
                if (position >= bytes.size) -1 else bytes[position++].toInt() and 0xff

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (firstBulkRead) {
                    firstBulkRead = false
                    return 0
                }
                if (position >= bytes.size) return -1
                val count = minOf(length, bytes.size - position)
                System.arraycopy(bytes, position, buffer, offset, count)
                position += count
                return count
            }
        }
        val bounded = MaxBytesInputStream(source, 3)
        val output = ByteArrayOutputStream()
        bounded.copyTo(output)
        assertArrayEquals(byteArrayOf(7, 8, 9), output.toByteArray())
        assertEquals(-1, bounded.read())
    }

    @Test
    fun boundedArchiveStreamRejectsInvalidBufferRanges() {
        val limited = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 3)
        val buffer = ByteArray(3)
        assertTrue(runCatching { limited.read(buffer, -1, 1) }.exceptionOrNull() is IndexOutOfBoundsException)
        assertTrue(runCatching { limited.read(buffer, 1, 3) }.exceptionOrNull() is IndexOutOfBoundsException)
        assertEquals(3, limited.read(buffer, 0, 3))
        assertArrayEquals(byteArrayOf(1, 2, 3), buffer)
    }

    @Test
    fun physicalArchiveStreamLimitCannotBeBypassedWithSkip() {
        val limited = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5)), 4)
        assertEquals(4L, limited.skip(4))
        val failure = runCatching { limited.skip(1) }
        assertTrue(failure.exceptionOrNull() is IOException)
    }

    @Test
    fun physicalArchiveStreamDoesNotAllowMarkResetToDesynchronizeLimit() {
        val limited = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5)), 4)
        assertFalse(limited.markSupported())
        limited.mark(4)
        assertEquals(4, limited.read(ByteArray(4)))
        val failure = runCatching { limited.reset() }
        assertTrue(failure.exceptionOrNull() is IOException)
        assertTrue(runCatching { limited.read() }.exceptionOrNull() is IOException)
    }

    @Test
    fun boundedPhysicalReadChecksBytesAfterZipParserWouldStop() {
        val source = ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5))
        val limited = MaxBytesInputStream(source, 4)
        val copied = ByteArrayOutputStream()
        val failure = runCatching { limited.copyTo(copied) }
        assertTrue(failure.exceptionOrNull() is IOException)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), copied.toByteArray())
    }

    @Test
    fun backupImageRetentionUsesTheSame48HourBoundaryAndFailsClosedForUnknownDates() {
        val now = 1_800_000_000_000L
        val recent = now - 48L * 60L * 60L * 1000L + 1L
        val boundary = now - 48L * 60L * 60L * 1000L
        val expired = now - 48L * 60L * 60L * 1000L - 1L

        assertTrue(shouldIncludeBackupAnalysisImage(recent, now))
        assertTrue(shouldIncludeBackupAnalysisImage(boundary, now))
        assertFalse(shouldIncludeBackupAnalysisImage(expired, now))
        assertTrue(shouldIncludeBackupAnalysisImage(null, now))
        assertTrue(shouldIncludeBackupAnalysisImage(-1L, now))
        assertTrue(shouldIncludeBackupAnalysisImage(now + 1L, now))

        val profile = SavedPlayerProfile(
            id = "retention01",
            name = "Profil",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "expired",
                    analyzedAtIso = java.time.Instant.ofEpochMilli(now).toString(),
                    sourceCapturedAtEpochMillis = expired,
                    imageUriString = "file:///expired.jpg",
                    resumeCapture = "Texte OCR conservé"
                ),
                ScreenshotAnalysis(
                    id = "recent",
                    analyzedAtIso = java.time.Instant.ofEpochMilli(now).toString(),
                    sourceCapturedAtEpochMillis = recent,
                    imageUriString = "file:///recent.jpg"
                )
            )
        )
        val sanitized = withoutExpiredBackupAnalysisImages(listOf(profile), now).single()
        assertEquals("", sanitized.analyses[0].imageUriString)
        assertEquals("Texte OCR conservé", sanitized.analyses[0].resumeCapture)
        assertEquals("file:///recent.jpg", sanitized.analyses[1].imageUriString)
    }

    @Test
    fun zipImportDoesNotRestoreImageWhoseAnalysisExpiredAfterExport() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(9, 8, 7, 6, 5, 4)
        val sourceImage = File(context.cacheDir, "expired-after-export.jpg").apply {
            writeBytes(imageBytes)
        }
        val now = System.currentTimeMillis()
        val recentAtExport = java.time.Instant.ofEpochMilli(now).toString()
        val profile = SavedPlayerProfile(
            id = "expired01",
            name = "Profil expiration",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "analysis-expired",
                    analyzedAtIso = recentAtExport,
                    sourceCapturedAtEpochMillis = now,
                    imageUriString = Uri.fromFile(sourceImage).toString(),
                    resumeCapture = "Texte OCR à conserver"
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit())

        val originalArchive = File(context.cacheDir, "retention-source.zip")
        val expiredArchive = File(context.cacheDir, "retention-expired.zip")
        try {
            val exported = PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(originalArchive))
            assertEquals(1, exported.images)

            val entries = linkedMapOf<String, ByteArray>()
            ZipInputStream(originalArchive.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries[entry.name] = zip.readBytes()
                    zip.closeEntry()
                }
            }
            val profilesJson = JSONObject(String(requireNotNull(entries["profiles.json"]), Charsets.UTF_8))
            val profilesArray = profilesJson.getJSONArray("profiles")
            val analyses = profilesArray.getJSONObject(0).getJSONArray("analyses")
            val expiredAt = java.time.Instant.ofEpochMilli(
                System.currentTimeMillis() - 49L * 60L * 60L * 1000L
            ).toString()
            analyses.getJSONObject(0).put("sourceCapturedAtEpochMillis",
                System.currentTimeMillis() - 49L * 60L * 60L * 1000L)
            val updatedProfilesBytes = profilesJson.toString().toByteArray(Charsets.UTF_8)
            entries["profiles.json"] = updatedProfilesBytes

            val manifest = JSONObject(String(requireNotNull(entries["manifest.json"]), Charsets.UTF_8))
            val checksums = manifest.getJSONObject("checksums_sha256")
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(updatedProfilesBytes)
                .joinToString("") { byte -> "%02x".format(byte) }
            checksums.put("profiles.json", digest)
            entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)

            ZipOutputStream(expiredArchive.outputStream().buffered()).use { zip ->
                entries.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }

            assertTrue(prefs.edit()
                .putString("player_profiles_v1", "[]")
                .putString("active_profile_id", "")
                .commit())
            val restored = PlayerProfileBackupArchive.importFromInputLocked(
                context,
                { expiredArchive.inputStream() }
            )
            assertEquals(1, restored.profiles)
            assertEquals(0, restored.images)

            val restoredProfile = json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", "[]")!!
            ).single()
            assertEquals("Texte OCR à conserver", restoredProfile.analyses.single().resumeCapture)
            assertEquals("", restoredProfile.analyses.single().imageUriString)
        } finally {
            sourceImage.delete()
            originalArchive.delete()
            expiredArchive.delete()
        }
    }

    @Test
    fun exportAndImportRestoresAllProfilesAndImageAndPreservesLocalSecret() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(1, 3, 5, 7, 9, 11)
        val sourceImage = File(context.cacheDir, "source-capture.jpg").apply {
            writeBytes(imageBytes)
        }
        val profiles = listOf(
            SavedPlayerProfile(
                id = "profile-main",
                name = "Compte principal",
                languageCode = "ru",
                playerRoleName = "ASSAUT_DPS",
                heroes = listOf(HeroRecord(nom = "ADA", niveau = 5, niveauTexte = "5", rarete = "Légendaire")),
                robots = listOf(RobotRecord(nom = "Hercules Alpha", niveau = "12", puissance = "1.2M")),
                resources = listOf(ResourceRecord(nom = "Nourriture", quantiteTexte = "5B", quantiteNumerique = 5_000_000_000.0)),
                currentPower = PowerMetric(puissanceTotaleTexte = "250M", puissanceTotaleNumerique = 250_000_000L, niveauPrisonOuQG = "30"),
                forticladLevel = 4,
                forticladBuildings = mapOf("wardens_office" to ForticladBuildingProgress(level = 3, completedStages = 2, targetLevel = 5)),
                forticladLabProgress = mapOf("combat" to ForticladLabProgress(tier1 = 2, tier2 = listOf(1, 2, 3, 4), tier3 = 5, tier4 = true, tier5 = listOf(6, 7))),
                eventRecords = listOf(
                    EventProgressRecord(
                        id = "event-1",
                        eventId = "TRIAL_CAGE",
                        eventName = "Trial Cage",
                        date = "11/12/2026",
                        score = "12.5M dégâts",
                        notes = "ADA + Edwin",
                        updatedAtIso = "2026-12-11T12:00:00Z"
                    )
                ),
                svsPreparationChecks = listOf(true, false, true, true, false),
                objectivePower = "250M",
                objectiveTroops = "12M",
                objectiveResources = "5B nourriture",
                cloudAllianceId = "31111111-2222-4333-8444-555555555555",
                allianceWorkspace = AllianceWorkspace(
                    server = "311",
                    allianceName = "YRo",
                    ownProfile = AlliancePlayerProfile(playerName = "Joueur source", rank = AllianceRank.R5),
                    members = listOf(AlliancePlayerProfile(id = "member-1", playerName = "Membre source"))
                ),
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "analysis-1",
                        imageUriString = Uri.fromFile(sourceImage).toString(),
                        resumeCapture = "Capture de test"
                    )
                )
            ),
            SavedPlayerProfile(
                id = "profile-alt",
                name = "Compte secondaire",
                gorillaRuns = listOf(
                    GorillaDamageRecord(
                        id = "gorilla-1",
                        date = "2026-12-10",
                        gorilla = "Test",
                        damage = 123,
                        shield = 0,
                        bomber = 15,
                        shooter = 85
                    )
                )
            )
        )
        context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
            .edit()
            .putString("alliance_workspace", """{"ownProfile":{"playerName":"Joueur legacy"}}""")
            .putString("cloud_alliance_id", "12345678-1234-1234-1234-123456789abc")
            .putString("auth_token", "never-export-this")
            .putString("api_key", "never-export-api-key")
            .putString("service_credential", "never-export-credential")
            .putString("authorization_bearer", "never-export-bearer")
            .putString("session_cookie", "never-export-cookie")
            .putString("private_key", "never-export-private-key")
            .putString("accessKey", "never-export-access-key")
            .putString("jwt", "never-export-jwt")
            .commit()
        context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
            .edit()
            .putInt("minutes_g1", 45)
            .commit()
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "profile-alt")
            .putString("gorilla_damage_log_v1", "[]")
            .putString("routine_items_v1", """[{"id":"g1","minutes":135,"enabled":true,"endsAtMs":1800000000000,"pausedRemainingMs":null,"durationInput":"135"}]""")
            .putString("goal_power", "125M")
            .putString("goal_troops", "80M")
            .putString("goal_resources", "900M")
            .putBoolean("svs_prep_check_0", true)
            .putBoolean("svs_prep_check_4", true)
            .putString("auth_token", "keep-local-only")
            .commit()

        val archive = File(context.cacheDir, "profiles-backup.zip")
        val exported = PlayerProfileBackupArchive.exportToUri(
            context,
            Uri.fromFile(archive)
        )
        assertEquals(2, exported.profiles)
        assertEquals(1, exported.images)
        assertTrue(exported.verifiedArchiveSha256.matches(Regex("[0-9a-f]{64}")))
        assertEquals(setOf("profile-main", "profile-alt"), exported.profileFingerprints.keys)
        val fingerprintJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        assertEquals(
            ProfileOwnershipRegistry.fingerprint(fingerprintJson.encodeToString(profiles.first { it.id == "profile-main" })),
            exported.profileFingerprints["profile-main"]
        )
        assertEquals(
            ProfileOwnershipRegistry.fingerprint(fingerprintJson.encodeToString(profiles.first { it.id == "profile-alt" })),
            exported.profileFingerprints["profile-alt"]
        )

        prefs.edit()
            .putString("player_profiles_v1", "[]")
            .putString("active_profile_id", "profile-main")
            .putString("goal_power", "999M")
            .putString("goal_troops", "0")
            .putString("goal_resources", "0")
            .putBoolean("svs_prep_check_0", false)
            .putBoolean("svs_prep_check_4", false)
            .remove("routine_items_v1")
            .commit()

        val imported = PlayerProfileBackupArchive.importFromUri(
            context,
            Uri.fromFile(archive)
        )
        assertEquals(2, imported.profiles)
        assertEquals(1, imported.images)
        assertTrue(imported.createdAt.isNotBlank())
        assertEquals("", imported.verifiedArchiveSha256)
        assertTrue(imported.profileFingerprints.isEmpty())
        assertEquals("keep-local-only", prefs.getString("auth_token", null))
        assertEquals("profile-alt", prefs.getString("active_profile_id", null))
        assertEquals(
            "12345678-1234-1234-1234-123456789abc",
            prefs.getString("restored_cloud_alliance_id", null)
        )
        assertFalse(prefs.getBoolean("profile_cloud_alliance_migrated_v1", true))
        assertEquals("125M", prefs.getString("goal_power", null))
        assertEquals("80M", prefs.getString("goal_troops", null))
        assertEquals("900M", prefs.getString("goal_resources", null))
        assertTrue(prefs.getBoolean("svs_prep_check_0", false))
        assertTrue(prefs.getBoolean("svs_prep_check_4", false))
        val restoredProfiles = json.decodeFromString<List<SavedPlayerProfile>>(
            prefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals(
            123L,
            restoredProfiles.single { it.id == "profile-alt" }.gorillaRuns.single().damage
        )
        val legacyAccount = prefs.getString("legacy_account_preferences_v1", "").orEmpty()
        val legacyRoutine = prefs.getString("legacy_routine_preferences_v1", "").orEmpty()
        assertTrue(legacyAccount.contains("alliance_workspace"))
        assertFalse(legacyAccount.contains("never-export-this"))
        listOf(
            "never-export-api-key",
            "never-export-credential",
            "never-export-bearer",
            "never-export-cookie",
            "never-export-private-key",
            "never-export-access-key",
            "never-export-jwt"
        ).forEach { secretValue -> assertFalse(legacyAccount.contains(secretValue)) }
        assertTrue(legacyRoutine.contains("minutes_g1"))
        val restoredRoutines = org.json.JSONArray(prefs.getString("routine_items_v1", "[]"))
        assertEquals(135, restoredRoutines.getJSONObject(0).getInt("minutes"))
        assertEquals(1_800_000_000_000L, restoredRoutines.getJSONObject(0).getLong("endsAtMs"))

        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            prefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals(listOf("profile-main", "profile-alt"), restored.map { it.id })
        assertEquals("ru", restored.first().languageCode)
        assertEquals("ASSAUT_DPS", restored.first().playerRoleName)
        assertEquals("ADA", restored.first().heroes.single().nom)
        assertEquals(5, restored.first().heroes.single().niveau)
        assertEquals("Hercules Alpha", restored.first().robots.single().nom)
        assertEquals("1.2M", restored.first().robots.single().puissance)
        assertEquals("Nourriture", restored.first().resources.single().nom)
        assertEquals(5_000_000_000.0, restored.first().resources.single().quantiteNumerique!!, 0.0)
        assertEquals(250_000_000L, restored.first().currentPower?.puissanceTotaleNumerique)
        assertEquals(4, restored.first().forticladLevel)
        assertEquals(ForticladBuildingProgress(level = 3, completedStages = 2, targetLevel = 5), restored.first().forticladBuildings["wardens_office"])
        assertEquals(ForticladLabProgress(tier1 = 2, tier2 = listOf(1, 2, 3, 4), tier3 = 5, tier4 = true, tier5 = listOf(6, 7)), restored.first().forticladLabProgress["combat"])
        assertEquals("311", restored.first().allianceWorkspace.server)
        assertEquals("YRo", restored.first().allianceWorkspace.allianceName)
        assertEquals(AllianceRank.R5, restored.first().allianceWorkspace.ownProfile.rank)
        assertEquals("Membre source", restored.first().allianceWorkspace.members.single().playerName)
        assertEquals("12.5M dégâts", restored.first().eventRecords.single().score)
        assertEquals("ADA + Edwin", restored.first().eventRecords.single().notes)
        assertEquals(listOf(true, false, true, true, false), restored.first().svsPreparationChecks)
        assertEquals("250M", restored.first().objectivePower)
        assertEquals("12M", restored.first().objectiveTroops)
        assertEquals("5B nourriture", restored.first().objectiveResources)
        assertEquals("31111111-2222-4333-8444-555555555555", restored.first().cloudAllianceId)
        assertEquals("", restored.last().cloudAllianceId)
        assertEquals(List(5) { false }, restored.last().svsPreparationChecks)
        val restoredUri = Uri.parse(restored.first().analyses.single().imageUriString)
        val restoredBytes = context.contentResolver.openInputStream(restoredUri)!!.use { it.readBytes() }
        assertArrayEquals(imageBytes, restoredBytes)
    }



    @Test
    fun exportAndImportPreservesPausedCustomizedRoutineTimer() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil")
        val pausedRoutine = """[{"id":"g1","title":"Routine personnalisée","subtitle":"Test de reprise","minutes":27,"enabled":true,"endsAtMs":null,"pausedRemainingMs":420000,"durationInput":"27"}]"""
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .putString("gorilla_damage_log_v1", "[]")
            .putString("routine_items_v1", pausedRoutine)
            .commit()

        val archive = File(context.cacheDir, "paused-custom-routine.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        prefs.edit().putString(
            "routine_items_v1",
            """[{"id":"g1","title":"Routine écrasée","subtitle":"","minutes":1,"enabled":false,"endsAtMs":null,"pausedRemainingMs":null,"durationInput":"1"}]"""
        ).commit()
        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        val restored = org.json.JSONArray(prefs.getString("routine_items_v1", "[]"))
            .getJSONObject(0)
        assertEquals("Routine personnalisée", restored.getString("title"))
        assertEquals(27, restored.getInt("minutes"))
        assertEquals(true, restored.getBoolean("enabled"))
        assertTrue(restored.isNull("endsAtMs"))
        assertEquals(420000L, restored.getLong("pausedRemainingMs"))
        assertEquals("27", restored.getString("durationInput"))
        archive.delete()
    }

    @Test
    fun importingArchiveWithoutLegacyAccountDataClearsDestinationLegacySnapshot() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val accountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        accountPrefs.edit().clear().commit()
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Profil source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .putString("gorilla_damage_log_v1", "[]")
            .remove("legacy_account_preferences_v1")
            .commit()

        val archive = File(context.cacheDir, "source-without-legacy-account-data.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        prefs.edit()
            .putString(
                "legacy_account_preferences_v1",
                """{"alliance_workspace":{"type":"string","value":"ancienne tablette"}}"""
            )
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals("{}", prefs.getString("legacy_account_preferences_v1", null))
    }

    @Test
    fun importingArchiveWithoutRoutineDataClearsDestinationRoutineSchedule() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Profil source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .putString("gorilla_damage_log_v1", "[]")
            .remove("routine_items_v1")
            .commit()

        val archive = File(context.cacheDir, "source-without-routines.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        val staleTabletRoutine = """[{"id":"g1","minutes":999,"enabled":true,"endsAtMs":1800000000000,"pausedRemainingMs":null,"durationInput":"999"}]"""
        prefs.edit().putString("routine_items_v1", staleTabletRoutine).commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals("[]", prefs.getString("routine_items_v1", null))
    }

    @Test
    fun importingArchiveWithoutLegacyProgressClearsDestinationProgressPreferences() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Profil source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val archive = File(context.cacheDir, "source-without-legacy-progress.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        prefs.edit()
            .putString("goal_power", "999M")
            .putString("goal_troops", "888M")
            .putString("goal_resources", "777M")
            .putBoolean("svs_prep_check_0", true)
            .putBoolean("svs_prep_check_4", true)
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals(null, prefs.getString("goal_power", null))
        assertEquals(null, prefs.getString("goal_troops", null))
        assertEquals(null, prefs.getString("goal_resources", null))
        assertFalse(prefs.getBoolean("svs_prep_check_0", false))
        assertFalse(prefs.getBoolean("svs_prep_check_4", false))
    }

    @Test
    fun zipRoundTripPreservesDistinctConfirmedCoachProgressForEveryPlayerProfile() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profileMain = SavedPlayerProfile(id = "profile-main", name = "Profil principal")
        val profileAlt = SavedPlayerProfile(id = "profile-alt", name = "Profil secondaire")
        val mainCoach = ProgressionPlayerProfile(profileId = profileMain.id)
            .recordManualLevelValue("wardens_office", 17, 1_700L)
            .recordManualResourceValue("wood", 17_000L, 1_710L)
            .copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        id = "main-primary",
                        domain = com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                        targetId = "wardens_office",
                        targetLevel = 20,
                        isPrimary = true,
                        createdAtEpochMillis = 1_720L
                    )
                ),
                updatedAtEpochMillis = 1_720L
            )
        val altCoach = ProgressionPlayerProfile(profileId = profileAlt.id)
            .recordManualLevelValue("wardens_office", 8, 2_700L)
            .recordManualResourceValue("wood", 8_000L, 2_710L)
            .copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        id = "alt-primary",
                        domain = com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                        targetId = "main_lab",
                        targetLevel = 11,
                        isPrimary = true,
                        createdAtEpochMillis = 2_720L
                    )
                ),
                updatedAtEpochMillis = 2_720L
            )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profileMain, profileAlt)))
            .putString("active_profile_id", profileMain.id)
            .putString("progression_profile_${profileMain.id}", ProgressionProfileCodec.encode(mainCoach))
            .putString("progression_profile_${profileAlt.id}", ProgressionProfileCodec.encode(altCoach))
            .putBoolean("progression_profile_migrated_${profileMain.id}", true)
            .putBoolean("progression_profile_migrated_${profileAlt.id}", true)
            .commit()

        val archive = File(context.cacheDir, "distinct-coach-progress-roundtrip.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        // Simulate a clean destination tablet with unrelated local progression.
        val tabletOnly = ProgressionPlayerProfile(profileId = "tablet-only")
            .recordManualLevelValue("wardens_office", 99, 9_900L)
        prefs.edit()
            .putString("player_profiles_v1", "[]")
            .putString("active_profile_id", "tablet-only")
            .putString("progression_profile_tablet-only", ProgressionProfileCodec.encode(tabletOnly))
            .putBoolean("progression_profile_migrated_tablet-only", true)
            .remove("progression_profile_${profileMain.id}")
            .remove("progression_profile_${profileAlt.id}")
            .remove("progression_profile_migrated_${profileMain.id}")
            .remove("progression_profile_migrated_${profileAlt.id}")
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        val restoredMain = ProgressionProfileCodec.decodeOrNull(
            prefs.getString("progression_profile_${profileMain.id}", null), profileMain.id
        )!!
        val restoredAlt = ProgressionProfileCodec.decodeOrNull(
            prefs.getString("progression_profile_${profileAlt.id}", null), profileAlt.id
        )!!
        assertEquals(17, restoredMain.confirmedLevel("wardens_office"))
        assertEquals(17_000L, restoredMain.confirmedStock("wood"))
        assertEquals("main-primary", restoredMain.primaryObjective?.id)
        assertEquals(8, restoredAlt.confirmedLevel("wardens_office"))
        assertEquals(8_000L, restoredAlt.confirmedStock("wood"))
        assertEquals("alt-primary", restoredAlt.primaryObjective?.id)
        assertEquals(profileMain.id, prefs.getString("active_profile_id", null))
        assertEquals(null, prefs.getString("progression_profile_tablet-only", null))
    }

    @Test
    fun zipRestoreReplacesPerProfileCoachDataAndRemovesTabletOnlyProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfiles = listOf(
            SavedPlayerProfile(id = "profile-main", name = "Profil principal"),
            SavedPlayerProfile(id = "profile-alt", name = "Profil secondaire")
        )
        val mainCoach = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(profileId = "profile-main")
        )
        val altCoach = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(profileId = "profile-alt")
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(sourceProfiles))
            .putString("active_profile_id", "profile-main")
            .putString("progression_profile_profile-main", mainCoach)
            .putString("progression_profile_profile-alt", altCoach)
            .putBoolean("progression_profile_migrated_profile-main", true)
            .putBoolean("progression_profile_migrated_profile-alt", true)
            .commit()

        val archive = File(context.cacheDir, "per-profile-coach-transfer.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        val tabletOnlyCoach = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(profileId = "tablet-only")
        )
        prefs.edit()
            .putString("player_profiles_v1", "[]")
            .putString("active_profile_id", "tablet-only")
            .putString("progression_profile_tablet-only", tabletOnlyCoach)
            .putBoolean("progression_profile_migrated_tablet-only", true)
            .remove("progression_profile_profile-main")
            .remove("progression_profile_profile-alt")
            .remove("progression_profile_migrated_profile-main")
            .remove("progression_profile_migrated_profile-alt")
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals(mainCoach, prefs.getString("progression_profile_profile-main", null))
        assertEquals(altCoach, prefs.getString("progression_profile_profile-alt", null))
        assertTrue(prefs.getBoolean("progression_profile_migrated_profile-main", false))
        assertTrue(prefs.getBoolean("progression_profile_migrated_profile-alt", false))
        assertEquals(null, prefs.getString("progression_profile_tablet-only", null))
        assertFalse(prefs.getBoolean("progression_profile_migrated_tablet-only", false))
        assertEquals("profile-main", prefs.getString("active_profile_id", null))
    }

    @Test
    fun legacyPreferenceImportRejectsCredentialLikeKeys() {
        val validator = PlayerProfileBackupArchive::class.java.getDeclaredMethod(
            "validateLegacyPreferences", String::class.java
        ).apply { isAccessible = true }

        listOf(
            "api_key", "api-key", "service_credential", "authorization_bearer",
            "session_cookie", "private_key", "accessKey", "jwt"
        ).forEach { key ->
            val payload = org.json.JSONObject()
                .put(key, org.json.JSONObject().put("type", "string").put("value", "secret"))
                .toString()
            val result = runCatching { validator.invoke(PlayerProfileBackupArchive, payload) }
            assertTrue("Sensitive preference key must be rejected: $key", result.isFailure)
        }
    }

    @Test
    fun backupProfileCountHasAnExplicitUpperBound() {
        PlayerProfileBackupArchive.validateProfileCount(1)
        PlayerProfileBackupArchive.validateProfileCount(PlayerProfileBackupArchive.MAX_PROFILES)
        assertTrue(
            runCatching {
                PlayerProfileBackupArchive.validateProfileCount(PlayerProfileBackupArchive.MAX_PROFILES + 1)
            }.isFailure
        )
        assertTrue(runCatching { PlayerProfileBackupArchive.validateProfileCount(0) }.isFailure)
    }

    @Test
    fun legacyFlatPreferencesMigrateIntoTheCurrentPlayerProfile() {
        val legacy = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        val oldAnalyses = listOf(
            ScreenshotAnalysis(
                id = "legacy-analysis",
                resumeCapture = "Historique conservé",
                robots = listOf(RobotRecord(nom = "Robot legacy"))
            )
        )
        legacy.edit()
            .putString("analyses", json.encodeToString(oldAnalyses))
            .putString("pending_background_analyses", json.encodeToString(
                listOf(ScreenshotAnalysis(id = "pending-analysis", resumeCapture = "En attente"))
            ))
            .putString("heroes", json.encodeToString(listOf(HeroRecord(nom = "Héros legacy", niveauTexte = "80"))))
            .putString("resources", json.encodeToString(listOf(ResourceRecord(nom = "Vivres", quantiteTexte = "1M"))))
            .putString("current_power", json.encodeToString(PowerMetric(puissanceTotaleTexte = "12M")))
            .putString(
                "alliance_workspace",
                json.encodeToString(
                    AllianceWorkspace(
                        server = "311",
                        allianceName = "YRo",
                        ownProfile = AlliancePlayerProfile(playerName = "Ancien joueur", rank = AllianceRank.R5),
                        members = listOf(AlliancePlayerProfile(playerName = "Membre historique"))
                    )
                )
            )
            .putString("vip_level", "VIP 8")
            .commit()

        val migrated = LegacyProfileMigration.migrateIfNeeded(context, emptyList(), json)

        assertEquals(1, migrated.size)
        assertEquals("Ancien joueur", migrated.single().name)
        assertEquals("311", migrated.single().allianceWorkspace.server)
        assertEquals("YRo", migrated.single().allianceWorkspace.allianceName)
        assertEquals(AllianceRank.R5, migrated.single().allianceWorkspace.ownProfile.rank)
        assertEquals("Membre historique", migrated.single().allianceWorkspace.members.single().playerName)
        assertEquals(2, migrated.single().analyses.size)
        assertEquals("legacy-analysis", migrated.single().analyses.first().id)
        assertEquals("Héros legacy", migrated.single().heroes.single().nom)
        assertEquals("Vivres", migrated.single().resources.single().nom)
        assertEquals("12M", migrated.single().currentPower?.puissanceTotaleTexte)
        assertEquals("Robot legacy", migrated.single().robots.single().nom)
        assertEquals("VIP 8", legacy.getString("vip_level", null))
    }

    @Test
    fun legacyAllianceWorkspaceIsAddedWithoutReplacingExistingProfileData() {
        val legacy = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        val workspace = AllianceWorkspace(
            server = "311",
            allianceName = "YRo",
            ownProfile = AlliancePlayerProfile(playerName = "Joueur existant"),
            members = listOf(AlliancePlayerProfile(playerName = "Membre cloud"))
        )
        legacy.edit().putString("alliance_workspace", json.encodeToString(workspace)).commit()
        val existing = SavedPlayerProfile(
            id = "existing",
            name = "Profil déjà migré",
            heroes = listOf(HeroRecord(nom = "Héros conservé", niveauTexte = "90"))
        )

        val migrated = LegacyProfileMigration.migrateIfNeeded(context, listOf(existing), json)

        assertEquals(1, migrated.size)
        assertEquals("Profil déjà migré", migrated.single().name)
        assertEquals("Héros conservé", migrated.single().heroes.single().nom)
        assertEquals("YRo", migrated.single().allianceWorkspace.allianceName)
        assertEquals("Membre cloud", migrated.single().allianceWorkspace.members.single().playerName)
    }

    @Test
    fun restoredProfilesAreNotMixedWithDestinationLegacyPreferences() {
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        profilePrefs.edit().putBoolean("legacy_profile_migration_blocked_v1", true).commit()
        val legacy = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        legacy.edit()
            .putString("heroes", json.encodeToString(listOf(HeroRecord(nom = "Ancien appareil", niveauTexte = "90"))))
            .commit()
        val restored = listOf(SavedPlayerProfile(id = "source01", name = "Profil source"))

        val result = LegacyProfileMigration.migrateIfNeeded(context, restored, json)

        assertEquals(restored, result)
        assertTrue(result.single().heroes.isEmpty())
    }

    @Test
    fun legacyMigrationIgnoresPreferencesWithUnexpectedStoredTypes() {
        val legacy = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        legacy.edit()
            .putString("alliance_workspace", "{\"ownProfile\":{\"playerName\":\"Joueur conservé\"}}")
            .putInt("heroes", 17)
            .putBoolean("resources", true)
            .putLong("current_power", 99L)
            .commit()

        val result = runCatching {
            LegacyProfileMigration.migrateIfNeeded(context, emptyList(), json)
        }

        assertTrue("Legacy migration must not crash on wrong preference types", result.isSuccess)
        assertEquals("Joueur conservé", result.getOrThrow().single().name)
        assertTrue(result.getOrThrow().single().heroes.isEmpty())
        assertTrue(result.getOrThrow().single().resources.isEmpty())
        assertEquals(17, legacy.getInt("heroes", -1))
    }

    @Test
    fun invalidArchiveDoesNotReplaceExistingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val original = json.encodeToString(listOf(SavedPlayerProfile(id = "keep", name = "À conserver")))
        prefs.edit()
            .putString("player_profiles_v1", original)
            .putString("active_profile_id", "keep")
            .commit()

        val invalidArchive = File(context.cacheDir, "invalid-backup.zip").apply {
            writeBytes("not a ZIP archive".toByteArray())
        }
        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(invalidArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(original, prefs.getString("player_profiles_v1", null))
        assertEquals("keep", prefs.getString("active_profile_id", null))
    }

    @Test
    fun importingArchiveWithoutLegacyAllianceIdDoesNotAdoptDestinationTabletId() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val destinationAccountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        destinationAccountPrefs.edit().clear().commit()
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .remove("restored_cloud_alliance_id")
            .commit()

        val archive = File(context.cacheDir, "backup-without-legacy-alliance.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        prefs.edit()
            .putString("restored_cloud_alliance_id", "31111111-2222-4333-8444-555555555555")
            .commit()
        destinationAccountPrefs.edit()
            .putString("cloud_alliance_id", "aaaaaaaa-2222-4333-8444-555555555555")
            .commit()

        PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals(null, prefs.getString("restored_cloud_alliance_id", null))
        assertTrue(prefs.getBoolean("profile_cloud_alliance_migrated_v1", false))
        // The destination value may remain in legacy storage, but the one-time migration
        // is permanently marked complete so it cannot be attached to the imported profile.
        assertEquals(
            "aaaaaaaa-2222-4333-8444-555555555555",
            destinationAccountPrefs.getString("cloud_alliance_id", null)
        )
        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            prefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals("", restored.single().cloudAllianceId)
    }

    @Test
    fun modifiedArchivePayloadIsRejectedBeforeReplacingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .commit()

        val originalArchive = File(context.cacheDir, "valid-backup.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(originalArchive))
        val tamperedArchive = File(context.cacheDir, "tampered-backup.zip")
        ZipInputStream(originalArchive.inputStream()).use { input ->
            ZipOutputStream(tamperedArchive.outputStream()).use { output ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val bytes = input.readBytes()
                    output.putNextEntry(ZipEntry(entry.name))
                    output.write(
                        if (entry.name == "profiles.json") bytes + byteArrayOf(32) else bytes
                    )
                    output.closeEntry()
                    input.closeEntry()
                }
            }
        }

        val keepProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "keep", name = "Do not replace"))
        )
        prefs.edit()
            .putString("player_profiles_v1", keepProfiles)
            .putString("active_profile_id", "keep")
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(tamperedArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(keepProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("keep", prefs.getString("active_profile_id", null))
    }

    @Test
    fun exportFailsWhenAReferencedImageIsUnavailable() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profiles = listOf(
            SavedPlayerProfile(
                id = "profile-main",
                name = "Compte principal",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "missing-image",
                        imageUriString = Uri.fromFile(File(context.cacheDir, "does-not-exist.jpg")).toString()
                    )
                )
            )
        )
        val raw = json.encodeToString(profiles)
        prefs.edit()
            .putString("player_profiles_v1", raw)
            .putString("active_profile_id", "profile-main")
            .commit()

        val archive = File(context.cacheDir, "incomplete-backup.zip")
        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
        }

        assertTrue(result.isFailure)
        assertEquals(raw, prefs.getString("player_profiles_v1", null))
        assertFalse(archive.exists() && archive.length() > 0L)
    }

    @Test
    fun truncatedZipCentralDirectoryIsRejectedWithoutReplacingTabletProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val tabletProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "tablet01", name = "Profil tablette"))
        )
        prefs.edit()
            .putString("player_profiles_v1", tabletProfiles)
            .putString("active_profile_id", "tablet01")
            .commit()

        val completeZip = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write("{}".toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("profiles.json"))
                zip.write("{}".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        // A ZIP without its end-of-central-directory record can still be partially
        // traversed by ZipInputStream; it must not be accepted as a complete backup.
        val truncated = File(context.cacheDir, "truncated-central-directory.zip")
        truncated.writeBytes(completeZip.copyOf(completeZip.size - 22))

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(truncated))
        }

        assertTrue("A ZIP missing its central-directory terminator must be rejected", result.isFailure)
        assertEquals(tabletProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet01", prefs.getString("active_profile_id", null))
        assertTrue(
            "Truncated ZIP rejection must also clean the staged source",
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-import-check-") && it.name.endsWith(".zip")
            }
        )
    }

    @Test
    fun interruptedSourceStreamRemovesPartialStagingFiles() {
        val delivered = AtomicBoolean(false)
        val closed = AtomicBoolean(false)
        val interrupted = object : InputStream() {
            override fun read(): Int {
                if (delivered.compareAndSet(false, true)) return 0x50
                throw IOException("Simulated interruption while staging source archive")
            }

            override fun close() {
                closed.set(true)
            }
        }

        val failure = runCatching {
            PlayerProfileBackupArchive.importFromInputLocked(context, openSource = { interrupted })
        }

        assertTrue("An interrupted source stream must fail the import", failure.exceptionOrNull() is IOException)
        assertTrue("The source stream must be closed after interruption", closed.get())
        assertTrue(
            "An interrupted source copy must remove its staged ZIP",
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-import-check-") && it.name.endsWith(".zip")
            }
        )
        assertTrue(
            "An interrupted source copy must not leave staged profile or image files",
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && (
                    (it.name.startsWith("loj-import-profiles-") && it.name.endsWith(".tmp")) ||
                        (it.name.startsWith("loj-import-image-") && it.name.endsWith(".tmp"))
                    )
            }
        )
    }

    @Test
    fun rejectedImportRemovesItsStagedSourceArchive() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val tabletProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "tablet01", name = "Profil tablette"))
        )
        prefs.edit()
            .putString("player_profiles_v1", tabletProfiles)
            .putString("active_profile_id", "tablet01")
            .commit()
        val invalidSource = File(context.cacheDir, "not-a-valid-profile-backup.zip").apply {
            writeBytes("not a ZIP archive".toByteArray())
        }

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(invalidSource))
        }

        assertTrue(result.isFailure)
        assertEquals(tabletProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet01", prefs.getString("active_profile_id", null))
        assertTrue(
            "Rejected import must remove its temporary staged ZIP",
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-import-check-") && it.name.endsWith(".zip")
            }
        )
    }

    @Test
    fun startupCleanupDeletesOnlyUnreferencedRestoredImages() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val folder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val retained = File(folder, "a".repeat(64) + ".bin").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val orphan = File(folder, "b".repeat(64) + ".bin").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val interruptedTemporary = File(folder, "c".repeat(64) + ".tmp").apply { writeBytes(byteArrayOf(7)) }
        val interruptedExport = File(context.cacheDir, "loj-profile-backup-interrupted.zip").apply {
            writeBytes(byteArrayOf(10, 11, 12))
        }
        val interruptedImport = File(context.cacheDir, "loj-import-check-interrupted.zip").apply {
            writeBytes(byteArrayOf(13, 14, 15))
        }
        val interruptedExportImage = File(context.cacheDir, "loj-export-image-interrupted.tmp").apply {
            writeBytes(byteArrayOf(22, 23))
        }
        val interruptedExportProfiles = File(context.cacheDir, "loj-export-profiles-interrupted.tmp").apply {
            writeBytes(byteArrayOf(26, 27))
        }
        val interruptedImportImage = File(context.cacheDir, "loj-import-image-interrupted.tmp").apply {
            writeBytes(byteArrayOf(24, 25))
        }
        val interruptedImportProfiles = File(context.cacheDir, "loj-import-profiles-interrupted.tmp").apply {
            writeBytes(byteArrayOf(28, 29))
        }
        val unrelatedZip = File(context.cacheDir, "user-document.zip").apply {
            writeBytes(byteArrayOf(16, 17, 18))
        }
        val unrelatedTemp = File(folder, "user-note.tmp").apply {
            writeBytes(byteArrayOf(19, 20, 21))
        }
        val profiles = listOf(
            SavedPlayerProfile(
                id = "profile-main",
                name = "Profil conservé",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "analysis-retained",
                        imageUriString = Uri.fromFile(retained).toString()
                    )
                )
            )
        )
        prefs.edit().putString("player_profiles_v1", json.encodeToString(profiles)).commit()

        val deleted = PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)

        assertEquals(8, deleted)
        assertTrue(retained.exists())
        assertFalse(orphan.exists())
        assertFalse(interruptedTemporary.exists())
        assertFalse(interruptedExport.exists())
        assertFalse(interruptedImport.exists())
        assertFalse(interruptedExportImage.exists())
        assertFalse(interruptedExportProfiles.exists())
        assertFalse(interruptedImportImage.exists())
        assertFalse(interruptedImportProfiles.exists())
        assertTrue("Cleanup must leave unrelated cache ZIPs untouched", unrelatedZip.exists())
        assertTrue("Cleanup must leave unrelated files in the image folder untouched", unrelatedTemp.exists())
    }

    @Test
    fun startupCleanupDoesNotDeleteImagesWhenProfileDataIsUnreadable() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val folder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val possiblyReferenced = File(folder, "d".repeat(64) + ".bin").apply {
            writeBytes(byteArrayOf(8, 9))
        }
        prefs.edit().putString("player_profiles_v1", "{invalid-json").commit()

        val deleted = PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)

        assertEquals(0, deleted)
        assertTrue(possiblyReferenced.exists())
    }

    @Test
    fun startupCleanupPreservesImagesWhenProfilePreferenceHasWrongType() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val folder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val possiblyReferenced = File(folder, "e".repeat(64) + ".bin").apply {
            writeBytes(byteArrayOf(10, 11, 12))
        }
        prefs.edit().remove("player_profiles_v1").putInt("player_profiles_v1", 42).commit()

        val result = runCatching {
            PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)
        }

        assertTrue("Cleanup must not crash on a wrong preference type", result.isSuccess)
        assertEquals(0, result.getOrThrow())
        assertTrue("Unknown profile references require preserving images", possiblyReferenced.exists())
    }

    @Test
    fun startupCleanupPreservesImagesWhenLocalFileUriHasNoPath() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val folder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val possiblyReferenced = File(folder, "f".repeat(64) + ".bin").apply {
            writeBytes(byteArrayOf(21, 22, 23))
        }
        val profile = SavedPlayerProfile(
            id = "profile-main",
            name = "Profil",
            analyses = listOf(
                ScreenshotAnalysis(id = "malformed-local-reference", imageUriString = "file://")
            )
        )
        prefs.edit().putString("player_profiles_v1", json.encodeToString(listOf(profile))).commit()

        val deleted = PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)

        assertEquals(0, deleted)
        assertTrue("Malformed local references must prevent destructive image cleanup", possiblyReferenced.exists())
    }

    @Test
    fun exportRejectsMissingActiveProfileBeforeTouchingDestination() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        prefs.edit()
            .putString(
                "player_profiles_v1",
                json.encodeToString(listOf(SavedPlayerProfile(id = "profile-one", name = "Profil")))
            )
            .putString("active_profile_id", "missing-profile")
            .commit()
        val destination = File(context.cacheDir, "existing-backup.zip")
        val originalBytes = byteArrayOf(9, 8, 7, 6)
        destination.writeBytes(originalBytes)

        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destination))
        }

        assertTrue(result.isFailure)
        assertArrayEquals(originalBytes, destination.readBytes())
    }

    @Test
    fun exportRejectsDuplicateProfileIdsBeforeTouchingDestination() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        // Keep the duplicate ID valid in isolation so this test reaches the
        // duplicate-identity guard rather than failing the minimum-length check.
        val duplicateProfiles = listOf(
            SavedPlayerProfile(id = "same-id01", name = "Premier"),
            SavedPlayerProfile(id = "same-id01", name = "Second")
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(duplicateProfiles))
            .putString("active_profile_id", "same-id01")
            .commit()
        val destination = File(context.cacheDir, "existing-duplicate-backup.zip")
        val originalBytes = byteArrayOf(4, 3, 2, 1)
        destination.writeBytes(originalBytes)

        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destination))
        }

        assertTrue(result.isFailure)
        assertArrayEquals(originalBytes, destination.readBytes())
    }


    @Test
    fun onePreferencesMapSnapshotDoesNotMixAtomicProfileWrites() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val keys = listOf("player_profiles_v1", "active_profile_id", "gorilla_damage_log_v1")
        fun writeGeneration(value: String) {
            prefs.edit()
                .putString(keys[0], value)
                .putString(keys[1], value)
                .putString(keys[2], value)
                .commit()
        }

        writeGeneration("generation-a")
        val started = CountDownLatch(1)
        val finished = AtomicBoolean(false)
        val writer = Thread {
            started.countDown()
            try {
                repeat(300) { index ->
                    writeGeneration(if (index % 2 == 0) "generation-b" else "generation-a")
                }
            } finally {
                finished.set(true)
            }
        }
        writer.start()
        started.await()

        do {
            val snapshot = prefs.all.toMap()
            val values = keys.map { snapshot[it] as? String }
            assertEquals("A profile snapshot must come from one Editor transaction", 1, values.distinct().size)
            Thread.yield()
        } while (!finished.get())

        writer.join()
        val finalSnapshot = prefs.all.toMap()
        assertEquals(1, keys.map { finalSnapshot[it] as? String }.distinct().size)
    }

    @Test
    fun invalidRoutineTimestampIsRejectedBeforeReplacingExistingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .putString(
                "routine_items_v1",
                """[{"id":"g1","minutes":120,"enabled":true,"endsAtMs":1800000000000,"pausedRemainingMs":null,"durationInput":"120"}]"""
            )
            .commit()

        val validArchive = File(context.cacheDir, "valid-routine-timestamp.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(validArchive))

        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(validArchive.inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                entries[entry.name] = input.readBytes()
                input.closeEntry()
            }
        }
        val payload = org.json.JSONObject(String(entries.getValue("profiles.json"), Charsets.UTF_8))
            .put(
                "routineItemsJson",
                """[{"id":"g1","minutes":120,"enabled":true,"endsAtMs":"not-a-timestamp","pausedRemainingMs":null,"durationInput":"120"}]"""
            )
        val changedPayload = payload.toString().toByteArray(Charsets.UTF_8)
        entries["profiles.json"] = changedPayload

        val manifest = org.json.JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(changedPayload)
            .joinToString("") { "%02x".format(it) }
        manifest.getJSONObject("checksums_sha256").put("profiles.json", digest)
        entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)

        val tamperedArchive = File(context.cacheDir, "invalid-routine-timestamp.zip")
        ZipOutputStream(tamperedArchive.outputStream()).use { output ->
            entries.forEach { (name, bytes) ->
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }

        val keepProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "keep", name = "Ne pas remplacer"))
        )
        prefs.edit()
            .putString("player_profiles_v1", keepProfiles)
            .putString("active_profile_id", "keep")
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(tamperedArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(keepProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("keep", prefs.getString("active_profile_id", null))
    }

    @Test
    fun oversizedProfileMetadataIsRejectedBeforeReplacingExistingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val keepProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "keep", name = "Ne pas remplacer"))
        )
        prefs.edit()
            .putString("player_profiles_v1", keepProfiles)
            .putString("active_profile_id", "keep")
            .commit()

        val oversizedArchive = File(context.cacheDir, "oversized-profile-metadata.zip")
        ZipOutputStream(oversizedArchive.outputStream()).use { output ->
            // Include the second required ZIP entry so this test reaches the profiles-size guard.
            output.putNextEntry(ZipEntry("manifest.json"))
            output.write("{}".toByteArray())
            output.closeEntry()
            output.putNextEntry(ZipEntry("profiles.json"))
            output.write(ByteArray(16 * 1024 * 1024 + 1))
            output.closeEntry()
        }

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(oversizedArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(keepProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("keep", prefs.getString("active_profile_id", null))
        assertTrue(
            "Oversized profiles entry must not leave a staged JSON file",
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-import-profiles-") && it.name.endsWith(".tmp")
            }
        )
    }



    @Test
    fun importRejectsInvalidProfileIdentityBeforeReplacingExistingData() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "source01", name = "Profil source"))
        )
        prefs.edit()
            .putString("player_profiles_v1", sourceProfiles)
            .putString("active_profile_id", "source01")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val validArchive = File(context.cacheDir, "valid-profile-identity.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(validArchive))

        val originalEntries = linkedMapOf<String, ByteArray>()
        ZipInputStream(validArchive.inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                originalEntries[entry.name] = input.readBytes()
                input.closeEntry()
            }
        }

        val invalidMutations = listOf<(org.json.JSONObject) -> Unit>(
            { payload -> payload.getJSONArray("profiles").getJSONObject(0).put("id", "bad/id") },
            { payload -> payload.getJSONArray("profiles").getJSONObject(0).put("name", "   ") }
        )

        val keepProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "tablet01", name = "Profil tablette"))
        )
        invalidMutations.forEachIndexed { index, mutate ->
            val entries = originalEntries.toMutableMap()
            val payload = org.json.JSONObject(String(entries.getValue("profiles.json"), Charsets.UTF_8))
            mutate(payload)
            val changedPayload = payload.toString().toByteArray(Charsets.UTF_8)
            entries["profiles.json"] = changedPayload

            val manifest = org.json.JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(changedPayload)
                .joinToString("") { "%02x".format(it) }
            manifest.getJSONObject("checksums_sha256").put("profiles.json", digest)
            entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)

            val tamperedArchive = File(context.cacheDir, "invalid-profile-identity-$index.zip")
            ZipOutputStream(tamperedArchive.outputStream()).use { output ->
                entries.forEach { (name, bytes) ->
                    output.putNextEntry(ZipEntry(name))
                    output.write(bytes)
                    output.closeEntry()
                }
            }

            prefs.edit()
                .putString("player_profiles_v1", keepProfiles)
                .putString("active_profile_id", "tablet01")
                .commit()

            val result = runCatching {
                PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(tamperedArchive))
            }

            assertTrue(result.isFailure)
            assertEquals(keepProfiles, prefs.getString("player_profiles_v1", null))
            assertEquals("tablet01", prefs.getString("active_profile_id", null))
        }
    }

    @Test
    fun exportRejectsInvalidRoutineSnapshotBeforeTouchingDestination() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profiles = listOf(SavedPlayerProfile(id = "profile-main", name = "Profil"))
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "profile-main")
            .putString(
                "routine_items_v1",
                """[{"id":"g1","minutes":45,"enabled":true,"endsAtMs":"invalid","pausedRemainingMs":null,"durationInput":"45"}]"""
            )
            .commit()

        val destination = File(context.cacheDir, "existing-valid-backup.zip")
        val originalBytes = byteArrayOf(21, 22, 23, 24)
        destination.writeBytes(originalBytes)

        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destination))
        }

        assertTrue(result.isFailure)
        assertArrayEquals(originalBytes, destination.readBytes())
    }


    @Test
    fun exportRejectsInconsistentRoutineTimerStateAndInvalidDurationInput() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profiles = listOf(SavedPlayerProfile(id = "profile-main", name = "Profil"))
        val invalidSnapshots = listOf(
            """[{"id":"g1","minutes":45,"enabled":false,"endsAtMs":1800000000000,"pausedRemainingMs":3000,"durationInput":"45"}]""",
            """[{"id":"g1","minutes":45,"enabled":true,"endsAtMs":null,"pausedRemainingMs":null,"durationInput":"45min"}]"""
        )

        invalidSnapshots.forEachIndexed { index, invalidSnapshot ->
            prefs.edit()
                .putString("player_profiles_v1", json.encodeToString(profiles))
                .putString("active_profile_id", "profile-main")
                .putString("routine_items_v1", invalidSnapshot)
                .commit()

            val destination = File(context.cacheDir, "existing-routine-backup-$index.zip")
            val originalBytes = byteArrayOf(41, 42, 43, index.toByte())
            destination.writeBytes(originalBytes)

            val result = runCatching {
                PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destination))
            }

            assertTrue(result.isFailure)
            assertArrayEquals(originalBytes, destination.readBytes())
        }
    }


    @Test
    fun exportRejectsInvalidProfileNamesAndIdentifiersBeforeTouchingDestination() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val invalidProfiles = listOf(
            SavedPlayerProfile(id = "profile-main", name = ""),
            SavedPlayerProfile(id = "profile-main", name = "N".repeat(33)),
            SavedPlayerProfile(id = "bad/id", name = "Profil")
        )

        invalidProfiles.forEachIndexed { index, profile ->
            prefs.edit()
                .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
                .putString("active_profile_id", profile.id)
                .remove("routine_items_v1")
                .commit()

            val destination = File(context.cacheDir, "invalid-profile-identity-$index.zip")
            val originalBytes = byteArrayOf(51, 52, 53, index.toByte())
            destination.writeBytes(originalBytes)

            val result = runCatching {
                PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destination))
            }

            assertTrue(result.isFailure)
            assertArrayEquals(originalBytes, destination.readBytes())
        }
    }

    @Test
    fun exportRejectsInvalidLegacyPreferenceSnapshotBeforeTouchingDestination() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profiles = listOf(SavedPlayerProfile(id = "profile-main", name = "Profil"))
        val originalBytes = byteArrayOf(31, 32, 33, 34)
        val destination = File(context.cacheDir, "existing-legacy-backup.zip")
        destination.writeBytes(originalBytes)
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "profile-main")
            .putString(
                "legacy_account_preferences_v1",
                """{"legacy_value":{"type":"unsupported","value":"data"}}"""
            )
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destination))
        }

        assertTrue(result.isFailure)
        assertArrayEquals(originalBytes, destination.readBytes())
    }

    @Test
    fun missingReferencedImageIsRejectedWithoutReplacingTabletProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceImage = File(context.cacheDir, "source-image-for-missing-entry.jpg").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6, 5))
        }
        val sourceProfiles = listOf(
            SavedPlayerProfile(
                id = "source001",
                name = "Profil source",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "source-analysis",
                        imageUriString = Uri.fromFile(sourceImage).toString()
                    )
                )
            )
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(sourceProfiles))
            .putString("active_profile_id", "source001")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val validArchive = File(context.cacheDir, "source-with-image.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(validArchive))

        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(validArchive.inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                entries[entry.name] = input.readBytes()
                input.closeEntry()
            }
        }
        val imageEntry = entries.keys.single { it.startsWith("images/") }
        entries.remove(imageEntry)
        val manifest = org.json.JSONObject(
            String(entries.getValue("manifest.json"), Charsets.UTF_8)
        )
        manifest.put("image_count", 0)
        manifest.getJSONObject("checksums_sha256").remove(imageEntry)
        entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)

        val incompleteArchive = File(context.cacheDir, "missing-referenced-image.zip")
        ZipOutputStream(incompleteArchive.outputStream()).use { output ->
            entries.forEach { (name, bytes) ->
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }

        val tabletProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "tablet001", name = "Profil tablette"))
        )
        prefs.edit()
            .putString("player_profiles_v1", tabletProfiles)
            .putString("active_profile_id", "tablet001")
            .putString("gorilla_damage_log_v1", """[{"id":"keep-tablet-log"}]""")
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(incompleteArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(tabletProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet001", prefs.getString("active_profile_id", null))
        assertEquals("""[{"id":"keep-tablet-log"}]""", prefs.getString("gorilla_damage_log_v1", null))
    }


    @Test
    fun failedProfileReferenceAfterImageRestoreDeletesNewImagesAndPreservesTabletData() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceImage = File(context.cacheDir, "source-image-for-late-reference-failure.jpg").apply {
            writeBytes(byteArrayOf(7, 6, 5, 4, 3, 2, 1))
        }
        val sourceProfiles = listOf(
            SavedPlayerProfile(
                id = "source001",
                name = "Profil source",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "source-analysis",
                        imageUriString = Uri.fromFile(sourceImage).toString()
                    )
                )
            )
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(sourceProfiles))
            .putString("active_profile_id", "source001")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val validArchive = File(context.cacheDir, "late-reference-source.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(validArchive))
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(validArchive.inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                entries[entry.name] = input.readBytes()
                input.closeEntry()
            }
        }
        val imageEntry = entries.keys.single { it.startsWith("images/") }
        val imageFileName = imageEntry.removePrefix("images/")
        val payload = String(entries.getValue("profiles.json"), Charsets.UTF_8)
        val archivedReference = Regex("lojbackup://images/[0-9a-f]{64}\\.bin")
            .find(payload)?.value ?: error("Référence d'image exportée introuvable.")
        val invalidPayload = payload.replace(
            archivedReference,
            "lojbackup://images/${"f".repeat(64)}.bin"
        )
        entries["profiles.json"] = invalidPayload.toByteArray(Charsets.UTF_8)
        val manifest = org.json.JSONObject(
            String(entries.getValue("manifest.json"), Charsets.UTF_8)
        )
        val profileDigest = MessageDigest.getInstance("SHA-256")
            .digest(entries.getValue("profiles.json"))
            .joinToString("") { "%02x".format(it) }
        manifest.getJSONObject("checksums_sha256").put("profiles.json", profileDigest)
        entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)

        val malformedArchive = File(context.cacheDir, "late-reference-invalid.zip")
        ZipOutputStream(malformedArchive.outputStream()).use { output ->
            entries.forEach { (name, bytes) ->
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }

        val tabletProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "tablet001", name = "Profil tablette"))
        )
        val tabletCoach = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(profileId = "tablet001")
        )
        prefs.edit()
            .putString("player_profiles_v1", tabletProfiles)
            .putString("active_profile_id", "tablet001")
            .putString("gorilla_damage_log_v1", """[{"id":"tablet-log"}]""")
            .putString("goal_power", "777M")
            .putString("progression_profile_tablet001", tabletCoach)
            .putBoolean("progression_profile_migrated_tablet001", true)
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(malformedArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(tabletProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet001", prefs.getString("active_profile_id", null))
        assertEquals("""[{"id":"tablet-log"}]""", prefs.getString("gorilla_damage_log_v1", null))
        assertEquals("777M", prefs.getString("goal_power", null))
        assertEquals(tabletCoach, prefs.getString("progression_profile_tablet001", null))
        assertTrue(prefs.getBoolean("progression_profile_migrated_tablet001", false))
        assertFalse(File(context.filesDir, "profile-backup-images/$imageFileName").exists())
        assertTrue(
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-import-image-") && it.name.endsWith(".tmp")
            }
        )
    }


    @Test
    fun failedImportKeepsPreexistingVerifiedImageEvenWhenProfileReferenceIsInvalid() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(3, 1, 4, 1, 5, 9)
        val sourceImage = File(context.cacheDir, "source-preexisting-image.jpg").apply {
            writeBytes(imageBytes)
        }
        val sourceProfiles = listOf(
            SavedPlayerProfile(
                id = "source001",
                name = "Profil source",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "source-analysis",
                        imageUriString = Uri.fromFile(sourceImage).toString()
                    )
                )
            )
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(sourceProfiles))
            .putString("active_profile_id", "source001")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()
        val validArchive = File(context.cacheDir, "preexisting-image-source.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(validArchive))

        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(validArchive.inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                entries[entry.name] = input.readBytes()
                input.closeEntry()
            }
        }
        val imageEntry = entries.keys.single { it.startsWith("images/") }
        val imageFileName = imageEntry.removePrefix("images/")
        val payload = String(entries.getValue("profiles.json"), Charsets.UTF_8)
        val archivedReference = Regex("lojbackup://images/[0-9a-f]{64}\\.bin")
            .find(payload)?.value ?: error("Référence d'image exportée introuvable.")
        entries["profiles.json"] = payload.replace(
            archivedReference,
            "lojbackup://images/${"e".repeat(64)}.bin"
        ).toByteArray(Charsets.UTF_8)
        val manifest = org.json.JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
        val profileDigest = MessageDigest.getInstance("SHA-256")
            .digest(entries.getValue("profiles.json"))
            .joinToString("") { "%02x".format(it) }
        manifest.getJSONObject("checksums_sha256").put("profiles.json", profileDigest)
        entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)
        val malformedArchive = File(context.cacheDir, "preexisting-image-invalid.zip")
        ZipOutputStream(malformedArchive.outputStream()).use { output ->
            entries.forEach { (name, bytes) ->
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(imageBytes)
            .joinToString("") { "%02x".format(it) }
        val existingImage = File(context.filesDir, "profile-backup-images/$digest.bin")
            .apply { parentFile?.mkdirs(); writeBytes(imageBytes) }
        val tabletProfiles = json.encodeToString(
            listOf(SavedPlayerProfile(id = "tablet002", name = "Tablette intacte"))
        )
        prefs.edit()
            .putString("player_profiles_v1", tabletProfiles)
            .putString("active_profile_id", "tablet002")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(malformedArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(tabletProfiles, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet002", prefs.getString("active_profile_id", null))
        assertTrue(existingImage.exists())
        assertArrayEquals(imageBytes, existingImage.readBytes())
        assertEquals(digest, imageFileName.removeSuffix(".bin"))
    }

    @Test
    fun zipPathTraversalIsRejectedBeforeReplacingExistingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val existingProfiles = listOf(SavedPlayerProfile(id = "tablet-profile", name = "Profil tablette"))
        val existingProfilesJson = json.encodeToString(existingProfiles)
        prefs.edit()
            .putString("player_profiles_v1", existingProfilesJson)
            .putString("active_profile_id", "tablet-profile")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val archive = File(context.cacheDir, "path-traversal.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("../outside.txt"))
            zip.write("not allowed".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))
        }

        assertTrue(result.isFailure)
        assertEquals(existingProfilesJson, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet-profile", prefs.getString("active_profile_id", null))
        assertEquals("[]", prefs.getString("gorilla_damage_log_v1", null))
    }

    @Test
    fun oversizedExistingRestoredImageIsRejectedWithoutReplacingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceImage = File(context.cacheDir, "source-small-image.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        }
        val sourceProfiles = listOf(
            SavedPlayerProfile(
                id = "source-profile",
                name = "Profil source",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "image-analysis",
                        imageUriString = Uri.fromFile(sourceImage).toString()
                    )
                )
            )
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(sourceProfiles))
            .putString("active_profile_id", "source-profile")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()
        val archive = File(context.cacheDir, "image-size-check.zip")
        PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(sourceImage.readBytes())
            .joinToString("") { "%02x".format(it) }
        val imageFolder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val oversizedImage = File(imageFolder, "$digest.bin")
        oversizedImage.outputStream().use { output ->
            val chunk = ByteArray(1024 * 1024)
            repeat(33) { output.write(chunk) }
        }

        val existingProfiles = listOf(SavedPlayerProfile(id = "tablet-profile", name = "Profil tablette"))
        val existingJson = json.encodeToString(existingProfiles)
        prefs.edit()
            .putString("player_profiles_v1", existingJson)
            .putString("active_profile_id", "tablet-profile")
            .commit()

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))
        }

        assertTrue(result.isFailure)
        assertEquals(existingJson, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet-profile", prefs.getString("active_profile_id", null))
        assertTrue(oversizedImage.exists())
        assertEquals(33L * 1024L * 1024L, oversizedImage.length())
    }

    @Test
    fun duplicateZipEntriesAreRejectedWithoutReplacingExistingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val existingProfiles = listOf(SavedPlayerProfile(id = "tablet-profile", name = "Profil tablette"))
        val existingJson = json.encodeToString(existingProfiles)
        prefs.edit()
            .putString("player_profiles_v1", existingJson)
            .putString("active_profile_id", "tablet-profile")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        // ZipOutputStream itself rejects duplicate names. Build two valid entries with
        // equal-length names, then rename the second entry in both ZIP headers.
        val archive = File(context.cacheDir, "duplicate-entry.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write("{}".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("profiles.json"))
            zip.write("{}".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        val archiveBytes = archive.readBytes()
        val originalName = "profiles.json".toByteArray(Charsets.UTF_8)
        val duplicateName = "manifest.json".toByteArray(Charsets.UTF_8)
        assertEquals(originalName.size, duplicateName.size)
        var replacements = 0
        for (index in 0..archiveBytes.size - originalName.size) {
            val matches = originalName.indices.all { offset ->
                archiveBytes[index + offset] == originalName[offset]
            }
            if (matches) {
                duplicateName.copyInto(archiveBytes, index)
                replacements += 1
            }
        }
        assertEquals("Both local and central ZIP headers must be renamed", 2, replacements)
        archive.writeBytes(archiveBytes)

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))
        }

        assertTrue(result.isFailure)
        assertEquals(existingJson, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet-profile", prefs.getString("active_profile_id", null))
        assertEquals("[]", prefs.getString("gorilla_damage_log_v1", null))
    }

    @Test
    fun zipLocalEntriesMustMatchCentralDirectoryBeforeReplacingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val existingProfiles = listOf(SavedPlayerProfile(id = "tablet-profile", name = "Profil tablette"))
        val existingJson = json.encodeToString(existingProfiles)
        prefs.edit()
            .putString("player_profiles_v1", existingJson)
            .putString("active_profile_id", "tablet-profile")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val archive = File(context.cacheDir, "local-central-mismatch.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write("{}".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("profiles.json"))
            zip.write("{}".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        // Change only the central-directory filename; the local header still
        // advertises profiles.json. The two ZIP structures must not disagree.
        val bytes = archive.readBytes()
        val originalName = "profiles.json".toByteArray(Charsets.UTF_8)
        val replacement = "shadow__.json".toByteArray(Charsets.UTF_8)
        assertEquals(originalName.size, replacement.size)
        val positions = mutableListOf<Int>()
        for (index in 0..bytes.size - originalName.size) {
            if (originalName.indices.all { offset -> bytes[index + offset] == originalName[offset] }) {
                positions += index
            }
        }
        assertEquals(2, positions.size)
        replacement.copyInto(bytes, positions.last())
        archive.writeBytes(bytes)

        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))
        }

        assertTrue(result.isFailure)
        assertEquals(existingJson, prefs.getString("player_profiles_v1", null))
        assertEquals("tablet-profile", prefs.getString("active_profile_id", null))
        assertEquals("[]", prefs.getString("gorilla_damage_log_v1", null))
    }

    @Test
    fun identicalScreenshotBytesAcrossProfilesAreArchivedOnceAndRestoredForBoth() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(4, 8, 15, 16, 23, 42)
        val sourceImage = File(context.cacheDir, "shared-source-capture.jpg").apply {
            writeBytes(imageBytes)
        }
        val secondSourceImage = File(context.cacheDir, "shared-source-capture-copy.jpg").apply {
            writeBytes(imageBytes)
        }
        val sourceUri = Uri.fromFile(sourceImage).toString()
        val secondSourceUri = Uri.fromFile(secondSourceImage).toString()
        val profiles = listOf(
            SavedPlayerProfile(
                id = "profile-main",
                name = "Profil principal",
                analyses = listOf(ScreenshotAnalysis(
                    id = "analysis-main",
                    imageUriString = sourceUri
                ))
            ),
            SavedPlayerProfile(
                id = "profile-alt",
                name = "Profil secondaire",
                analyses = listOf(ScreenshotAnalysis(
                    id = "analysis-alt",
                    imageUriString = secondSourceUri
                ))
            )
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "profile-main")
            .putString("gorilla_damage_log_v1", "[]")
            .commit()

        val archive = File(context.cacheDir, "shared-image-backup.zip")
        val exported = PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
        assertEquals(2, exported.profiles)
        assertEquals(1, exported.images)

        val imported = PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))
        assertEquals(2, imported.profiles)
        assertEquals(1, imported.images)
        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            prefs.getString("player_profiles_v1", "[]")!!
        )
        val firstUri = restored[0].analyses.single().imageUriString
        val secondUri = restored[1].analyses.single().imageUriString
        assertEquals(firstUri, secondUri)
        val restoredFile = File(requireNotNull(Uri.parse(firstUri).path))
        assertTrue(restoredFile.isFile)
        assertArrayEquals(imageBytes, restoredFile.readBytes())
        assertTrue(
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-import-image-") && it.name.endsWith(".tmp")
            }
        )
    }


    @Test
    fun failedSafExportRemovesItsStagedArchiveAndPreservesUnrelatedCacheFiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "profile-main", name = "Profil")
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .putString("gorilla_damage_log_v1", "[]")
            .commit()
        val unrelated = File(context.cacheDir, "user-document.zip").apply {
            writeBytes(byteArrayOf(31, 32, 33))
        }
        val destinationDirectory = File(context.cacheDir, "not-a-document").apply {
            mkdirs()
        }

        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(destinationDirectory))
        }

        assertTrue("Writing to a directory URI must fail", result.isFailure)
        assertTrue("Unrelated cache content must remain untouched", unrelated.exists())
        assertTrue(
            "The staged ZIP must be deleted even when writing to the selected URI fails",
            context.cacheDir.listFiles().orEmpty().none {
                it.isFile && it.name.startsWith("loj-profile-backup-") && it.name.endsWith(".zip")
            }
        )
    }


    @Test
    fun legacyZipWithoutProgressSnapshotClearsDestinationGoalsAndCoachState() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        assertTrue(prefs.edit()
            .putString("goal_power", "999M")
            .putString("goal_troops", "800M")
            .putString("goal_resources", "700M")
            .putBoolean("svs_prep_check_0", true)
            .putString("progression_profile_profile-main", ProgressionProfileCodec.encode(
                ProgressionPlayerProfile(
                    profileId = "profile-main",
                    levels = listOf(
                        com.landsofjail.assistant.model.ProgressionLevelRecord(
                            "warden_office", 30, true, 100L
                        )
                    )
                )
            ))
            .putBoolean("progression_profile_migrated_profile-main", true)
            .putBoolean("profile_progress_migrated_v1", false)
            .commit())

        val editor = prefs.edit()
        PlayerProfileBackupArchive.clearLegacyProgressForArchiveWithoutSnapshot(
            editor,
            prefs.all.keys
        )
        assertTrue(editor.commit())

        assertFalse(prefs.contains("goal_power"))
        assertFalse(prefs.contains("goal_troops"))
        assertFalse(prefs.contains("goal_resources"))
        assertFalse(prefs.contains("svs_prep_check_0"))
        assertFalse(prefs.contains("progression_profile_profile-main"))
        assertFalse(prefs.contains("progression_profile_migrated_profile-main"))
        assertTrue(prefs.getBoolean("profile_progress_migrated_v1", false))
    }

    @Test
    fun localProgressRollbackRemovesImportedCoachKeysAndPreservesOriginalTypes() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        assertTrue(
            prefs.edit()
                .putInt("goal_power", 77)
                .putBoolean("svs_prep_check_0", false)
                .commit()
        )
        val previousSnapshot = prefs.all.toMap()

        // Simulate preference values left behind by a failed archive commit.
        assertTrue(
            prefs.edit()
                .putString("goal_power", "imported-value")
                .putString("progression_profile_profile-main", "{\"schemaVersion\":1}")
                .putBoolean("svs_prep_check_0", true)
                .commit()
        )

        val rollback = prefs.edit()
        PlayerProfileBackupArchive.restoreLocalProgressPreferenceSnapshot(
            rollback,
            previousSnapshot,
            prefs.all.keys
        )
        assertTrue(rollback.commit())

        assertEquals(77, prefs.all["goal_power"])
        assertEquals(false, prefs.all["svs_prep_check_0"])
        assertTrue("New Coach keys from the failed import must be removed",
            !prefs.all.containsKey("progression_profile_profile-main"))
    }

    @Test
    fun rollbackRestoresMalformedProfileKeysWithTheirOriginalPreferenceTypes() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val originalSet = setOf("legacy-value")
        assertTrue(
            prefs.edit()
                .putInt("player_profiles_v1", 42)
                .putLong("active_profile_id", 99L)
                .putStringSet("routine_items_v1", originalSet)
                .putBoolean("restored_cloud_alliance_id", true)
                .commit()
        )
        val snapshot = prefs.all.toMap()

        val rollback = prefs.edit()
            .putString("player_profiles_v1", "replacement")
            .putString("active_profile_id", "replacement")
            .putString("routine_items_v1", "replacement")
            .putString("restored_cloud_alliance_id", "replacement")
        listOf("player_profiles_v1", "active_profile_id", "routine_items_v1", "restored_cloud_alliance_id").forEach { key ->
            PlayerProfileBackupArchive.restorePreferenceValue(rollback, key, snapshot[key])
        }

        assertTrue(rollback.commit())
        assertEquals(42, prefs.all["player_profiles_v1"])
        assertEquals(99L, prefs.all["active_profile_id"])
        assertEquals(originalSet, prefs.all["routine_items_v1"])
        assertEquals(true, prefs.all["restored_cloud_alliance_id"])
    }

    @Test
    fun rollbackPreferenceRestorationPreservesUnexpectedOriginalMarkerType() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("legacy_profile_migration_blocked_v1", "malformed-true")
            .putString("profile_cloud_alliance_migrated_v1", "malformed-false")
            .commit()

        val snapshot = prefs.all.toMap()
        val rollback = prefs.edit()
        PlayerProfileBackupArchive.restorePreferenceValue(
            rollback,
            "legacy_profile_migration_blocked_v1",
            snapshot["legacy_profile_migration_blocked_v1"]
        )
        PlayerProfileBackupArchive.restorePreferenceValue(
            rollback,
            "profile_cloud_alliance_migrated_v1",
            snapshot["profile_cloud_alliance_migrated_v1"]
        )
        assertTrue(rollback.commit())

        assertEquals("malformed-true", prefs.all["legacy_profile_migration_blocked_v1"])
        assertEquals("malformed-false", prefs.all["profile_cloud_alliance_migrated_v1"])
    }

    @Test
    fun rollbackPreferenceRestorationPreservesBooleanAndAbsentMarkers() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("legacy_profile_migration_blocked_v1", false)
            .remove("profile_cloud_alliance_migrated_v1")
            .commit()

        val snapshot = prefs.all.toMap()
        val rollback = prefs.edit()
            .putBoolean("legacy_profile_migration_blocked_v1", true)
            .putBoolean("profile_cloud_alliance_migrated_v1", true)
        PlayerProfileBackupArchive.restorePreferenceValue(
            rollback,
            "legacy_profile_migration_blocked_v1",
            snapshot["legacy_profile_migration_blocked_v1"]
        )
        PlayerProfileBackupArchive.restorePreferenceValue(
            rollback,
            "profile_cloud_alliance_migrated_v1",
            snapshot["profile_cloud_alliance_migrated_v1"]
        )
        assertTrue(rollback.commit())

        assertEquals(false, prefs.all["legacy_profile_migration_blocked_v1"])
        assertFalse(prefs.contains("profile_cloud_alliance_migrated_v1"))
    }



    @Test
    fun fatalBackupVerificationFailuresAreRethrown() {
        val outOfMemory = OutOfMemoryError("test")
        val linkage = LinkageError("test")
        val threadDeath = ThreadDeath()

        assertTrue(runCatching { PlayerProfileBackupArchive.rethrowFatalBackupFailure(outOfMemory) }.exceptionOrNull() === outOfMemory)
        assertTrue(runCatching { PlayerProfileBackupArchive.rethrowFatalBackupFailure(linkage) }.exceptionOrNull() === linkage)
        assertTrue(runCatching { PlayerProfileBackupArchive.rethrowFatalBackupFailure(threadDeath) }.exceptionOrNull() === threadDeath)
    }

    @Test
    fun ordinaryBackupVerificationFailuresRemainRecoverable() {
        assertTrue(runCatching {
            PlayerProfileBackupArchive.rethrowFatalBackupFailure(IllegalStateException("invalid document"))
        }.isSuccess)
    }



    @Test
    fun malformedLegacyAllianceIdStopsBackupInsteadOfSilentlyDroppingIt() {
        assertTrue(
            runCatching {
                PlayerProfileBackupArchive.parseLegacyCloudAllianceId(mapOf("cloud_alliance_id" to 42))
            }.isFailure
        )
        assertTrue(
            runCatching {
                PlayerProfileBackupArchive.parseLegacyCloudAllianceId(mapOf("cloud_alliance_id" to "not-a-uuid"))
            }.isFailure
        )
    }

    @Test
    fun validOrAbsentLegacyAllianceIdIsPreservedPrecisely() {
        assertEquals(
            "12345678-1234-1234-1234-123456789abc",
            PlayerProfileBackupArchive.parseLegacyCloudAllianceId(
                mapOf("cloud_alliance_id" to " 12345678-1234-1234-1234-123456789abc ")
            )
        )
        assertEquals(null, PlayerProfileBackupArchive.parseLegacyCloudAllianceId(emptyMap<String, Any>()))
        assertEquals(null, PlayerProfileBackupArchive.parseLegacyCloudAllianceId(mapOf("cloud_alliance_id" to "  ")))
    }



    @Test
    fun legacyPreferenceExportRejectsUnsupportedValueInsteadOfDroppingIt() {
        val result = runCatching {
            PlayerProfileBackupArchive.encodeLegacyPreferences(
                mapOf("unexpected_value" to Any()),
                emptySet()
            )
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun legacyPreferenceExportRejectsMalformedStringSetInsteadOfFilteringElements() {
        val malformedSet: Set<Any> = setOf("valid-entry", 42)
        val result = runCatching {
            PlayerProfileBackupArchive.encodeLegacyPreferences(
                mapOf("legacy_tags" to malformedSet),
                emptySet()
            )
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun legacyPreferenceExportRejectsNonFiniteFloatInsteadOfCreatingInvalidBackup() {
        val result = runCatching {
            PlayerProfileBackupArchive.encodeLegacyPreferences(
                mapOf("legacy_ratio" to Float.NaN),
                emptySet()
            )
        }
        assertTrue(result.isFailure)
    }



    @Test
    fun legacyIntegerPreferenceValuesMustBeExactAndWithinRange() {
        PlayerProfileBackupArchive.validateLegacyPreferenceValue("int", 12)
        PlayerProfileBackupArchive.validateLegacyPreferenceValue("long", 12L)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("int", 12.5)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("int", 2147483648L)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("long", java.math.BigDecimal("9223372036854775808"))
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("long", java.math.BigDecimal("1.25"))
        }
    }

    @Test
    fun imageStreamCopyUsesBoundedBufferAndComputesSha256() {
        val bytes = ByteArray(32 * 1024) { (it % 251).toByte() }
        val destination = File.createTempFile("loj-image-stream-test-", ".tmp", context.cacheDir)
        try {
            val (length, hash) = copyImageStreamToFile(
                ByteArrayInputStream(bytes),
                destination,
                maxBytes = bytes.size.toLong()
            )
            val expectedHash = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { byte -> "%02x".format(byte) }

            assertEquals(bytes.size.toLong(), length)
            assertEquals(expectedHash, hash)
            assertArrayEquals(bytes, destination.readBytes())
        } finally {
            destination.delete()
        }
    }

    @Test
    fun imageStreamCopyDeletesPartialFileWhenImageLimitIsExceeded() {
        val destination = File.createTempFile("loj-image-stream-limit-", ".tmp", context.cacheDir)
        val result = runCatching {
            copyImageStreamToFile(
                ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5)),
                destination,
                maxBytes = 4L
            )
        }

        assertTrue(result.isFailure)
        assertFalse(destination.exists())
    }

    @Test
    fun legacyFloatAndStringSetPreferencesRejectInvalidValues() {
        PlayerProfileBackupArchive.validateLegacyPreferenceValue("float", 1.25)
        PlayerProfileBackupArchive.validateLegacyPreferenceValue("string_set", org.json.JSONArray().put("one").put("two"))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("float", Double.POSITIVE_INFINITY)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("float", Double.MAX_VALUE)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlayerProfileBackupArchive.validateLegacyPreferenceValue("string_set", org.json.JSONArray().put("one").put(2))
        }
    }

    @Test
    fun boundedArchiveStreamAcceptsExactPhysicalByteLimit() {
        val source = byteArrayOf(10, 20, 30, 40)
        val bounded = MaxBytesInputStream(ByteArrayInputStream(source), source.size.toLong())
        val received = ByteArray(source.size)

        assertEquals(source.size, bounded.read(received))
        assertArrayEquals(source, received)
        assertEquals(-1, bounded.read())
    }

    @Test
    fun boundedArchiveStreamRejectsOneByteBeyondPhysicalLimit() {
        val bounded = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 2L)
        val received = ByteArray(8)

        assertEquals(2, bounded.read(received))
        org.junit.Assert.assertThrows(IOException::class.java) { bounded.read() }
    }

    @Test
    fun boundedArchiveStreamCannotBypassLimitWithSkip() {
        val bounded = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 2L)

        assertEquals(2L, bounded.skip(8L))
        org.junit.Assert.assertThrows(IOException::class.java) { bounded.skip(1L) }
    }

    @Test
    fun boundedArchiveStreamDoesNotSupportMarkOrReset() {
        val bounded = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 3L)

        assertFalse(bounded.markSupported())
        bounded.mark(3)
        org.junit.Assert.assertThrows(IOException::class.java) { bounded.reset() }
        assertEquals(1, bounded.read())
    }


    @Test
    fun cleanupAbandonedCloudArchiveFilesOnlyRemovesGeneratedZipFiles() {
        val abandoned = File(
            context.noBackupFilesDir,
            "loj-profile-backup-cloud-12345678.zip"
        ).apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(System.currentTimeMillis() - 48L * 60L * 60L * 1000L)
        }
        val unrelatedZip = File(
            context.noBackupFilesDir,
            "user-export.zip"
        ).apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val similarlyNamedTemp = File(
            context.noBackupFilesDir,
            "loj-profile-backup-cloud-12345678.tmp"
        ).apply { writeBytes(byteArrayOf(7, 8, 9)) }

        val deleted = PlayerProfileBackupArchive.cleanupAbandonedCloudBackupArchives(context)

        assertEquals(1, deleted)
        assertFalse(abandoned.exists())
        assertTrue(unrelatedZip.exists())
        assertTrue(similarlyNamedTemp.exists())
    }



    @Test
    fun cleanupPreservesCloudArchiveWhenModificationTimeIsUnknown() {
        val unknownAge = File(
            context.noBackupFilesDir,
            "loj-profile-backup-cloud-unknown-age.zip"
        ).apply {
            writeBytes(byteArrayOf(1, 2, 3))
            assertTrue("The test filesystem must accept the unknown timestamp", setLastModified(0L))
            assertEquals(0L, lastModified())
        }

        val deleted = PlayerProfileBackupArchive.cleanupAbandonedCloudBackupArchives(context)

        assertEquals(0, deleted)
        assertTrue("An archive with unknown age must be preserved", unknownAge.exists())
    }

    @Test
    fun cleanupPreservesFreshCloudArchiveCreatedBeforeUploadCheckpoint() {
        val fresh = File(
            context.noBackupFilesDir,
            "loj-profile-backup-cloud-fresh.zip"
        ).apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val deleted = PlayerProfileBackupArchive.cleanupAbandonedCloudBackupArchives(context)

        assertEquals(0, deleted)
        assertTrue(fresh.exists())
        fresh.delete()
    }

    @Test
    fun importGuardFailureLeavesExistingProfilesAndPreferencesUntouched() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val originalProfile = SavedPlayerProfile(id = "tablet001", name = "Tablette à conserver")
        val originalJson = json.encodeToString(listOf(originalProfile))
        assertTrue(
            prefs.edit()
                .putString("player_profiles_v1", originalJson)
                .putString("active_profile_id", originalProfile.id)
                .commit()
        )

        val archive = File(context.cacheDir, "guarded-import-source.zip")
        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            val snapshotBeforeImport = prefs.all.toMap()
            // The import guard models a pending capture/inbox that must block restore.
            val result = runCatching {
                PlayerProfileBackupArchive.importFromFile(context, archive) {
                    throw IllegalStateException("Capture en attente : import bloqué.")
                }
            }

            assertTrue(result.isFailure)
            assertEquals(snapshotBeforeImport, prefs.all.toMap())
            assertEquals(originalJson, prefs.getString("player_profiles_v1", null))
            assertEquals(originalProfile.id, prefs.getString("active_profile_id", null))
        } finally {
            archive.delete()
        }
    }


    @Test
    fun zipRestoreKeepsCoachProgressionForEveryProfileAndRestoresActiveProfile() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profiles = listOf(
            SavedPlayerProfile(id = "profile-one", name = "Profil un"),
            SavedPlayerProfile(id = "profile-two", name = "Profil deux")
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "profile-two")
            .commit())

        val expected = profiles.associate { profile ->
            val progression = ProgressionPlayerProfile(
                profileId = profile.id,
                levels = listOf(
                    com.landsofjail.assistant.model.ProgressionLevelRecord(
                        itemId = if (profile.id == "profile-one") "wardens_office" else "combat_lab",
                        level = if (profile.id == "profile-one") 7 else 11,
                        confirmed = true,
                        updatedAtEpochMillis = if (profile.id == "profile-one") 111L else 222L
                    )
                )
            )
            val encoded = ProgressionProfileCodec.encode(progression)
            prefs.edit()
                .putString("progression_profile_${profile.id}", encoded)
                .putBoolean("progression_profile_migrated_${profile.id}", true)
                .commit()
            profile.id to progression
        }

        val archive = File(context.cacheDir, "multi-profile-coach-transfer.zip")
        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

            val clear = prefs.edit()
                .putString("player_profiles_v1", "[]")
                .remove("active_profile_id")
            profiles.forEach { profile ->
                clear.remove("progression_profile_${profile.id}")
                    .remove("progression_profile_migrated_${profile.id}")
            }
            assertTrue(clear.commit())

            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

            assertEquals(profiles, json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", null)!!
            ))
            assertEquals("profile-two", prefs.getString("active_profile_id", null))
            expected.forEach { (profileId, progression) ->
                val restored = prefs.getString("progression_profile_${profileId}", null)
                assertNotNull(restored)
                val decoded = ProgressionProfileCodec.decodeOrNull(restored!!, profileId)
                assertNotNull(decoded)
                assertEquals(progression.profileId, decoded!!.profileId)
                assertEquals(progression.levels, decoded.levels)
                assertEquals(
                    progression.confirmedLevel(progression.levels.single().itemId),
                    decoded.confirmedLevel(decoded.levels.single().itemId)
                )
                assertTrue(decoded.calculatorObservations.isNotEmpty())
                assertTrue(prefs.getBoolean("progression_profile_migrated_${profileId}", false))
            }
        } finally {
            archive.delete()
        }
    }


    @Test
    fun zipManifestVersionAndImageCountRequireExactNonNegativeIntegers() {
        val valid = JSONObject("""{"version":1,"image_count":2}""")
        validateBackupManifestHeader(valid)
        validateBackupManifestHeader(valid, 2)

        val invalidVersions = listOf(
            """{"version":"1","image_count":2}""",
            """{"version":1.5,"image_count":2}""",
            """{"version":-1,"image_count":2}""",
            """{"version":9223372036854775808,"image_count":2}"""
        )
        invalidVersions.forEach { raw ->
            val manifest = JSONObject(raw)
            assertTrue(runCatching {
                validateBackupManifestHeader(manifest)
            }.isFailure)
        }

        val invalidImageCounts = listOf(
            """{"version":1,"image_count":"2"}""",
            """{"version":1,"image_count":2.5}""",
            """{"version":1,"image_count":-1}""",
            """{"version":1,"image_count":9223372036854775808}"""
        )
        invalidImageCounts.forEach { raw ->
            val manifest = JSONObject(raw)
            assertTrue(runCatching {
                validateBackupManifestHeader(manifest, 2)
            }.isFailure)
        }
        assertTrue(runCatching {
            validateBackupManifestHeader(valid, 1)
        }.isFailure)
    }


    @Test
    fun backupChecksumManifestRequires64CharacterHexStrings() {
        val valid = JSONObject(
            """{"profiles.json":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","images/bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb.bin":"CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC"}"""
        )
        validateBackupChecksumValues(valid)

        val invalid = listOf(
            """{"profiles.json":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}""",
            """{"profiles.json":"gggggggggggggggggggggggggggggggggggggggggggggggggggggggggggggggg"}""",
            """{"profiles.json":123}""",
            """{"profiles.json":null}""",
            """{"profiles.json":true}"""
        )
        invalid.forEach { raw ->
            assertTrue(runCatching {
                validateBackupChecksumValues(JSONObject(raw))
            }.isFailure)
        }
    }


    @Test
    fun imageStreamCopyMakesProgressWhenBulkReadReturnsZero() {
        val bytes = byteArrayOf(11, 22, 33, 44)
        val input = object : ByteArrayInputStream(bytes) {
            private var firstBulkRead = true
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (firstBulkRead) {
                    firstBulkRead = false
                    return 0
                }
                return super.read(buffer, offset, length)
            }
        }
        val destination = File.createTempFile("loj-image-zero-progress-", ".tmp", context.cacheDir)
        try {
            val (length, hash) = copyImageStreamToFile(input, destination, bytes.size.toLong())
            val expectedHash = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { byte -> "%02x".format(byte) }

            assertEquals(bytes.size.toLong(), length)
            assertEquals(expectedHash, hash)
            assertArrayEquals(bytes, destination.readBytes())
        } finally {
            destination.delete()
        }
    }

    @Test
    fun imageStreamCopyRejectsOverflowAfterZeroProgressAndDeletesPartialFile() {
        val input = object : ByteArrayInputStream(byteArrayOf(1, 2, 3)) {
            private var firstBulkRead = true
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (firstBulkRead) {
                    firstBulkRead = false
                    return 0
                }
                return super.read(buffer, offset, length)
            }
        }
        val destination = File.createTempFile("loj-image-zero-limit-", ".tmp", context.cacheDir)

        val failure = runCatching { copyImageStreamToFile(input, destination, 2L) }

        assertTrue(failure.isFailure)
        assertFalse(destination.exists())
    }


    @Test
    fun privateArchivePublicationAtomicallyReplacesExistingDestination() {
        val parent = File(context.cacheDir, "atomic-backup-test").apply { mkdirs() }
        val staged = File(parent, "prepared.zip").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        val destination = File(parent, "existing-backup.zip").apply { writeBytes(byteArrayOf(9, 8, 7)) }
        try {
            val result = publishBackupArchiveAtomically(staged, destination)
            assertEquals(5L, result.first)
            assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), destination.readBytes())
            assertEquals(
                MessageDigest.getInstance("SHA-256").digest(destination.readBytes())
                    .joinToString("") { "%02x".format(it) },
                result.second
            )
            assertTrue(parent.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
        } finally {
            staged.delete()
            destination.delete()
            parent.delete()
        }
    }

    @Test
    fun privateArchivePublicationWriteFailurePreservesExistingDestinationAndCleansTemporaryFile() {
        val parent = File(context.cacheDir, "atomic-backup-write-failure-test").apply { mkdirs() }
        val staged = File(parent, "prepared.zip").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6)) }
        val destination = File(parent, "existing-backup.zip").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6))
        }
        val original = destination.readBytes()
        val failingOps = object : BackupArchivePublicationFileOps {
            override fun copyAndSync(source: File, target: File) {
                target.writeBytes(byteArrayOf(1, 2))
                throw IOException("Simulated ENOSPC while publishing archive")
            }

            override fun rename(source: File, destination: File): Boolean =
                error("Rename must not run after a failed durable copy")
        }

        try {
            val failure = runCatching {
                publishBackupArchiveAtomically(staged, destination, failingOps)
            }

            assertTrue("The simulated storage exhaustion must fail publication", failure.exceptionOrNull() is IOException)
            assertArrayEquals("The previous backup must remain byte-for-byte intact", original, destination.readBytes())
            assertTrue("The staged source must remain available for retry", staged.isFile)
            assertTrue("The incomplete sibling temporary file must be removed", parent.listFiles().orEmpty()
                .none { it.name.endsWith(".tmp") })
        } finally {
            staged.delete()
            destination.delete()
            parent.delete()
        }
    }

    @Test
    fun privateArchivePublicationRenameFailurePreservesExistingDestinationAndCleansTemporaryFile() {
        val parent = File(context.cacheDir, "atomic-backup-rename-failure-test").apply { mkdirs() }
        val staged = File(parent, "prepared.zip").apply { writeBytes(byteArrayOf(1, 3, 5, 7, 9)) }
        val destination = File(parent, "existing-backup.zip").apply {
            writeBytes(byteArrayOf(2, 4, 6, 8))
        }
        val original = destination.readBytes()
        val refusingRenameOps = object : BackupArchivePublicationFileOps {
            override fun copyAndSync(source: File, target: File) {
                target.writeBytes(source.readBytes())
            }

            override fun rename(source: File, destination: File): Boolean = false
        }

        try {
            val failure = runCatching {
                publishBackupArchiveAtomically(staged, destination, refusingRenameOps)
            }

            assertTrue("A refused atomic rename must fail publication", failure.exceptionOrNull() is IOException)
            assertArrayEquals("The previous backup must remain byte-for-byte intact", original, destination.readBytes())
            assertTrue("The staged source must remain available for retry", staged.isFile)
            assertTrue("The verified sibling temporary file must be removed", parent.listFiles().orEmpty()
                .none { it.name.endsWith(".tmp") })
        } finally {
            staged.delete()
            destination.delete()
            parent.delete()
        }
    }

    @Test
    fun privateArchivePublicationPreparationFailurePreservesExistingDestination() {
        val parent = File(context.cacheDir, "atomic-backup-failure-test").apply { mkdirs() }
        val staged = File(parent, "missing-prepared.zip")
        val destination = File(parent, "existing-backup.zip").apply {
            writeBytes(byteArrayOf(7, 7, 7, 7))
        }
        val original = destination.readBytes()
        try {
            val failure = runCatching {
                publishBackupArchiveAtomically(staged, destination)
            }
            assertTrue(failure.isFailure)
            assertArrayEquals(original, destination.readBytes())
            assertTrue(parent.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
        } finally {
            destination.delete()
            parent.delete()
        }
    }


    @Test
    fun imageStreamCopyDeletesPartialFileWhenSourceReadIsInterrupted() {
        val input = object : ByteArrayInputStream(byteArrayOf(11, 22, 33, 44)) {
            private var delivered = false

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (!delivered) {
                    delivered = true
                    buffer[offset] = 11
                    buffer[offset + 1] = 22
                    buffer[offset + 2] = 33
                    return 3
                }
                throw IOException("Simulated source interruption")
            }
        }
        val destination = File.createTempFile(
            "loj-image-interrupted-source-",
            ".tmp",
            context.cacheDir
        )

        val failure = runCatching {
            copyImageStreamToFile(input, destination, 16L)
        }

        assertTrue("The interrupted source must fail the copy", failure.exceptionOrNull() is IOException)
        assertFalse("A partial image must not remain published", destination.exists())
    }


    @Test
    fun restoredImagePublicationCleansTemporaryFileWhenDurableWriteFails() {
        val parent = File(context.cacheDir, "restore-write-failure").apply { mkdirs() }
        val staged = File(parent, "staged.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val temporary = File(parent, "restored.tmp")
        val destination = File(parent, "restored.bin")
        val failingOps = object : BackupRestoreFileOps {
            override fun copyAndSync(source: File, target: File) {
                target.writeBytes(byteArrayOf(1, 2))
                throw IOException("Simulated durable image write failure")
            }
            override fun hashFile(file: File): String = error("Hash must not run after write failure")
            override fun rename(source: File, target: File): Boolean = error("Rename must not run after write failure")
        }

        try {
            val failure = runCatching {
                publishRestoredBackupImage(staged, temporary, destination, "unused", failingOps)
            }
            assertTrue(failure.exceptionOrNull() is IOException)
            assertFalse("Partial temporary image must be removed", temporary.exists())
            assertFalse("Final image must not be published", destination.exists())
        } finally {
            staged.delete()
            temporary.delete()
            destination.delete()
            parent.delete()
        }
    }

    @Test
    fun restoredImagePublicationCleansTemporaryFileWhenRenameIsRejected() {
        val parent = File(context.cacheDir, "restore-rename-failure").apply { mkdirs() }
        val bytes = byteArrayOf(9, 8, 7, 6)
        val staged = File(parent, "staged.bin").apply { writeBytes(bytes) }
        val temporary = File(parent, "restored.tmp")
        val destination = File(parent, "restored.bin")
        val expectedHash = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }
        val rejectingOps = object : BackupRestoreFileOps {
            override fun copyAndSync(source: File, target: File) {
                target.writeBytes(source.readBytes())
            }
            override fun hashFile(file: File): String =
                MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                    .joinToString("") { byte -> "%02x".format(byte) }
            override fun rename(source: File, target: File): Boolean = false
        }

        try {
            val failure = runCatching {
                publishRestoredBackupImage(staged, temporary, destination, expectedHash, rejectingOps)
            }
            assertTrue(failure.isFailure)
            assertFalse("Temporary image must be removed after rejected rename", temporary.exists())
            assertFalse("Final image must not be published after rejected rename", destination.exists())
        } finally {
            staged.delete()
            temporary.delete()
            destination.delete()
            parent.delete()
        }
    }



    @Test
    fun restoredImagePublicationPreservesExistingImageWhenChecksumFails() {
        val parent = File(context.cacheDir, "restore-checksum-failure").apply { mkdirs() }
        val stagedBytes = byteArrayOf(1, 2, 3, 4)
        val existingBytes = byteArrayOf(9, 8, 7, 6)
        val staged = File(parent, "staged.bin").apply { writeBytes(stagedBytes) }
        val temporary = File(parent, "restored.tmp")
        val destination = File(parent, "restored.bin").apply { writeBytes(existingBytes) }
        val mismatchingOps = object : BackupRestoreFileOps {
            override fun copyAndSync(source: File, target: File) {
                target.writeBytes(source.readBytes())
            }
            override fun hashFile(file: File): String = "0".repeat(64)
            override fun rename(source: File, target: File): Boolean =
                error("Rename must not run after checksum mismatch")
        }

        try {
            val failure = runCatching {
                publishRestoredBackupImage(
                    staged,
                    temporary,
                    destination,
                    "1".repeat(64),
                    mismatchingOps
                )
            }

            assertTrue(failure.isFailure)
            assertFalse("Temporary image must be removed after checksum mismatch", temporary.exists())
            assertArrayEquals(
                "Existing destination must remain untouched until the new image is verified",
                existingBytes,
                destination.readBytes()
            )
        } finally {
            staged.delete()
            temporary.delete()
            destination.delete()
            parent.delete()
        }
    }

    @Test
    fun zipRestorePreferenceCommitFailureRollsBackPreviousSnapshot() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceImageBytes = byteArrayOf(2, 4, 6, 8, 10)
        val sourceImage = File(context.cacheDir, "restore-commit-source-image.jpg").apply {
            writeBytes(sourceImageBytes)
        }
        val sourceProfile = SavedPlayerProfile(
            id = "source001",
            name = "Profil source",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "source-analysis",
                    imageUriString = Uri.fromFile(sourceImage).toString()
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(sourceProfile)))
            .putString("active_profile_id", sourceProfile.id)
            .commit())
        val imageHash = MessageDigest.getInstance("SHA-256").digest(sourceImageBytes)
            .joinToString("") { "%02x".format(it) }
        val restoredImage = File(context.filesDir, "profile-backup-images/$imageHash.bin")
        val archive = File(context.cacheDir, "restore-pref-commit-failure.zip")
        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

            val previousProfile = SavedPlayerProfile(id = "tablet001", name = "Profil tablette")
            assertTrue(prefs.edit().clear()
                .putString("player_profiles_v1", json.encodeToString(listOf(previousProfile)))
                .putString("active_profile_id", previousProfile.id)
                .putString("unrelated_setting", "keep-me")
                // Preserve malformed legacy types exactly if the restore commit fails.
                .putString("legacy_profile_migration_blocked_v1", "legacy-string")
                .putInt("profile_cloud_alliance_migrated_v1", 17)
                .putString("gorilla_history_profile_migrated_v1", "legacy-boolean-string")
                .commit())
            val before = prefs.all.toMap()
            // Account credentials live in a separate preference namespace and must
            // remain untouched even when an archive restore and its rollback are attempted.
            val accountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
            assertTrue(accountPrefs.edit()
                .putString("auth_token", "destination-secret")
                .putString("api_key", "destination-api-key")
                .putString("session_cookie", "destination-cookie")
                .commit())
            val accountSnapshotBefore = accountPrefs.all.toMap()
            var commitCalls = 0
            val failFirstCommit = BackupRestorePreferenceCommitter { editor ->
                commitCalls++
                if (commitCalls == 1) false else editor.commit()
            }

            val failure = runCatching {
                PlayerProfileBackupArchive.importFromInputLocked(
                    context,
                    { archive.inputStream() },
                    preferenceCommitter = failFirstCommit
                )
            }

            assertTrue(failure.isFailure)
            assertTrue(failure.exceptionOrNull()?.message.orEmpty().contains("retour arrière a été confirmé"))
            assertEquals(2, commitCalls)
            assertEquals(before, prefs.all.toMap())
            assertEquals("Account credentials must remain unchanged after failed restore", accountSnapshotBefore, accountPrefs.all.toMap())
            assertEquals(previousProfile.id, prefs.getString("active_profile_id", null))
            assertFalse("Newly restored image must be deleted after confirmed rollback", restoredImage.exists())
        } finally {
            archive.delete()
            sourceImage.delete()
        }
    }

    @Test
    fun zipRestorePreferenceRollbackFailureReportsUncertainState() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceImageBytes = byteArrayOf(1, 3, 5, 7, 9)
        val sourceImage = File(context.cacheDir, "restore-rollback-source-image.jpg").apply {
            writeBytes(sourceImageBytes)
        }
        val sourceProfile = SavedPlayerProfile(
            id = "source002",
            name = "Profil source",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "source-analysis",
                    imageUriString = Uri.fromFile(sourceImage).toString()
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(sourceProfile)))
            .putString("active_profile_id", sourceProfile.id)
            .commit())
        val imageHash = MessageDigest.getInstance("SHA-256").digest(sourceImageBytes)
            .joinToString("") { "%02x".format(it) }
        val restoredImage = File(context.filesDir, "profile-backup-images/$imageHash.bin")
        val archive = File(context.cacheDir, "restore-pref-rollback-failure.zip")
        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

            val previousProfile = SavedPlayerProfile(id = "tablet002", name = "Profil tablette")
            assertTrue(prefs.edit().clear()
                .putString("player_profiles_v1", json.encodeToString(listOf(previousProfile)))
                .putString("active_profile_id", previousProfile.id)
                .putString("unrelated_setting", "keep-me")
                .commit())
            val before = prefs.all.toMap()
            var commitCalls = 0
            val failAfterAmbiguousFirstCommit = BackupRestorePreferenceCommitter { editor ->
                commitCalls++
                if (commitCalls == 1) {
                    // Simulate commit() returning false even though the new snapshot reached disk.
                    editor.commit()
                    false
                } else {
                    // The rollback also fails, leaving the persisted state uncertain.
                    false
                }
            }

            val failure = runCatching {
                PlayerProfileBackupArchive.importFromInputLocked(
                    context,
                    { archive.inputStream() },
                    preferenceCommitter = failAfterAmbiguousFirstCommit
                )
            }

            assertTrue(failure.isFailure)
            assertTrue(failure.exceptionOrNull()?.message.orEmpty().contains("enregistrement et le retour arrière ont échoué"))
            assertEquals(2, commitCalls)
            assertFalse("The test must exercise the ambiguous persisted replacement", prefs.all.toMap() == before)
            assertEquals(sourceProfile.id, prefs.getString("active_profile_id", null))
            val persistedProfiles = json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", null)!!
            )
            assertEquals(sourceProfile.id, persistedProfiles.single().id)
            assertEquals(restoredImage.canonicalPath, Uri.parse(persistedProfiles.single().analyses.single().imageUriString).path)
            assertTrue("New image must be retained when rollback durability is uncertain", restoredImage.isFile)
            assertArrayEquals(sourceImageBytes, restoredImage.readBytes())
        } finally {
            archive.delete()
            sourceImage.delete()
            restoredImage.delete()
        }
    }


    @Test
    fun zipRestoreReusesExistingVerifiedImageWithoutRewritingIt() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(3, 6, 9, 12, 15, 18)
        val sourceImage = File(context.cacheDir, "restore-reuse-source.jpg").apply {
            writeBytes(imageBytes)
        }
        val profile = SavedPlayerProfile(
            id = "restore001",
            name = "Profil image",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "restore-reuse-analysis",
                    imageUriString = Uri.fromFile(sourceImage).toString()
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit())
        val digest = MessageDigest.getInstance("SHA-256").digest(imageBytes)
            .joinToString("") { byte -> "%02x".format(byte) }
        val archive = File(context.cacheDir, "restore-reuse-image.zip")
        val existingImage = File(context.filesDir, "profile-backup-images/$digest.bin")
        val fileOpsThatMustNotRun = object : BackupRestoreFileOps {
            override fun copyAndSync(source: File, destination: File) {
                error("A verified existing image must be reused without copying")
            }
            override fun hashFile(file: File): String =
                error("Existing image verification uses the production SHA-256 path")
            override fun rename(source: File, destination: File): Boolean =
                error("A verified existing image must not be renamed")
        }

        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            assertTrue(existingImage.parentFile!!.exists() || existingImage.parentFile!!.mkdirs())
            existingImage.writeBytes(imageBytes)
            val originalBytes = existingImage.readBytes()

            val restored = PlayerProfileBackupArchive.importFromInputLocked(
                context,
                { archive.inputStream() },
                fileOps = fileOpsThatMustNotRun
            )

            assertEquals(1, restored.images)
            assertArrayEquals(originalBytes, existingImage.readBytes())
            val restoredProfile = json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", null)!!
            ).single()
            assertEquals(
                existingImage.canonicalPath,
                Uri.parse(restoredProfile.analyses.single().imageUriString).path
            )
        } finally {
            archive.delete()
            sourceImage.delete()
            existingImage.delete()
        }
    }


    @Test
    fun zipRestoreRejectsCorruptExistingImageWithoutReplacingItOrChangingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(21, 22, 23, 24, 25)
        val sourceImage = File(context.cacheDir, "restore-corrupt-existing-source.jpg").apply {
            writeBytes(imageBytes)
        }
        val sourceProfile = SavedPlayerProfile(
            id = "source003",
            name = "Profil source",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "corrupt-existing-analysis",
                    imageUriString = Uri.fromFile(sourceImage).toString()
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(sourceProfile)))
            .putString("active_profile_id", sourceProfile.id)
            .commit())
        val digest = MessageDigest.getInstance("SHA-256").digest(imageBytes)
            .joinToString("") { byte -> "%02x".format(byte) }
        val archive = File(context.cacheDir, "restore-corrupt-existing.zip")
        val existingImage = File(context.filesDir, "profile-backup-images/$digest.bin")
        val corruptBytes = byteArrayOf(99, 98, 97)

        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            val previousProfile = SavedPlayerProfile(id = "tablet003", name = "Profil tablette")
            assertTrue(prefs.edit().clear()
                .putString("player_profiles_v1", json.encodeToString(listOf(previousProfile)))
                .putString("active_profile_id", previousProfile.id)
                .putString("unrelated_setting", "preserve")
                .commit())
            val beforePreferences = prefs.all.toMap()
            assertTrue(existingImage.parentFile!!.exists() || existingImage.parentFile!!.mkdirs())
            existingImage.writeBytes(corruptBytes)

            val failure = runCatching {
                PlayerProfileBackupArchive.importFromInputLocked(
                    context,
                    { archive.inputStream() }
                )
            }

            assertTrue("A corrupt pre-existing image must reject the archive import", failure.isFailure)
            assertEquals(beforePreferences, prefs.all.toMap())
            assertArrayEquals(corruptBytes, existingImage.readBytes())
        } finally {
            archive.delete()
            sourceImage.delete()
            existingImage.delete()
        }
    }


    @Test
    fun zipRestoreConfirmedRollbackPreservesPreviouslyExistingVerifiedImage() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(31, 32, 33, 34, 35, 36)
        val sourceImage = File(context.cacheDir, "restore-existing-rollback-source.jpg").apply {
            writeBytes(imageBytes)
        }
        val sourceProfile = SavedPlayerProfile(
            id = "source004",
            name = "Profil source",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "existing-rollback-analysis",
                    imageUriString = Uri.fromFile(sourceImage).toString()
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(sourceProfile)))
            .putString("active_profile_id", sourceProfile.id)
            .commit())
        val digest = MessageDigest.getInstance("SHA-256").digest(imageBytes)
            .joinToString("") { byte -> "%02x".format(byte) }
        val archive = File(context.cacheDir, "restore-existing-rollback.zip")
        val existingImage = File(context.filesDir, "profile-backup-images/$digest.bin")

        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            assertTrue(existingImage.parentFile!!.exists() || existingImage.parentFile!!.mkdirs())
            existingImage.writeBytes(imageBytes)
            val existingBytes = existingImage.readBytes()

            val previousProfile = SavedPlayerProfile(id = "tablet004", name = "Profil tablette")
            assertTrue(prefs.edit().clear()
                .putString("player_profiles_v1", json.encodeToString(listOf(previousProfile)))
                .putString("active_profile_id", previousProfile.id)
                .putString("unrelated_setting", "must-survive")
                .commit())
            val beforePreferences = prefs.all.toMap()
            var commitCalls = 0
            val failRestoreCommitThenRollback = BackupRestorePreferenceCommitter { editor ->
                commitCalls++
                if (commitCalls == 1) false else editor.commit()
            }

            val failure = runCatching {
                PlayerProfileBackupArchive.importFromInputLocked(
                    context,
                    { archive.inputStream() },
                    preferenceCommitter = failRestoreCommitThenRollback
                )
            }

            assertTrue(failure.isFailure)
            assertTrue(failure.exceptionOrNull()?.message.orEmpty().contains("retour arrière a été confirmé"))
            assertEquals(2, commitCalls)
            assertEquals(beforePreferences, prefs.all.toMap())
            assertArrayEquals(existingBytes, existingImage.readBytes())
        } finally {
            archive.delete()
            sourceImage.delete()
            existingImage.delete()
        }
    }


    @Test
    fun zipImageReferenceValidationRejectsOrphanMissingAndExternalEntries() {
        val hashA = "a".repeat(64)
        val hashB = "b".repeat(64)
        val referencedProfile = SavedPlayerProfile(
            id = "image001",
            name = "Images",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "image-analysis",
                    imageUriString = "lojbackup://images/$hashA.bin"
                )
            )
        )

        PlayerProfileBackupArchive.validateBackupImageReferences(
            listOf(referencedProfile),
            setOf("images/$hashA.bin")
        )

        val orphanEntry = runCatching {
            PlayerProfileBackupArchive.validateBackupImageReferences(
                listOf(referencedProfile),
                setOf("images/$hashA.bin", "images/$hashB.bin")
            )
        }
        assertTrue("An unreferenced ZIP image must be rejected", orphanEntry.isFailure)

        val missingEntry = runCatching {
            PlayerProfileBackupArchive.validateBackupImageReferences(
                listOf(referencedProfile),
                emptySet()
            )
        }
        assertTrue("A profile reference without a ZIP image must be rejected", missingEntry.isFailure)

        val externalReferenceProfile = referencedProfile.copy(
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "external-image-analysis",
                    imageUriString = "file:///data/local/tmp/private.jpg"
                )
            )
        )
        val externalReference = runCatching {
            PlayerProfileBackupArchive.validateBackupImageReferences(
                listOf(externalReferenceProfile),
                emptySet()
            )
        }
        assertTrue("External image references must be rejected", externalReference.isFailure)
    }


    @Test
    fun zipImageReferenceValidationAllowsOneImageSharedAcrossProfilesAndAnalyses() {
        val hash = "c".repeat(64)
        val archivedUri = "lojbackup://images/$hash.bin"
        val firstProfile = SavedPlayerProfile(
            id = "profile01",
            name = "Premier",
            analyses = listOf(
                ScreenshotAnalysis(id = "analysis-1", imageUriString = archivedUri),
                ScreenshotAnalysis(id = "analysis-2", imageUriString = archivedUri)
            )
        )
        val secondProfile = SavedPlayerProfile(
            id = "profile02",
            name = "Second",
            analyses = listOf(
                ScreenshotAnalysis(id = "analysis-3", imageUriString = archivedUri)
            )
        )

        // The archive stores image bytes once by SHA-256 even when multiple
        // analyses and profiles point to the same image.
        PlayerProfileBackupArchive.validateBackupImageReferences(
            profiles = listOf(firstProfile, secondProfile),
            imageEntryNames = setOf("images/$hash.bin")
        )
    }


    @Test
    fun zipRestoreSharesOnePublishedImageAcrossProfilesAndAnalyses() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(41, 42, 43, 44, 45, 46, 47)
        val sourceImage = File(context.cacheDir, "shared-profile-image-source.jpg").apply {
            writeBytes(imageBytes)
        }
        val sourceUri = Uri.fromFile(sourceImage).toString()
        val profiles = listOf(
            SavedPlayerProfile(
                id = "shared001",
                name = "Profil un",
                analyses = listOf(
                    ScreenshotAnalysis(id = "shared-a1", imageUriString = sourceUri),
                    ScreenshotAnalysis(id = "shared-a2", imageUriString = sourceUri)
                )
            ),
            SavedPlayerProfile(
                id = "shared002",
                name = "Profil deux",
                analyses = listOf(
                    ScreenshotAnalysis(id = "shared-b1", imageUriString = sourceUri)
                )
            )
        )
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "shared001")
            .commit())
        val digest = MessageDigest.getInstance("SHA-256").digest(imageBytes)
            .joinToString("") { byte -> "%02x".format(byte) }
        val archive = File(context.cacheDir, "shared-profile-image.zip")
        val restoredImage = File(context.filesDir, "profile-backup-images/$digest.bin")

        try {
            val exported = PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            assertEquals(1, exported.images)

            val restored = PlayerProfileBackupArchive.importFromInputLocked(
                context,
                { archive.inputStream() }
            )
            assertEquals(1, restored.images)
            assertTrue(restoredImage.isFile)
            assertArrayEquals(imageBytes, restoredImage.readBytes())

            val restoredProfiles = json.decodeFromString<List<SavedPlayerProfile>>(
                prefs.getString("player_profiles_v1", null)!!
            )
            assertEquals(2, restoredProfiles.size)
            val imagePaths = restoredProfiles.flatMap { profile ->
                profile.analyses.map { Uri.parse(it.imageUriString).path }
            }
            assertEquals(3, imagePaths.size)
            assertTrue(imagePaths.all { it == restoredImage.canonicalPath })
        } finally {
            archive.delete()
            sourceImage.delete()
            restoredImage.delete()
        }
    }

    @Test
    fun zipRestoreRejectsOrphanImageBeforePublishingAnyRestoredFile() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val sourceProfile = SavedPlayerProfile(id = "orphan001", name = "Profil sans image")
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(sourceProfile)))
            .putString("active_profile_id", sourceProfile.id)
            .commit())
        val archive = File(context.cacheDir, "orphan-image-source.zip")
        val malformedArchive = File(context.cacheDir, "orphan-image-malformed.zip")
        val orphanBytes = byteArrayOf(71, 72, 73, 74)
        val orphanHash = MessageDigest.getInstance("SHA-256").digest(orphanBytes)
            .joinToString("") { byte -> "%02x".format(byte) }
        val orphanEntry = "images/$orphanHash.bin"
        val orphanDestination = File(context.filesDir, "profile-backup-images/$orphanHash.bin")

        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            val entries = linkedMapOf<String, ByteArray>()
            ZipInputStream(archive.inputStream()).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    entries[entry.name] = input.readBytes()
                    input.closeEntry()
                }
            }
            val manifest = JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
            manifest.put("image_count", 1)
            manifest.getJSONObject("checksums_sha256").put(orphanEntry, orphanHash)
            entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)
            entries[orphanEntry] = orphanBytes
            ZipOutputStream(malformedArchive.outputStream()).use { output ->
                entries.forEach { (name, bytes) ->
                    output.putNextEntry(ZipEntry(name))
                    output.write(bytes)
                    output.closeEntry()
                }
            }

            val previousProfile = SavedPlayerProfile(id = "tablet001", name = "Profil tablette")
            assertTrue(prefs.edit()
                .putString("player_profiles_v1", json.encodeToString(listOf(previousProfile)))
                .putString("active_profile_id", previousProfile.id)
                .commit())
            val before = prefs.all.toMap()
            val failure = runCatching {
                PlayerProfileBackupArchive.importFromInputLocked(
                    context,
                    { malformedArchive.inputStream() }
                )
            }

            assertTrue("An unreferenced image entry must reject the complete import", failure.isFailure)
            assertEquals(before, prefs.all.toMap())
            assertFalse("Orphan image must not be published to private storage", orphanDestination.exists())
        } finally {
            archive.delete()
            malformedArchive.delete()
            orphanDestination.delete()
        }
    }


    @Test
    fun explicitlyChosenCoachPrimaryGoalSurvivesZipExportAndRestore() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profileId = "profile-main"
        val player = SavedPlayerProfile(id = profileId, name = "Profil principal")
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(player)))
            .putString("active_profile_id", profileId)
            .commit())

        val selectedGoal = com.landsofjail.assistant.model.ProgressionObjective(
            id = "selected-research",
            domain = com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
            targetId = "main_lab",
            targetLevel = 11,
            isPrimary = true,
            createdAtEpochMillis = 123_400L
        )
        val secondaryGoal = com.landsofjail.assistant.model.ProgressionObjective(
            id = "secondary-building",
            domain = com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
            targetId = "warden_office",
            targetLevel = 18,
            isPrimary = false,
            createdAtEpochMillis = 123_500L
        )
        val coach = ProgressionPlayerProfile(
            profileId = profileId,
            objectives = listOf(selectedGoal, secondaryGoal),
            updatedAtEpochMillis = 123_600L
        )
        prefs.edit()
            .putString("progression_profile_$profileId", ProgressionProfileCodec.encode(coach))
            .putBoolean("progression_profile_migrated_$profileId", true)
            .commit()

        val archive = File(context.cacheDir, "coach-primary-roundtrip.zip")
        try {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
            prefs.edit()
                .remove("progression_profile_$profileId")
                .remove("progression_profile_migrated_$profileId")
                .commit()

            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(archive))

            val restored = ProgressionProfileCodec.decodeOrNull(
                prefs.getString("progression_profile_$profileId", null), profileId
            )!!
            assertEquals("selected-research", restored.primaryObjective?.id)
            assertEquals(listOf("selected-research"), restored.objectives
                .filter { it.isPrimary }.map { it.id })
            assertEquals(11, restored.primaryObjective?.targetLevel)
            assertEquals("secondary-building", restored.objectives.single {
                !it.isPrimary
            }.id)
        } finally {
            archive.delete()
        }
    }


    @Test
    fun createdSafDocumentCleanupUsesRealDocumentsContractProviderCall() {
        RecordingSafProvider.reset()
        val authority = "com.landsofjail.test.saf.delete"
        val providerInfo = ProviderInfo().apply { this.authority = authority }
        val controller = Robolectric.buildContentProvider(RecordingSafProvider::class.java)
            .create(providerInfo)
        val uri = DocumentsContract.buildDocumentUri(authority, "new-export.zip")
        try {
            cleanupCreatedSafDocument(
                deleteDocument = { DocumentsContract.deleteDocument(context.contentResolver, uri) },
                fallbackDelete = { context.contentResolver.delete(uri, null, null) }
            )

            assertEquals(1, RecordingSafProvider.documentsContractDeleteCalls)
            assertEquals(0, RecordingSafProvider.fallbackDeleteCalls)
        } finally {
            controller.shutdown()
        }
    }

    @Test
    fun createdSafDocumentCleanupUsesResolverDeleteWhenProviderRejectsContractCall() {
        RecordingSafProvider.reset()
        RecordingSafProvider.rejectDocumentsContractDelete = true
        val authority = "com.landsofjail.test.saf.fallback"
        val providerInfo = ProviderInfo().apply { this.authority = authority }
        val controller = Robolectric.buildContentProvider(RecordingSafProvider::class.java)
            .create(providerInfo)
        val uri = DocumentsContract.buildDocumentUri(authority, "new-export.zip")
        try {
            cleanupCreatedSafDocument(
                deleteDocument = { DocumentsContract.deleteDocument(context.contentResolver, uri) },
                fallbackDelete = { context.contentResolver.delete(uri, null, null) }
            )

            assertEquals(1, RecordingSafProvider.documentsContractDeleteCalls)
            assertEquals(1, RecordingSafProvider.fallbackDeleteCalls)
        } finally {
            controller.shutdown()
        }
    }

    class RecordingSafProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
            if (method == "android:deleteDocument") {
                documentsContractDeleteCalls += 1
                if (rejectDocumentsContractDelete) {
                    throw UnsupportedOperationException("Simulated provider delete rejection")
                }
                return Bundle()
            }
            return super.call(method, arg, extras)
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            fallbackDeleteCalls += 1
            return 1
        }

        override fun getType(uri: Uri): String = "application/zip"

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? = null

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int = 0

        companion object {
            var documentsContractDeleteCalls = 0
            var fallbackDeleteCalls = 0
            var rejectDocumentsContractDelete = false

            fun reset() {
                documentsContractDeleteCalls = 0
                fallbackDeleteCalls = 0
                rejectDocumentsContractDelete = false
            }
        }
    }

    @Test
    fun createdSafDocumentCleanupUsesDocumentsContractWhenItSucceeds() {
        var fallbackCalls = 0

        cleanupCreatedSafDocument(
            deleteDocument = { true },
            fallbackDelete = { fallbackCalls++; 0 }
        )

        assertEquals(0, fallbackCalls)
    }

    @Test
    fun createdSafDocumentCleanupFallsBackWhenDocumentsContractReturnsFalse() {
        var fallbackCalls = 0

        cleanupCreatedSafDocument(
            deleteDocument = { false },
            fallbackDelete = { fallbackCalls++; 1 }
        )

        assertEquals(1, fallbackCalls)
    }

    @Test
    fun createdSafDocumentCleanupFallsBackWhenDocumentsContractIsUnsupported() {
        var fallbackCalls = 0

        cleanupCreatedSafDocument(
            deleteDocument = { throw UnsupportedOperationException("Provider does not support deleteDocument") },
            fallbackDelete = { fallbackCalls++; 1 }
        )

        assertEquals(1, fallbackCalls)
    }

    @Test
    fun createdSafDocumentCleanupDenialDoesNotReplaceOriginalPublicationFailure() {
        val publicationFailure = IOException("Interrupted SAF publication")
        val failure = runCatching {
            publishCreatedSafDocument<String>(
                publish = { throw publicationFailure },
                cleanupCreatedDocument = {
                    cleanupCreatedSafDocument(
                        deleteDocument = { throw SecurityException("Delete denied") },
                        fallbackDelete = { throw SecurityException("Fallback delete denied") }
                    )
                }
            )
        }.exceptionOrNull()

        assertTrue(failure === publicationFailure)
    }

    @Test
    fun createdSafDocumentIsNotDeletedAfterSuccessfulPublication() {
        var cleanupCalls = 0

        val result = publishCreatedSafDocument(
            publish = { "verified-sha256" },
            cleanupCreatedDocument = { cleanupCalls++ }
        )

        assertEquals("verified-sha256", result)
        assertEquals(0, cleanupCalls)
    }

    @Test
    fun createdSafDocumentIsCleanedUpWhenPublicationFails() {
        var cleanupCalls = 0
        val publicationFailure = IOException("Simulated interrupted SAF copy")

        val failure = runCatching {
            publishCreatedSafDocument<String>(
                publish = { throw publicationFailure },
                cleanupCreatedDocument = { cleanupCalls++ }
            )
        }.exceptionOrNull()

        assertTrue(failure === publicationFailure)
        assertEquals(1, cleanupCalls)
    }

    @Test
    fun createdSafDocumentCleanupFailureDoesNotMaskPublicationFailure() {
        val publicationFailure = IOException("Simulated read-back or SHA-256 failure")
        val cleanupFailure = SecurityException("Provider refused document deletion")

        val failure = runCatching {
            publishCreatedSafDocument<String>(
                publish = { throw publicationFailure },
                cleanupCreatedDocument = { throw cleanupFailure }
            )
        }.exceptionOrNull()

        assertTrue(failure === publicationFailure)
    }


    @Test
    fun exportedArchiveOpensWithStandardZipFileAndContainsExpectedEntries() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profile = SavedPlayerProfile(id = "zipcheck01", name = "Archive standard")
        assertTrue(prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .putString("active_profile_id", profile.id)
            .commit())

        val archive = File(context.cacheDir, "standard-zip-validation.zip")
        try {
            val report = PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))

            assertTrue("The exported archive must exist and be non-empty", archive.isFile && archive.length() > 0L)
            assertEquals(1, report.profiles)
            ZipFile(archive).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toSet()
                assertEquals(setOf("manifest.json", "profiles.json"), names)
                assertTrue(zip.getEntry("manifest.json") != null)
                assertTrue(zip.getEntry("profiles.json") != null)
                assertTrue(zip.getInputStream(zip.getEntry("profiles.json")).use { it.read() } >= 0)
            }
        } finally {
            archive.delete()
        }
    }


}
