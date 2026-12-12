package com.kianabites.app.data.food

import android.util.Log
import com.kianabites.app.data.local.MealEntryDao
import com.kianabites.app.data.local.MealEntryEntity
import com.kianabites.app.data.local.Micros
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
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class MealType(val db: String, val label: String) {
    Breakfast("breakfast", "Breakfast"),
    Lunch("lunch", "Lunch"),
    Dinner("dinner", "Dinner"),
    Snack("snack", "Snacks"),
    ;

    companion object {
        fun fromDb(value: String): MealType = entries.firstOrNull { it.db == value } ?: Snack

        /** The meal people usually mean at this time of day. */
        fun forTime(time: LocalTime): MealType = when {
            time < LocalTime.of(10, 30) -> Breakfast
            time < LocalTime.of(15, 0) -> Lunch
            time in LocalTime.of(17, 0)..LocalTime.of(21, 30) -> Dinner
            else -> Snack
        }
    }
}

/** What the person is logging, before it gets an id. Nutrition is the total for the portion eaten. */
data class NewMeal(
    val name: String,
    val mealType: MealType,
    val date: LocalDate,
    val servings: Double = 1.0,
    val calories: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val photoPath: String? = null,
    val micros: Micros? = null,
)

/** Where the sync stands, so the Food tab can say "Waiting to sync" and offer a retry. */
sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Failed(val error: Throwable) : SyncStatus
}

/**
 * The food log. Every change lands in Room first, so logging works offline, then gets pushed
 * to Supabase `meal_entries` (upsert by id). Rows stay `synced = false` until a push succeeds.
 */
@Singleton
class FoodRepository @Inject constructor(
    private val dao: MealEntryDao,
    private val supabase: SupabaseClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncLock = Mutex()
    private val _sync = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _sync.asStateFlow()

    fun observeDay(date: LocalDate): Flow<List<MealEntryEntity>> = dao.observeDay(date.toString())
    fun observeRecent(): Flow<List<MealEntryEntity>> = dao.observeRecent()
    fun observePending(): Flow<Int> = dao.observeUnsyncedCount()

    suspend fun log(meal: NewMeal): String {
        val id = UUID.randomUUID().toString()
        dao.upsert(
            MealEntryEntity(
                id = id,
                date = meal.date.toString(),
                mealType = meal.mealType.db,
                foodId = null,
                foodName = meal.name.trim(),
                servings = meal.servings,
                calories = meal.calories,
                proteinG = meal.proteinG,
                carbsG = meal.carbsG,
                fatG = meal.fatG,
                photoPath = meal.photoPath,
                micros = meal.micros?.takeUnless { it.isEmpty },
                updatedAt = System.currentTimeMillis(),
            ),
        )
        syncSoon()
        return id
    }

    suspend fun logAll(meals: List<NewMeal>) {
        meals.forEach { log(it) }
    }

    suspend fun update(entry: MealEntryEntity) {
        dao.upsert(entry.copy(updatedAt = System.currentTimeMillis(), synced = false))
        syncSoon()
    }

    /** Soft delete, so the deletion reaches Supabase too. */
    suspend fun delete(id: String) {
        val entry = dao.get(id) ?: return
        dao.upsert(entry.copy(deleted = true, updatedAt = System.currentTimeMillis(), synced = false))
        syncSoon()
    }

    suspend fun restore(entry: MealEntryEntity) {
        dao.upsert(entry.copy(deleted = false, updatedAt = System.currentTimeMillis(), synced = false))
        syncSoon()
    }

    fun syncSoon() {
        scope.launch { sync() }
    }

    /** Pushes every unsynced row. Failures are kept in [syncStatus]; the rows stay queued. */
    suspend fun sync(): Result<Unit> = syncLock.withLock {
        val pending = dao.unsynced()
        if (pending.isEmpty()) {
            _sync.value = SyncStatus.Idle
            return Result.success(Unit)
        }
        _sync.value = SyncStatus.Syncing
        runCatching {
            supabase.from(TABLE).upsert(pending.map { it.toRow() })
            pending.forEach { dao.markSynced(it.id, it.updatedAt) }
        }.onSuccess {
            _sync.value = SyncStatus.Idle
        }.onFailure { e ->
            Log.w(TAG, "Meal sync failed", e)
            _sync.value = SyncStatus.Failed(e)
        }
    }

    /**
     * Brings down a day's entries from Supabase (for a new phone or a reinstall).
     * Rows with local changes that haven't been pushed yet are left alone.
     */
    suspend fun pull(date: LocalDate): Result<Unit> = runCatching {
        val remote = supabase.from(TABLE)
            .select { filter { eq("date", date.toString()) } }
            .decodeList<MealEntryRow>()
        val dirty = dao.unsynced().map { it.id }.toSet()
        val now = System.currentTimeMillis()
        dao.upsertAll(remote.filter { it.id !in dirty }.map { it.toEntity(now) })
    }.onFailure { Log.w(TAG, "Meal pull failed", it) }

    suspend fun clearLocal() = dao.clear()

    private companion object {
        const val TABLE = "meal_entries"
        const val TAG = "KianaBites"
    }
}

@Serializable
private data class MealEntryRow(
    val id: String,
    val date: String,
    @SerialName("meal_type") val mealType: String,
    @SerialName("food_name") val foodName: String,
    val servings: Double,
    val calories: Double,
    @SerialName("protein_g") val proteinG: Double,
    @SerialName("carbs_g") val carbsG: Double,
    @SerialName("fat_g") val fatG: Double,
    @SerialName("photo_path") val photoPath: String? = null,
    val deleted: Boolean = false,
    @SerialName("fiber_g") val fiberG: Double? = null,
    @SerialName("sugar_g") val sugarG: Double? = null,
    @SerialName("sodium_mg") val sodiumMg: Double? = null,
    @SerialName("potassium_mg") val potassiumMg: Double? = null,
    @SerialName("calcium_mg") val calciumMg: Double? = null,
    @SerialName("iron_mg") val ironMg: Double? = null,
    @SerialName("vitamin_c_mg") val vitaminCMg: Double? = null,
) {
    fun toEntity(now: Long) = MealEntryEntity(
        id = id, date = date, mealType = mealType, foodId = null, foodName = foodName,
        servings = servings, calories = calories, proteinG = proteinG, carbsG = carbsG, fatG = fatG,
        photoPath = photoPath, updatedAt = now, deleted = deleted, synced = true,
        micros = Micros(fiberG, sugarG, sodiumMg, potassiumMg, calciumMg, ironMg, vitaminCMg).takeUnless { it.isEmpty },
    )
}

private fun MealEntryEntity.toRow() = MealEntryRow(
    id = id, date = date, mealType = mealType, foodName = foodName, servings = servings,
    calories = calories, proteinG = proteinG, carbsG = carbsG, fatG = fatG, photoPath = photoPath, deleted = deleted,
    fiberG = micros?.fiberG, sugarG = micros?.sugarG, sodiumMg = micros?.sodiumMg, potassiumMg = micros?.potassiumMg,
    calciumMg = micros?.calciumMg, ironMg = micros?.ironMg, vitaminCMg = micros?.vitaminCMg,
)
