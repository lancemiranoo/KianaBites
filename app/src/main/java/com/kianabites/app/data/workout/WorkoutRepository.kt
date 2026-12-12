package com.kianabites.app.data.workout

import android.util.Log
import com.kianabites.app.data.local.ExerciseSetEntity
import com.kianabites.app.data.local.WorkoutDao
import com.kianabites.app.data.local.WorkoutEntity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class WorkoutType(val db: String, val label: String) {
    Strength("strength", "Strength"),
    Cardio("cardio", "Cardio"),
    ;

    companion object {
        fun fromDb(value: String) = entries.firstOrNull { it.db == value } ?: Strength
    }
}

/**
 * Cardio activities with their MET value (energy use relative to rest), from the Compendium of
 * Physical Activities. kcal ≈ MET × body weight (kg) × hours.
 */
enum class CardioActivity(val label: String, val met: Double) {
    Walking("Walking", 3.5),
    Running("Running", 9.8),
    Cycling("Cycling", 7.5),
    Swimming("Swimming", 6.0),
    Hiking("Hiking", 6.0),
    JumpRope("Jump rope", 11.0),
    Dancing("Dancing", 5.0),
    Basketball("Basketball", 6.5),
    Badminton("Badminton", 5.5),
    Other("Other cardio", 6.0),
}

/** General weight training (Compendium code 02054, moderate effort). */
const val STRENGTH_MET = 5.0

object BurnEstimate {
    /** Used when the profile has no weight yet. */
    const val DEFAULT_WEIGHT_KG = 60.0

    fun kcal(met: Double, minutes: Int, weightKg: Double?): Int =
        (met * (weightKg ?: DEFAULT_WEIGHT_KG) * minutes / 60.0).roundToInt()
}

/** One set as the person enters it. */
data class SetInput(val exercise: String, val reps: Int?, val weightKg: Double?)

/** A whole workout as the person enters it, before it gets ids. */
data class WorkoutInput(
    val date: LocalDate,
    val name: String,
    val type: WorkoutType,
    val durationMin: Int?,
    val distanceKm: Double?,
    val caloriesBurned: Int?,
    val notes: String?,
    val sets: List<SetInput> = emptyList(),
)

/**
 * The workout log. Like meals, everything lands in Room first and is pushed to Supabase
 * (workouts, then exercise_sets) in the background; deletes are soft so they sync too.
 */
@Singleton
class WorkoutRepository @Inject constructor(
    private val dao: WorkoutDao,
    private val supabase: SupabaseClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncLock = Mutex()
    private val _syncError = MutableStateFlow<Throwable?>(null)
    val syncError: StateFlow<Throwable?> = _syncError.asStateFlow()

    fun observeDay(date: LocalDate): Flow<List<WorkoutEntity>> = dao.observeDay(date.toString())
    fun observeSetsOnDay(date: LocalDate): Flow<List<ExerciseSetEntity>> = dao.observeSetsOnDay(date.toString())
    fun observeBurned(date: LocalDate): Flow<Int> = dao.observeBurned(date.toString())
    fun observeExerciseNames(): Flow<List<String>> = dao.observeExerciseNames()
    fun observePending(): Flow<Int> = dao.observeUnsyncedCount()

    suspend fun get(id: String): Pair<WorkoutEntity, List<ExerciseSetEntity>>? {
        val workout = dao.get(id)?.takeUnless { it.deleted } ?: return null
        return workout to dao.getSets(id)
    }

    /** Creates a workout, or replaces [id]'s details and sets. Returns its id. */
    suspend fun save(input: WorkoutInput, id: String? = null): String {
        val now = System.currentTimeMillis()
        val workoutId = id ?: UUID.randomUUID().toString()
        dao.upsert(
            WorkoutEntity(
                id = workoutId,
                date = input.date.toString(),
                name = input.name.trim(),
                type = input.type.db,
                durationMin = input.durationMin,
                distanceKm = input.distanceKm,
                caloriesBurned = input.caloriesBurned,
                notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = now,
            ),
        )
        // Old sets are soft-deleted rather than edited in place, so a removed set also disappears on Supabase.
        if (id != null) dao.upsertSets(dao.getSets(id).map { it.copy(deleted = true, synced = false, updatedAt = now) })
        dao.upsertSets(
            input.sets.mapIndexed { i, s ->
                ExerciseSetEntity(
                    id = UUID.randomUUID().toString(),
                    workoutId = workoutId,
                    exerciseName = s.exercise.trim(),
                    setIndex = i,
                    reps = s.reps,
                    weightKg = s.weightKg,
                    updatedAt = now,
                )
            },
        )
        syncSoon()
        return workoutId
    }

    suspend fun delete(id: String) = setDeleted(id, true)

    suspend fun restore(id: String) = setDeleted(id, false)

    private suspend fun setDeleted(id: String, deleted: Boolean) {
        val workout = dao.get(id) ?: return
        dao.upsert(workout.copy(deleted = deleted, synced = false, updatedAt = System.currentTimeMillis()))
        syncSoon()
    }

    fun syncSoon() {
        scope.launch { sync() }
    }

    suspend fun sync(): Result<Unit> = syncLock.withLock {
        runCatching {
            val workouts = dao.unsyncedWorkouts()
            if (workouts.isNotEmpty()) {
                supabase.from(WORKOUTS).upsert(workouts.map { it.toRow() })
                workouts.forEach { dao.markWorkoutSynced(it.id, it.updatedAt) }
            }
            // Sets go second: each needs its workout on the server already.
            val sets = dao.unsyncedSets()
            if (sets.isNotEmpty()) {
                supabase.from(SETS).upsert(sets.map { it.toRow() })
                sets.forEach { dao.markSetSynced(it.id, it.updatedAt) }
            }
        }.onSuccess { _syncError.value = null }
            .onFailure { Log.w(TAG, "Workout sync failed", it); _syncError.value = it }
    }

    /** Brings down a day's workouts and their sets, leaving rows with unpushed changes alone. */
    suspend fun pull(date: LocalDate): Result<Unit> = runCatching {
        val remote = supabase.from(WORKOUTS)
            .select { filter { eq("date", date.toString()) } }
            .decodeList<WorkoutRow>()
        if (remote.isEmpty()) return@runCatching
        val dirty = dao.unsyncedWorkouts().map { it.id }.toSet()
        val now = System.currentTimeMillis()
        dao.upsertAll(remote.filter { it.id !in dirty }.map { it.toEntity(now) })
        val sets = supabase.from(SETS)
            .select { filter { isIn("workout_id", remote.map { it.id }) } }
            .decodeList<SetRow>()
        val dirtySets = dao.unsyncedSets().map { it.id }.toSet()
        dao.upsertSets(sets.filter { it.id !in dirtySets }.map { it.toEntity(now) })
    }.onFailure { Log.w(TAG, "Workout pull failed", it) }

    suspend fun clearLocal() {
        dao.clearSets()
        dao.clearWorkouts()
    }

    private companion object {
        const val WORKOUTS = "workouts"
        const val SETS = "exercise_sets"
        const val TAG = "KianaBites"
    }
}

@Serializable
private data class WorkoutRow(
    val id: String,
    val date: String,
    val name: String,
    val type: String,
    @SerialName("duration_min") val durationMin: Int? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    @SerialName("calories_burned") val caloriesBurned: Int? = null,
    val notes: String? = null,
    val deleted: Boolean = false,
) {
    fun toEntity(now: Long) = WorkoutEntity(id, date, name, type, durationMin, distanceKm, caloriesBurned, notes, now, deleted, synced = true)
}

private fun WorkoutEntity.toRow() = WorkoutRow(id, date, name, type, durationMin, distanceKm, caloriesBurned, notes, deleted)

@Serializable
private data class SetRow(
    val id: String,
    @SerialName("workout_id") val workoutId: String,
    @SerialName("exercise_name") val exerciseName: String,
    @SerialName("set_index") val setIndex: Int,
    val reps: Int? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    val deleted: Boolean = false,
) {
    fun toEntity(now: Long) = ExerciseSetEntity(id, workoutId, exerciseName, setIndex, reps, weightKg, now, deleted, synced = true)
}

private fun ExerciseSetEntity.toRow() = SetRow(id, workoutId, exerciseName, setIndex, reps, weightKg, deleted)

/**
 * Training splits for strength days. The chosen split becomes the workout's name (e.g. "Push"),
 * and its exercises are offered as one-tap suggestions.
 */
enum class Split(val label: String, val exercises: List<String>) {
    Push("Push", listOf("Bench press", "Overhead press", "Incline dumbbell press", "Lateral raise", "Triceps pushdown", "Dips")),
    Pull("Pull", listOf("Deadlift", "Pull-up", "Barbell row", "Lat pulldown", "Face pull", "Biceps curl")),
    Legs("Legs", listOf("Squat", "Romanian deadlift", "Leg press", "Lunge", "Leg curl", "Calf raise")),
    Anterior("Anterior", listOf("Squat", "Bench press", "Overhead press", "Leg extension", "Biceps curl", "Hanging leg raise")),
    Posterior("Posterior", listOf("Deadlift", "Pull-up", "Barbell row", "Hip thrust", "Leg curl", "Triceps extension")),
    FullBody("Full body", listOf("Squat", "Bench press", "Barbell row", "Overhead press", "Romanian deadlift", "Plank")),
    Upper("Upper", listOf("Bench press", "Barbell row", "Overhead press", "Pull-up", "Biceps curl", "Triceps pushdown")),
    Lower("Lower", listOf("Squat", "Romanian deadlift", "Leg press", "Hip thrust", "Leg curl", "Calf raise")),
    ;

    companion object {
        fun fromName(name: String): Split? = entries.firstOrNull { it.label.equals(name.trim(), ignoreCase = true) }
    }
}
