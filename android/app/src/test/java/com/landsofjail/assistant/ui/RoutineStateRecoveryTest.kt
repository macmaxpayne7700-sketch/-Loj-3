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
    fun routinePreferenceWithUnexpectedTypeIsQuarantined() {
        preferences.edit().putInt(ROUTINE_STATE_KEY, 42).commit()

        val restored = loadAndroidRoutineItems(context)

        assertEquals(defaultAndroidRoutineItems(), restored)
        val backup = preferences.getString("routine_items_corrupt_backup_v1", null).orEmpty()
        assertTrue(backup.contains("java.lang.Integer"))
        assertTrue(backup.contains("42"))
    }
}
