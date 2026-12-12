package com.kianabites.app.ui.food

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.kianabites.app.data.UserError
import com.kianabites.app.data.food.FoodRepository
import com.kianabites.app.data.food.FoodResult
import com.kianabites.app.data.food.FoodSearch
import com.kianabites.app.data.food.MealType
import com.kianabites.app.data.food.NewMeal
import com.kianabites.app.data.local.MealEntryEntity
import com.kianabites.app.data.local.Micros
import com.kianabites.app.ui.navigation.AddFoodRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class SearchState(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<FoodResult> = emptyList(),
    /** Plain-language problem with a retry, e.g. offline. */
    val error: String? = null,
    /** True once a search finished with nothing found. */
    val empty: Boolean = false,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class AddFoodViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val food: FoodRepository,
    private val search: FoodSearch,
) : ViewModel() {

    private val route = savedState.toRoute<AddFoodRoute>()
    val date: LocalDate = LocalDate.parse(route.date)

    private val _meal = MutableStateFlow(MealType.fromDb(route.meal))
    val meal: StateFlow<MealType> = _meal.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val searchState: StateFlow<SearchState> = _search.asStateFlow()

    val recent: StateFlow<List<MealEntryEntity>> = food.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Set when something was logged, so the screen can close. */
    private val _done = MutableStateFlow(false)
    val done: StateFlow<Boolean> = _done.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        // Search as the person types, once they pause for 400 ms.
        viewModelScope.launch {
            _search.map { it.query.trim() }.distinctUntilChanged().debounce(400).collect { q ->
                if (q.length >= 2) runSearch(q) else _search.update { it.copy(results = emptyList(), error = null, empty = false) }
            }
        }
    }

    fun setMeal(type: MealType) { _meal.value = type }
    fun onQuery(q: String) = _search.update { it.copy(query = q) }
    fun retrySearch() { viewModelScope.launch { runSearch(_search.value.query.trim()) } }
    fun clearError() { _error.value = null }

    private suspend fun runSearch(q: String) {
        _search.update { it.copy(loading = true, error = null, empty = false) }
        runCatching { search.search(q) }
            .onSuccess { found ->
                // Ignore a stale answer if the person has typed something else since.
                if (_search.value.query.trim() == q) _search.update { it.copy(loading = false, results = found, empty = found.isEmpty()) }
            }
            .onFailure { e ->
                Log.w("KianaBites", "Food search failed", e)
                _search.update { it.copy(loading = false, error = UserError.from(e, "search foods").message) }
            }
    }

    fun logFood(result: FoodResult, grams: Double) {
        val n = result.forGrams(grams)
        val name = listOfNotNull(result.name, result.brand?.let { "($it)" }).joinToString(" ")
        log(NewMeal(name, _meal.value, date, grams / 100.0, n.calories, n.proteinG, n.carbsG, n.fatG, micros = n.micros))
    }

    fun logAgain(entry: MealEntryEntity) = log(
        NewMeal(entry.foodName, _meal.value, date, entry.servings, entry.calories, entry.proteinG, entry.carbsG, entry.fatG, micros = entry.micros),
    )

    fun quickAdd(name: String, kcal: Double, protein: Double, carbs: Double, fat: Double, micros: Micros? = null) =
        log(NewMeal(name, _meal.value, date, 1.0, kcal, protein, carbs, fat, micros = micros))

    private fun log(meal: NewMeal) {
        viewModelScope.launch {
            runCatching { food.log(meal) }
                .onSuccess { _done.value = true }
                .onFailure { e ->
                    Log.w("KianaBites", "Logging food failed", e)
                    _error.value = UserError.from(e, "save this food").message
                }
        }
    }
}
