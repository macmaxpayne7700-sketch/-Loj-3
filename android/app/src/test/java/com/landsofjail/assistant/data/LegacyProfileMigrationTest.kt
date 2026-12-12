package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.AlliancePlayerProfile
import com.landsofjail.assistant.model.AllianceWorkspace
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.PowerMetric
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LegacyProfileMigrationTest {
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
        assertEquals(listOf(destinationHero), Json.decodeFromString<List<HeroRecord>>(
            legacyPrefs.getString("heroes", "[]") ?: "[]"
        ))
    }

}
