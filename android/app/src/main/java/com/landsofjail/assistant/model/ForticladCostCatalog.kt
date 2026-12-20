package com.landsofjail.assistant.model

/**
 * Community reference costs per paid Forticlad stage.
 * Values are estimates; confirm them in-game before spending resources.
 */
data class ForticladBuildingCostTable(
    val buildingId: String,
    val stages: List<Pair<Int, Int>>
)

object ForticladCostCatalog {
    val buildings = listOf(
        ForticladBuildingCostTable("warden_office", listOf(
            250 to 0, 320 to 0, 490 to 0, 600 to 0, 720 to 0,
            360 to 24, 400 to 36, 460 to 48, 510 to 72, 630 to 168
        )),
        ForticladBuildingCostTable("shield_barracks", listOf(
            130 to 0, 150 to 0, 230 to 0, 250 to 0, 300 to 0,
            160 to 10, 180 to 15, 210 to 22, 230 to 32, 290 to 75
        )),
        ForticladBuildingCostTable("bomber_barracks", listOf(
            130 to 0, 150 to 0, 230 to 0, 250 to 0, 300 to 0,
            160 to 10, 180 to 15, 210 to 22, 230 to 32, 290 to 75
        )),
        ForticladBuildingCostTable("shooter_barracks", listOf(
            130 to 0, 150 to 0, 230 to 0, 250 to 0, 300 to 0,
            160 to 10, 180 to 15, 210 to 22, 230 to 32, 290 to 75
        )),
        ForticladBuildingCostTable("communication_center", listOf(
            50 to 0, 60 to 0, 80 to 0, 110 to 0, 130 to 0,
            90 to 5, 100 to 8, 110 to 12, 130 to 17, 160 to 41
        )),
        ForticladBuildingCostTable("command_center", listOf(
            50 to 0, 60 to 0, 80 to 0, 110 to 0, 130 to 0,
            70 to 5, 80 to 8, 90 to 12, 100 to 14, 130 to 34
        )),
        ForticladBuildingCostTable("medical_station", listOf(
            50 to 0, 60 to 0, 80 to 0, 110 to 0, 130 to 0,
            70 to 5, 80 to 8, 90 to 12, 100 to 14, 130 to 34
        ))
    )
}
