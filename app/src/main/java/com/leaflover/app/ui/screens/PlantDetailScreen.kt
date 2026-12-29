package com.leaflover.app.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.LineageCodec
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.domain.shortWateringDateLabel
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.FloatingRoundButton
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.LocalOpenHausmeister
import com.leaflover.app.ui.components.LocalOpenSettings
import com.leaflover.app.ui.components.LocalShowHausmeister
import com.leaflover.app.ui.components.PlantAvatar
import com.leaflover.app.ui.components.WateringCanIcon
import com.leaflover.app.ui.components.rememberPlantPainter
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantDetailScreen(
    plant: PlantEntity,
    allPlants: List<PlantEntity>,
    todayEpochDay: Long,
    preferredWateringDays: Set<Int>,
    onBack: () -> Unit,
    onOpenPlant: (Long) -> Unit,
    onOpenChat: () -> Unit,
    onOpenWaterPicker: (PlantEntity, Rect) -> Unit,
    onNotice: (String) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var careExpanded by rememberSaveable(plant.id) { mutableStateOf(false) }
    var waterButtonBounds by remember { mutableStateOf(Rect.Zero) }
    val hasPreferredDays = preferredWateringDays.isNotEmpty()

    val shareLineage: () -> Unit = {
        val shareText = LineageCodec.encodeShareText(plant, allPlants)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "LeafLover Stammbaum: ${plant.nickname}")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Stammbaum teilen"))
        }.onFailure {
            onNotice("Teilen ist auf diesem Gerät nicht verfügbar.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 186.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
            ) {
                Image(
                    painter = rememberPlantPainter(plant.heroImageRes),
                    contentDescription = plant.nickname,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = plant.nickname,
                        color = Cream,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 36.sp,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(10.dp))
                    CircleIconButton(
                        icon = Icons.Outlined.Edit,
                        onClick = onEdit,
                        contentDescription = "${plant.nickname} bearbeiten",
                        size = 38.dp,
                        iconSize = 18.dp,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${speciesLabel(plant.scientificName, plant.germanName)} · ${plant.room}",
                    modifier = Modifier.clickable(onClick = onEdit),
                    color = Gold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxLines = 2,
                ) {
                    DetailFactChip(Icons.Outlined.WaterDrop, "${plant.waterAmountMl} ml")
                    DetailFactChip(
                        Icons.Outlined.CalendarMonth,
                        WateringSchedule.intervalChipLabel(plant.waterIntervalDays, hasPreferredDays),
                    )
                    DetailFactChip(
                        Icons.Outlined.LocalFlorist,
                        listOfNotNull(plant.potType, plant.potSizeCm?.let { "$it cm" }).joinToString(" · "),
                    )
                    leafLabel(plant)?.let { DetailFactChip(Icons.Outlined.Spa, it) }
                    DetailFactChip(
                        Icons.Outlined.Pets,
                        if (plant.toxicToPets) "giftig (Tiere)" else "tierfreundlich",
                    )
                }
                Spacer(Modifier.height(16.dp))
                CareDetailsCard(
                    plant = plant,
                    hasPreferredDays = hasPreferredDays,
                    expanded = careExpanded,
                    onToggle = { careExpanded = !careExpanded },
                )
                Spacer(Modifier.height(14.dp))
                LineageCard(
                    plant = plant,
                    allPlants = allPlants,
                    onOpenPlant = onOpenPlant,
                    onShare = shareLineage,
                )
            }
        }

        // Pinned top bar: Back, Hausmeister & Settings stay put while scrolling down.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                onClick = onBack,
                contentDescription = "Zurück",
                backgroundColor = ForestBg.copy(alpha = 0.78f),
                borderColor = ForestCardBorder.copy(alpha = 0.5f),
            )
            Spacer(Modifier.weight(1f))
            if (LocalShowHausmeister.current) {
                CircleIconButton(
                    icon = Icons.Outlined.Handyman,
                    onClick = LocalOpenHausmeister.current,
                    contentDescription = "Hausmeister",
                    backgroundColor = ForestBg.copy(alpha = 0.78f),
                    borderColor = ForestCardBorder.copy(alpha = 0.5f),
                )
                Spacer(Modifier.width(8.dp))
            }
            CircleIconButton(
                icon = Icons.Outlined.Settings,
                onClick = LocalOpenSettings.current,
                contentDescription = "Einstellungen",
                backgroundColor = ForestBg.copy(alpha = 0.78f),
                borderColor = ForestCardBorder.copy(alpha = 0.5f),
            )
        }

        // Slim centered bottom bar: "Nächste Gießung:" + "Di. 22. Jän.".
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ForestHeader)
                .drawBehind {
                    drawLine(
                        color = ForestDivider,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Nächste Gießung:",
                color = Sage,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = shortWateringDateLabel(plant.nextWateringEpochDay),
                color = Cream,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
        }

        // Bottom-right floating action stack:
        // Top = Water Drop button (gold filled), Bottom = Chat button directly underneath in the Lupe look.
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 62.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FloatingRoundButton(
                icon = WateringCanIcon,
                contentDescription = "${plant.nickname} gießen",
                onClick = { onOpenWaterPicker(plant, waterButtonBounds) },
                filled = true,
                modifier = Modifier.onGloballyPositioned { coords -> waterButtonBounds = coords.boundsInRoot() },
            )
            FloatingRoundButton(
                icon = Icons.Outlined.ChatBubbleOutline,
                contentDescription = "Mit ${plant.nickname} chatten",
                onClick = onOpenChat,
                filled = false,
            )
        }
    }
}

private fun leafLabel(plant: PlantEntity): String? = listOfNotNull(
    plant.leafCount?.let { if (it == 1) "1 Blatt" else "$it Bl." },
    plant.leafSizeCm?.let { "$it cm" },
).joinToString(" · ").ifEmpty { null }

@Composable
private fun DetailFactChip(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ForestSurface)
            .border(1.dp, ForestCardBorder, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            color = Cream,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class LineageNode(
    val name: String,
    val subtitle: String,
    val imageRes: String,
    val isCurrent: Boolean,
    val linkedPlantId: Long? = null,
)

@Composable
private fun LineageCard(
    plant: PlantEntity,
    allPlants: List<PlantEntity>,
    onOpenPlant: (Long) -> Unit,
    onShare: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val nodes = remember(plant, allPlants) {
        buildList {
            plant.parentName?.takeIf { it.isNotBlank() }?.let { pName ->
                val parentEntity = allPlants.firstOrNull { it.nickname.equals(pName, ignoreCase = true) }
                add(
                    LineageNode(
                        name = parentEntity?.nickname ?: pName,
                        subtitle = "Mutterpflanze · ${plant.parentYear ?: parentEntity?.ownYear ?: "—"}",
                        imageRes = parentEntity?.imageRes ?: plant.imageRes,
                        isCurrent = false,
                        linkedPlantId = parentEntity?.id,
                    ),
                )
            }
            add(
                LineageNode(
                    name = plant.nickname,
                    subtitle = "Diese Pflanze · ${plant.ownYear}",
                    imageRes = plant.imageRes,
                    isCurrent = true,
                ),
            )
            val children = LineageCodec.childrenOf(plant, allPlants)
            children.forEach { child ->
                add(
                    LineageNode(
                        name = child.name,
                        subtitle = "Ableger · ${child.year ?: "—"}",
                        imageRes = child.imageRes ?: plant.imageRes,
                        isCurrent = false,
                        linkedPlantId = child.plantId,
                    ),
                )
            }
        }
    }

    ForestCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Ableger-Stammbaum",
                color = Cream,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            // Subtle 3-dot menu hiding the Share action cleanly.
            Box {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { menuExpanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Stammbaum-Optionen",
                        tint = SageDim,
                        modifier = Modifier.size(19.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = ForestSurfaceHigh,
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Stammbaum teilen",
                                color = Cream,
                                fontSize = 14.sp,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                tint = Gold,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        nodes.forEachIndexed { index, node ->
            val rowModifier = if (node.linkedPlantId != null && !node.isCurrent) {
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenPlant(node.linkedPlantId) }
            } else {
                Modifier.fillMaxWidth()
            }
            Row(modifier = rowModifier) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(54.dp),
                ) {
                    PlantAvatar(
                        imageRes = node.imageRes,
                        size = 52.dp,
                        borderColor = if (node.isCurrent) Gold else null,
                        borderWidth = 2.dp,
                    )
                    if (index != nodes.lastIndex) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .height(26.dp)
                                .background(Gold.copy(alpha = 0.45f)),
                        )
                    } else {
                        Spacer(Modifier.height(4.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 4.dp, bottom = 6.dp),
                ) {
                    Text(
                        text = node.name,
                        color = Cream,
                        fontSize = 17.sp,
                        fontWeight = if (node.isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    )
                    Text(
                        text = node.subtitle,
                        color = Sage,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CareDetailsCard(
    plant: PlantEntity,
    hasPreferredDays: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onToggle,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(ChipGreenBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Spa,
                    contentDescription = null,
                    tint = Gold,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Substrat & Pflege",
                    color = Cream,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${plant.substrate} · ${plant.light} · Düngen alle ${plant.fertilizeDays} Tage",
                    color = Sage,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Details schließen" else "Details öffnen",
                tint = Gold,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HorizontalDivider(color = ForestDivider)
                DetailInfoRow("Substrat", plant.substrate)
                DetailInfoRow("Licht", plant.light)
                DetailInfoRow("Düngung", "alle ${plant.fertilizeDays} Tage")
                DetailInfoRow(
                    "Gießen",
                    "${plant.waterAmountMl} ml ${WateringSchedule.intervalFullLabel(plant.waterIntervalDays, hasPreferredDays)}",
                )
                DetailInfoRow("Topf", listOfNotNull(plant.potType, plant.potSizeCm?.let { "$it cm" }).joinToString(" · "))
                leafLabel(plant)?.let { DetailInfoRow("Blätter", it) }
                DetailInfoRow(
                    "Haustiere",
                    if (plant.toxicToPets) "giftig – außer Reichweite stellen" else "ungefährlich",
                )
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = SageDim,
            fontSize = 13.sp,
            modifier = Modifier.width(82.dp),
        )
        Text(
            text = value,
            color = Cream,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
