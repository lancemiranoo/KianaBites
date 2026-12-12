package com.kianabites.app.di

import android.content.Context
import androidx.room.Room
import com.kianabites.app.data.local.AppDatabase
import com.kianabites.app.data.local.MealEntryDao
import com.kianabites.app.data.local.ProfileDao
import com.kianabites.app.data.local.WaterDao
import com.kianabites.app.data.local.WorkoutDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "kianabites.db").build()

    @Provides
    fun provideMealEntryDao(db: AppDatabase): MealEntryDao = db.mealEntryDao()

    @Provides
    fun provideWorkoutDao(db: AppDatabase): WorkoutDao = db.workoutDao()

    @Provides
    fun provideProfileDao(db: AppDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideWaterDao(db: AppDatabase): WaterDao = db.waterDao()
}
