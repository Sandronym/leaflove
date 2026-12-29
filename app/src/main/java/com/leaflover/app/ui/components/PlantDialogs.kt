package com.leaflover.app.ui.components

import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.plantImageFor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.NewPlantDraft
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.domain.PLANNER_VACATION
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.UPCOMING_DAYS
import com.leaflover.app.domain.VacationItem
import com.leaflover.app.domain.WateringCandidate
import com.leaflover.app.domain.splitUpcoming
import com.leaflover.app.domain.vacationPlan
import com.leaflover.app.ui.formatReminderTime
import java.time.Instant
import java.time.ZoneId
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.ChipGreenText
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestCard
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage

private data class ScheduleRow(
    val sortDay: Long,
    val title: String,
    val subtitle: String,
    val highlight: Boolean,
    val isWater: Boolean,
    val event: PlannerEvent? = null,
)

@Composable
fun RemindersDialog(
    reminders: List<ReminderEntity>,
    events: List<PlannerEvent>,
    plants: List<PlantEntity>,
    todayEpochDay: Long,
    onDeleteEvent: (PlannerEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val plantsById = remember(plants) { plants.associateBy { it.id } }
    val (upcomingRows, longTermRows) = remember(reminders, events, plantsById, todayEpochDay) {
        val zone = ZoneId.systemDefault()
        val (upcomingEvents, longTermEvents) = splitUpcoming(events, todayEpochDay)
        val waterRows = reminders
            .filter { it.kind == ReminderKind.WATER && it.plantId in plantsById }
            .map { reminder ->
                val plant = plantsById.getValue(reminder.plantId)
                val day = Instant.ofEpochMilli(reminder.dueAtEpochMs).atZone(zone).toLocalDate().toEpochDay()
                ScheduleRow(
                    sortDay = day,
                    title = "${plant.nickname} · ${plant.waterAmountMl} ml",
                    subtitle = formatReminderTime(reminder.dueAtEpochMs),
                    highlight = reminder.enabled,
                    isWater = true,
                )
            }
        val (upcomingWater, longTermWater) = waterRows.partition { it.sortDay <= todayEpochDay + UPCOMING_DAYS }
        fun eventRow(event: PlannerEvent): ScheduleRow {
            val overdue = event.endEpochDay < todayEpochDay
            val subtitle = when {
                event.isVacation -> "${dateLabel(event.startEpochDay)} – ${dateLabel(event.endEpochDay)}"
                overdue -> "Überfällig seit ${dateLabel(event.startEpochDay)}"
                event.startEpochDay == todayEpochDay -> "Heute"
                else -> dateLabel(event.startEpochDay)
            }
            return ScheduleRow(
                sortDay = event.startEpochDay,
                title = event.title,
                subtitle = subtitle,
                highlight = overdue || event.startEpochDay == todayEpochDay,
                isWater = false,
                event = event,
            )
        }
        val up = (upcomingWater + upcomingEvents.map(::eventRow)).sortedBy { it.sortDay }
        val later = (longTermWater + longTermEvents.map(::eventRow)).sortedBy { it.sortDay }
        up to later
    }

    ForestDialog(onDismiss = onDismiss, title = "Nächste Gießungen & Termine") {
        if (upcomingRows.isEmpty() && longTermRows.isEmpty()) {
            Text("Keine Erinnerungen vorhanden.", color = Sage, fontSize = 14.sp)
        } else {
            if (upcomingRows.isNotEmpty()) {
                SectionLabel("Kommende (bis 14 Tage)")
                Spacer(Modifier.height(4.dp))
                ScheduleSection(upcomingRows, onDeleteEvent)
            }
            if (longTermRows.isNotEmpty()) {
                if (upcomingRows.isNotEmpty()) Spacer(Modifier.height(14.dp))
                SectionLabel("Langzeit")
                Spacer(Modifier.height(4.dp))
                ScheduleSection(longTermRows, onDeleteEvent)
            }
        }
        Spacer(Modifier.height(16.dp))
        PillButton(text = "Schließen", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ScheduleSection(
    rows: List<ScheduleRow>,
    onDeleteEvent: (PlannerEvent) -> Unit,
) {
    rows.forEachIndexed { index, row ->
        val event = row.event
        val icon = when {
            row.isWater -> Icons.Outlined.WaterDrop
            event?.kind == PLANNER_VACATION -> Icons.Outlined.WbSunny
            event?.kind == ReminderKind.PURCHASE -> Icons.Outlined.ShoppingCart
            event?.kind == ReminderKind.TREATMENT -> StethoscopeIcon
            event?.kind == ReminderKind.CUTTING -> Icons.Outlined.ContentCut
            else -> Icons.Outlined.LocalFlorist
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (row.isWater) ChipAmberBg else ChipGreenBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (row.isWater) Gold else ChipGreenText,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    row.title,
                    color = Cream,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    row.subtitle,
                    color = if (row.highlight) Gold else Sage,
                    fontSize = 13.sp,
                )
            }
            if (event != null) {
                CircleIconButton(
                    icon = if (event.isVacation) Icons.Outlined.Close else Icons.Outlined.CheckCircle,
                    onClick = { onDeleteEvent(event) },
                    contentDescription = if (event.isVacation) "Urlaub entfernen" else "Erledigt",
                    size = 34.dp,
                    iconSize = 17.dp,
                )
            }
        }
        if (index != rows.lastIndex) {
            HorizontalDivider(color = ForestDivider)
        }
    }
}

@Composable
fun VacationCheckDialog(
    plants: List<PlantEntity>,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
) {
    val items: List<VacationItem> = remember(plants, todayEpochDay) {
        vacationPlan(
            candidates = plants.map {
                WateringCandidate(
                    id = it.id,
                    nickname = it.nickname,
                    room = it.room,
                    nextWateringEpochDay = it.nextWateringEpochDay,
                    intervalDays = it.waterIntervalDays,
                    waterAmountMl = it.waterAmountMl,
                )
            },
            todayEpochDay = todayEpochDay,
            tripDays = 7,
        )
    }
    ForestDialog(onDismiss = onDismiss, title = "Urlaubs-Check: 1 Woche weg?") {
        Text(
            text = "Diese Pflanzen brauchen innerhalb der nächsten 7 Tage Wasser:",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, null, tint = ChipGreenText, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Alle Pflanzen sind in den nächsten 7 Tagen versorgt.", color = Cream, fontSize = 15.sp)
            }
        } else {
            items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ChipAmberBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.WaterDrop,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.nickname,
                            color = Cream,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            vacationDueLabel(item.dueInDays),
                            color = GoldBright,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        Text(
                            "${item.room} · ${item.waterAmountMl} ml alle ${item.intervalDays} Tage",
                            color = Sage,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ForestCard)
                .border(1.dp, ForestCardBorder, RoundedCornerShape(16.dp))
                .padding(14.dp),
        ) {
            Text("Reise-Tipp", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Stelle die Pflanzen vor der Abreise etwas kühler und ohne direkte Mittagssonne. So verdunstet weniger Wasser. Pflanzen mit sehr kurzem Intervall lieber vorher gründlich gießen.",
                color = Sage,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
        Spacer(Modifier.height(16.dp))
        PillButton(text = "Alles klar", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

private fun vacationDueLabel(dueInDays: Long): String = when {
    dueInDays < 0 -> "Überfällig – jetzt gießen"
    dueInDays == 0L -> "Heute fällig – jetzt gießen"
    dueInDays == 1L -> "Morgen fällig – vor der Abreise gießen"
    else -> "In $dueInDays Tagen fällig – vor der Abreise gießen"
}

val PLANT_IMAGES = listOf(
    "plant_brian" to "Monstera",
    "plant_luna" to "Calathea",
    "plant_freddy" to "Efeutute",
    "plant_generic" to "Andere",
)

@Composable
fun AddPlantDialog(
    onDismiss: () -> Unit,
    onAdd: (NewPlantDraft) -> Unit,
) {
    var nickname by remember { mutableStateOf("") }
    var species by remember { mutableStateOf<PlantSpecies?>(null) }
    var room by remember { mutableStateOf("Wohnzimmer") }
    var potType by remember { mutableStateOf("Terrakotta") }
    var waterAmount by remember { mutableStateOf("100") }
    var intervalDays by remember { mutableStateOf("7") }
    var toxic by remember { mutableStateOf(false) }
    var imageRes by remember { mutableStateOf("plant_generic") }

    val amountValue = waterAmount.toIntOrNull() ?: 0
    val intervalValue = intervalDays.toIntOrNull() ?: 0
    val canAdd = nickname.isNotBlank() && species != null &&
        amountValue > 0 && intervalValue > 0

    ForestDialog(onDismiss = onDismiss, title = "Pflanze hinzufügen") {
        Text(
            text = "Suche die Art und tippe auf den passenden Treffer.",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(12.dp))
        ForestTextField(
            value = nickname,
            onValueChange = { nickname = it },
            label = "Name",
            placeholder = "z. B. Pia",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        SpeciesPicker(
            selected = species,
            onSelect = {
                species = it
                if (it != null) imageRes = plantImageFor(it.scientificName)
            },
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ForestTextField(
                value = room,
                onValueChange = { room = it },
                label = "Raum",
                modifier = Modifier.weight(1f),
            )
            ForestTextField(
                value = potType,
                onValueChange = { potType = it },
                label = "Topf",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ForestTextField(
                value = waterAmount,
                onValueChange = { value -> waterAmount = value.filter { it.isDigit() }.take(4) },
                label = "Wasser (ml)",
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number,
            )
            ForestTextField(
                value = intervalDays,
                onValueChange = { value -> intervalDays = value.filter { it.isDigit() }.take(3) },
                label = "Alle (Tage)",
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text("Bild wählen", color = Sage, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PLANT_IMAGES.forEach { (key, label) ->
                val selected = key == imageRes
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { imageRes = key }
                        .padding(2.dp),
                ) {
                    PlantAvatar(
                        imageRes = key,
                        size = 56.dp,
                        borderColor = if (selected) Gold else ForestCardBorder,
                        borderWidth = 2.dp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        color = if (selected) Gold else Sage,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Giftig für Haustiere",
                color = Cream,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            GoldSwitch(checked = toxic, onCheckedChange = { toxic = it })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                text = "Abbrechen",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
            )
            PillButton(
                text = "Hinzufügen",
                onClick = {
                    onAdd(
                        NewPlantDraft(
                            nickname = nickname.trim(),
                            scientificName = species?.scientificName.orEmpty(),
                            germanName = species?.germanName,
                            room = room.trim().ifEmpty { "Wohnzimmer" },
                            waterAmountMl = amountValue,
                            waterIntervalDays = intervalValue,
                            potType = potType.trim().ifEmpty { "Terrakotta" },
                            toxicToPets = toxic,
                            imageRes = imageRes,
                        ),
                    )
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
                enabled = canAdd,
            )
        }
    }
}
