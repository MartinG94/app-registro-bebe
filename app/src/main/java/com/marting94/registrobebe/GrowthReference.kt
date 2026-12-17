package com.marting94.registrobebe

import kotlin.math.*

// Daily WHO Child Growth Standards, extracted and checked by tools/import_growth.py.
internal const val LAST_WHO_DAY = 1856
internal const val FIRST_STANDING_DAY = 731
private const val Z97 = 1.880793608151251
private const val Z99 = 2.326347874040841

internal data class Lms(val power: Double, val median: Double, val scale: Double) {
    private fun quantile(z: Double) = median * if (power == 0.0) exp(scale * z)
        else (1.0 + power * scale * z).pow(1.0 / power)

    val low = quantile(-Z97)
    val high = quantile(Z97)

    // Only rank the central range. No extrapolated z-scores or medical thresholds.
    fun percentile(value: Double): String {
        require(value > 0 && value.isFinite())
        val ratio = ln(value / median)
        val z = if (power == 0.0) ratio / scale else expm1(power * ratio) / (power * scale)
        if (z < -Z99) return "< P1"
        if (z > Z99) return "> P99"
        // Integral of the standard normal density, evaluated for |z| <= 2.327.
        var term = z
        var sum = z
        for (n in 1..24) {
            term *= z * z / (2 * n + 1)
            sum += term
        }
        val probability = 0.5 + sum * exp(-z * z / 2) / sqrt(2 * PI)
        return "P${(probability * 100).roundToInt()}"
    }
}

internal class GrowthReference private constructor(
    val table: GrowthTable,
    val metric: GrowthMetric,
    val birthDay: Long,
    private val rows: List<Lms>
) {
    fun row(day: Long): Lms? {
        val age = day - birthDay
        return if (age in 0L..LAST_WHO_DAY.toLong()) rows[age.toInt()] else null
    }

    fun unavailable(check: GrowthCheck): String? {
        if (row(check.day) == null) return "Esta fecha queda fuera de las tablas de la OMS."
        if (metric == GrowthMetric.HEIGHT) {
            val needsLength = check.day - birthDay < FIRST_STANDING_DAY
            val expected = if (needsLength) Posture.LYING else Posture.STANDING
            if (check.posture != expected) return if (needsLength)
                "Para esta edad la curva usa la longitud medida acostado. Revisá la posición en el control."
            else "Para esta edad la curva usa la talla de pie. Revisá la posición en el control."
        }
        return null
    }

    fun percentile(check: GrowthCheck): String? {
        val value = metric.value(check) ?: return null
        if (unavailable(check) != null) return null
        return row(check.day)?.percentile(value.toDouble() / metric.scale)
    }

    companion object {
        fun load(profile: Profile, metric: GrowthMetric): GrowthReference? {
            val table = profile.growthTable ?: return null
            val birth = profile.birthDate ?: return null
            val resource = "/growth/${metric.code}-${table.file}.csv"
            val stream = checkNotNull(GrowthReference::class.java.getResourceAsStream(resource))
            val rows = stream.bufferedReader().use { reader ->
                check(reader.readLine() == "day,L,M,S")
                List(LAST_WHO_DAY + 1) { index ->
                    val parts = reader.readLine().split(',')
                    check(index == parts[0].toInt())
                    Lms(parts[1].toDouble(), parts[2].toDouble(), parts[3].toDouble())
                }
            }
            return GrowthReference(table, metric, birth.toEpochDay(), rows)
        }
    }
}
