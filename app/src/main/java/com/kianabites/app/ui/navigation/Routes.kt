package com.kianabites.app.ui.navigation

import androidx.annotation.DrawableRes
import com.kianabites.app.R
import kotlinx.serialization.Serializable

@Serializable data object TodayRoute
@Serializable data object FoodRoute
@Serializable data object WorkoutsRoute
@Serializable data object CoachRoute
@Serializable data object ProfileRoute
@Serializable data object EditProfileRoute

/** Add a food to [meal] (MealType.db) on [date] (ISO yyyy-MM-dd). */
@Serializable data class AddFoodRoute(val date: String, val meal: String)

/** Take a meal photo and let Kiana estimate it, then log to [meal] on [date]. */
@Serializable data class ScanMealRoute(val date: String, val meal: String)

/** Log a [type] (WorkoutType.db) workout on [date], or edit workout [id] when given. */
@Serializable data class WorkoutEditRoute(val date: String, val type: String, val id: String? = null)

enum class TopLevelDestination(val route: Any, val label: String, @DrawableRes val icon: Int) {
    Today(TodayRoute, "Today", R.drawable.ic_today),
    Food(FoodRoute, "Food", R.drawable.ic_food),
    Workouts(WorkoutsRoute, "Workouts", R.drawable.ic_workouts),
    Coach(CoachRoute, "Coach", R.drawable.ic_coach),
    Profile(ProfileRoute, "Profile", R.drawable.ic_profile),
}
