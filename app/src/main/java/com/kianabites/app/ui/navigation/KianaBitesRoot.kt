package com.kianabites.app.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextAlign
import com.kianabites.app.ui.profile.EditProfileScreen
import com.kianabites.app.ui.profile.OnboardingScreen
import com.kianabites.app.ui.auth.AuthScreen
import com.kianabites.app.ui.screens.CoachScreen
import com.kianabites.app.ui.food.AddFoodScreen
import com.kianabites.app.ui.food.FoodScreen
import com.kianabites.app.ui.food.ScanScreen
import androidx.navigation.toRoute
import com.kianabites.app.ui.screens.ProfileScreen
import com.kianabites.app.ui.today.TodayScreen
import com.kianabites.app.ui.components.LoadingSplash
import com.kianabites.app.ui.workouts.WorkoutEditScreen
import com.kianabites.app.ui.workouts.WorkoutsScreen

@Composable
fun KianaBitesRoot(viewModel: RootViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize()) {
        when (val s = state) {
            AppState.Loading -> LoadingSplash()
            AppState.SignedOut -> AuthScreen()
            AppState.Onboarding -> OnboardingScreen()
            AppState.Ready -> MainShell()
            is AppState.Error -> CenteredMascot(MascotMood.Sad) {
                Text(s.message, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
                Spacer(Modifier.height(12.dp))
                Button(onClick = viewModel::refresh) { Text("Try again") }
                TextButton(onClick = viewModel::signOut) { Text("Sign out") }
            }
        }
    }
}

@Composable
private fun CenteredMascot(mood: MascotMood, below: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MascotImage(mood, Modifier.size(160.dp))
        Spacer(Modifier.height(16.dp))
        below()
    }
}

@Composable
private fun MainShell() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            // Only the five tabs show the bar; add-food, scan and edit-profile get the full height.
            val onTab = TopLevelDestination.entries.any { d -> currentDestination?.hasRoute(d.route::class) == true }
            if (onTab) NavigationBar {
                TopLevelDestination.entries.forEach { dest ->
                    val selected = currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(painterResource(dest.icon), contentDescription = null) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = TodayRoute,
            // Consuming the bars' insets stops imePadding() below from adding them a second time.
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable<TodayRoute> { TodayScreen() }
            composable<FoodRoute> {
                FoodScreen(
                    onAdd = { date, meal -> navController.navigate(AddFoodRoute(date.toString(), meal.db)) },
                    onScan = { date, meal -> navController.navigate(ScanMealRoute(date.toString(), meal.db)) },
                )
            }
            composable<AddFoodRoute> { entry ->
                val route = entry.toRoute<AddFoodRoute>()
                AddFoodScreen(
                    onBack = { navController.popBackStack() },
                    onScan = {
                        navController.navigate(ScanMealRoute(route.date, route.meal)) {
                            popUpTo<AddFoodRoute> { inclusive = true }
                        }
                    },
                )
            }
            composable<ScanMealRoute> { entry ->
                val route = entry.toRoute<ScanMealRoute>()
                ScanScreen(
                    onBack = { navController.popBackStack() },
                    onSearchInstead = {
                        navController.navigate(AddFoodRoute(route.date, route.meal)) {
                            popUpTo<ScanMealRoute> { inclusive = true }
                        }
                    },
                )
            }
            composable<WorkoutsRoute> {
                WorkoutsScreen(
                    onAdd = { date, type -> navController.navigate(WorkoutEditRoute(date.toString(), type.db)) },
                    onOpen = { date, id -> navController.navigate(WorkoutEditRoute(date.toString(), "", id)) },
                )
            }
            composable<WorkoutEditRoute> { WorkoutEditScreen(onBack = { navController.popBackStack() }) }
            composable<CoachRoute> { CoachScreen() }
            composable<ProfileRoute> { ProfileScreen(onEdit = { navController.navigate(EditProfileRoute) }) }
            composable<EditProfileRoute> { EditProfileScreen(onDone = { navController.popBackStack() }) }
        }
    }
}
