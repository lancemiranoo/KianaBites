package com.kianabites.app.ui.food

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.kianabites.app.data.UserError
import com.kianabites.app.data.food.DailyLimitException
import com.kianabites.app.data.food.FoodRepository
import com.kianabites.app.data.food.MealScanRepository
import com.kianabites.app.data.food.MealType
import com.kianabites.app.data.food.NewMeal
import com.kianabites.app.data.food.ScanFailedException
import com.kianabites.app.data.food.ScannedItem
import com.kianabites.app.ui.navigation.ScanMealRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/** One scanned food the person can rename, resize or drop before logging. */
data class ReviewItem(
    val key: String = UUID.randomUUID().toString(),
    val name: String,
    val grams: String,
    val original: ScannedItem,
) {
    /** Nutrition scaled from Kiana's estimate to the grams now entered. */
    val factor: Double
        get() {
            val g = grams.toAmount() ?: return 0.0
            return if (original.grams > 0) g / original.grams else 1.0
        }
    val calories get() = original.calories * factor
    val proteinG get() = original.proteinG * factor
    val carbsG get() = original.carbsG * factor
    val fatG get() = original.fatG * factor
    val micros get() = original.micros.scaled(factor)
    val valid get() = name.isNotBlank() && (grams.toAmount() ?: 0.0) > 0
}

sealed interface ScanState {
    data object Camera : ScanState
    data object Analyzing : ScanState
    data class Review(
        val items: List<ReviewItem>,
        val note: String?,
        val remaining: Int?,
        val photoPath: String?,
        val showErrors: Boolean = false,
        val saving: Boolean = false,
    ) : ScanState
    /** [retry] is false when trying the same photo again won't help (e.g. the daily limit). */
    data class Failed(val message: String, val retry: Boolean, val code: String? = null) : ScanState
}

@HiltViewModel
class ScanViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val scanner: MealScanRepository,
    private val food: FoodRepository,
) : ViewModel() {

    private val route = savedState.toRoute<ScanMealRoute>()
    val date: LocalDate = LocalDate.parse(route.date)

    private val _meal = MutableStateFlow(MealType.fromDb(route.meal))
    val meal: StateFlow<MealType> = _meal.asStateFlow()

    private val _state = MutableStateFlow<ScanState>(ScanState.Camera)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val _done = MutableStateFlow(false)
    val done: StateFlow<Boolean> = _done.asStateFlow()

    private var lastPhoto: File? = null

    fun setMeal(type: MealType) { _meal.value = type }

    /** Where the camera should save the next photo. */
    fun newPhotoFile(): File =
        File(context.cacheDir, "meal-photos").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")

    fun onPhotoTaken(file: File) {
        lastPhoto = file
        analyze(file)
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val file = newPhotoFile()
            val copied = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
                        ?: error("Couldn't open the picked photo")
                }
            }
            if (copied.isSuccess) onPhotoTaken(file)
            else _state.value = ScanState.Failed("Couldn't open that photo. Try another one.", retry = false)
        }
    }

    fun onCameraError(e: Throwable) {
        Log.w(TAG, "Camera capture failed", e)
        _state.value = ScanState.Failed("The camera couldn't take the photo. Try again.", retry = false)
    }

    fun retry() { lastPhoto?.let(::analyze) ?: retake() }

    fun retake() { _state.value = ScanState.Camera }

    private fun analyze(file: File) {
        _state.value = ScanState.Analyzing
        viewModelScope.launch {
            runCatching { scanner.scan(file) }
                .onSuccess { scan ->
                    _state.value = ScanState.Review(
                        items = scan.items.map { ReviewItem(name = it.name, grams = it.grams.plain(), original = it) },
                        note = scan.note?.takeIf { it.isNotBlank() },
                        remaining = scan.remaining,
                        photoPath = scan.photoPath,
                    )
                }
                .onFailure { e ->
                    Log.w(TAG, "Meal scan failed", e)
                    _state.value = explain(e)
                }
        }
    }

    fun updateItem(key: String, name: String? = null, grams: String? = null) = updateReview { r ->
        r.copy(items = r.items.map { if (it.key == key) it.copy(name = name ?: it.name, grams = grams ?: it.grams) else it })
    }

    fun removeItem(key: String) = updateReview { r -> r.copy(items = r.items.filterNot { it.key == key }) }

    fun log() {
        val review = _state.value as? ScanState.Review ?: return
        if (review.items.isEmpty() || review.items.any { !it.valid }) {
            updateReview { it.copy(showErrors = true) }
            return
        }
        updateReview { it.copy(saving = true) }
        viewModelScope.launch {
            runCatching {
                food.logAll(
                    review.items.map {
                        NewMeal(
                            name = it.name.trim(),
                            mealType = _meal.value,
                            date = date,
                            servings = it.factor.takeIf { f -> f > 0 } ?: 1.0,
                            calories = it.calories,
                            proteinG = it.proteinG,
                            carbsG = it.carbsG,
                            fatG = it.fatG,
                            photoPath = review.photoPath,
                            micros = it.micros,
                        )
                    },
                )
            }.onSuccess {
                lastPhoto?.delete()
                _done.value = true
            }.onFailure { e ->
                Log.w(TAG, "Logging scanned meal failed", e)
                updateReview { it.copy(saving = false) }
                _state.value = ScanState.Failed(UserError.from(e, "save these foods").message, retry = false)
            }
        }
    }

    private fun updateReview(change: (ScanState.Review) -> ScanState.Review) =
        _state.update { (it as? ScanState.Review)?.let(change) ?: it }

    private companion object {
        const val TAG = "KianaBites"

        fun explain(e: Throwable): ScanState.Failed {
            if (e is DailyLimitException) {
                return ScanState.Failed(
                    "You've used today's 20 AI scans. They reset at midnight UTC. You can still search or quick add.",
                    retry = false,
                )
            }
            if (e !is ScanFailedException) {
                // Class names only (never messages, which can hold URLs and keys), so a screenshot shows what broke.
                val chain = generateSequence(e) { it.cause }.take(3).joinToString(" < ") { it::class.java.simpleName }
                return UserError.from(e, "scan this photo").let { ScanState.Failed(it.message, it.retryable, code = chain) }
            }
            val message = when (e.code) {
                "NOT_FOUND" ->
                    "The scan isn't set up on Supabase yet. Deploy the meal-photo Edge Function, then try again."
                "not_configured" ->
                    "The scan needs its Gemini key. Add GEMINI_API_KEY under Edge Functions, Secrets in Supabase."
                "ai_bad_output", "ai_failed" ->
                    "I couldn't make sense of that photo. Try again, or take one with the whole plate in view."
                "ai_busy" -> "The AI is busy right now. Try again in a minute."
                "photo_not_found" -> "The photo didn't finish uploading. Try again."
                "not_authenticated" -> "Your sign-in expired. Sign out and sign in again."
                else -> "The scan didn't work this time. Try again in a moment."
            }
            // The code is shown small under the message so a screenshot says exactly what failed.
            return ScanState.Failed(message, retry = e.code != "not_authenticated", code = "${e.status} ${e.code}")
        }
    }
}
