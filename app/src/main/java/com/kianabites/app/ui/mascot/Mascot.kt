package com.kianabites.app.ui.mascot

import androidx.annotation.DrawableRes
import com.kianabites.app.R

/**
 * The one place the mascot is defined. Screens read name, avatar and lines from here,
 * so swapping the character (for example to an original moon-themed mascot before
 * publishing) means changing only this file and the drawable it points at.
 *
 * The placeholder uses a plain moon icon and no third-party character art.
 */
object Mascot {
    const val NAME = "Kiana"

    @DrawableRes
    val avatar: Int = R.drawable.ic_moon

    fun greeting(email: String?): String {
        val who = email?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: "there"
        return "Hi $who! Ready to reach for the moon today?"
    }

    const val EMPTY_STATE = "Nothing here yet. Every journey to the moon starts with one bite."
}
