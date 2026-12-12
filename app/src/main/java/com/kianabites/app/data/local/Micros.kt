package com.kianabites.app.data.local

import kotlin.math.roundToInt

/**
 * Fiber, sugar and a few minerals and vitamins. Every value is optional: a food database or the
 * photo scan may not know them, and an unknown value is left out rather than counted as zero.
 * Stored flat on meal_entries (Room embeds it; Supabase has matching snake_case columns).
 */
data class Micros(
    val fiberG: Double? = null,
    val sugarG: Double? = null,
    val sodiumMg: Double? = null,
    val potassiumMg: Double? = null,
    val calciumMg: Double? = null,
    val ironMg: Double? = null,
    val vitaminCMg: Double? = null,
) {
    val isEmpty: Boolean get() = Nutrient.entries.all { it.of(this) == null }

    fun scaled(factor: Double) = Micros(
        fiberG?.times(factor), sugarG?.times(factor), sodiumMg?.times(factor), potassiumMg?.times(factor),
        calciumMg?.times(factor), ironMg?.times(factor), vitaminCMg?.times(factor),
    )

    /** "Fiber 3 g · Potassium 422 mg …", only the known ones. */
    val summary: String
        get() = Nutrient.entries.mapNotNull { n -> n.of(this)?.let { "${n.label} ${n.format(it)}" } }.joinToString(" · ")

    /**
     * The nutrients shown in the app, with a general adult daily reference (US FDA Daily Values).
     * [limit] marks the ones to stay under rather than reach.
     */
    enum class Nutrient(val label: String, val unit: String, val daily: Double, val limit: Boolean, val of: (Micros) -> Double?) {
        Fiber("Fiber", "g", 28.0, false, Micros::fiberG),
        Sugar("Sugar", "g", 50.0, true, Micros::sugarG),
        Sodium("Sodium", "mg", 2300.0, true, Micros::sodiumMg),
        Potassium("Potassium", "mg", 4700.0, false, Micros::potassiumMg),
        Calcium("Calcium", "mg", 1300.0, false, Micros::calciumMg),
        Iron("Iron", "mg", 18.0, false, Micros::ironMg),
        VitaminC("Vitamin C", "mg", 90.0, false, Micros::vitaminCMg),
        ;

        fun format(value: Double): String =
            (if (value < 10 && unit == "mg" && value % 1 != 0.0) "%.1f".format(value) else "%,d".format(value.roundToInt())) + " $unit"
    }

    companion object {
        /** Adds two sets, keeping a value unknown only when both sides are unknown. */
        fun sum(items: List<Micros?>): Micros {
            fun total(pick: (Micros) -> Double?): Double? =
                items.mapNotNull { it?.let(pick) }.takeIf { it.isNotEmpty() }?.sum()
            return Micros(
                total(Micros::fiberG), total(Micros::sugarG), total(Micros::sodiumMg), total(Micros::potassiumMg),
                total(Micros::calciumMg), total(Micros::ironMg), total(Micros::vitaminCMg),
            )
        }
    }
}
