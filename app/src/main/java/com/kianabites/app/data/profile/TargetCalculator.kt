package com.kianabites.app.data.profile

import java.time.LocalDate
import java.time.Period
import kotlin.math.max
import kotlin.math.roundToInt

/** Values match the check constraints in the Supabase profiles and goals tables. */
enum class Sex(val db: String, val label: String) {
    Female("female", "Female"),
    Male("male", "Male");

    companion object { fun fromDb(v: String?) = entries.firstOrNull { it.db == v } }
}

enum class ActivityLevel(val db: String, val label: String, val detail: String, val factor: Double) {
    Sedentary("sedentary", "Sedentary", "Desk job, little exercise", 1.2),
    Light("light", "Lightly active", "Exercise 1 to 3 days a week", 1.375),
    Moderate("moderate", "Moderately active", "Exercise 3 to 5 days a week", 1.55),
    Active("active", "Very active", "Hard exercise 6 to 7 days a week", 1.725),
    VeryActive("very_active", "Athlete", "Physical job or training twice a day", 1.9);

    companion object { fun fromDb(v: String?) = entries.firstOrNull { it.db == v } }
}

enum class GoalType(val db: String, val label: String, val calorieShift: Int) {
    Lose("lose", "Lose weight", -500),
    Maintain("maintain", "Maintain", 0),
    Gain("gain", "Build muscle", 300);

    companion object { fun fromDb(v: String?) = entries.firstOrNull { it.db == v } }
}

data class Targets(
    val calories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val waterMl: Int = 2000,
) {
    companion object {
        /** Used before onboarding has produced real targets. */
        val Default = Targets(calories = 2000, proteinG = 150, carbsG = 200, fatG = 65)
    }
}

object TargetCalculator {

    fun age(birthDate: LocalDate, today: LocalDate = LocalDate.now()): Int =
        Period.between(birthDate, today).years

    /** Resting energy from the Mifflin-St Jeor equation, in kcal per day. */
    fun bmr(sex: Sex, weightKg: Double, heightCm: Double, age: Int): Double {
        val base = 10 * weightKg + 6.25 * heightCm - 5 * age
        return if (sex == Sex.Male) base + 5 else base - 161
    }

    /**
     * Daily targets: maintenance (BMR times activity) shifted by the goal, never below a safe floor.
     * Protein 1.8 g per kg body weight, fat 25% of calories, carbs fill the rest.
     */
    fun targets(
        sex: Sex,
        weightKg: Double,
        heightCm: Double,
        age: Int,
        activity: ActivityLevel,
        goal: GoalType,
    ): Targets {
        val maintenance = bmr(sex, weightKg, heightCm, age) * activity.factor
        val floor = if (sex == Sex.Male) 1500 else 1200
        val calories = max(floor, (maintenance + goal.calorieShift).roundToInt()).roundTo(10)
        val protein = (weightKg * 1.8).roundToInt()
        val fat = (calories * 0.25 / 9).roundToInt()
        val carbs = max(0, ((calories - protein * 4 - fat * 9) / 4.0).roundToInt())
        return Targets(calories = calories, proteinG = protein, carbsG = carbs, fatG = fat, waterMl = (weightKg * 35).roundToInt().roundTo(50))
    }

    private fun Int.roundTo(step: Int) = ((this + step / 2) / step) * step
}
