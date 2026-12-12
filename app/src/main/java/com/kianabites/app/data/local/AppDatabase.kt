package com.kianabites.app.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MealEntryEntity::class, WorkoutEntity::class, ExerciseSetEntity::class, ProfileEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mealEntryDao(): MealEntryDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun profileDao(): ProfileDao
}
