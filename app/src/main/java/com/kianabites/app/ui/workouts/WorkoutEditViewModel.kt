package com.kianabites.app.ui.workouts

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.kianabites.app.data.UserError
import com.kianabites.app.data.profile.ProfileRepository
import com.kianabites.app.data.workout.BurnEstimate
import com.kianabites.app.data.workout.CardioActivity
import com.kianabites.app.data.workout.STRENGTH_MET
import com.kianabites.app.data.workout.SetInput
import com.kianabites.app.data.workout.Split
import com.kianabites.app.data.workout.WorkoutInput
import com.kianabites.app.data.workout.WorkoutRepository
import com.kianabites.app.data.workout.WorkoutType
import com.kianabites.app.ui.food.toAmount
import com.kianabites.app.ui.navigation.WorkoutEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlin.math.roundToInt

data class SetDraft(val key: String = UUID.randomUUID().toString(), val reps: String = "", val weight: String = "")

data class ExerciseDraft(
    val key: String = UUID.randomUUID().toString(),
    val name: String = "",
    val sets: List<SetDraft> = listOf(SetDraft()),
)

data class WorkoutForm(
    val type: WorkoutType = WorkoutType.Strength,
    val name: String = "",
    val activity: CardioActivity = CardioActivity.Walking,
    val duration: String = "",
    val distance: String = "",
    val calories: String = "",
    /** Once the person types calories themselves, stop overwriting them with the estimate. */
    val caloriesByHand: Boolean = false,
    val notes: String = "",
    val exercises: List<ExerciseDraft> = listOf(ExerciseDraft()),
) {
    val split: Split? get() = Split.fromName(name)

    fun errors(): Map<String, String> = buildMap {
        if (name.isBlank()) put("name", if (type == WorkoutType.Strength) "Pick a split or name it" else "Name it")
        if (duration.isNotBlank() && duration.toIntOrNull()?.takeIf { it in 1..1440 } == null) put("duration", "Enter minutes, 1 to 1440")
        if (type == WorkoutType.Cardio && duration.isBlank()) put("duration", "Enter how many minutes")
        if (distance.isNotBlank() && distance.toAmount() == null) put("distance", "Enter a number")
        if (calories.isNotBlank() && calories.toIntOrNull()?.takeIf { it in 0..10_000 } == null) put("calories", "Enter kcal, up to 10,000")
        if (type == WorkoutType.Strength) {
            if (exercises.none { it.name.isNotBlank() }) put("exercises", "Add at least one exercise")
            exercises.forEach { e ->
                if (e.name.isBlank() && e.sets.any { it.reps.isNotBlank() || it.weight.isNotBlank() }) put("ex:${e.key}", "Name this exercise")
                e.sets.forEach { s ->
                    if (s.reps.isNotBlank() && s.reps.toIntOrNull()?.takeIf { it in 1..1000 } == null) put("reps:${s.key}", "Reps")
                    if (s.weight.isNotBlank() && s.weight.toAmount()?.takeIf { it <= 1000 } == null) put("kg:${s.key}", "kg")
                }
            }
        }
    }
}

data class WorkoutEditState(
    val form: WorkoutForm = WorkoutForm(),
    val isEdit: Boolean = false,
    val loading: Boolean = false,
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val done: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class WorkoutEditViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: WorkoutRepository,
    profiles: ProfileRepository,
) : ViewModel() {

    private val route = savedState.toRoute<WorkoutEditRoute>()
    val date: LocalDate = LocalDate.parse(route.date)
    private var weightKg: Double? = null

    private val _state = MutableStateFlow(
        WorkoutEditState(
            form = WorkoutForm(type = WorkoutType.fromDb(route.type)).let {
                if (it.type == WorkoutType.Cardio) it.copy(name = CardioActivity.Walking.label) else it
            },
            isEdit = route.id != null,
            loading = route.id != null,
        ),
    )
    val state: StateFlow<WorkoutEditState> = _state.asStateFlow()

    val pastExercises: StateFlow<List<String>> =
        repo.observeExerciseNames().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            weightKg = profiles.profile.first()?.weightKg
            route.id?.let { load(it) }
        }
    }

    private suspend fun load(id: String) {
        val (w, sets) = repo.get(id) ?: run {
            _state.update { it.copy(loading = false, done = true) }
            return
        }
        val type = WorkoutType.fromDb(w.type)
        val exercises = sets.sortedBy { it.setIndex }.groupBy { it.exerciseName }.map { (name, group) ->
            ExerciseDraft(
                name = name,
                sets = group.map { SetDraft(reps = it.reps?.toString().orEmpty(), weight = it.weightKg?.clean().orEmpty()) },
            )
        }
        _state.update {
            it.copy(
                loading = false,
                form = WorkoutForm(
                    type = type,
                    name = w.name,
                    activity = CardioActivity.entries.firstOrNull { a -> a.label == w.name } ?: CardioActivity.Other,
                    duration = w.durationMin?.toString().orEmpty(),
                    distance = w.distanceKm?.clean().orEmpty(),
                    calories = w.caloriesBurned?.toString().orEmpty(),
                    caloriesByHand = true,
                    notes = w.notes.orEmpty(),
                    exercises = exercises.ifEmpty { listOf(ExerciseDraft()) },
                ),
            )
        }
    }

    /** Applies a change and refreshes the calorie estimate unless the person set calories themselves. */
    fun edit(change: (WorkoutForm) -> WorkoutForm) = _state.update { s ->
        var f = change(s.form)
        if (!f.caloriesByHand) f = f.copy(calories = estimate(f)?.toString().orEmpty())
        s.copy(form = f, error = null)
    }

    fun setCalories(v: String) = _state.update { it.copy(form = it.form.copy(calories = v.filter(Char::isDigit), caloriesByHand = v.isNotBlank())) }

    fun pickSplit(split: Split) = edit { f ->
        // Keep exercises already typed in; otherwise start from the split's first one.
        val typed = f.exercises.filter { it.name.isNotBlank() }
        f.copy(name = split.label, exercises = typed.ifEmpty { listOf(ExerciseDraft()) })
    }

    fun pickActivity(a: CardioActivity) = edit { f ->
        val autoName = f.name.isBlank() || CardioActivity.entries.any { it.label == f.name }
        f.copy(activity = a, name = if (autoName) a.label else f.name)
    }

    /** Adds [name] as a new exercise, filling an empty row if there is one. */
    fun addExercise(name: String = "") = edit { f ->
        val empty = f.exercises.indexOfFirst { it.name.isBlank() && it.sets.all { s -> s.reps.isBlank() && s.weight.isBlank() } }
        if (name.isNotBlank() && empty >= 0) {
            f.copy(exercises = f.exercises.toMutableList().also { it[empty] = it[empty].copy(name = name) })
        } else {
            f.copy(exercises = f.exercises + ExerciseDraft(name = name))
        }
    }

    fun updateExercise(key: String, change: (ExerciseDraft) -> ExerciseDraft) = edit { f ->
        f.copy(exercises = f.exercises.map { if (it.key == key) change(it) else it })
    }

    fun removeExercise(key: String) = edit { f ->
        f.copy(exercises = f.exercises.filterNot { it.key == key }.ifEmpty { listOf(ExerciseDraft()) })
    }

    /** A new set copies the last one, since most sets repeat the same reps and weight. */
    fun addSet(key: String) = updateExercise(key) { e ->
        val last = e.sets.lastOrNull() ?: SetDraft()
        e.copy(sets = e.sets + SetDraft(reps = last.reps, weight = last.weight))
    }

    fun removeSet(exKey: String, setKey: String) = updateExercise(exKey) { e ->
        e.copy(sets = e.sets.filterNot { it.key == setKey }.ifEmpty { listOf(SetDraft()) })
    }

    fun save() {
        val s = _state.value
        val f = s.form
        if (f.errors().isNotEmpty()) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        val sets = if (f.type == WorkoutType.Strength) {
            f.exercises.filter { it.name.isNotBlank() }.flatMap { e ->
                e.sets.map { SetInput(e.name, it.reps.toIntOrNull(), it.weight.toAmount()) }
            }
        } else emptyList()
        val input = WorkoutInput(
            date = date,
            name = f.name,
            type = f.type,
            durationMin = f.duration.toIntOrNull(),
            distanceKm = if (f.type == WorkoutType.Cardio) f.distance.toAmount() else null,
            caloriesBurned = f.calories.toIntOrNull(),
            notes = f.notes,
            sets = sets,
        )
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            runCatching { repo.save(input, route.id) }
                .onSuccess { _state.update { it.copy(saving = false, done = true) } }
                .onFailure { e ->
                    Log.w("KianaBites", "Saving workout failed", e)
                    _state.update { it.copy(saving = false, error = UserError.from(e, "save this workout").message) }
                }
        }
    }

    fun delete() {
        val id = route.id ?: return
        viewModelScope.launch {
            repo.delete(id)
            _state.update { it.copy(done = true) }
        }
    }

    private fun estimate(f: WorkoutForm): Int? {
        val minutes = f.duration.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val met = if (f.type == WorkoutType.Cardio) f.activity.met else STRENGTH_MET
        return BurnEstimate.kcal(met, minutes, weightKg)
    }

    private fun Double.clean() = if (this % 1.0 == 0.0) roundToInt().toString() else toString()
}
