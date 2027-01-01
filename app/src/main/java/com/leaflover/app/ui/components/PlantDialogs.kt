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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WaterDrop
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.leaflover.app.data.NewPlantDraft
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.UPCOMING_HORIZON_DAYS
import com.leaflover.app.domain.UpcomingScheduleItem
import com.leaflover.app.domain.VacationItem
import com.leaflover.app.domain.WateringCandidate
import com.leaflover.app.domain.shortWateringDateLabel
import com.leaflover.app.domain.upcomingScheduleEntries
import com.leaflover.app.domain.vacationPlan
import com.leaflover.app.ui.screens.PLANNER_CARD_CORNER_RADIUS_DP
import com.leaflover.app.ui.screens.WateringDaysPickerBar
import com.leaflover.app.ui.screens.drawCrescentLeftAccentBar
import com.leaflover.app.ui.screens.plannerCategoryStyle
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipGreenText
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestCard
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass

@Composable
fun RemindersDialog(
    events: List<PlannerEvent>,
    plants: List<PlantEntity>,
    vacations: List<VacationEntity>,
    preferredWateringDays: Set<Int>,
    todayEpochDay: Long,
    onSelectWateringDays: (Set<Int>) -> Unit,
    onJumpToDay: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val entries = remember(plants, events, vacations, preferredWateringDays, todayEpochDay) {
        upcomingScheduleEntries(
            plants = plants,
            events = events,
            vacations = vacations,
            preferredWateringDays = preferredWateringDays,
            todayEpochDay = todayEpochDay,
            daysAhead = UPCOMING_HORIZON_DAYS,
        )
    }
    var expandedKey by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .leafGlass(
                        shape = RoundedCornerShape(24.dp),
                        intensity = GlassIntensity.SUBTLE,
                        borderWidth = 1.dp,
                        topRimGlow = true,
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "Kommende Termine",
                    color = Cream,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 25.sp,
                )
                Spacer(Modifier.height(10.dp))
                WateringDaysPickerBar(
                    preferredWateringDays = preferredWateringDays,
                    onSelectWateringDays = onSelectWateringDays,
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = ForestDivider)
                Spacer(Modifier.height(8.dp))

                if (entries.isEmpty()) {
                    Text(
                        text = "Keine kommenden Termine im nächsten Jahr.",
                        color = Sage,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        items(entries, key = { it.key }) { item ->
                            UpcomingTermRow(
                                item = item,
                                todayEpochDay = todayEpochDay,
                                expanded = expandedKey == item.key,
                                onToggle = {
                                    expandedKey = if (expandedKey == item.key) null else item.key
                                },
                                onJump = {
                                    onDismiss()
                                    onJumpToDay(item.epochDay)
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                PillButton(
                    text = "Schließen",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    height = 40.dp,
                )
            }
        }
    }
}

@Composable
private fun UpcomingTermRow(
    item: UpcomingScheduleItem,
    todayEpochDay: Long,
    expanded: Boolean,
    onToggle: () -> Unit,
    onJump: () -> Unit,
) {
    val style = remember(item.kind) { plannerCategoryStyle(item.kind) }
    val shape = RoundedCornerShape(PLANNER_CARD_CORNER_RADIUS_DP.dp)
    val dateText = remember(item.epochDay, item.isOverdue, item.event, todayEpochDay) {
        val ev = item.event
        when {
            ev != null && ev.isVacation -> "${dateLabel(ev.startEpochDay)} – ${dateLabel(ev.endEpochDay)}"
            item.isOverdue -> "Überfällig"
            item.epochDay == todayEpochDay -> "Heute"
            item.epochDay == todayEpochDay + 1L -> "Morgen"
            else -> shortWateringDateLabel(item.epochDay)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .drawBehind {
                drawCrescentLeftAccentBar(color = style.accent)
            }
            .border(
                width = 1.dp,
                color = if (expanded) style.accent.copy(alpha = 0.72f) else style.accent.copy(alpha = 0.30f),
                shape = shape,
            )
            .clickable(onClick = onToggle)
            .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = Cream,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = style.badgeLabel,
                        color = style.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (item.detail.isNotBlank()) {
                        Text(
                            text = "· ${item.detail}",
                            color = SageDim,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = dateText,
                color = if (item.isOverdue || item.epochDay == todayEpochDay) GoldBright else Sage,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            PillButton(
                text = "Zum Termin springen",
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                onClick = onJump,
                height = 32.dp,
                horizontalPadding = 12.dp,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth(),
            )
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
