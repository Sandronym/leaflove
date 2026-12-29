package com.leaflover.app.ui.screens

import com.leaflover.app.domain.speciesLabel
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WaterDrop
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.ui.components.AddPlantDialog
import com.leaflover.app.ui.components.FloatingRoundButton
import com.leaflover.app.ui.components.FloatingStatus
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.LogoMark
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantAvatar
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.StatusChip
import com.leaflover.app.ui.components.StatusTone
import com.leaflover.app.ui.components.dashedBorder
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim

@Composable
fun FleetScreen(
    plants: List<PlantEntity>,
    todayEpochDay: Long,
    onPlantClick: (Long) -> Unit,
    onWatered: (Long) -> Unit,
    onSnoozeEvening: (Long) -> Unit,
    onRestoreDemo: () -> Unit,
    onAddPlant: (com.leaflover.app.data.NewPlantDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchOpen by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val thirsty = plants.count { it.nextWateringEpochDay <= todayEpochDay }
    val status = buildString {
        append(if (plants.size == 1) "1 Pflanze" else "${plants.size} Pflanzen")
        if (thirsty > 0) append(" · $thirsty durstig")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        ScreenHeader(
            title = "Family",
            modifier = Modifier.statusBarsPadding(),
        )

        Box(Modifier.fillMaxSize().weight(1f)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 34.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (plants.isEmpty()) {
                item(key = "empty") {
                    EmptyFleetCard(
                        onRestoreDemo = onRestoreDemo,
                        onAddPlant = { showAddDialog = true },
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

            item(key = "add") {
                AddPlantDashedCard(onClick = { showAddDialog = true })
            }
        }
        if (plants.isNotEmpty()) {
            FloatingStatus(status, Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
            FloatingRoundButton(
                icon = Icons.Outlined.Search,
                contentDescription = "Pflanzen suchen",
                onClick = { searchOpen = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
        }
    }

    if (searchOpen) {
        PlantSearchDialog(
            plants = plants,
            onDismiss = { searchOpen = false },
            onOpen = {
                searchOpen = false
                onPlantClick(it)
            },
        )
    }

    if (showAddDialog) {
        AddPlantDialog(
            onDismiss = { showAddDialog = false },
            onAdd = onAddPlant,
        )
    }
}

@Composable
private fun PlantSearchDialog(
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
            Text("Keine Pflanze für „${query.trim()}“ gefunden.", color = Sage, fontSize = 14.sp)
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
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlantAvatar(imageRes = plant.imageRes, size = 86.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = plant.nickname,
                    color = Cream,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp,
                )
                Text(
                    text = "${speciesLabel(plant.scientificName, plant.germanName)} · ${plant.room}",
                    color = Sage,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(8.dp))
                StatusChip(
                    text = status.homeLabel,
                    icon = if (status.isThirsty) Icons.Outlined.WaterDrop else Icons.Outlined.CheckCircle,
                    tone = if (status.isThirsty) StatusTone.AMBER else StatusTone.GREEN,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (status.isThirsty) {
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
            } else {
                PillButton(
                    text = "Status prüfen",
                    onClick = onClick,
                    icon = Icons.Outlined.Info,
                    filled = false,
                    contentColor = Sage,
                    borderColor = ForestCardBorder,
                    height = 40.dp,
                    horizontalPadding = 16.dp,
                )
            }
        }
    }
}

@Composable
private fun AddPlantDashedCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .dashedBorder(color = Gold.copy(alpha = 0.45f), radius = 20.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Pflanze hinzufügen",
                color = Gold,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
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
