package com.landsofjail.assistant.ui

import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.ComposeView
import com.landsofjail.assistant.data.ProgressionProfileStore
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.CalculatorDataMode
import com.landsofjail.assistant.model.PlayerResourceStock
import com.landsofjail.assistant.model.ProgressionCatalog
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.ResourceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class ProgressionCoachScreenResourceCaptureTest {

    private fun seedProfile(activity: ComponentActivity, profile: ProgressionPlayerProfile) {
        ProgressionProfileStore.save(activity, profile)
    }

    private fun readProfile(activity: ComponentActivity, profileId: String): ProgressionPlayerProfile {
        val preferences = activity.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val encoded = preferences.getString("progression_profile_$profileId", null)
        return ProgressionProfileCodec.decodeOrNull(encoded, profileId)
            ?: error("Profile $profileId was not persisted")
    }

    private fun openCoach(
        activity: ComponentActivity,
        profileId: String,
        onRefreshCompleted: () -> Unit
    ): ComposeView {
        val view = ComposeView(activity)
        activity.setContentView(view)
        view.setContent {
            MaterialTheme {
                ProgressionCoachScreen(
                    profileId = profileId,
                    language = AppLanguage.EN,
                    resources = listOf(ResourceRecord("Wood", "900", 900.0, false)),
                    onRefreshCompleted = onRefreshCompleted
                )
            }
        }
        return view
    }

    private fun awaitCallback(callbackCount: AtomicInteger, expected: Int) {
        var attempts = 0
        while (callbackCount.get() < expected && attempts < 120) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
            attempts++
        }
        assertEquals("Coach refresh callback did not run for opening $expected", expected, callbackCount.get())
    }

    private fun closeCoach(activity: ComponentActivity, view: ComposeView) {
        activity.runOnUiThread {
            view.disposeComposition()
            activity.setContentView(android.view.View(activity))
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun mixedModeOpensRealCoachAndKeepsManual500AsTheSingleDisplayedRow() {
        val profileId = "coach-ui-mixed-manual-priority"
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val seeded = ProgressionPlayerProfile(profileId = profileId, calculatorDataMode = CalculatorDataMode.MIXED)
            .recordManualResourceValue("wood", 500L, 100L)
            .recordResourceCapture("wood", 900L, uncertain = false, capturedAtEpochMillis = 200L)
        seedProfile(activity, seeded)
        val callbackCount = AtomicInteger()
        var view: ComposeView? = null

        try {
            activity.runOnUiThread {
                view = openCoach(activity, profileId) { callbackCount.incrementAndGet() }
            }
            awaitCallback(callbackCount, 1)

            val persisted = readProfile(activity, profileId)
            val selected = persisted.calculatorResourceStocks().single { it.resourceId == "wood" }
            assertEquals(500L, selected.quantity)
            val rows = progressionResourceDisplayRows(persisted).filter { it.resourceId == "wood" }
            assertEquals("Exactly one wood row must be displayed", 1, rows.size)
            assertEquals(500L, rows.single().quantity)
            assertEquals(ProgressionResourceDisplaySource.MANUAL, rows.single().source)
        } finally {
            view?.let { closeCoach(activity, it) }
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun legacyUnconfirmedResourceStockIsDisplayedAsReviewNeverAsOcr() {
        val profile = ProgressionPlayerProfile(
            profileId = "coach-display-legacy-review",
            resourceStocks = listOf(PlayerResourceStock("wood", 700L, false, 100L))
        )
        val row = progressionResourceDisplayRows(profile).single()
        assertEquals("wood", row.resourceId)
        assertEquals(700L, row.quantity)
        assertEquals(ProgressionResourceDisplaySource.REVIEW, row.source)
    }

    @Test
    fun validatedOcrInManualModeIsDisplayedAsReview() {
        val profile = ProgressionPlayerProfile(
            profileId = "coach-display-manual-mode",
            calculatorDataMode = CalculatorDataMode.MANUAL
        ).recordResourceCapture("wood", 900L, uncertain = false, capturedAtEpochMillis = 200L)

        assertTrue(profile.calculatorResourceStocks().isEmpty())
        val row = progressionResourceDisplayRows(profile).single()
        assertEquals(900L, row.quantity)
        assertEquals(ProgressionResourceDisplaySource.REVIEW, row.source)
    }

    @Test
    fun twoCoachOpeningsEachRunRefreshAndSecondStartsAfterFirstIsClosed() {
        val profileId = "coach-ui-two-openings"
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val seeded = ProgressionPlayerProfile(profileId = profileId)
            .recordResourceCapture("wood", 700L, uncertain = true, capturedAtEpochMillis = 100L)
        seedProfile(activity, seeded)
        val originalHistory = seeded.calculatorObservations
        val callbackCount = AtomicInteger()
        var first: ComposeView? = null
        var second: ComposeView? = null

        try {
            activity.runOnUiThread {
                first = openCoach(activity, profileId) { callbackCount.incrementAndGet() }
            }
            awaitCallback(callbackCount, 1)
            assertEquals(originalHistory, readProfile(activity, profileId).calculatorObservations)

            first?.let { closeCoach(activity, it) }
            first = null

            activity.runOnUiThread {
                second = openCoach(activity, profileId) { callbackCount.incrementAndGet() }
            }
            awaitCallback(callbackCount, 2)
            assertEquals(originalHistory, readProfile(activity, profileId).calculatorObservations)
        } finally {
            second?.let { closeCoach(activity, it) }
            first?.let { closeCoach(activity, it) }
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun openingCoachDoesNotTurnOcrResourceIntoConfirmedStock() {
        val profileId = "coach-ui-d1a-no-confirmation"
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val callbackCount = AtomicInteger()
        var view: ComposeView? = null

        try {
            seedProfile(
                activity,
                ProgressionPlayerProfile(profileId = profileId)
                    .recordResourceCapture("wood", 900L, uncertain = false, capturedAtEpochMillis = 100L)
            )
            activity.runOnUiThread {
                view = openCoach(activity, profileId) { callbackCount.incrementAndGet() }
            }
            awaitCallback(callbackCount, 1)

            val saved = readProfile(activity, profileId)
            assertNotNull(saved)
            assertFalse(saved.resourceStocks.any { it.confirmed })
            assertEquals(
                "Opening the Coach must not append or rewrite OCR resource observations",
                1,
                saved.calculatorObservations.count { it.fieldKey == "progression:stock:wood" }
            )
        } finally {
            view?.let { closeCoach(activity, it) }
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun firstConfirmedCatalogLevelStillAllowsAutomaticObjectiveRefresh() {
        val profileId = "coach-ui-objective-refresh"
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val callbackCount = AtomicInteger()
        var view: ComposeView? = null
        val firstLevel = ProgressionCatalog.wardensOffice.first().step.toLevel
        val seeded = ProgressionPlayerProfile(profileId = profileId)
            .recordManualLevelValue("warden_office", firstLevel, 100L)
        seedProfile(activity, seeded)

        try {
            activity.runOnUiThread {
                view = openCoach(activity, profileId) { callbackCount.incrementAndGet() }
            }
            awaitCallback(callbackCount, 1)
            val saved = readProfile(activity, profileId)
            assertTrue(saved.objectives.any {
                it.domain.name == "BUILDING" && it.targetId == "warden_office"
            })
        } finally {
            view?.let { closeCoach(activity, it) }
            controller.pause().stop().destroy()
        }
    }
}
