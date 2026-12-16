package com.landsofjail.assistant.model

import java.math.BigInteger

/**
 * A candidate troop composition. Percentages always refer to the order
 * Shieldbearer / Bomber / Shooter and must form exactly 100%.
 */
data class RallyTroopRatio(
    val shieldPercent: Int,
    val bomberPercent: Int,
    val shooterPercent: Int
) {
    init {
        require(shieldPercent in 0..100)
        require(bomberPercent in 0..100)
        require(shooterPercent in 0..100)
        require(shieldPercent + bomberPercent + shooterPercent == 100) {
            "Troop percentages must total 100."
        }
    }
}

/** Exact troop counts calculated from a march capacity. */
data class RallyTroopAllocation(
    val shield: Long,
    val bomber: Long,
    val shooter: Long
) {
    init {
        require(shield >= 0L && bomber >= 0L && shooter >= 0L)
        require(shield <= Long.MAX_VALUE - bomber) {
            "Troop allocation total exceeds Long range."
        }
        require(shield + bomber <= Long.MAX_VALUE - shooter) {
            "Troop allocation total exceeds Long range."
        }
    }

    fun total(): Long = shield + bomber + shooter
}

/**
 * Converts a percentage candidate into exact troop counts.
 *
 * Uses integer arithmetic and largest-remainder allocation. The sum always
 * equals the requested march capacity, including capacities near Long.MAX_VALUE.
 * Ties are resolved consistently in Shieldbearer, Bomber, Shooter order.
 */
fun calculateRallyTroopAllocation(
    totalTroops: Long,
    ratio: RallyTroopRatio
): RallyTroopAllocation {
    require(totalTroops >= 0L) { "Troop capacity cannot be negative." }
    val total = BigInteger.valueOf(totalTroops)
    val percentages = listOf(
        ratio.shieldPercent,
        ratio.bomberPercent,
        ratio.shooterPercent
    )
    val divisor = BigInteger.valueOf(100L)
    val shares = percentages.map { percent ->
        total.multiply(BigInteger.valueOf(percent.toLong())).divideAndRemainder(divisor)
    }
    val counts = shares.map { it[0] }.toMutableList()
    val allocated = counts.fold(BigInteger.ZERO, BigInteger::add)
    // Percentages sum to 100, so largest-remainder distribution leaves 0..2 troops.
    val remaining = total.subtract(allocated).toInt()
    val priority = shares.indices.sortedWith(
        compareByDescending<Int> { shares[it][1] }.thenBy { it }
    )
    repeat(remaining) { index ->
        counts[priority[index]] = counts[priority[index]].add(BigInteger.ONE)
    }
    // Each count is non-negative and no larger than totalTroops (a Long).
    return RallyTroopAllocation(
        shield = counts[0].toLong(),
        bomber = counts[1].toLong(),
        shooter = counts[2].toLong()
    )
}