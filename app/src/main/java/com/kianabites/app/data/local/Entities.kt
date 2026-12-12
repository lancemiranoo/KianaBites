package com.kianabites.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local mirrors of the Supabase tables. Ids are UUID strings made on the device so a row
 * can be saved offline and upserted later. [synced] is false until the sync job pushes it.
 * Dates are ISO yyyy-MM-dd strings; timestamps are epoch millis.
 */
@Entity(tableName = "meal_entries", indices = [Index("date")])
data class MealEntryEntity(
    @PrimaryKey val id: String,
    val date: String,
    val mealType: String,
    val foodId: String?,
    val foodName: String,
    val servings: Double,
    val calories: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val photoPath: String? = null,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val synced: Boolean = false,
    @Embedded val micros: Micros? = null,
)

@Entity(tableName = "workouts", indices = [Index("date")])
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val date: String,
    val name: String,
    val type: String,
    val durationMin: Int? = null,
    val distanceKm: Double? = null,
    val caloriesBurned: Int? = null,
    val notes: String? = null,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val synced: Boolean = false,
)

@Entity(
    tableName = "exercise_sets",
    indices = [Index("workoutId")],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ExerciseSetEntity(
    @PrimaryKey val id: String,
    val workoutId: String,
    val exerciseName: String,
    val setIndex: Int,
    val reps: Int?,
    val weightKg: Double?,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val synced: Boolean = false,
)

/**
 * The signed-in user's profile and current targets, cached so Today works offline.
 * One row at most; cleared on sign-out.
 */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val userId: String,
    val username: String?,
    val sex: String?,
    val birthDate: String?,
    val heightCm: Double?,
    val weightKg: Double?,
    val activityLevel: String?,
    val goalType: String?,
    val targetWeightKg: Double?,
    val onboarded: Boolean,
    val calories: Int?,
    val proteinG: Int?,
    val carbsG: Int?,
    val fatG: Int?,
    val waterMl: Int?,
)

/** One glass (or bottle) of water. Mirrors public.water_entries. */
@Entity(tableName = "water_entries", indices = [Index("date")])
data class WaterEntryEntity(
    @PrimaryKey val id: String,
    val date: String,
    val amountMl: Int,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val synced: Boolean = false,
)
