package com.kianabites.app.ui.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.UserError
import com.kianabites.app.data.local.ExerciseSetEntity
import com.kianabites.app.data.local.WorkoutDao
import com.kianabites.app.data.local.WorkoutEntity
import com.kianabites.app.data.workout.WorkoutRepository
import com.kianabites.app.data.workout.WorkoutType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/** One exercise in a strength workout, summed up for the list: "3 sets · 8 reps · 60 kg". */
data class ExerciseSummary(val name: String, val sets: Int, val detail: String)

data class WorkoutItem(val workout: WorkoutEntity, val exercises: List<ExerciseSummary>) {
    val type: WorkoutType get() = WorkoutType.fromDb(workout.type)
}

data class WorkoutsUiState(
    val date: LocalDate = LocalDate.now(),
    val workouts: List<WorkoutItem> = emptyList(),
    val burned: Int = 0,
    val thisWeek: Int = 0,
    val pending: Int = 0,
    val syncProblem: String? = null,
) {
    val isToday: Boolean get() = date == LocalDate.now()
}

sealed interface WorkoutMessage {
    data class Deleted(val workout: WorkoutEntity) : WorkoutMessage
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val repo: WorkoutRepository,
    dao: WorkoutDao,
) : ViewModel() {

    private val date = MutableStateFlow(LocalDate.now())
    private val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private val day = date.flatMapLatest { d ->
        combine(repo.observeDay(d), repo.observeSetsOnDay(d), repo.observeBurned(d)) { w, s, b -> Triple(w, s, b) }
    }

    val state: StateFlow<WorkoutsUiState> = combine(
        date,
        day,
        dao.observeCount(weekStart.toString(), weekStart.plusDays(6).toString()),
        repo.observePending(),
        repo.syncError,
    ) { d, (workouts, sets, burned), week, pending, error ->
        WorkoutsUiState(
            date = d,
            workouts = workouts.map { WorkoutItem(it, summarize(sets.filter { s -> s.workoutId == it.id })) },
            burned = burned,
            thisWeek = week,
            pending = pending,
            syncProblem = error?.let { UserError.from(it, "sync your workouts").message },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutsUiState())

    private val _messages = Channel<WorkoutMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch { date.collect { repo.pull(it) } }
    }

    fun previousDay() { date.value = date.value.minusDays(1) }
    fun nextDay() { if (date.value < LocalDate.now()) date.value = date.value.plusDays(1) }
    fun goToToday() { date.value = LocalDate.now() }
    fun retrySync() = repo.syncSoon()

    fun delete(workout: WorkoutEntity) {
        viewModelScope.launch {
            repo.delete(workout.id)
            _messages.send(WorkoutMessage.Deleted(workout))
        }
    }

    fun undoDelete(workout: WorkoutEntity) {
        viewModelScope.launch { repo.restore(workout.id) }
    }

    companion object {
        /** Groups sets by exercise, keeping the order they were logged in. */
        fun summarize(sets: List<ExerciseSetEntity>): List<ExerciseSummary> =
            sets.sortedBy { it.setIndex }.groupBy { it.exerciseName }.map { (name, group) ->
                val reps = group.mapNotNull { it.reps }.distinct()
                val weights = group.mapNotNull { it.weightKg }
                val detail = listOfNotNull(
                    if (group.size == 1) "1 set" else "${group.size} sets",
                    when {
                        reps.isEmpty() -> null
                        reps.size == 1 -> "${reps[0]} reps"
                        else -> "${reps.min()}–${reps.max()} reps"
                    },
                    weights.maxOrNull()?.let { "up to ${it.clean()} kg" },
                ).joinToString(" · ")
                ExerciseSummary(name, group.size, detail)
            }

        private fun Double.clean() = if (this % 1.0 == 0.0) toInt().toString() else "%.1f".format(this)
    }
}
