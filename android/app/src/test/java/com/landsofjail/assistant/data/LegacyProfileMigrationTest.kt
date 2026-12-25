package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.PlayerResourceStock
import com.landsofjail.assistant.model.ProgressionDomain
import com.landsofjail.assistant.model.ProgressionLevelRecord
import com.landsofjail.assistant.model.ProgressionObjective
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.landsofjail.assistant.model.AlliancePlayerProfile
import com.landsofjail.assistant.model.AllianceWorkspace
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.FieldProvenance
import com.landsofjail.assistant.model.HeroSkill
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.RobotSkill
import com.landsofjail.assistant.model.ScreenshotAnalysis
import com.landsofjail.assistant.model.resolveFieldProvenance
import com.landsofjail.assistant.model.PowerMetric
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LegacyProfileMigrationTest {
    @Test
    fun legacyProgressFieldsFillOnlyMissingValuesInPartiallyPopulatedProfile() {
        val existing = SavedPlayerProfile(
            id = "profile_12345678",
            name = "Profil",
            svsPreparationChecks = listOf(true, false, false, false, false),
            objectivePower = "45M",
            objectiveTroops = "",
            objectiveResources = ""
        )

        val migrated = mergeLegacyProfileProgress(
            profile = existing,
            legacyChecks = listOf(false, true, true, false, true),
            legacyPower = "99M",
            legacyTroops = "80M",
            legacyResources = "700M"
        )

        assertEquals(existing.svsPreparationChecks, migrated.svsPreparationChecks)
        assertEquals("45M", migrated.objectivePower)
        assertEquals("80M", migrated.objectiveTroops)
        assertEquals("700M", migrated.objectiveResources)
    }

    @Test
    fun legacyProgressChecksAreImportedWhenCurrentProfileHasNoChecks() {
        val existing = SavedPlayerProfile(id = "profile_12345678", name = "Profil")
        val legacyChecks = listOf(true, false, true, false, true)

        val migrated = mergeLegacyProfileProgress(
            existing, legacyChecks, "10M", "20M", "30M"
        )

        assertEquals(legacyChecks, migrated.svsPreparationChecks)
        assertEquals("10M", migrated.objectivePower)
        assertEquals("20M", migrated.objectiveTroops)
        assertEquals("30M", migrated.objectiveResources)
    }

    @Test
    fun legacyFloatInventoryValuesAreAcceptedOnlyWithinExactIntegerRange() {
        assertEquals(16_777_215L, parseLegacyInventoryStockValue(16_777_215f))
        assertEquals(null, parseLegacyInventoryStockValue(16_777_216f))
        assertEquals(null, parseLegacyInventoryStockValue(16_777_218f))
        assertEquals(null, parseLegacyInventoryStockValue(Float.MAX_VALUE))
    }


    @Test
    fun legacyMigrationPreservesUncertaintyAndExplicitProvenanceForHeroesAndRobots() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().commit()

        val legacyHero = HeroRecord(
            nom = "ADA",
            niveau = 50,
            niveauTexte = "50",
            incertain = true,
            competences = listOf(HeroSkill(nom = "War", niveau = "10"))
        )
        val explicitlyAnnotatedHero = HeroRecord(
            nom = "EDWIN",
            niveau = 40,
            niveauTexte = "40",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            competences = listOf(
                HeroSkill(
                    nom = "Aim",
                    niveau = "8",
                    niveauProvenance = FieldProvenance.OCR_UNVERIFIED
                )
            )
        )
        val legacyRobot = RobotRecord(
            nom = "Hercules",
            niveau = "20",
            incertain = true,
            competences = listOf(RobotSkill(nom = "Pilot", niveau = "3"))
        )
        val analysis = ScreenshotAnalysis(
            id = "legacy-analysis",
            robots = listOf(legacyRobot)
        )
        legacyPrefs.edit()
            .putString("heroes", Json.encodeToString(listOf(legacyHero, explicitlyAnnotatedHero)))
            .putString("analyses", Json.encodeToString(listOf(analysis)))
            .commit()

        val migrated = LegacyProfileMigration.migrateIfNeeded(
            context,
            emptyList(),
            Json { ignoreUnknownKeys = true }
        ).single()

        assertEquals(listOf(legacyHero, explicitlyAnnotatedHero), migrated.heroes)
        assertEquals(listOf(legacyRobot), migrated.robots)
        assertEquals(
            FieldProvenance.LEGACY_UNVERIFIED,
            resolveFieldProvenance(
                hasValue = true,
                explicit = migrated.heroes.first().niveauProvenance,
                legacyUncertain = migrated.heroes.first().incertain
            )
        )
        assertEquals(
            FieldProvenance.MANUAL_CONFIRMED,
            migrated.heroes.last().niveauProvenance
        )
        assertEquals(
            FieldProvenance.OCR_UNVERIFIED,
            migrated.heroes.last().competences.single().niveauProvenance
        )
        assertEquals(
            FieldProvenance.LEGACY_UNVERIFIED,
            resolveFieldProvenance(
                hasValue = true,
                explicit = migrated.robots.single().niveauProvenance,
                legacyUncertain = migrated.robots.single().incertain
            )
        )
        assertEquals(
            FieldProvenance.LEGACY_UNVERIFIED,
            resolveFieldProvenance(
                hasValue = true,
                explicit = migrated.robots.single().competences.single().niveauProvenance,
                legacyUncertain = migrated.robots.single().incertain
            )
        )
    }

    @Test
    fun allianceWorkspaceDoesNotPreventOtherLegacyFieldsFromMigrating() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().commit()

        val workspace = AllianceWorkspace(
            server = "311",
            allianceName = "YRo",
            ownProfile = AlliancePlayerProfile(playerName = "Joueur")
        )
        val heroes = listOf(HeroRecord(nom = "Héros test", niveauTexte = "80"))
        val resources = listOf(ResourceRecord(nom = "Nourriture", quantiteTexte = "1.2M"))
        val power = PowerMetric(puissanceTotaleTexte = "25M")

        legacyPrefs.edit()
            .putString("alliance_workspace", Json.encodeToString(workspace))
            .putString("heroes", Json.encodeToString(heroes))
            .putString("resources", Json.encodeToString(resources))
            .putString("current_power", Json.encodeToString(power))
            .commit()

        val existing = SavedPlayerProfile(id = "profile-main", name = "Profil")
        val migrated = LegacyProfileMigration.migrateIfNeeded(
            context,
            listOf(existing),
            Json { ignoreUnknownKeys = true }
        )

        assertEquals(1, migrated.size)
        assertEquals("profile-main", migrated.single().id)
        assertEquals(workspace, migrated.single().allianceWorkspace)
        assertEquals(heroes, migrated.single().heroes)
        assertEquals(resources, migrated.single().resources)
        assertEquals(power, migrated.single().currentPower)
    }

    @Test
    fun existingAllianceWorkspaceIsPreservedWhileLegacyHeroesMigrate() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().commit()

        val currentWorkspace = AllianceWorkspace(
            server = "311",
            allianceName = "YRo",
            ownProfile = AlliancePlayerProfile(playerName = "Nom actuel")
        )
        val oldWorkspace = AllianceWorkspace(
            server = "999",
            allianceName = "Ancienne alliance",
            ownProfile = AlliancePlayerProfile(playerName = "Ancien nom")
        )
        val oldHeroes = listOf(HeroRecord(nom = "Héros historique", niveauTexte = "70"))
        legacyPrefs.edit()
            .putString("alliance_workspace", Json.encodeToString(oldWorkspace))
            .putString("heroes", Json.encodeToString(oldHeroes))
            .commit()

        val current = SavedPlayerProfile(
            id = "profile-main",
            name = "Profil",
            allianceWorkspace = currentWorkspace
        )
        val migrated = LegacyProfileMigration.migrateIfNeeded(
            context,
            listOf(current),
            Json { ignoreUnknownKeys = true }
        )

        assertEquals(1, migrated.size)
        assertEquals(currentWorkspace, migrated.single().allianceWorkspace)
        assertEquals(oldHeroes, migrated.single().heroes)
    }

    @Test
    fun populatedCurrentProfileIsNotOverwrittenByLegacyGameData() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().commit()

        val existingHero = HeroRecord(nom = "Héros actuel", niveauTexte = "90")
        val oldHero = HeroRecord(nom = "Ancien héros", niveauTexte = "50")
        legacyPrefs.edit().putString("heroes", Json.encodeToString(listOf(oldHero))).commit()

        val current = SavedPlayerProfile(
            id = "profile-main",
            name = "Profil",
            heroes = listOf(existingHero)
        )
        val migrated = LegacyProfileMigration.migrateIfNeeded(
            context,
            listOf(current),
            Json { ignoreUnknownKeys = true }
        )

        assertEquals(listOf(current), migrated)
        assertFalse(migrated.single().heroes.contains(oldHero))
    }
    @Test
    fun partiallyPopulatedCurrentProfileReceivesOnlyMissingLegacyFields() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().commit()

        val currentHero = HeroRecord(nom = "Héros actuel", niveauTexte = "90")
        val legacyHero = HeroRecord(nom = "Ancien héros", niveauTexte = "50")
        val legacyResources = listOf(ResourceRecord(nom = "Nourriture", quantiteTexte = "2M"))
        val legacyPower = PowerMetric(puissanceTotaleTexte = "30M")
        legacyPrefs.edit()
            .putString("heroes", Json.encodeToString(listOf(legacyHero)))
            .putString("resources", Json.encodeToString(legacyResources))
            .putString("current_power", Json.encodeToString(legacyPower))
            .commit()

        val current = SavedPlayerProfile(
            id = "profile-existing",
            name = "Profil existant",
            heroes = listOf(currentHero)
        )
        val migrated = LegacyProfileMigration.migrateIfNeeded(
            context,
            listOf(current),
            Json { ignoreUnknownKeys = true }
        )

        assertEquals(1, migrated.size)
        assertEquals("profile-existing", migrated.single().id)
        assertEquals("Profil existant", migrated.single().name)
        assertEquals(listOf(currentHero), migrated.single().heroes)
        assertEquals(legacyResources, migrated.single().resources)
        assertEquals(legacyPower, migrated.single().currentPower)
    }


    @Test
    fun unexpectedLegacyPreferenceTypeIsQuarantinedAndOriginalValueIsRetained() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().putInt("heroes", 73).commit()

        val existing = SavedPlayerProfile(id = "profile-main", name = "Profil")
        val migration = runCatching {
            LegacyProfileMigration.migrateIfNeeded(
                context,
                listOf(existing),
                Json { ignoreUnknownKeys = true }
            )
        }

        assertTrue("Unexpected legacy preference types must not abort migration", migration.isSuccess)
        assertEquals(listOf(existing), migration.getOrThrow())
        assertEquals(73, legacyPrefs.getInt("heroes", -1))
        val quarantine = legacyPrefs.getString("legacy_corrupt_heroes_backup_v1", null).orEmpty()
        assertTrue(quarantine.contains("java.lang.Integer"))
        assertTrue(quarantine.contains("73"))
    }

    @Test
    fun malformedLegacyJsonIsQuarantinedAndOtherValidFieldsStillMigrate() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        val legacyResources = listOf(ResourceRecord(nom = "Nourriture", quantiteTexte = "3M"))
        legacyPrefs.edit()
            .clear()
            .putString("heroes", "{broken-json")
            .putString("resources", Json.encodeToString(legacyResources))
            .commit()

        val existing = SavedPlayerProfile(id = "profile-main", name = "Profil")
        val migration = runCatching {
            LegacyProfileMigration.migrateIfNeeded(
                context,
                listOf(existing),
                Json { ignoreUnknownKeys = true }
            )
        }

        assertTrue(migration.isFailure)
        assertEquals(Json.encodeToString(legacyResources), legacyPrefs.getString("resources", null))
        assertEquals("{broken-json", legacyPrefs.getString("heroes", null))
        val quarantine = legacyPrefs.getString("legacy_corrupt_heroes_backup_v1", null).orEmpty()
        assertTrue(quarantine.contains("java.lang.String"))
        assertTrue(quarantine.contains("{broken-json"))
    }

    @Test
    fun zipRestoreMigrationBlockPreventsDestinationLegacyDataFromBeingMerged() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().putBoolean("legacy_profile_migration_blocked_v1", true).commit()
        legacyPrefs.edit().clear().commit()

        val restored = SavedPlayerProfile(
            id = "profile-source",
            name = "Profil source",
            heroes = listOf(HeroRecord(nom = "Héros source", niveauTexte = "90"))
        )
        val destinationHero = HeroRecord(nom = "Héros tablette", niveauTexte = "50")
        val destinationWorkspace = AllianceWorkspace(
            server = "999",
            allianceName = "Ancienne tablette",
            ownProfile = AlliancePlayerProfile(playerName = "Ancien joueur")
        )
        legacyPrefs.edit()
            .putString("heroes", Json.encodeToString(listOf(destinationHero)))
            .putString("alliance_workspace", Json.encodeToString(destinationWorkspace))
            .commit()

        val result = LegacyProfileMigration.migrateIfNeeded(
            context,
            listOf(restored),
            Json { ignoreUnknownKeys = true }
        )

        assertEquals(listOf(restored), result)
        assertEquals(Json.encodeToString(listOf(destinationHero)), legacyPrefs.getString("heroes", "[]"))
    }


    @Test
    fun historicalProgressionDataStoreAndForticladStocksAreImportedWithoutDeletingSources() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-001"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        oldInventory.edit().clear().putLong("forticlad_cores", 1_250L)
            .putLong("advanced_cores", 80L).commit()

        val historical = ProgressionPlayerProfile(
            profileId = profileId,
            objectives = listOf(
                ProgressionObjective("building-warden-20", ProgressionDomain.BUILDING, "warden_office", 20, true, 10L)
            ),
            levels = listOf(ProgressionLevelRecord("warden_office", 16, true, 20L)),
            resourceStocks = listOf(PlayerResourceStock("wood", 500L, true, 30L))
        )
        val oldStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        oldStore.edit {
            it[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(historical)
            it[booleanPreferencesKey("legacy_migration_complete")] = true
        }

        val migrated = ProgressionProfileMigration.load(context, profileId)

        assertEquals(historical.objectives, migrated.objectives)
        assertEquals(16, migrated.confirmedLevel("warden_office"))
        assertEquals(500L, migrated.confirmedStock("wood"))
        assertEquals(1_250L, migrated.confirmedStock("forticlad cores"))
        assertEquals(80L, migrated.confirmedStock("advanced forticlad cores"))
        assertEquals(
            ProgressionProfileCodec.encode(historical),
            oldStore.data.first()[stringPreferencesKey("profile_json")]
        )
        assertEquals(1_250L, oldInventory.getLong("forticlad_cores", -1L))
        assertEquals(true, targetPrefs.getBoolean("progression_profile_migrated_$profileId", false))
    }

    @Test
    fun currentProgressionValuesWinAndOnlyMissingForticladStockIsImported() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-002"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        val current = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 18, true, 200L)),
            resourceStocks = listOf(
                PlayerResourceStock("wood", 900L, true, 210L),
                PlayerResourceStock("forticlad cores", 100L, true, 220L)
            )
        )
        targetPrefs.edit()
            .remove("legacy_profile_migration_blocked_v1")
            .putString("progression_profile_$profileId", ProgressionProfileCodec.encode(current))
            .remove("progression_profile_migrated_$profileId").commit()
        oldInventory.edit().clear().putLong("forticlad_cores", 1_250L)
            .putLong("advanced_cores", 80L).commit()

        val historical = current.copy(
            levels = listOf(ProgressionLevelRecord("warden_office", 12, true, 100L)),
            resourceStocks = listOf(PlayerResourceStock("wood", 400L, true, 100L))
        )
        ProgressionProfileMigration.legacyDataStore(context, profileId).edit {
            it[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(historical)
        }

        val migrated = ProgressionProfileMigration.load(context, profileId)

        assertEquals(18, migrated.confirmedLevel("warden_office"))
        assertEquals(900L, migrated.confirmedStock("wood"))
        assertEquals(100L, migrated.confirmedStock("forticlad cores"))
        assertEquals(80L, migrated.confirmedStock("advanced forticlad cores"))
    }

    @Test
    fun corruptHistoricalProgressionDataIsRetainedAndDoesNotCreateAnEmptyTarget() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-003"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        val oldStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        oldStore.edit { it[stringPreferencesKey("profile_json")] = "{broken" }

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals("{broken", oldStore.data.first()[stringPreferencesKey("profile_json")])
    }

    @Test
    fun legacySharedPreferencesProgressionProfileAndPartialInventoryAreImported() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-004"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyProfilePrefs = context.getSharedPreferences("progression_profile_$profileId", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        val historical = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 14, true, 100L))
        )
        legacyProfilePrefs.edit().clear()
            .putString("profile", ProgressionProfileCodec.encode(historical)).commit()
        oldInventory.edit().clear().putLong("advanced_cores", 35L).commit()

        val migrated = ProgressionProfileMigration.load(context, profileId)

        assertEquals(14, migrated.confirmedLevel("warden_office"))
        assertEquals(35L, migrated.confirmedStock("advanced forticlad cores"))
        assertEquals(ProgressionProfileCodec.encode(historical), legacyProfilePrefs.getString("profile", null))
    }

    @Test
    fun legacyForticladStockWithUnexpectedTypeStopsMigrationWithoutLosingSource() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-bad-type"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        oldInventory.edit().clear().putString("forticlad_cores", "1250").commit()

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals("1250", oldInventory.getString("forticlad_cores", null))
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals(null, targetPrefs.all["progression_profile_migrated_$profileId"])
    }

    @Test
    fun legacyCoachProfileWithUnexpectedTypeStopsMigrationWithoutLosingSource() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-bad-profile"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyProfilePrefs = context.getSharedPreferences("progression_profile_$profileId", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        legacyProfilePrefs.edit().clear().putInt("profile", 42).commit()

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals(42, legacyProfilePrefs.all["profile"])
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals(null, targetPrefs.all["progression_profile_migrated_$profileId"])
    }

    @Test
    fun negativeLegacyForticladStockStopsMigrationInsteadOfBecomingZero() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-bad-negative"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        oldInventory.edit().clear().putLong("advanced_cores", -25L).commit()

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals(-25L, oldInventory.getLong("advanced_cores", 0L))
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals(null, targetPrefs.all["progression_profile_migrated_$profileId"])
    }

    @Test
    fun progressionMigrationRejectsUnsafeProfileIdsBeforeOpeningLegacyStores() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val result = runCatching { ProgressionProfileMigration.load(context, "../profile") }
        assertTrue(result.isFailure)
    }


    @Test
    fun completedMigrationDoesNotReimportStaleHistoricalStores() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-005"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .putBoolean("progression_profile_migrated_$profileId", true).commit()
        oldInventory.edit().clear().putLong("forticlad_cores", 999L).commit()
        val oldProfile = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 10, true, 10L))
        )
        ProgressionProfileMigration.legacyDataStore(context, profileId).edit {
            it[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(oldProfile)
        }

        val loaded = ProgressionProfileMigration.load(context, profileId)

        assertEquals(emptyList<ProgressionObjective>(), loaded.objectives)
        assertEquals(null, loaded.confirmedLevel("warden_office"))
        assertEquals(null, loaded.confirmedStock("forticlad cores"))
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals(999L, oldInventory.getLong("forticlad_cores", -1L))
    }


    @Test
    fun zipRestoreBlockPreventsDestinationProgressionAndForticladStoresFromBeingMerged() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-006"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        val restored = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 20, true, 300L))
        )
        targetPrefs.edit()
            .putBoolean("legacy_profile_migration_blocked_v1", true)
            .putString("progression_profile_$profileId", ProgressionProfileCodec.encode(restored))
            .remove("progression_profile_migrated_$profileId").commit()
        oldInventory.edit().clear().putLong("forticlad_cores", 777L).commit()
        val destinationOldProfile = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 8, true, 100L))
        )
        val oldStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        oldStore.edit {
            it[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(destinationOldProfile)
        }

        val migrated = ProgressionProfileMigration.load(context, profileId)

        assertEquals(20, migrated.confirmedLevel("warden_office"))
        assertEquals(null, migrated.confirmedStock("forticlad cores"))
        assertEquals(777L, oldInventory.getLong("forticlad_cores", -1L))
        assertEquals(
            ProgressionProfileCodec.encode(destinationOldProfile),
            oldStore.data.first()[stringPreferencesKey("profile_json")]
        )
        assertEquals(true, targetPrefs.getBoolean("progression_profile_migrated_$profileId", false))
    }

    @Test
    fun blankHistoricalProgressionDataIsRetainedAndDoesNotCompleteMigration() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-blank"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId").commit()
        oldStore.edit { it[stringPreferencesKey("profile_json")] = "   " }

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertFalse(targetPrefs.getBoolean("progression_profile_migrated_$profileId", false))
        assertEquals("   ", oldStore.data.first()[stringPreferencesKey("profile_json")])
    }

    @Test
    fun malformedRestoreBlockMarkerStopsLegacyMergeWithoutChangingSource() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().putString("legacy_profile_migration_blocked_v1", "true").commit()
        val legacyHeroes = listOf(HeroRecord(nom = "Héros historique", niveauTexte = "70"))
        legacyPrefs.edit().clear()
            .putString("heroes", Json.encodeToString(legacyHeroes))
            .commit()

        val result = runCatching {
            LegacyProfileMigration.migrateIfNeeded(
                context,
                listOf(SavedPlayerProfile(id = "profile-main", name = "Profil restauré")),
                Json { ignoreUnknownKeys = true }
            )
        }

        assertTrue(result.isFailure)
        assertEquals(Json.encodeToString(legacyHeroes), legacyPrefs.getString("heroes", null))
        assertFalse(profilePrefs.contains("progression_profile_profile-main"))
    }


    @Test
    fun malformedCoachRestoreBlockMarkerStopsProgressionMergeWithoutChangingSources() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-bad-block"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        val oldStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        targetPrefs.edit().remove("progression_profile_$profileId")
            .remove("progression_profile_migrated_$profileId")
            .putString("legacy_profile_migration_blocked_v1", "true").commit()
        oldInventory.edit().clear().putLong("forticlad_cores", 777L).commit()
        val historical = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 8, true, 100L))
        )
        oldStore.edit { it[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(historical) }

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals("true", targetPrefs.all["legacy_profile_migration_blocked_v1"])
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals(null, targetPrefs.all["progression_profile_migrated_$profileId"])
        assertEquals(777L, oldInventory.getLong("forticlad_cores", -1L))
        assertEquals(
            ProgressionProfileCodec.encode(historical),
            oldStore.data.first()[stringPreferencesKey("profile_json")]
        )
    }

    @Test
    fun malformedCoachMigrationCheckpointStopsReimportWithoutChangingSources() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val profileId = "legacy-ds-bad-checkpoint"
        val targetPrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val oldInventory = context.getSharedPreferences("forticlad_inventory_$profileId", Context.MODE_PRIVATE)
        val oldStore = ProgressionProfileMigration.legacyDataStore(context, profileId)
        targetPrefs.edit().remove("legacy_profile_migration_blocked_v1")
            .remove("progression_profile_$profileId")
            .putString("progression_profile_migrated_$profileId", "true").commit()
        oldInventory.edit().clear().putLong("forticlad_cores", 999L).commit()
        val historical = ProgressionPlayerProfile(
            profileId = profileId,
            levels = listOf(ProgressionLevelRecord("warden_office", 9, true, 110L))
        )
        oldStore.edit { it[stringPreferencesKey("profile_json")] = ProgressionProfileCodec.encode(historical) }

        val result = runCatching { ProgressionProfileMigration.load(context, profileId) }

        assertTrue(result.isFailure)
        assertEquals("true", targetPrefs.all["progression_profile_migrated_$profileId"])
        assertEquals(null, targetPrefs.all["progression_profile_$profileId"])
        assertEquals(999L, oldInventory.getLong("forticlad_cores", -1L))
        assertEquals(
            ProgressionProfileCodec.encode(historical),
            oldStore.data.first()[stringPreferencesKey("profile_json")]
        )
    }



    @Test
    fun completedLegacyProfileMigrationDoesNotResurrectUserClearedFields() {
        val context = RuntimeEnvironment.getApplication()
        val profilePrefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        profilePrefs.edit().clear().commit()
        legacyPrefs.edit().clear().commit()
        val oldHeroes = listOf(HeroRecord(nom = "Héros historique", niveauTexte = "80"))
        legacyPrefs.edit().putString("heroes", Json.encodeToString(oldHeroes)).commit()
        val original = SavedPlayerProfile(id = "profile-main", name = "Compte principal")

        val first = LegacyProfileMigration.migrateIfNeeded(context, listOf(original), Json { ignoreUnknownKeys = true })
        assertEquals(oldHeroes, first.single().heroes)
        assertTrue(profilePrefs.getBoolean("legacy_profile_migration_complete_v1", false))
        assertEquals(first, Json.decodeFromString<List<SavedPlayerProfile>>(
            profilePrefs.getString("player_profiles_v1", "[]")!!
        ))

        val userEdited = first.single().copy(heroes = emptyList())
        profilePrefs.edit().putString("player_profiles_v1", Json.encodeToString(listOf(userEdited))).commit()
        val second = LegacyProfileMigration.migrateIfNeeded(context, listOf(userEdited), Json { ignoreUnknownKeys = true })

        assertTrue(second.single().heroes.isEmpty())
        assertEquals(userEdited, Json.decodeFromString<List<SavedPlayerProfile>>(
            profilePrefs.getString("player_profiles_v1", "[]")!!
        ).single())
        assertEquals(Json.encodeToString(oldHeroes), legacyPrefs.getString("heroes", null))
    }


    @Test
    fun persistedProfileCollectionRejectsDuplicateAndInvalidIdentities() {
        val duplicateIds = listOf(
            SavedPlayerProfile(id = "profile_12345678", name = "Compte A"),
            SavedPlayerProfile(id = "profile_12345678", name = "Compte B")
        )
        assertTrue(runCatching {
            LegacyProfileMigration.validateProfileCollection(duplicateIds)
        }.isFailure)

        val invalidId = listOf(SavedPlayerProfile(id = "x", name = "Profil invalide"))
        assertTrue(runCatching {
            LegacyProfileMigration.validateProfileCollection(invalidId)
        }.isFailure)
    }

    @Test
    fun persistedProfileCollectionRejectsMoreThanOneHundredProfiles() {
        val profiles = (1..101).map { index ->
            SavedPlayerProfile(id = "profile_$index", name = "Profil $index")
        }
        assertTrue(runCatching {
            LegacyProfileMigration.validateProfileCollection(profiles)
        }.isFailure)
    }

}
