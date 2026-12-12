package com.kianabites.app.workout

import com.kianabites.app.data.local.ExerciseSetEntity
import com.kianabites.app.data.workout.BurnEstimate
import com.kianabites.app.data.workout.CardioActivity
import com.kianabites.app.data.workout.Split
import com.kianabites.app.ui.workouts.WorkoutsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutTest {
    private fun set(i: Int, name: String, reps: Int?, kg: Double?) =
        ExerciseSetEntity("s$i", "w", name, i, reps, kg, 0L)

    @Test
    fun setsAreGroupedByExerciseInOrder() {
        val summary = WorkoutsViewModel.summarize(
            listOf(set(2, "Squat", 5, 100.0), set(0, "Bench press", 8, 60.0), set(1, "Bench press", 6, 62.5)),
        )
        assertEquals(listOf("Bench press", "Squat"), summary.map { it.name })
        assertEquals("2 sets · 6–8 reps · up to 62.5 kg", summary[0].detail)
        assertEquals("1 set · 5 reps · up to 100 kg", summary[1].detail)
    }

    @Test
    fun burnUsesMetWeightAndTime() {
        // 30 min of running at 9.8 MET for 70 kg = 343 kcal.
        assertEquals(343, BurnEstimate.kcal(CardioActivity.Running.met, 30, 70.0))
        assertEquals(BurnEstimate.kcal(3.5, 60, BurnEstimate.DEFAULT_WEIGHT_KG), BurnEstimate.kcal(3.5, 60, null))
    }

    @Test
    fun splitsMatchByName() {
        assertEquals(Split.FullBody, Split.fromName(" full body "))
        assertEquals(Split.Posterior, Split.fromName("Posterior"))
        assertNull(Split.fromName("Arms"))
    }
}
