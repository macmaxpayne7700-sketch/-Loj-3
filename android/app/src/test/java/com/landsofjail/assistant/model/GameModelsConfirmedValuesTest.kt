package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameModelsConfirmedValuesTest {
    @Test
    fun uncertainWardenLevelIsNeverUsedAsConfirmedProgress() {
        val confirmed = PowerMetric(
            puissanceTotaleTexte = "12,345",
            niveauPrisonOuQG = "Niv. 18"
        )
        val uncertain = confirmed.copy(
            niveauPrisonOuQG = "Niv. 19",
            incertain = true,
            raisonIncertitude = "lecture partielle"
        )

        assertEquals(18, confirmed.confirmedWardenLevel())
        assertNull(uncertain.confirmedWardenLevel())
    }

    @Test
    fun legacyDuplicateResourcesCollapseAndConfirmedStockWinsOverUncertainTotal() {
        val legacy = listOf(
            ResourceRecord("Nourriture", "211.2M", 211_200_000.0),
            ResourceRecord("Nourriture", "7.0B", 7_000_000_000.0, incertain = true,
                raisonIncertitude = "Valeur OCR locale abrégée"),
            ResourceRecord("Bois", "256.8M", 256_800_000.0),
            ResourceRecord("Bois", "6.6B", 6_600_000_000.0, incertain = true,
                raisonIncertitude = "Valeur OCR locale abrégée")
        )

        val normalized = mergeResourceRecords(legacy, emptyList())

        assertEquals(2, normalized.size)
        assertEquals(211_200_000.0, normalized.single { it.nom == "Nourriture" }.confirmedQuantity()!!, 0.0)
        assertEquals(256_800_000.0, normalized.single { it.nom == "Bois" }.confirmedQuantity()!!, 0.0)
    }

    @Test
    fun uncertainOrInvalidResourceQuantitiesAreNeverUsedAsConfirmedStock() {
        val confirmed = ResourceRecord("Bois", "1 200", 1200.0)
        val uncertain = confirmed.copy(quantiteNumerique = 900.0, incertain = true)
        val missing = confirmed.copy(quantiteNumerique = null)
        val negative = confirmed.copy(quantiteNumerique = -1.0)
        val infinite = confirmed.copy(quantiteNumerique = Double.POSITIVE_INFINITY)

        assertEquals(1200.0, confirmed.confirmedQuantity()!!, 0.0)
        assertNull(uncertain.confirmedQuantity())
        assertNull(missing.confirmedQuantity())
        assertNull(negative.confirmedQuantity())
        assertNull(infinite.confirmedQuantity())
    }
    @Test
    fun levelOnlyCaptureDoesNotReplacePreviouslyMeasuredPower() {
        val measured = PowerMetric("509 256 511", 509_256_511L)
        val levelOnly = PowerMetric("Non mesurée", niveauPrisonOuQG = "Niv. 18",
            niveauLaboratoireForticlad = "Niv. 6")

        val merged = preferPowerMetric(measured, levelOnly)

        assertEquals("509 256 511", merged?.puissanceTotaleTexte)
        assertEquals(509_256_511L, merged?.puissanceTotaleNumerique)
        assertEquals("Niv. 18", merged?.niveauPrisonOuQG)
        assertEquals("Niv. 6", merged?.niveauLaboratoireForticlad)
    }

    @Test
    fun measuredPowerReplacesLevelOnlyPlaceholderAndKeepsExistingBuildingLevels() {
        val levelOnly = PowerMetric("Non mesurée", niveauPrisonOuQG = "Niv. 18")
        val measured = PowerMetric("8.6M", 8_600_000L)

        val merged = preferPowerMetric(levelOnly, measured)

        assertEquals(8_600_000L, merged?.puissanceTotaleNumerique)
        assertEquals("Niv. 18", merged?.niveauPrisonOuQG)
    }

    @Test
    fun weakerPowerObservationDoesNotEraseConfirmedPowerButCanFillMissingLevels() {
        val confirmed = PowerMetric("509 256 511", 509_256_511L)
        val weaker = PowerMetric("24.5M", 24_500_000L,
            niveauPrisonOuQG = "Niv. 17", incertain = true)

        val merged = preferPowerMetric(confirmed, weaker)

        assertEquals(509_256_511L, merged?.puissanceTotaleNumerique)
        assertEquals("Niv. 17", merged?.niveauPrisonOuQG)
    }

    @Test
    fun incomingPowerWithoutNumericMeasurementCannotReplaceConfirmedReading() {
        val confirmed = PowerMetric("509 256 511", 509_256_511L)
        val invalid = PowerMetric("valeur illisible", niveauLaboratoireForticlad = "Niv. 6",
            incertain = true)

        val merged = preferPowerMetric(confirmed, invalid)

        assertEquals(509_256_511L, merged?.puissanceTotaleNumerique)
        assertEquals("Niv. 6", merged?.niveauLaboratoireForticlad)
    }

}
