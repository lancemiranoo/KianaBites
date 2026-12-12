package com.kianabites.app.ui.navigation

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
    auth: AuthRepository,
    private val profiles: ProfileRepository,
) : ViewModel() {

    private val fetch = MutableStateFlow(Fetch.Idle)

    init {
        viewModelScope.launch {
            auth.sessionState.distinctUntilChanged().collect { session ->
                when (session) {
                    SessionState.SignedIn -> refresh()
                    SessionState.SignedOut -> {
                        fetch.value = Fetch.Idle
                        profiles.clearLocal()
                    }
                    SessionState.Loading -> Unit
                }
            }
        }
    }

    val state: StateFlow<AppState> = combine(auth.sessionState, profiles.profile, fetch) { session, profile, f ->
        resolve(session, profile, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppState.Loading)

    fun refresh() {
        viewModelScope.launch {
            fetch.value = Fetch.Running
            fetch.value = if (runCatching { profiles.refresh() }.isSuccess) Fetch.Done else Fetch.Failed
        }
    }

    private fun resolve(session: SessionState, profile: Profile?, f: Fetch): AppState = when (session) {
        SessionState.Loading -> AppState.Loading
        SessionState.SignedOut -> AppState.SignedOut
        SessionState.SignedIn -> when {
            // A cached, finished profile means the app works offline straight away.
            profile?.onboarded == true -> AppState.Ready
            f == Fetch.Done -> AppState.Onboarding
            f == Fetch.Failed && profile == null ->
                AppState.Error("Couldn't load your profile. Check your connection and try again.")
            f == Fetch.Failed -> AppState.Onboarding
            else -> AppState.Loading
        }
    }
}
