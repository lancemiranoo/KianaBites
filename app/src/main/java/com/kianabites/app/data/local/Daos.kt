package com.kianabites.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MealEntryDao {
    @Query("SELECT * FROM meal_entries WHERE date = :date AND deleted = 0 ORDER BY updatedAt")
    fun observeDay(date: String): Flow<List<MealEntryEntity>>

    /** Calorie and macro totals per day between two ISO dates, inclusive. Days with no meals are left out. */
    @Query(
        """
        SELECT date, SUM(calories) AS calories, SUM(proteinG) AS proteinG, SUM(carbsG) AS carbsG, SUM(fatG) AS fatG
        FROM meal_entries WHERE deleted = 0 AND date BETWEEN :from AND :to GROUP BY date
        """,
    )
    fun observeDailyTotals(from: String, to: String): Flow<List<DailyTotals>>

    @Upsert
    suspend fun upsert(entry: MealEntryEntity)

    @Query("SELECT * FROM meal_entries WHERE synced = 0")
    suspend fun unsynced(): List<MealEntryEntity>
}

data class DailyTotals(
    val date: String,
    val calories: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

@Dao
interface WorkoutDao {
    @Query("SELECT COUNT(*) FROM workouts WHERE deleted = 0 AND date BETWEEN :from AND :to")
    fun observeCount(from: String, to: String): Flow<Int>

    @Query("SELECT * FROM workouts WHERE date = :date AND deleted = 0 ORDER BY updatedAt")
    fun observeDay(date: String): Flow<List<WorkoutEntity>>

    @Upsert
    suspend fun upsert(workout: WorkoutEntity)

    @Upsert
    suspend fun upsertSets(sets: List<ExerciseSetEntity>)

    @Query("SELECT * FROM exercise_sets WHERE workoutId = :workoutId AND deleted = 0 ORDER BY setIndex")
    fun observeSets(workoutId: String): Flow<List<ExerciseSetEntity>>
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile LIMIT 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile LIMIT 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun clear()
}
