package com.kianabites.app.data.profile

import com.kianabites.app.data.local.ProfileDao
import com.kianabites.app.data.local.ProfileEntity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the user enters in onboarding or Edit profile. Age is derived from [birthDate]. */
data class ProfileInput(
    val username: String,
    val birthDate: LocalDate,
    val sex: Sex,
    val heightCm: Double,
    val weightKg: Double,
    val activity: ActivityLevel,
    val goal: GoalType,
    val targetWeightKg: Double?,
) {
    fun targets(today: LocalDate = LocalDate.now()): Targets = TargetCalculator.targets(
        sex, weightKg, heightCm, TargetCalculator.age(birthDate, today), activity, goal,
    )
}

/** The cached profile as the UI uses it. Fields are null until onboarding fills them. */
data class Profile(
    val username: String?,
    val birthDate: LocalDate?,
    val sex: Sex?,
    val heightCm: Double?,
    val weightKg: Double?,
    val activity: ActivityLevel?,
    val goal: GoalType?,
    val targetWeightKg: Double?,
    val onboarded: Boolean,
    val targets: Targets,
) {
    val age: Int? get() = birthDate?.let { TargetCalculator.age(it) }

    fun toInput(): ProfileInput? {
        return ProfileInput(
            username = username ?: return null,
            birthDate = birthDate ?: return null,
            sex = sex ?: return null,
            heightCm = heightCm ?: return null,
            weightKg = weightKg ?: return null,
            activity = activity ?: return null,
            goal = goal ?: return null,
            targetWeightKg = targetWeightKg,
        )
    }
}

class UsernameTakenException : Exception("That username is taken. Try another one.")

@Singleton
class ProfileRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val dao: ProfileDao,
) {
    val profile: Flow<Profile?> = dao.observe().map { it?.toProfile() }

    val targets: Flow<Targets> = profile.map { it?.targets ?: Targets.Default }

    private fun userId(): String =
        supabase.auth.currentUserOrNull()?.id ?: error("Not signed in")

    /** Pulls the profile row and the latest goal from Supabase into the local cache. Returns whether setup is finished. */
    suspend fun refresh(): Boolean {
        val uid = userId()
        val row = supabase.from("profiles")
            .select(Columns.raw("id, username, sex, birth_date, height_cm, weight_kg, activity_level, onboarded")) { filter { eq("id", uid) } }
            .decodeSingleOrNull<ProfileRow>()
        val goal = supabase.from("goals")
            .select(Columns.raw("goal_type, target_weight_kg, calories, protein_g, carbs_g, fat_g, water_ml, effective_from")) {
                filter { eq("user_id", uid) }
                order("effective_from", Order.DESCENDING)
                order("created_at", Order.DESCENDING)
                limit(1)
            }
            .decodeList<GoalRow>()
            .firstOrNull()
        dao.clear()
        dao.upsert(entity(uid, row, goal))
        return row?.onboarded == true
    }

    /** Saves profile details, records today's weight, and starts a new goal with fresh targets. */
    suspend fun save(input: ProfileInput) {
        val uid = userId()
        val targets = input.targets()
        val today = LocalDate.now().toString()
        val update = ProfileUpdate(
            id = uid,
            username = input.username,
            sex = input.sex.db,
            birthDate = input.birthDate.toString(),
            heightCm = input.heightCm,
            weightKg = input.weightKg,
            activityLevel = input.activity.db,
            onboarded = true,
        )
        try {
            // Upsert so a missing profile row (an account made before the sign-up trigger) is created too.
            supabase.from("profiles").upsert(update) { onConflict = "id" }
        } catch (e: Exception) {
            if (e.message.orEmpty().contains("profiles_username_lower_idx") ||
                e.message.orEmpty().contains("duplicate key")
            ) {
                throw UsernameTakenException()
            }
            throw e
        }
        val goal = GoalRow(
            goalType = input.goal.db,
            targetWeightKg = input.targetWeightKg,
            calories = targets.calories,
            proteinG = targets.proteinG,
            carbsG = targets.carbsG,
            fatG = targets.fatG,
            waterMl = targets.waterMl,
            effectiveFrom = today,
        )
        supabase.from("goals").insert(goal)
        supabase.from("weight_entries").upsert(WeightRow(uid, today, input.weightKg)) {
            onConflict = "user_id,date"
        }
        dao.clear()
        dao.upsert(
            entity(
                uid,
                ProfileRow(uid, input.username, update.sex, update.birthDate, input.heightCm, input.weightKg, update.activityLevel, true),
                goal,
            ),
        )
    }

    suspend fun clearLocal() = dao.clear()

    private fun entity(uid: String, row: ProfileRow?, goal: GoalRow?) = ProfileEntity(
        userId = uid,
        username = row?.username,
        sex = row?.sex,
        birthDate = row?.birthDate,
        heightCm = row?.heightCm,
        weightKg = row?.weightKg,
        activityLevel = row?.activityLevel,
        goalType = goal?.goalType,
        targetWeightKg = goal?.targetWeightKg,
        onboarded = row?.onboarded ?: false,
        calories = goal?.calories,
        proteinG = goal?.proteinG,
        carbsG = goal?.carbsG,
        fatG = goal?.fatG,
        waterMl = goal?.waterMl,
    )

    private fun ProfileEntity.toProfile() = Profile(
        username = username,
        birthDate = birthDate?.let(LocalDate::parse),
        sex = Sex.fromDb(sex),
        heightCm = heightCm,
        weightKg = weightKg,
        activity = ActivityLevel.fromDb(activityLevel),
        goal = GoalType.fromDb(goalType),
        targetWeightKg = targetWeightKg,
        onboarded = onboarded,
        targets = if (calories != null && proteinG != null && carbsG != null && fatG != null) {
            Targets(calories, proteinG, carbsG, fatG, waterMl ?: 2000)
        } else {
            Targets.Default
        },
    )
}

@Serializable
private data class ProfileRow(
    val id: String,
    val username: String? = null,
    val sex: String? = null,
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("height_cm") val heightCm: Double? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    @SerialName("activity_level") val activityLevel: String? = null,
    val onboarded: Boolean = false,
)

@Serializable
private data class ProfileUpdate(
    val id: String,
    val username: String,
    val sex: String,
    @SerialName("birth_date") val birthDate: String,
    @SerialName("height_cm") val heightCm: Double,
    @SerialName("weight_kg") val weightKg: Double,
    @SerialName("activity_level") val activityLevel: String,
    val onboarded: Boolean,
)

@Serializable
private data class GoalRow(
    @SerialName("goal_type") val goalType: String,
    @SerialName("target_weight_kg") val targetWeightKg: Double? = null,
    val calories: Int,
    @SerialName("protein_g") val proteinG: Int,
    @SerialName("carbs_g") val carbsG: Int,
    @SerialName("fat_g") val fatG: Int,
    @SerialName("water_ml") val waterMl: Int = 2000,
    @SerialName("effective_from") val effectiveFrom: String,
)

@Serializable
private data class WeightRow(
    @SerialName("user_id") val userId: String,
    val date: String,
    @SerialName("weight_kg") val weightKg: Double,
)
