package com.landsofjail.assistant.ui

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RoutineStateRecoveryTest {
    private lateinit var context: Context
    private lateinit var preferences: android.content.SharedPreferences

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        preferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun radarRoutineIsRestoredAsOptionalAndDisabledByDefault() {
        val radar = defaultAndroidRoutineItems().single { it.id == "radar" }

        assertEquals("Missions Radar", radar.title)
        assertEquals(360, radar.minutes)
        assertEquals(false, radar.enabled)
        assertEquals(null, radar.endsAtMs)
    }

    @Test
    fun malformedRoutineJsonIsQuarantinedAndDefaultsRemainUsable() {
        val raw = "[{not-json"
        preferences.edit().putString(ROUTINE_STATE_KEY, raw).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        assertEquals(raw, preferences.getString("routine_items_corrupt_backup_v1", null))
        assertEquals(raw, preferences.getString(ROUTINE_STATE_KEY, null))
    }

    @Test
    fun duplicateRoutineIdsAreQuarantinedInsteadOfSilentlyOverwriting() {
        val raw = """[{"id":"g1","minutes":30,"enabled":true},{"id":"g1","minutes":90,"enabled":false}]"""
        preferences.edit().putString(ROUTINE_STATE_KEY, raw).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        assertEquals(raw, preferences.getString("routine_items_corrupt_backup_v1", null))
        assertEquals(raw, preferences.getString(ROUTINE_STATE_KEY, null))
    }

    @Test
    fun unsupportedRoutineIdIsQuarantinedInsteadOfSilentlyDiscarded() {
        val raw = """[{"id":"g1","minutes":30,"enabled":true},{"id":"future-routine","minutes":60,"enabled":true}]"""
        preferences.edit().putString(ROUTINE_STATE_KEY, raw).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        assertEquals(raw, preferences.getString("routine_items_corrupt_backup_v1", null))
        assertEquals(raw, preferences.getString(ROUTINE_STATE_KEY, null))
    }

    @Test
    fun malformedLegacyRoutineSnapshotIsQuarantinedDuringMigration() {
        val raw = "{broken-legacy"
        preferences.edit().putString("legacy_routine_preferences_v1", raw).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        assertEquals(raw, preferences.getString("legacy_routine_preferences_v1", null))
        val legacyBackup = JSONObject(preferences.getString("legacy_routine_preferences_corrupt_backup_v1", null)!!)
        assertEquals("legacy-routine-snapshot-v1", legacyBackup.getString("format"))
        assertEquals(raw, legacyBackup.getString("value"))
        val quarantine = preferences.getString("legacy_routine_migration_corrupt_backup_v1", null)
        assertNotNull(quarantine)
        assertTrue(quarantine!!.contains("legacy-routine-migration-quarantine-v2"))
        assertTrue(quarantine.contains("legacy_snapshot"))
        assertTrue(preferences.contains(ROUTINE_STATE_KEY))
    }

    @Test
    fun invalidRoutineFieldsAreQuarantinedInsteadOfSilentlyCoerced() {
        val invalidRows = listOf(
            """{"id":"g1","minutes":0,"enabled":true}""",
            """{"id":"g1","minutes":"30","enabled":true}""",
            """{"id":"g1","minutes":30,"enabled":"true"}""",
            """{"id":"g1","minutes":30,"enabled":true,"endsAtMs":-1}""",
            """{"id":"g1","minutes":30,"enabled":true,"endsAtMs":12.5}""",
            """{"id":"g1","minutes":30,"enabled":true,"endsAtMs":9.223372036854776E18}""",
            """{"id":"g1","minutes":9.223372036854776E18,"enabled":true}""",
            """{"id":"g1","minutes":30,"enabled":false,"endsAtMs":1234,"pausedRemainingMs":500}""",
            """{"id":"g1","minutes":30,"enabled":false,"pausedRemainingMs":604800001}""",
            """{"id":"g1","minutes":30,"enabled":true,"durationInput":"30min"}"""
        )

        invalidRows.forEach { row ->
            preferences.edit().clear().putString(ROUTINE_STATE_KEY, "[$row]").commit()

            val restored = loadAndroidRoutineItems(context)

            assertEquals(defaultAndroidRoutineItems(), restored)
            assertEquals("[$row]", preferences.getString("routine_items_corrupt_backup_v1", null))
            assertEquals("[$row]", preferences.getString(ROUTINE_STATE_KEY, null))
        }
    }

    @Test
    fun legacyPausedTimerDoesNotRestoreAnActiveDeadlineAtTheSameTime() {
        context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
            .edit()
            .putInt("minutes_g1", 45)
            .putBoolean("enabled_g1", true)
            .putLong("end_g1", 5_000L)
            .putLong("paused_g1", 12_000L)
            .commit()

        val migrated = loadAndroidRoutineItems(context)
        val harvest = migrated.single { it.id == "g1" }

        assertEquals(45, harvest.minutes)
        assertEquals(null, harvest.endsAtMs)
        assertEquals(12_000L, harvest.pausedRemainingMs)

        val persisted = preferences.getString(ROUTINE_STATE_KEY, null)
        assertTrue(persisted != null)
        val reloaded = decodeRoutineItems(persisted!!, defaultAndroidRoutineItems())
            .single { it.id == "g1" }
        assertEquals(null, reloaded.endsAtMs)
        assertEquals(12_000L, reloaded.pausedRemainingMs)
    }

    @Test
    fun invalidLegacyRoutineValuesAreQuarantinedWithoutCoercionOrDeletingSources() {
        val offline = context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
        offline.edit()
            .putFloat("minutes_g1", 30.5f)
            .putBoolean("enabled_g1", true)
            .putLong("end_g1", -1L)
            .putLong("paused_g1", 604_800_001L)
            .putString("duration_g1", "30min")
            .commit()
        val rawLegacy = """{"minutes_g2":{"value":9.223372036854776E18}}"""
        preferences.edit().putString("legacy_routine_preferences_v1", rawLegacy).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        val quarantine = preferences.getString("legacy_routine_migration_corrupt_backup_v1", null).orEmpty()
        assertTrue(quarantine.contains("30.5"))
        assertTrue(quarantine.contains("-1"))
        assertTrue(quarantine.contains("30min"))
        assertTrue(quarantine.contains("9.223372036854776E18"))
        assertEquals(30.5f, offline.getFloat("minutes_g1", 0f))
        assertEquals(-1L, offline.getLong("end_g1", 0L))
        assertEquals("30min", offline.getString("duration_g1", null))
        assertEquals(rawLegacy, preferences.getString("legacy_routine_preferences_v1", null))
    }

    @Test
    fun oversizedLegacyRoutineSnapshotIsRecordedAsMetadataWithoutCopyingPayload() {
        val raw = "x".repeat(20_000)
        preferences.edit().putString("legacy_routine_preferences_v1", raw).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        val quarantine = preferences.getString("legacy_routine_migration_corrupt_backup_v1", null).orEmpty()
        assertTrue(quarantine.length <= 16 * 1024)
        assertTrue(quarantine.contains("value_omitted"))
        assertTrue(quarantine.contains("20000"))
        assertEquals(raw, preferences.getString("legacy_routine_preferences_v1", null))
    }

    @Test
    fun unsupportedLegacyPreferenceTypesAreNotStringifiedAndSourcesRemain() {
        val offline = context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
        val largeSet = (0 until 5_000).map { "entry-$it" }.toSet()
        offline.edit().putStringSet("minutes_g1", largeSet).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        val quarantine = preferences.getString("legacy_routine_migration_corrupt_backup_v1", null).orEmpty()
        assertTrue(quarantine.length <= 16 * 1024)
        assertTrue(quarantine.contains("java.util.Set") || quarantine.contains("java.util.HashSet"))
        assertTrue(quarantine.contains("value_omitted"))
        assertEquals(largeSet, offline.getStringSet("minutes_g1", emptySet()))
    }

    @Test
    fun legacyRoutineMigrationAcceptsExactValidValues() {
        context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
            .edit()
            .putInt("minutes_g1", 45)
            .putBoolean("enabled_g1", false)
            .putLong("end_g1", 5_000L)
            .putString("duration_g1", "45")
            .commit()

        val migrated = loadAndroidRoutineItems(context)
        val harvest = migrated.single { it.id == "g1" }

        assertEquals(45, harvest.minutes)
        assertEquals(false, harvest.enabled)
        assertEquals(5_000L, harvest.endsAtMs)
        assertEquals("45", harvest.durationInput)
        assertTrue(!preferences.contains("legacy_routine_migration_corrupt_backup_v1"))
    }

    @Test
    fun startingAllActiveRoutinesDoesNotResetExistingRunningOrDueTimers() {
        val defaults = defaultAndroidRoutineItems()
        val running = defaults[0].copy(endsAtMs = 90_000L)
        val due = defaults[1].copy(endsAtMs = 500L)
        val paused = defaults[2].copy(enabled = false, pausedRemainingMs = 45_000L)
        val notStarted = defaults[3]

        val started = startEnabledRoutinesWithoutActiveTimers(
            listOf(running, due, paused, notStarted),
            nowMs = 10_000L
        )

        assertEquals(90_000L, started[0].endsAtMs)
        assertEquals(500L, started[1].endsAtMs)
        assertEquals(45_000L, started[2].pausedRemainingMs)
        assertEquals(null, started[2].endsAtMs)
        assertEquals(10_000L + notStarted.minutes * 60_000L, started[3].endsAtMs)
    }

    @Test
    fun startingRoutineDoesNotCreateOverflowedOrNegativeDeadlines() {
        val defaults = defaultAndroidRoutineItems()
        val unchangedOnOverflow = startEnabledRoutinesWithoutActiveTimers(
            defaults,
            nowMs = Long.MAX_VALUE - 100L
        )
        assertEquals(defaults, unchangedOnOverflow)

        val unchangedOnNegativeClock = startEnabledRoutinesWithoutActiveTimers(
            defaults,
            nowMs = -1L
        )
        assertEquals(defaults, unchangedOnNegativeClock)
    }

    @Test
    fun routinePreferenceWithUnexpectedTypeIsQuarantined() {
        preferences.edit().putInt(ROUTINE_STATE_KEY, 42).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        val backup = preferences.getString("routine_items_corrupt_backup_v1", null).orEmpty()
        assertTrue(backup.contains("java.lang.Integer"))
        assertTrue(backup.contains("42"))
    }
}