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

enum class TopLevelDestination(val route: Any, val label: String, @DrawableRes val icon: Int) {
    Today(TodayRoute, "Today", R.drawable.ic_today),
    Food(FoodRoute, "Food", R.drawable.ic_food),
    Workouts(WorkoutsRoute, "Workouts", R.drawable.ic_workouts),
    Coach(CoachRoute, "Coach", R.drawable.ic_coach),
    Profile(ProfileRoute, "Profile", R.drawable.ic_profile),
}
