package com.kianabites.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kianabites.app.data.profile.ActivityLevel
import com.kianabites.app.data.profile.GoalType
import com.kianabites.app.data.profile.Sex
import com.kianabites.app.data.profile.TargetCalculator
import com.kianabites.app.data.profile.Targets
import com.kianabites.app.ui.components.CardLabel
import com.kianabites.app.ui.components.SectionCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val BIRTHDAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy")

@Composable
fun UsernameField(value: String, error: String?, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.trim()) },
        label = { Text("Username") },
        prefix = { Text("@") },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthdayField(value: LocalDate?, error: String?, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val age = value?.let { TargetCalculator.age(it) }
    Column {
        OutlinedTextField(
            value = value?.format(BIRTHDAY_FORMAT).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text("Birthday") },
            supportingText = { Text(error ?: age?.let { "You're $it" } ?: "We work out your age from this") },
            isError = error != null,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledSupportingTextColor = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Pick birthday") { open = true },
        )
    }
    if (open) {
        val initial = (value ?: LocalDate.now().minusYears(25)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}

@Composable
fun SexField(value: Sex?, error: String?, onChange: (Sex) -> Unit) {
    FieldLabel("Sex", error ?: "Used only for the calorie formula", isError = error != null)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Sex.entries.forEachIndexed { i, sex ->
            SegmentedButton(
                selected = value == sex,
                onClick = { onChange(sex) },
                shape = SegmentedButtonDefaults.itemShape(i, Sex.entries.size),
            ) { Text(sex.label) }
        }
    }
}

@Composable
fun NumberField(label: String, suffix: String, value: String, error: String?, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' }.take(6)) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun ActivityField(value: ActivityLevel?, error: String?, onChange: (ActivityLevel) -> Unit) {
    FieldLabel("Activity level", error, isError = true)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ActivityLevel.entries.forEach { level ->
            val selected = value == level
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { onChange(level) },
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(8.dp))
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(level.label, style = MaterialTheme.typography.bodyLarge)
                        Text(level.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun GoalField(value: GoalType?, error: String?, onChange: (GoalType) -> Unit) {
    FieldLabel("Goal", error, isError = true)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        GoalType.entries.forEachIndexed { i, goal ->
            SegmentedButton(
                selected = value == goal,
                onClick = { onChange(goal) },
                shape = SegmentedButtonDefaults.itemShape(i, GoalType.entries.size),
            ) { Text(goal.label, maxLines = 1) }
        }
    }
}

@Composable
fun TargetsCard(targets: Targets?) {
    SectionCard(Modifier.fillMaxWidth()) {
        CardLabel("Your daily targets")
        Spacer(Modifier.height(8.dp))
        if (targets == null) {
            Text("Fill in everything above and I'll work these out.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("%,d kcal".format(targets.calories), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Protein ${targets.proteinG} g · Carbs ${targets.carbsG} g · Fat ${targets.fatG} g · Water ${targets.waterMl} ml",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FieldLabel(label: String, note: String?, isError: Boolean) {
    Column(Modifier.padding(top = 4.dp, bottom = 6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        note?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
