package com.kianabites.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MealEntryEntity::class, WorkoutEntity::class, ExerciseSetEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mealEntryDao(): MealEntryDao
    abstract fun workoutDao(): WorkoutDao
}
