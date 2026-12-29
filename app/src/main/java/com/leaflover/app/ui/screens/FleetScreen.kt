package com.leaflover.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.LogoMark
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantAvatar
import com.leaflover.app.ui.components.StatusChip
import com.leaflover.app.ui.components.StatusTone
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCard
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import java.time.LocalTime

/**
 * Warm, cozy "Home" view for the user's green family — deliberately softer,
 * warmer, and more personal than the crisp task-oriented Planer screen.
 */
@Composable
fun FleetScreen(
    plants: List<PlantEntity>,
    todayEpochDay: Long,
    onPlantClick: (Long) -> Unit,
    onWatered: (Long) -> Unit,
    onSnoozeEvening: (Long) -> Unit,
    onRestoreDemo: () -> Unit,
    onOpenAddPlant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thirsty = plants.count { it.nextWateringEpochDay <= todayEpochDay }
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..10 -> "Guten Morgen ☀️"
            in 11..16 -> "Schönen Tag 🌿"
            in 17..21 -> "Schönen Abend ✨"
            else -> "Ruhige Nacht 🌙"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to ForestBg,
                    0.35f to ForestBg,
                    1.0f to ForestBg,
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (plants.isNotEmpty()) {
                item(key = "home-welcome") {
                    WarmFamilyBanner(
                        greeting = greeting,
                        plantCount = plants.size,
                        thirstyCount = thirsty,
                    )
                }
            }

            if (plants.isEmpty()) {
                item(key = "empty") {
                    EmptyFleetCard(
                        onRestoreDemo = onRestoreDemo,
                        onAddPlant = onOpenAddPlant,
                    )
                }
            } else {
                items(plants, key = { it.id }) { plant ->
                    FleetPlantCard(
                        plant = plant,
                        todayEpochDay = todayEpochDay,
                        onClick = { onPlantClick(plant.id) },
                        onWatered = { onWatered(plant.id) },
                        onSnoozeEvening = { onSnoozeEvening(plant.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WarmFamilyBanner(
    greeting: String,
    plantCount: Int,
    thirstyCount: Int,
) {
    val shape = RoundedCornerShape(24.dp)
    val warmSummary = when {
        thirstyCount == 0 -> "Alle $plantCount Lieblinge fühlen sich wohl und sind versorgt."
        thirstyCount == 1 -> "1 Pflanze aus deiner grünen Runde freut sich heute über Wasser."
        else -> "$thirstyCount von $plantCount Pflanzen freuen sich heute über frisches Wasser."
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        ChipAmberBg.copy(alpha = 0.55f),
                        ForestSurface,
                        ChipGreenBg.copy(alpha = 0.55f),
                    ),
                ),
            )
            .border(1.dp, Gold.copy(alpha = 0.35f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    color = GoldBright,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = warmSummary,
                    color = Cream.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Gold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (thirstyCount == 0) Icons.Outlined.WbSunny else Icons.Outlined.Spa,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun PlantSearchDialog(
    plants: List<PlantEntity>,
    onDismiss: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val found = remember(plants, query) {
        val q = query.trim()
        plants.filter {
            q.isEmpty() ||
                it.nickname.contains(q, ignoreCase = true) ||
                speciesLabel(it.scientificName, it.germanName).contains(q, ignoreCase = true) ||
                it.room.contains(q, ignoreCase = true)
        }
    }
    ForestDialog(onDismiss = onDismiss, title = "Pflanze suchen") {
        ForestTextField(
            value = query,
            onValueChange = { query = it },
            label = "Name, Art oder Raum",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        if (found.isEmpty()) {
            Text(
                text = if (plants.isEmpty()) "Noch keine Pflanzen vorhanden." else "Keine Pflanze für „${query.trim()}“ gefunden.",
                color = Sage,
                fontSize = 14.sp,
            )
        }
        found.forEach { plant ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpen(plant.id) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlantAvatar(imageRes = plant.imageRes, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(plant.nickname, color = Cream, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${speciesLabel(plant.scientificName, plant.germanName)} · ${plant.room}",
                        color = Sage,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun FleetPlantCard(
    plant: PlantEntity,
    todayEpochDay: Long,
    onClick: () -> Unit,
    onWatered: () -> Unit,
    onSnoozeEvening: () -> Unit,
) {
    val status = plantStatusInfo(
        nextWateringEpochDay = plant.nextWateringEpochDay,
        todayEpochDay = todayEpochDay,
        waterAmountMl = plant.waterAmountMl,
    )
    val warmMoodLabel = when {
        status.daysUntilWatering < 0 -> "Durstig · Heute ${plant.waterAmountMl} ml"
        status.daysUntilWatering == 0L -> "Freut sich über Wasser · ${plant.waterAmountMl} ml"
        status.daysUntilWatering == 1L -> "Zufrieden · Morgen wieder dran"
        else -> "Fühlt sich wohl · Noch ${status.daysUntilWatering} Tage"
    }
    val shape = RoundedCornerShape(26.dp)
    val cardBorder = if (status.isThirsty) Gold.copy(alpha = 0.55f) else ForestCardBorder

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        ForestCard,
                        if (status.isThirsty) ChipAmberBg.copy(alpha = 0.35f) else ForestSurface,
                    ),
                ),
                shape,
            )
            .border(1.dp, cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlantAvatar(
                imageRes = plant.imageRes,
                size = 88.dp,
                borderColor = if (status.isThirsty) Gold else Gold.copy(alpha = 0.38f),
                borderWidth = 2.dp,
            )
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = plant.nickname,
                    color = Cream,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = speciesLabel(plant.scientificName, plant.germanName),
                    color = GoldBright.copy(alpha = 0.9f),
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = null,
                        tint = SageDim,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = plant.room,
                        color = Sage,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(9.dp))
                StatusChip(
                    text = warmMoodLabel,
                    icon = if (status.isThirsty) Icons.Outlined.WaterDrop else Icons.Outlined.WbSunny,
                    tone = if (status.isThirsty) StatusTone.AMBER else StatusTone.GREEN,
                )
            }
        }
        if (status.isThirsty) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = "Gegossen",
                    onClick = onWatered,
                    icon = Icons.Outlined.WaterDrop,
                    height = 40.dp,
                    horizontalPadding = 16.dp,
                )
                Spacer(Modifier.width(10.dp))
                PillButton(
                    text = "18:00",
                    onClick = onSnoozeEvening,
                    icon = Icons.Outlined.AccessTime,
                    filled = false,
                    contentColor = GoldBright,
                    borderColor = Gold.copy(alpha = 0.65f),
                    height = 40.dp,
                    horizontalPadding = 16.dp,
                )
            }
        }
    }
}

@Composable
private fun EmptyFleetCard(
    onRestoreDemo: () -> Unit,
    onAddPlant: () -> Unit,
) {
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = ForestSurface,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LogoMark(Modifier.size(72.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Deine Family ist noch leer",
                color = Cream,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Lege deine erste Pflanze an oder lade die Demo-Pflanzen mit Brian, Luna und Freddy.",
                color = Sage,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            PillButton(
                text = "Demo-Daten laden",
                onClick = onRestoreDemo,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            PillButton(
                text = "Eigene Pflanze hinzufügen",
                onClick = onAddPlant,
                modifier = Modifier.fillMaxWidth(),
                filled = false,
                contentColor = Gold,
                borderColor = Gold.copy(alpha = 0.65f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Alle Daten bleiben lokal auf diesem Gerät.",
                color = SageDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
