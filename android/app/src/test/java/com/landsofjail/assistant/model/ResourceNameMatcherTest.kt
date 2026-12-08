package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceNameMatcherTest {
    @Test
    fun matchesResourceNamesInAllSupportedLanguages() {
        val cases = listOf(
            // French
            "Nourriture" to "food", "Bois" to "wood", "Acier" to "steel", "Essence" to "gasoline",
            // English
            "Food" to "food", "Wood" to "wood", "Steel" to "steel", "Gasoline" to "gasoline",
            // German
            "Nahrung" to "food", "Holz" to "wood", "Stahl" to "steel", "Benzin" to "gasoline",
            // Turkish
            "Yiyecek" to "food", "Odun" to "wood", "Çelik" to "steel", "Benzin" to "gasoline",
            // Russian
            "Еда" to "food", "Дерево" to "wood", "Сталь" to "steel", "Бензин" to "gasoline",
            // Chinese
            "食物" to "food", "木材" to "wood", "钢材" to "steel", "汽油" to "gasoline",
            // Italian
            "Cibo" to "food", "Legno" to "wood", "Acciaio" to "steel", "Benzina" to "gasoline",
            // Japanese
            "食料" to "food", "木材" to "wood", "鋼材" to "steel", "ガソリン" to "gasoline",
            // Korean
            "식량" to "food", "목재" to "wood", "강철" to "steel", "휘발유" to "gasoline",
            // Composite labels shown by the app
            "Nourriture (Food)" to "food", "Acier (Steel)" to "steel"
        )
        cases.forEach { (name, key) ->
            assertTrue("$name should match $key", ResourceNameMatcher.matchesWardenCost(name, key))
        }
    }

    @Test
    fun doesNotMatchUnknownOrEmptyResourceNames() {
        assertFalse(ResourceNameMatcher.matchesWardenCost("", "food"))
        assertFalse(ResourceNameMatcher.matchesWardenCost("Diamants", "food"))
        assertFalse(ResourceNameMatcher.matchesWardenCost("Nourriture", "unknown"))
        assertFalse(ResourceNameMatcher.matchesWardenCost("Different", "steel"))
        assertFalse(ResourceNameMatcher.matchesWardenCost("Seafood", "food"))
        assertFalse(ResourceNameMatcher.matchesWardenCost("Wooden", "wood"))
    }
    @Test
    fun uncertainResourceReadDoesNotOverwriteConfirmedQuantity() {
        val confirmed = ResourceRecord(
            nom = "Nourriture",
            quantiteTexte = "12.5M",
            quantiteNumerique = 12_500_000.0,
            incertain = false
        )
        val uncertain = ResourceRecord(
            nom = "nourriture",
            quantiteTexte = "125M",
            quantiteNumerique = 125_000_000.0,
            incertain = true,
            raisonIncertitude = "Chiffres partiellement masqués"
        )

        val merged = mergeResourceRecords(listOf(confirmed), listOf(uncertain))

        assertTrue(merged.single().quantiteTexte == "12.5M")
        assertTrue(merged.single().quantiteNumerique == 12_500_000.0)
        assertFalse(merged.single().incertain)
    }

    @Test
    fun reliableResourceReadReplacesPreviousAndKeepsMissingNumericValue() {
        val previous = ResourceRecord("Bois", "8M", 8_000_000.0)
        val fresh = ResourceRecord("Bois", "9M", null, incertain = false)

        val merged = mergeResourceRecords(listOf(previous), listOf(fresh)).single()

        assertTrue(merged.quantiteTexte == "9M")
        assertTrue(merged.quantiteNumerique == 8_000_000.0)
        assertFalse(merged.incertain)
    }

    @Test
    fun blankOrUnknownResourceReadCannotErasePreviousValue() {
        val previous = ResourceRecord("Acier", "4M", 4_000_000.0)
        val blank = ResourceRecord("Acier", "", null, incertain = true)

        val merged = mergeResourceRecords(listOf(previous), listOf(blank)).single()

        assertTrue(merged.quantiteTexte == "4M")
        assertTrue(merged.quantiteNumerique == 4_000_000.0)
    }


    @Test
    fun localizedResourceAliasesWithSameConfirmedQuantityResolveSafely() {
        val resources = listOf(
            ResourceRecord("Food", "12M", 12_000_000.0),
            ResourceRecord("Nourriture", "12M", 12_000_000.0)
        )
        assertEquals(12_000_000.0, confirmedWardenResourceQuantity(resources, "food"))
    }

    @Test
    fun conflictingLocalizedResourceAliasesRemainUnknown() {
        val resources = listOf(
            ResourceRecord("Food", "12M", 12_000_000.0),
            ResourceRecord("Nourriture", "15M", 15_000_000.0)
        )
        assertNull(confirmedWardenResourceQuantity(resources, "food"))
    }

    @Test
    fun uncertainLocalizedAliasDoesNotOverrideSingleConfirmedStock() {
        val resources = listOf(
            ResourceRecord("Food", "12M", 12_000_000.0),
            ResourceRecord("Nourriture", "125M", 125_000_000.0, incertain = true)
        )
        assertEquals(12_000_000.0, confirmedWardenResourceQuantity(resources, "food"))
    }
}
