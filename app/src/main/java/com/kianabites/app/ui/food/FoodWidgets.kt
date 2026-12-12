package com.kianabites.app.ui.food

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.kianabites.app.data.food.MealType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MealTypePicker(selected: MealType, onSelect: (MealType) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        MealType.entries.forEachIndexed { i, type ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(i, MealType.entries.size),
                label = { Text(type.label, maxLines = 1) },
            )
        }
    }
}

/** A text field for a decimal number, with an error line under it. */
@Composable
fun DecimalField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    error: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

/** Parses what [DecimalField] holds, or null when it isn't a usable number. */
fun String.toAmount(): Double? = trim().toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }

/** "Today", "Yesterday" or "Mon, Dec 8". */
fun dayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
}

fun Double.kcal(): String = "%,d kcal".format(roundToInt())

/** Trims "2.0" to "2" so numbers read naturally in fields. */
fun Double.plain(): String = if (this % 1.0 == 0.0) roundToInt().toString() else "%.1f".format(Locale.US, this)
