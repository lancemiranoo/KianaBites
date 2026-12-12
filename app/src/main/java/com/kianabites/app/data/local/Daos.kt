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

    /** Fiber, sugar, minerals and vitamins eaten on one day; a nutrient no entry knows stays null. */
    @Query(
        """
        SELECT SUM(fiberG) AS fiberG, SUM(sugarG) AS sugarG, SUM(sodiumMg) AS sodiumMg, SUM(potassiumMg) AS potassiumMg,
               SUM(calciumMg) AS calciumMg, SUM(ironMg) AS ironMg, SUM(vitaminCMg) AS vitaminCMg
        FROM meal_entries WHERE deleted = 0 AND date = :date
        """,
    )
    fun observeMicros(date: String): Flow<Micros>

    @Upsert
    suspend fun upsert(entry: MealEntryEntity)

    @Query("SELECT * FROM meal_entries WHERE synced = 0")
    suspend fun unsynced(): List<MealEntryEntity>

    @Query("SELECT COUNT(*) FROM meal_entries WHERE synced = 0")
    fun observeUnsyncedCount(): Flow<Int>

    @Query("SELECT * FROM meal_entries WHERE id = :id")
    suspend fun get(id: String): MealEntryEntity?

    /** Marks a pushed row synced, unless it was edited again while the push was running. */
    @Query("UPDATE meal_entries SET synced = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, updatedAt: Long)

    /** The most recent distinct foods, for one-tap re-logging. */
    @Query(
        """
        SELECT * FROM meal_entries WHERE deleted = 0 AND id IN (
            SELECT id FROM meal_entries WHERE deleted = 0 GROUP BY lower(foodName) HAVING updatedAt = MAX(updatedAt)
        ) ORDER BY updatedAt DESC LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int = 12): Flow<List<MealEntryEntity>>

    @Upsert
    suspend fun upsertAll(entries: List<MealEntryEntity>)

    @Query("DELETE FROM meal_entries")
    suspend fun clear()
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

    /** Every live set of every workout on a day, for the Workouts list. */
    @Query(
        """
        SELECT s.* FROM exercise_sets s JOIN workouts w ON w.id = s.workoutId
        WHERE w.date = :date AND w.deleted = 0 AND s.deleted = 0 ORDER BY s.setIndex
        """,
    )
    fun observeSetsOnDay(date: String): Flow<List<ExerciseSetEntity>>

    @Query("SELECT COALESCE(SUM(caloriesBurned), 0) FROM workouts WHERE date = :date AND deleted = 0")
    fun observeBurned(date: String): Flow<Int>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun get(id: String): WorkoutEntity?

    @Query("SELECT * FROM exercise_sets WHERE workoutId = :workoutId AND deleted = 0 ORDER BY setIndex")
    suspend fun getSets(workoutId: String): List<ExerciseSetEntity>

    /** Exercise names used before, most recent first, for suggestions. */
    @Query("SELECT exerciseName FROM exercise_sets WHERE deleted = 0 GROUP BY exerciseName ORDER BY MAX(updatedAt) DESC LIMIT 20")
    fun observeExerciseNames(): Flow<List<String>>

    @Upsert
    suspend fun upsertAll(workouts: List<WorkoutEntity>)

    @Query("SELECT * FROM workouts WHERE synced = 0")
    suspend fun unsyncedWorkouts(): List<WorkoutEntity>

    @Query("SELECT * FROM exercise_sets WHERE synced = 0")
    suspend fun unsyncedSets(): List<ExerciseSetEntity>

    @Query("SELECT COUNT(*) FROM workouts WHERE synced = 0")
    fun observeUnsyncedCount(): Flow<Int>

    @Query("UPDATE workouts SET synced = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markWorkoutSynced(id: String, updatedAt: Long)

    @Query("UPDATE exercise_sets SET synced = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSetSynced(id: String, updatedAt: Long)

    @Query("DELETE FROM exercise_sets")
    suspend fun clearSets()

    @Query("DELETE FROM workouts")
    suspend fun clearWorkouts()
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

@Dao
interface WaterDao {
    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_entries WHERE date = :date AND deleted = 0")
    fun observeTotal(date: String): Flow<Int>

    /** The newest glass of the day still counted, for undo. */
    @Query("SELECT * FROM water_entries WHERE date = :date AND deleted = 0 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(date: String): WaterEntryEntity?

    @Upsert
    suspend fun upsert(entry: WaterEntryEntity)

    @Upsert
    suspend fun upsertAll(entries: List<WaterEntryEntity>)

    @Query("SELECT * FROM water_entries WHERE synced = 0")
    suspend fun unsynced(): List<WaterEntryEntity>

    @Query("UPDATE water_entries SET synced = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("DELETE FROM water_entries")
    suspend fun clear()
}
