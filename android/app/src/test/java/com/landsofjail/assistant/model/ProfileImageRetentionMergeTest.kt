package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class ProfileImageRetentionMergeTest {

    @Test
    fun staleAutosaveCannotResurrectAnImagePointerClearedByRetention() {
        val stale = SavedPlayerProfile(
            id = "profile-a",
            name = "Player A",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "analysis-1",
                    imageUriString = "file:///private/analysis-captures/old.jpg",
                    resumeCapture = "OCR data remains"
                )
            )
        )
        val durable = stale.copy(
            analyses = stale.analyses.map { it.copy(imageUriString = "") }
        )

        val merged = preserveRetainedAnalysisImagePointers(listOf(stale), listOf(durable))

        assertEquals("", merged.single().analyses.single().imageUriString)
        assertEquals("OCR data remains", merged.single().analyses.single().resumeCapture)
        assertNotSame(stale, merged.single())
    }

    @Test
    fun retentionTombstonesAreScopedToBothProfileAndAnalysisIdentity() {
        val staleA = SavedPlayerProfile(
            id = "profile-a",
            name = "A",
            analyses = listOf(
                ScreenshotAnalysis(id = "same-analysis", imageUriString = "file:///a.jpg"),
                ScreenshotAnalysis(id = "new-analysis", imageUriString = "file:///new.jpg")
            )
        )
        val staleB = SavedPlayerProfile(
            id = "profile-b",
            name = "B",
            analyses = listOf(
                ScreenshotAnalysis(id = "same-analysis", imageUriString = "file:///b.jpg")
            )
        )
        val durable = listOf(
            staleA.copy(analyses = listOf(
                ScreenshotAnalysis(id = "same-analysis", imageUriString = "")
            )),
            staleB.copy(analyses = listOf(
                ScreenshotAnalysis(id = "same-analysis", imageUriString = "file:///b.jpg")
            ))
        )

        val merged = preserveRetainedAnalysisImagePointers(listOf(staleA, staleB), durable)

        assertEquals("", merged[0].analyses[0].imageUriString)
        assertEquals("file:///new.jpg", merged[0].analyses[1].imageUriString)
        assertEquals("file:///b.jpg", merged[1].analyses[0].imageUriString)
    }

    @Test
    fun missingDurableAnalysisDoesNotBlockNewCaptureImages() {
        val candidate = SavedPlayerProfile(
            id = "profile-a",
            name = "A",
            analyses = listOf(
                ScreenshotAnalysis(id = "new-analysis", imageUriString = "file:///new.jpg")
            )
        )
        val durable = listOf(SavedPlayerProfile(id = "profile-a", name = "A"))

        val merged = preserveRetainedAnalysisImagePointers(listOf(candidate), durable)

        assertEquals("file:///new.jpg", merged.single().analyses.single().imageUriString)
    }
}
