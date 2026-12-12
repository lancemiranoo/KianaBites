package com.kianabites.app

import com.kianabites.app.data.profile.ActivityLevel
import com.kianabites.app.data.profile.GoalType
import com.kianabites.app.data.profile.Sex
import com.kianabites.app.data.profile.TargetCalculator
import com.kianabites.app.ui.profile.ProfileForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TargetCalculatorTest {
    @Test
    fun ageFromBirthday() {
        val today = LocalDate.of(2026, 12, 12)
        assertEquals(25, TargetCalculator.age(LocalDate.of(2001, 12, 12), today))
        assertEquals(24, TargetCalculator.age(LocalDate.of(2001, 12, 13), today))
    }

    @Test
    fun mifflinStJeor() {
        // 10*70 + 6.25*175 - 5*25 + 5 = 1673.75
        assertEquals(1673.75, TargetCalculator.bmr(Sex.Male, 70.0, 175.0, 25), 0.001)
        // 10*60 + 6.25*165 - 5*30 - 161 = 1320.25
        assertEquals(1320.25, TargetCalculator.bmr(Sex.Female, 60.0, 165.0, 30), 0.001)
    }

    @Test
    fun targetsAddUpAndRespectGoal() {
        val maintain = TargetCalculator.targets(Sex.Male, 70.0, 175.0, 25, ActivityLevel.Moderate, GoalType.Maintain)
        val lose = TargetCalculator.targets(Sex.Male, 70.0, 175.0, 25, ActivityLevel.Moderate, GoalType.Lose)
        // 1673.75 * 1.55 = 2594 -> 2590
        assertEquals(2590, maintain.calories)
        assertEquals(2090, lose.calories)
        assertEquals(126, maintain.proteinG)
        val kcalFromMacros = maintain.proteinG * 4 + maintain.carbsG * 4 + maintain.fatG * 9
        assertTrue(kotlin.math.abs(kcalFromMacros - maintain.calories) < 15)
    }

    @Test
    fun caloriesNeverBelowFloor() {
        val t = TargetCalculator.targets(Sex.Female, 35.0, 140.0, 80, ActivityLevel.Sedentary, GoalType.Lose)
        assertEquals(1200, t.calories)
    }
}

class ProfileFormTest {
    private val valid = ProfileForm(
        username = "lance_m",
        birthDate = LocalDate.of(2000, 1, 1),
        sex = Sex.Male,
        heightCm = "175",
        weightKg = "70.5",
        activity = ActivityLevel.Light,
        goal = GoalType.Lose,
    )

    @Test
    fun validFormBuildsInput() {
        assertTrue(valid.errors().isEmpty())
        assertNotNull(valid.toInput())
        assertEquals(70.5, valid.toInput()!!.weightKg, 0.0)
    }

    @Test
    fun badFieldsAreReported() {
        val bad = valid.copy(username = "x", heightCm = "abc", targetWeightKg = "5")
        val errors = bad.errors().keys
        assertEquals(setOf(ProfileForm.Field.Username, ProfileForm.Field.Height, ProfileForm.Field.TargetWeight), errors)
        assertNull(bad.toInput())
    }

    @Test
    fun tooYoungIsRejected() {
        val kid = valid.copy(birthDate = LocalDate.now().minusYears(10))
        assertTrue(ProfileForm.Field.Birthday in kid.errors())
    }
}
