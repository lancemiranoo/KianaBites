package com.kianabites.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MealEntryDao {
    @Query("SELECT * FROM meal_entries WHERE date = :date AND deleted = 0 ORDER BY updatedAt")
    fun observeDay(date: String): Flow<List<MealEntryEntity>>

    @Upsert
    suspend fun upsert(entry: MealEntryEntity)

    @Query("SELECT * FROM meal_entries WHERE synced = 0")
    suspend fun unsynced(): List<MealEntryEntity>
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts WHERE date = :date AND deleted = 0 ORDER BY updatedAt")
    fun observeDay(date: String): Flow<List<WorkoutEntity>>

    @Upsert
    suspend fun upsert(workout: WorkoutEntity)

    @Upsert
    suspend fun upsertSets(sets: List<ExerciseSetEntity>)

    @Query("SELECT * FROM exercise_sets WHERE workoutId = :workoutId AND deleted = 0 ORDER BY setIndex")
    fun observeSets(workoutId: String): Flow<List<ExerciseSetEntity>>
}
