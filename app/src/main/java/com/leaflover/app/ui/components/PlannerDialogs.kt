package com.leaflover.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.domain.plantsThirstyDuring
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage

@Composable
fun VacationDialog(
    plants: List<PlantEntity>,
    startEpochDay: Long,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit,
) {
    var from by remember { mutableLongStateOf(startEpochDay) }
    var until by remember { mutableLongStateOf(startEpochDay + 7) }
    val thirsty = remember(plants, until) { plantsThirstyDuring(plants, until) }
    ForestDialog(onDismiss = onDismiss, title = "Urlaub eintragen") {
        DateButton("Von", from, onPick = {
            from = it
            if (until < it) until = it
        }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        DateButton("Bis", until, onPick = { until = maxOf(it, from) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (thirsty.isEmpty()) {
                "Bis dahin muss keine Pflanze gegossen werden."
            } else {
                "Vor der Abreise gießen: " + thirsty.joinToString { it.nickname }
            },
            color = Sage,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        SaveButton(enabled = true) {
            onSave(from, until)
            onDismiss()
        }
    }
}

/** Adds a cutting or treatment date for one plant. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerEntryDialog(
    kind: String,
    plants: List<PlantEntity>,
    startEpochDay: Long,
    onDismiss: () -> Unit,
    onSave: (plantId: Long, note: String, epochDays: List<Long>) -> Unit,
) {
    val treatment = kind == ReminderKind.TREATMENT
    val suggestions = if (treatment) {
        listOf("Nematoden", "Raubmilben", "Gelbtafeln", "Abduschen")
    } else {
        listOf("Ableger schneiden", "Ableger eintopfen")
    }
    var plantId by remember { mutableStateOf(plants.singleOrNull()?.id) }
    var note by remember { mutableStateOf(suggestions.first()) }
    var day by remember { mutableLongStateOf(startEpochDay) }
    var repeat by remember { mutableStateOf("") }

    ForestDialog(
        onDismiss = onDismiss,
        title = if (treatment) "Behandlung eintragen" else "Ablegertermin eintragen",
    ) {
        if (plants.isEmpty()) {
            Text("Lege zuerst unter „Family“ eine Pflanze an.", color = Sage, fontSize = 14.sp)
            return@ForestDialog
        }
        Text("Für welche Pflanze?", color = Sage, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            plants.forEach { plant ->
                ChoicePill(plant.nickname, plant.id == plantId) { plantId = plant.id }
            }
        }
        Spacer(Modifier.height(12.dp))
        ForestTextField(
            value = note,
            onValueChange = { note = it.take(120) },
            label = if (treatment) "Behandlung" else "Was ist geplant?",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            suggestions.forEach { ChoicePill(it, it == note) { note = it } }
        }
        Spacer(Modifier.height(12.dp))
        DateButton("Am", day, onPick = { day = it }, modifier = Modifier.fillMaxWidth())
        if (treatment) {
            Spacer(Modifier.height(8.dp))
            ForestTextField(
                value = repeat,
                onValueChange = { text -> repeat = text.filter { it.isDigit() }.take(3) },
                label = "Wiederholen nach (Tage, optional)",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
            )
        }
        SaveButton(enabled = plantId != null && note.isNotBlank()) {
            val second = repeat.toLongOrNull()?.takeIf { it > 0 }?.let { day + it }
            plantId?.let { onSave(it, note.trim(), listOfNotNull(day, second)) }
            onDismiss()
        }
    }
}

@Composable
private fun SaveButton(enabled: Boolean, onClick: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    PillButton(text = "Eintragen", onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ChoicePill(text: String, selected: Boolean, onClick: () -> Unit) {
    PillButton(
        text = text,
        onClick = onClick,
        filled = selected,
        contentColor = if (selected) OnGold else Cream,
        borderColor = if (selected) Gold else ForestCardBorder,
        height = 34.dp,
        horizontalPadding = 12.dp,
        fontSize = 13.sp,
    )
}
