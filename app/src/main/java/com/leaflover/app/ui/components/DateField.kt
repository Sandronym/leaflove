package com.leaflover.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.Sage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DAY_MS = 86_400_000L
private val DATE_FORMAT = DateTimeFormatter.ofPattern("EE, d. MMM yyyy", Locale.GERMAN)

fun dateLabel(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DATE_FORMAT)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForestDatePicker(
    epochDay: Long,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    // The picker works with UTC midnights, which are exactly the epoch days.
    val state = rememberDatePickerState(initialSelectedDateMillis = epochDay * DAY_MS)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onPick(Math.floorDiv(it, DAY_MS)) }
                    onDismiss()
                },
            ) { Text("Übernehmen", color = Gold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen", color = Sage) }
        },
    ) {
        DatePicker(state = state)
    }
}

/** Button that shows a date and opens the picker. */
@Composable
fun DateButton(
    label: String,
    epochDay: Long,
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    PillButton(
        text = "$label: ${dateLabel(epochDay)}",
        onClick = { open = true },
        modifier = modifier,
        icon = Icons.Outlined.CalendarMonth,
        filled = false,
        contentColor = Cream,
        borderColor = ForestCardBorder,
        height = 44.dp,
        fontSize = 13.sp,
    )
    if (open) ForestDatePicker(epochDay, onPick) { open = false }
}
