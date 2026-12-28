package com.landsofjail.assistant.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.ComposeView
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.canonicalProgressionResourceId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ProgressionCoachScreenResourceCaptureTest {

    @Test
    fun screenDoesNotPersistCertainOcrResourceAsPlayerConfirmation() {
        val profileId = "coach-ui-d1a"
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val composeView = ComposeView(activity)

        try {
            activity.runOnUiThread {
                activity.setContentView(composeView)
                composeView.setContent {
                    MaterialTheme {
                        ProgressionCoachScreen(
                            profileId = profileId,
                            language = AppLanguage.EN,
                            resources = listOf(
                                ResourceRecord(
                                    "Wood",
                                    "900",
                                    900.0,
                                    false
                                )
                            )
                        )
                    }
                }
            }

            val preferences = activity.getSharedPreferences(
                "loj_assistant",
                android.content.Context.MODE_PRIVATE
            )
            val key = "progression_profile_$profileId"

            var attempts = 0
            while (!preferences.contains(key) && attempts < 40) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(25)
                attempts++
            }

            assertTrue(
                "The real Coach screen did not persist its resource refresh",
                preferences.contains(key)
            )

            val saved = ProgressionProfileCodec.decodeOrNull(
                preferences.getString(key, null),
                profileId
            )
            assertNotNull(saved)

            val wood = saved!!.resourceStocks.single {
                canonicalProgressionResourceId(it.resourceId) == "wood"
            }

            assertFalse(
                "OCR from ProgressionCoachScreen must not become a player confirmation",
                wood.confirmed
            )
        } finally {
            activity.runOnUiThread {
                composeView.disposeComposition()
            }
            controller.pause().stop().destroy()
        }
    }
}
