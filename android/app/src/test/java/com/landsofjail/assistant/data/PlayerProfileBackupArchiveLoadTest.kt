package com.landsofjail.assistant.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerProfileBackupArchiveLoadTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun deterministicProfileCountLoadRoundTripsOneTwentyFiveAndOneHundredProfiles() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)

        listOf(1, 25, 100).forEach { count ->
            prefs.edit().clear().commit()
            val profiles = (1..count).map { index ->
                SavedPlayerProfile(
                    id = "load%04d".format(index),
                    name = "Profil %03d".format(index)
                )
            }
            assertTrue(
                prefs.edit()
                    .putString("player_profiles_v1", json.encodeToString(profiles))
                    .putString("active_profile_id", profiles.first().id)
                    .commit()
            )

            val (archive, report) = PlayerProfileBackupArchive.exportToCacheFile(context)
            try {
                assertTrue(archive.isFile)
                assertTrue(archive.length() > 0L)
                assertEquals(count, report.profiles)

                val restored = PlayerProfileBackupArchive.importFromFile(context, archive)
                assertEquals(count, restored.profiles)

                val restoredProfiles = json.decodeFromString<List<SavedPlayerProfile>>(
                    prefs.getString("player_profiles_v1", "[]")!!
                )
                assertEquals(profiles.map { it.id }, restoredProfiles.map { it.id })
                assertEquals(profiles.map { it.name }, restoredProfiles.map { it.name })
                assertEquals(profiles.first().id, prefs.getString("active_profile_id", null))
            } finally {
                archive.delete()
            }
        }
    }
}
