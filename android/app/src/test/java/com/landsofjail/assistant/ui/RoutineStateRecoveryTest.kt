package com.landsofjail.assistant.ui

import android.content.Context
import org.junit.Assert.assertEquals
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
        assertEquals(raw, preferences.getString("legacy_routine_preferences_corrupt_backup_v1", null))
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
    fun routinePreferenceWithUnexpectedTypeIsQuarantined() {
        preferences.edit().putInt(ROUTINE_STATE_KEY, 42).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        val backup = preferences.getString("routine_items_corrupt_backup_v1", null).orEmpty()
        assertTrue(backup.contains("java.lang.Integer"))
        assertTrue(backup.contains("42"))
    }
}