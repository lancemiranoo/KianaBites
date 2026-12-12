package com.kianabites.app.ui.mascot

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.kianabites.app.R

/** The mascot's reactions, each backed by one pose image. See docs/spec.md for where each one shows. */
enum class MascotMood(@DrawableRes val drawable: Int) {
    /** Something was logged, or a neutral "you've got this". */
    ThumbsUp(R.drawable.mascot_thumbs_up),

    /** A goal was hit, a streak continued, or a friendly greeting. */
    Happy(R.drawable.mascot_happy),

    /** A goal was missed by a wide margin. */
    Sad(R.drawable.mascot_sad),

    /** Rest days, long inactivity, or late at night. */
    Sleepy(R.drawable.mascot_sleepy),

    /** A new personal record or a big swing in the numbers. */
    Surprised(R.drawable.mascot_surprised),

    /** Waiting on something: app start, the AI coach, or a meal photo being analyzed. */
    Thinking(R.drawable.mascot_thinking),

    /** Workouts: the Workouts screen and right after a workout is logged. */
    FiredUp(R.drawable.mascot_fired_up),
}

/**
 * The one place the mascot is defined. Screens read the name, poses and lines from here,
 * so the character can be swapped by changing only this file and the mascot_* drawables.
 *
 * The current art is Kiana Kaslana (HoYoverse), used because KianaBites is a personal,
 * unpublished app. Replace it with an original character before any public release.
 */
object Mascot {
    const val NAME = "Kiana"

    fun greeting(email: String?): String {
        val who = email?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: "there"
        return "Hi $who! Ready to reach for the moon today?"
    }

    /** Sleepy late at night (10 PM to 5 AM), otherwise [daytime]. */
    fun moodForHour(hour: Int, daytime: MascotMood = MascotMood.ThumbsUp): MascotMood =
        if (hour >= 22 || hour < 5) MascotMood.Sleepy else daytime

    /** The short tip in Today's insight card, in the mascot's voice. */
    fun insight(eaten: Double, target: Double, hour: Int): String {
        val ratio = if (target > 0) eaten / target else 0.0
        return when {
            eaten <= 0 && (hour >= 22 || hour < 5) -> "Nothing logged today. Rest up, tomorrow is a fresh orbit!"
            eaten <= 0 -> "No meals logged yet. Start with breakfast and I'll keep count!"
            ratio > 1.25 -> "We went a bit past the target today. That's okay, tomorrow we bounce back!"
            ratio >= 0.9 -> "Right on target. That's how we reach the moon!"
            ratio >= 0.5 -> "Halfway there and pacing nicely. Keep it steady!"
            else -> "Good start! Plenty of room left for a proper meal."
        }
    }

    const val EMPTY_STATE = "Nothing here yet. Every journey to the moon starts with one bite."

    /**
     * Mood for a day's calories against the target: happy within 10% of the target,
     * sad when more than 25% over, otherwise a thumbs up to keep going.
     */
    fun moodForCalories(consumed: Double, target: Double): MascotMood {
        if (target <= 0) return MascotMood.ThumbsUp
        val ratio = consumed / target
        return when {
            ratio > 1.25 -> MascotMood.Sad
            ratio >= 0.9 && ratio <= 1.1 -> MascotMood.Happy
            else -> MascotMood.ThumbsUp
        }
    }
}

@Composable
fun MascotImage(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    contentDescription: String? = "${Mascot.NAME}, ${mood.name}",
) {
    Image(
        painter = painterResource(mood.drawable),
        contentDescription = contentDescription,
        modifier = modifier,
    )
}
