package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForticladCostCatalogTest {
    @Test
    fun everyDisplayedBuildingHasTenNonNegativeStageCosts() {
        assertEquals(7, ForticladCostCatalog.buildings.size)
        assertEquals(
            7,
            ForticladCostCatalog.buildings.map { it.buildingId }.distinct().size
        )
        ForticladCostCatalog.buildings.forEach { building ->
            assertEquals(building.buildingId, 10, building.stages.size)
            assertTrue(building.stages.all { (fc, afc) -> fc > 0 && afc >= 0 })
        }
    }

    @Test
    fun fcNineAndTenValuesMatchTheReviewedCommunityCatalog() {
        val byId = ForticladCostCatalog.buildings.associateBy { it.buildingId }

        assertEquals(510 to 72, byId.getValue("warden_office").stages[8])
        assertEquals(630 to 168, byId.getValue("warden_office").stages[9])

        listOf("shield_barracks", "bomber_barracks", "shooter_barracks").forEach { id ->
            assertEquals(230 to 32, byId.getValue(id).stages[8])
            assertEquals(290 to 75, byId.getValue(id).stages[9])
        }

        assertEquals(130 to 17, byId.getValue("communication_center").stages[8])
        assertEquals(160 to 41, byId.getValue("communication_center").stages[9])

        listOf("command_center", "medical_station").forEach { id ->
            assertEquals(100 to 14, byId.getValue(id).stages[8])
            assertEquals(130 to 34, byId.getValue(id).stages[9])
        }
    }
}
