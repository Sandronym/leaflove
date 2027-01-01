package com.leaflover.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.WATER_STEP_ML
import com.leaflover.app.domain.plantsThirstyDuring
import com.leaflover.app.domain.purchaseReminderDay
import com.leaflover.app.domain.roundToWaterStep
import com.leaflover.app.domain.shortWateringDateLabel
import com.leaflover.app.domain.vacationNeighborPlan
import com.leaflover.app.ui.NEIGHBOR_CALENDAR_EVENT_TITLE
import com.leaflover.app.ui.openExternalCalendarEvent
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.Danger
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage

/** What the new-entry window can create. */
enum class EntryType(val label: String, val pillWeight: Float) {
    WATERED("Gegossen", 1.05f),
    CUTTING("Ableger", 0.9f),
    TREATMENT("Behandlung", 1.25f),
    VACATION("Urlaub", 0.8f),
}

private const val MAX_WATER_ML = 2000
private const val DAYS_BACK = 365L
private const val DAYS_AHEAD = 3 * 365L

@Composable
fun NewEntryDialog(
    plants: List<PlantEntity>,
    todayEpochDay: Long,
    startEpochDay: Long,
    onDismiss: () -> Unit,
    onWatered: (plantId: Long, epochDay: Long, ml: Int) -> Unit,
    onEntry: (plantId: Long, kind: String, note: String, epochDays: List<Long>) -> Unit,
    onVacation: (Long, Long) -> Unit,
    onNotice: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var type by remember { mutableStateOf(EntryType.WATERED) }
    var plantId by remember { mutableStateOf(plants.singleOrNull()?.id) }
    var pickPlant by remember { mutableStateOf(false) }
    var day by remember { mutableLongStateOf(minOf(startEpochDay, todayEpochDay)) }
    var endDay by remember { mutableLongStateOf(startEpochDay + 7) }
    var ml by remember { mutableIntStateOf(roundToWaterStep(plants.singleOrNull()?.waterAmountMl ?: 100)) }
    var cuttingNote by remember { mutableStateOf("Abschneidung") }
    var treatment by remember { mutableStateOf("") }
    var buyReminder by remember { mutableStateOf(false) }
    val plant = plants.firstOrNull { it.id == plantId }

    // Waterings cannot lie in the future.
    val maxDay = if (type == EntryType.WATERED) todayEpochDay else todayEpochDay + DAYS_AHEAD
    val effectiveDay = minOf(day, maxDay)
    val effectiveEndDay = maxOf(endDay, effectiveDay)

    ForestDialog(onDismiss = onDismiss, title = "Neuer Eintrag") {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            EntryType.entries.forEach { entry ->
                ChoicePill(entry.label, entry == type, Modifier.weight(entry.pillWeight)) {
                    type = entry
                    if (entry == EntryType.WATERED && day > todayEpochDay) day = todayEpochDay
                    if (entry == EntryType.VACATION && endDay < day) endDay = day
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (type != EntryType.VACATION) {
            if (plants.isEmpty()) {
                Text("Lege zuerst unter „Family“ eine Pflanze an.", color = Sage, fontSize = 14.sp)
                return@ForestDialog
            }
            PlantChooser(plant = plant, onClick = { pickPlant = true })
            Spacer(Modifier.height(12.dp))
        }
        FieldLabel(if (type == EntryType.VACATION) "Von" else "Am")
        DateWheel(
            epochDay = effectiveDay,
            onChange = {
                day = it
                if (endDay < it) endDay = it
            },
            minEpochDay = todayEpochDay - DAYS_BACK,
            maxEpochDay = maxDay,
        )

        when (type) {
            EntryType.WATERED -> {
                Spacer(Modifier.height(10.dp))
                FieldLabel("Menge: $ml ml")
                Slider(
                    value = ml.toFloat(),
                    onValueChange = { ml = roundToWaterStep(it.toInt()) },
                    valueRange = WATER_STEP_ML.toFloat()..MAX_WATER_ML.toFloat(),
                    steps = MAX_WATER_ML / WATER_STEP_ML - 2,
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold),
                )
                Text(
                    "Wird auch als übliche Menge der Pflanze gespeichert.",
                    color = Sage,
                    fontSize = 11.sp,
                )
            }
            EntryType.CUTTING -> {
                Spacer(Modifier.height(10.dp))
                FieldLabel("Aufgabe")
                val careActions = listOf(
                    "Abschneidung",
                    "Beschneidung",
                    "Ableger eintopfen",
                    "Düngen",
                    "Abwischen",
                    "Spritzen",
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    careActions.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowItems.forEach { action ->
                                ChoicePill(action, action == cuttingNote, Modifier.weight(1f)) { cuttingNote = action }
                            }
                        }
                    }
                }
            }
            EntryType.TREATMENT -> {
                Spacer(Modifier.height(10.dp))
                ForestTextField(
                    value = treatment,
                    onValueChange = { treatment = it.take(120) },
                    label = "Behandlung, z. B. Nematoden",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { buyReminder = !buyReminder },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = buyReminder,
                        onCheckedChange = { buyReminder = it },
                        colors = CheckboxDefaults.colors(checkedColor = Gold, checkmarkColor = OnGold),
                    )
                    Text("Kauferinnerung 2 Wochen vorher", color = Cream, fontSize = 14.sp)
                }
            }
            EntryType.VACATION -> {
                Spacer(Modifier.height(10.dp))
                FieldLabel("Bis")
                DateWheel(effectiveEndDay, { endDay = maxOf(it, effectiveDay) }, effectiveDay, todayEpochDay + DAYS_AHEAD)
                val thirsty = plantsThirstyDuring(plants, effectiveEndDay)
                val neighborPlan = remember(plants, effectiveDay, effectiveEndDay) {
                    vacationNeighborPlan(plants, effectiveDay, effectiveEndDay)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (thirsty.isEmpty()) {
                        "Bis dahin muss keine Pflanze gegossen werden."
                    } else {
                        "Vor der Abreise gießen: " + thirsty.joinToString { it.nickname }
                    },
                    color = Sage,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                if (neighborPlan != null) {
                    Spacer(Modifier.height(10.dp))
                    val neighborAccent = Color(0xFF4ECDC4)
                    val visitDates = neighborPlan.visitEpochDays.joinToString(", ") { dateLabel(it) }
                    val sensitiveList = neighborPlan.sensitivePlants.joinToString(", ") {
                        "${it.nickname} (${it.waterAmountMl} ml)"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestSurface, RoundedCornerShape(12.dp))
                            .border(1.dp, neighborAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(11.dp),
                    ) {
                        Text(
                            text = "Sondertermin „Netter Nachbar“",
                            color = neighborAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Für empfindliche Pflanzen wird am $visitDates automatisch „Netter Nachbar“ eingetragen: $sensitiveList.",
                            color = Cream,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        PillButton(
                            text = "Termin übertragen",
                            icon = Icons.Outlined.CalendarMonth,
                            onClick = {
                                val description = buildString {
                                    append("Urlaub: ${dateLabel(effectiveDay)} – ${dateLabel(effectiveEndDay)}\n")
                                    append("Zwischengießen am: $visitDates\n")
                                    append("Empfindliche Pflanzen:\n")
                                    neighborPlan.sensitivePlants.forEach { p ->
                                        append("• ${p.nickname}: ${p.waterAmountMl} ml (alle ${p.waterIntervalDays} Tage)\n")
                                    }
                                }
                                openExternalCalendarEvent(
                                    context = context,
                                    title = NEIGHBOR_CALENDAR_EVENT_TITLE,
                                    description = description.trim(),
                                    epochDay = maxOf(todayEpochDay, effectiveDay - 2L),
                                    onError = { onNotice("Kein externer Kalender auf diesem Gerät gefunden.") },
                                )
                            },
                            filled = false,
                            contentColor = neighborAccent,
                            borderColor = neighborAccent.copy(alpha = 0.7f),
                            height = 34.dp,
                            fontSize = 12.5.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        val ready = when (type) {
            EntryType.VACATION -> true
            EntryType.TREATMENT -> plant != null && treatment.isNotBlank()
            else -> plant != null
        }
        Spacer(Modifier.height(16.dp))
        PillButton(
            text = "Eintragen",
            enabled = ready,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val id = plant?.id
                when (type) {
                    EntryType.VACATION -> onVacation(effectiveDay, effectiveEndDay)
                    EntryType.WATERED -> if (id != null) onWatered(id, effectiveDay, ml)
                    EntryType.CUTTING -> if (id != null) onEntry(id, ReminderKind.CUTTING, cuttingNote, listOf(effectiveDay))
                    EntryType.TREATMENT -> if (id != null) {
                        onEntry(id, ReminderKind.TREATMENT, treatment.trim(), listOf(effectiveDay))
                        if (buyReminder) {
                            onEntry(
                                id,
                                ReminderKind.PURCHASE,
                                "Kaufen: ${treatment.trim()}",
                                listOf(purchaseReminderDay(effectiveDay, todayEpochDay)),
                            )
                        }
                    }
                }
                onDismiss()
            },
        )
    }

    if (pickPlant) {
        PlantGalleryDialog(
            plants = plants,
            selectedId = plantId,
            onDismiss = { pickPlant = false },
            onPick = {
                plantId = it.id
                ml = roundToWaterStep(it.waterAmountMl)
                pickPlant = false
            },
        )
    }
}

/** All plants with small pictures; one tap picks one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantGalleryDialog(
    plants: List<PlantEntity>,
    selectedId: Long?,
    onDismiss: () -> Unit,
    onPick: (PlantEntity) -> Unit,
) {
    ForestDialog(onDismiss = onDismiss, title = "Pflanze wählen") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            plants.forEach { plant ->
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPick(plant) }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PlantAvatar(
                        imageRes = plant.imageRes,
                        size = 56.dp,
                        borderColor = if (plant.id == selectedId) Gold else ForestCardBorder,
                    )
                    Text(
                        plant.nickname,
                        color = if (plant.id == selectedId) GoldBright else Cream,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlantChooser(plant: PlantEntity?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = "Pflanze wählen", onClick = onClick)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (plant != null) {
            PlantAvatar(imageRes = plant.imageRes, size = 42.dp, borderColor = Gold)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = plant?.nickname ?: "Pflanze wählen",
            color = if (plant != null) Cream else GoldBright,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = Gold)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, color = Sage, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
}

@Composable
private fun ChoicePill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    PillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        filled = selected,
        contentColor = if (selected) OnGold else Cream,
        borderColor = if (selected) Gold else ForestCardBorder,
        height = 34.dp,
        horizontalPadding = 2.dp,
        fontSize = 11.sp,
    )
}

/**
 * Edit & explicit Delete dialog for planner entries (Ableger, Behandlung, Besorgung, Urlaub,
 * Netter Nachbar). Prevents accidental one-tap deletion from the Planer list.
 */
@Composable
fun EditPlannerEventDialog(
    event: PlannerEvent,
    todayEpochDay: Long,
    onSave: (newStartEpochDay: Long, newEndEpochDay: Long, newNote: String) -> Unit,
    onDelete: () -> Unit,
    onNotice: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var startDay by remember(event.id) { mutableLongStateOf(event.startEpochDay) }
    var endDay by remember(event.id) { mutableLongStateOf(event.endEpochDay) }
    val initialNote = remember(event.id, event.rawNote, event.title) {
        event.rawNote.ifBlank { event.title.substringAfter(" · ", event.title) }
    }
    var note by remember(event.id) { mutableStateOf(initialNote) }
    val effectiveEndDay = maxOf(endDay, startDay)

    ForestDialog(
        onDismiss = onDismiss,
        title = if (event.isVacation) "Urlaub bearbeiten" else "Eintrag bearbeiten",
    ) {
        if (!event.isVacation) {
            Text(
                text = event.title,
                color = GoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))
            ForestTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = "Bezeichnung / Notiz",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
        }

        FieldLabel(if (event.isVacation) "Von" else "Am")
        DateWheel(
            epochDay = startDay,
            onChange = {
                startDay = it
                if (endDay < it) endDay = it
            },
            minEpochDay = todayEpochDay - DAYS_BACK,
            maxEpochDay = todayEpochDay + DAYS_AHEAD,
        )

        if (event.isVacation) {
            Spacer(Modifier.height(10.dp))
            FieldLabel("Bis")
            DateWheel(
                epochDay = effectiveEndDay,
                onChange = { endDay = maxOf(it, startDay) },
                minEpochDay = startDay,
                maxEpochDay = todayEpochDay + DAYS_AHEAD,
            )
        }

        if (event.isNeighbor) {
            Spacer(Modifier.height(10.dp))
            val neighborAccent = Color(0xFF4ECDC4)
            PillButton(
                text = "Termin übertragen",
                icon = Icons.Outlined.CalendarMonth,
                onClick = {
                    openExternalCalendarEvent(
                        context = context,
                        title = NEIGHBOR_CALENDAR_EVENT_TITLE,
                        description = "${note.ifBlank { event.title }}\nGeplanter Gießtag: ${dateLabel(startDay)}",
                        epochDay = startDay,
                        onError = { onNotice("Kein externer Kalender auf diesem Gerät gefunden.") },
                    )
                },
                filled = false,
                contentColor = neighborAccent,
                borderColor = neighborAccent.copy(alpha = 0.7f),
                height = 36.dp,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                text = "Löschen",
                icon = Icons.Outlined.DeleteOutline,
                onClick = {
                    onDelete()
                    onDismiss()
                },
                filled = false,
                contentColor = Danger,
                borderColor = Danger.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "Speichern",
                enabled = event.isVacation || note.isNotBlank(),
                onClick = {
                    onSave(startDay, effectiveEndDay, note.trim())
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Shown after manually rescheduling a plant's watering to a one-time custom day when other
 * plants sit within ±2 days and can be bundled onto that same watering day.
 */
@Composable
fun NearbyWateringBundleDialog(
    movedPlantName: String,
    targetEpochDay: Long,
    nearbyPlants: List<PlantEntity>,
    onConfirmBundle: (List<Long>) -> Unit,
    onSkip: () -> Unit,
) {
    var selectedIds by remember(nearbyPlants, targetEpochDay) {
        mutableStateOf(nearbyPlants.map { it.id }.toSet())
    }

    ForestDialog(onDismiss = onSkip, title = "Naheliegende mitverschieben?") {
        Text(
            text = "Einmaliger Gießtag am ${shortWateringDateLabel(targetEpochDay)}. Diese Pflanzen liegen innerhalb von ±2 Tagen:",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(10.dp))
        nearbyPlants.forEach { plant ->
            val checked = plant.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        selectedIds = if (checked) selectedIds - plant.id else selectedIds + plant.id
                    }
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { isChecked ->
                        selectedIds = if (isChecked) selectedIds + plant.id else selectedIds - plant.id
                    },
                    colors = CheckboxDefaults.colors(checkedColor = Gold, checkmarkColor = OnGold),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${plant.nickname} · ${plant.waterAmountMl} ml",
                        color = Cream,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Bisher: ${shortWateringDateLabel(plant.nextWateringEpochDay)} · ${plant.room}",
                        color = Sage,
                        fontSize = 12.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                text = "Nur $movedPlantName",
                onClick = onSkip,
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "Mitverschieben",
                enabled = selectedIds.isNotEmpty(),
                onClick = { onConfirmBundle(selectedIds.toList()) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
