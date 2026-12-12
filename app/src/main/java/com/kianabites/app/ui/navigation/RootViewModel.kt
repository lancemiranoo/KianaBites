package com.kianabites.app.ui.navigation

import android.util.Log
import com.kianabites.app.data.UserError
import com.kianabites.app.data.food.FoodRepository
import com.kianabites.app.data.food.WaterRepository
import com.kianabites.app.data.workout.WorkoutRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.auth.AuthRepository
import com.kianabites.app.data.auth.SessionState
import com.kianabites.app.data.profile.Profile
import com.kianabites.app.data.profile.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AppState {
    data object Loading : AppState
    data object SignedOut : AppState
    data object Onboarding : AppState
    data object Ready : AppState
    data class Error(val message: String) : AppState
}

private enum class Fetch { Idle, Running, Done, Failed }

@HiltViewModel
class RootViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val profiles: ProfileRepository,
    private val food: FoodRepository,
    private val water: WaterRepository,
    private val workouts: WorkoutRepository,
) : ViewModel() {

    private val fetch = MutableStateFlow(Fetch.Idle)
    private val failure = MutableStateFlow<String?>(null)
    /** What the last fetch said about setup, so routing doesn't wait on the local cache catching up. */
    private val fetchedOnboarded = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            auth.sessionState.distinctUntilChanged().collect { session ->
                when (session) {
                    SessionState.SignedIn -> {
                        refresh()
                        food.syncSoon() // push meals logged while offline
                        water.syncSoon()
                        workouts.syncSoon()
                    }
                    SessionState.SignedOut -> {
                        fetch.value = Fetch.Idle
                        fetchedOnboarded.value = false
                        profiles.clearLocal()
                        food.clearLocal() // the next account must not see these meals
                        water.clearLocal()
                        workouts.clearLocal()
                    }
                    SessionState.Loading -> Unit
                }
            }
        }
    }

    val state: StateFlow<AppState> = combine(auth.sessionState, profiles.profile, fetch, failure, fetchedOnboarded) { session, profile, f, why, done ->
        resolve(session, profile, f, why, done)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppState.Loading)


    fun refresh() {
        viewModelScope.launch {
            fetch.value = Fetch.Running
            failure.value = null
            val result = runCatching { profiles.refresh() }
            fetchedOnboarded.value = result.getOrDefault(false)
            result.exceptionOrNull()?.let { e ->
                Log.w(TAG, "Profile refresh failed", e)
                failure.value = explain(e)
            }
            fetch.value = if (result.isSuccess) Fetch.Done else Fetch.Failed
        }
    }

    /** Turns a Supabase error into something actionable on screen. */
    private fun explain(e: Throwable): String {
        val msg = e.message.orEmpty()
        return when {
            "does not exist" in msg || "42703" in msg || "PGRST204" in msg ->
                "Your Supabase database is missing the profile update. Run " +
                    "20261212010000_profile_fields.sql in the SQL Editor, then try again."
            // The raw text carries the request URL and headers, so it only goes to the log.
            else -> UserError.from(e, "load your profile").message
        }
    }

    fun signOut() {
        viewModelScope.launch { runCatching { auth.signOut() } }
    }

    private companion object { const val TAG = "KianaBites" }

    private fun resolve(session: SessionState, profile: Profile?, f: Fetch, why: String?, fetchedDone: Boolean): AppState = when (session) {
        SessionState.Loading -> AppState.Loading
        SessionState.SignedOut -> AppState.SignedOut
        SessionState.SignedIn -> when {
            // A cached, finished profile means the app works offline straight away.
            profile?.onboarded == true -> AppState.Ready
            // The fetch finishes a moment before the local cache shows the new row; trust the fetch.
            f == Fetch.Done && fetchedDone -> AppState.Ready
            f == Fetch.Done -> AppState.Onboarding
            // Without a fresh copy we can't tell whether setup is finished, so never guess "not yet".
            f == Fetch.Failed -> AppState.Error(why ?: "Couldn't load your profile. Try again.")
            else -> AppState.Loading
        }
    }
}
