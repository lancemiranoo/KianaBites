package com.kianabites.app.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.UserError
import com.kianabites.app.data.food.FoodRepository
import com.kianabites.app.data.food.MealType
import com.kianabites.app.data.food.SyncStatus
import com.kianabites.app.data.local.MealEntryEntity
import com.kianabites.app.data.profile.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class MealSection(val type: MealType, val entries: List<MealEntryEntity>) {
    val calories: Double get() = entries.sumOf { it.calories }
}

data class FoodUiState(
    val date: LocalDate = LocalDate.now(),
    val sections: List<MealSection> = MealType.entries.map { MealSection(it, emptyList()) },
    val eaten: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val targetCalories: Int = 2000,
    /** Meals saved on the phone that haven't reached Supabase yet. */
    val pending: Int = 0,
    /** A plain sentence about why syncing failed, shown with a retry. */
    val syncProblem: String? = null,
    val syncing: Boolean = false,
) {
    val isToday: Boolean get() = date == LocalDate.now()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FoodViewModel @Inject constructor(
    private val food: FoodRepository,
    profiles: ProfileRepository,
) : ViewModel() {

    private val date = MutableStateFlow(LocalDate.now())

    /** One-off messages for the snackbar, such as "Deleted" with an undo. */
    private val _messages = Channel<FoodMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val state: StateFlow<FoodUiState> = combine(
        date.flatMapLatest { d -> food.observeDay(d).map { d to it } },
        profiles.targets,
        food.observePending(),
        food.syncStatus,
    ) { (day, entries), targets, pending, sync ->
        FoodUiState(
            date = day,
            sections = MealType.entries.map { t -> MealSection(t, entries.filter { MealType.fromDb(it.mealType) == t }) },
            eaten = entries.sumOf { it.calories },
            proteinG = entries.sumOf { it.proteinG },
            carbsG = entries.sumOf { it.carbsG },
            fatG = entries.sumOf { it.fatG },
            targetCalories = targets.calories,
            pending = pending,
            syncProblem = (sync as? SyncStatus.Failed)?.let { UserError.from(it.error, "sync your meals").message }
                ?.takeIf { pending > 0 },
            syncing = sync == SyncStatus.Syncing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoodUiState())

    init {
        viewModelScope.launch { date.collect { food.pull(it) } }
    }

    /** The meal a new entry most likely belongs to: the current one today, dinner on past days. */
    fun suggestedMeal(): MealType =
        if (date.value == LocalDate.now()) MealType.forTime(LocalTime.now()) else MealType.Dinner

    fun previousDay() = date.update { it.minusDays(1) }
    fun nextDay() = date.update { d -> d.plusDays(1).takeIf { !it.isAfter(LocalDate.now()) } ?: d }
    fun goToToday() { date.value = LocalDate.now() }

    fun retrySync() {
        viewModelScope.launch { food.sync() }
    }

    fun save(entry: MealEntryEntity) {
        viewModelScope.launch {
            runCatching { food.update(entry) }
                .onFailure { _messages.send(FoodMessage.Error(UserError.from(it, "save that change").message)) }
        }
    }

    fun delete(entry: MealEntryEntity) {
        viewModelScope.launch {
            runCatching { food.delete(entry.id) }
                .onSuccess { _messages.send(FoodMessage.Deleted(entry)) }
                .onFailure { _messages.send(FoodMessage.Error(UserError.from(it, "delete that").message)) }
        }
    }

    fun undoDelete(entry: MealEntryEntity) {
        viewModelScope.launch { runCatching { food.restore(entry) } }
    }
}

sealed interface FoodMessage {
    data class Deleted(val entry: MealEntryEntity) : FoodMessage
    data class Error(val text: String) : FoodMessage
}
