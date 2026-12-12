package com.kianabites.app.ui.profile

import com.kianabites.app.data.UserError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.profile.ActivityLevel
import com.kianabites.app.data.profile.GoalType
import com.kianabites.app.data.profile.ProfileInput
import com.kianabites.app.data.profile.ProfileRepository
import com.kianabites.app.data.profile.Sex
import com.kianabites.app.data.profile.TargetCalculator
import com.kianabites.app.data.profile.Targets
import com.kianabites.app.data.profile.UsernameTakenException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Raw form fields as typed. [validate] turns them into a [ProfileInput] or field errors. */
data class ProfileForm(
    val username: String = "",
    val birthDate: LocalDate? = null,
    val sex: Sex? = null,
    val heightCm: String = "",
    val weightKg: String = "",
    val activity: ActivityLevel? = null,
    val goal: GoalType? = null,
    val targetWeightKg: String = "",
) {
    fun errors(today: LocalDate = LocalDate.now()): Map<Field, String> = buildMap {
        if (!USERNAME.matches(username)) put(Field.Username, "3 to 20 letters, numbers, dots or underscores")
        when {
            birthDate == null -> put(Field.Birthday, "Pick your birthday")
            TargetCalculator.age(birthDate, today) !in 13..100 -> put(Field.Birthday, "You need to be between 13 and 100")
        }
        if (sex == null) put(Field.Sex, "Pick one, it changes the calorie formula")
        if (heightCm.toDoubleOrNull()?.takeIf { it in 100.0..250.0 } == null) put(Field.Height, "Height in cm, 100 to 250")
        if (weightKg.toDoubleOrNull()?.takeIf { it in 30.0..300.0 } == null) put(Field.Weight, "Weight in kg, 30 to 300")
        if (activity == null) put(Field.Activity, "Pick your activity level")
        if (goal == null) put(Field.Goal, "Pick a goal")
        if (targetWeightKg.isNotBlank() && targetWeightKg.toDoubleOrNull()?.takeIf { it in 30.0..300.0 } == null) {
            put(Field.TargetWeight, "Target in kg, 30 to 300, or leave it empty")
        }
    }

    fun toInput(): ProfileInput? {
        if (errors().isNotEmpty()) return null
        return ProfileInput(
            username = username,
            birthDate = birthDate!!,
            sex = sex!!,
            heightCm = heightCm.toDouble(),
            weightKg = weightKg.toDouble(),
            activity = activity!!,
            goal = goal!!,
            targetWeightKg = targetWeightKg.toDoubleOrNull(),
        )
    }

    enum class Field { Username, Birthday, Sex, Height, Weight, Activity, Goal, TargetWeight }

    companion object {
        private val USERNAME = Regex("^[A-Za-z0-9_.]{3,20}$")

        fun from(input: ProfileInput?) = if (input == null) ProfileForm() else ProfileForm(
            username = input.username,
            birthDate = input.birthDate,
            sex = input.sex,
            heightCm = input.heightCm.clean(),
            weightKg = input.weightKg.clean(),
            activity = input.activity,
            goal = input.goal,
            targetWeightKg = input.targetWeightKg?.clean().orEmpty(),
        )

        private fun Double.clean() = if (this % 1.0 == 0.0) toInt().toString() else toString()
    }
}

data class ProfileFormState(
    val form: ProfileForm = ProfileForm(),
    /** Errors are only shown for fields the user has tried to move past. */
    val shownErrors: Map<ProfileForm.Field, String> = emptyMap(),
    val step: Int = 0,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    /** The username was chosen at sign-up, so onboarding doesn't ask again. */
    val hasUsername: Boolean = false,
) {
    val preview: Targets? get() = form.toInput()?.targets()
}

@HiltViewModel
class ProfileFormViewModel @Inject constructor(
    private val repo: ProfileRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileFormState())
    val state: StateFlow<ProfileFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = repo.profile.first()
            val existing = profile?.toInput()
            // A half-finished profile still keeps the username picked at sign-up.
            val username = profile?.username?.takeIf { it.isNotBlank() }
            val form = ProfileForm.from(existing).let { f -> if (username != null) f.copy(username = username) else f }
            _state.update { it.copy(form = form, hasUsername = username != null) }
        }
    }

    fun edit(change: (ProfileForm) -> ProfileForm) = _state.update { s ->
        val form = change(s.form)
        // Clear an error as soon as its field becomes valid.
        val stillWrong = form.errors()
        s.copy(form = form, shownErrors = s.shownErrors.filterKeys { it in stillWrong }, error = null)
    }

    /** Moves to the next onboarding step if the given fields are valid. */
    fun next(fields: Set<ProfileForm.Field>) {
        val errors = _state.value.form.errors().filterKeys { it in fields }
        if (errors.isEmpty()) {
            _state.update { it.copy(step = it.step + 1, shownErrors = emptyMap()) }
        } else {
            _state.update { it.copy(shownErrors = errors) }
        }
    }

    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0), shownErrors = emptyMap()) }

    fun save() {
        val s = _state.value
        val input = s.form.toInput()
        if (input == null) {
            _state.update { it.copy(shownErrors = s.form.errors()) }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching { repo.save(input) }
                .onSuccess { _state.update { it.copy(saving = false, saved = true) } }
                .onFailure { e ->
                    val message = when (e) {
                        is UsernameTakenException -> e.message
                        else -> UserError.from(e, "save your profile").message
                    }
                    _state.update {
                        it.copy(
                            saving = false,
                            error = message,
                            // The username field is on the first onboarding step, so go back there to show it.
                            step = if (e is UsernameTakenException) 0 else it.step,
                            shownErrors = if (e is UsernameTakenException) {
                                mapOf(ProfileForm.Field.Username to e.message!!)
                            } else {
                                it.shownErrors
                            },
                        )
                    }
                }
        }
    }
}
