package com.leaflover.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.PLANT_PERSONAS
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.personaForPlant
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.ui.components.FAMILY_POLAROID_ITEM_SPACING_DP
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.LogoMark
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantPolaroid
import com.leaflover.app.ui.components.PlantPolaroidGlassCard
import com.leaflover.app.ui.components.PolaroidVisualConfig
import com.leaflover.app.ui.components.SeamlessVerticalWoodBackboard
import com.leaflover.app.ui.components.WoodBackboardId
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass
import kotlin.math.roundToInt

/**
 * Warm, cozy "Home" view for the user's green family — Polaroid portraits pinned with
 * procedural tangential washi/masking tape over semi-transparent frosted botanical glass cards
 * and a vertically scrolling wooden backboard.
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
    personas: List<PlantPersona> = PLANT_PERSONAS,
    woodBackboard: WoodBackboardId = WoodBackboardId.RUSTIC_HEARTH,
    polaroidVisual: PolaroidVisualConfig = PolaroidVisualConfig.Default,
    polaroidVisualLocked: Boolean = true,
    onUpdatePolaroidVisual: (PolaroidVisualConfig) -> Unit = {},
    onLockPolaroidVisual: () -> Unit = {},
) {
    val activePersonas = remember(personas) { personas.ifEmpty { PLANT_PERSONAS } }
    val listState = rememberLazyListState()
    // Plain non-state map updated inside draw phase for 1:1 pixel-exact scrolling with zero recompositions.
    val measuredItemSteps = remember { HashMap<Int, Int>() }
    var showVisualTuner by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        // Vertical ("Stehend") seamless wooden backboard scrolling in 1:1 lockstep behind the plants.
        SeamlessVerticalWoodBackboard(
            woodId = woodBackboard,
            scrollYPxProvider = {
                val info = listState.layoutInfo
                val spacing = info.mainAxisItemSpacing
                info.visibleItemsInfo.forEach { item ->
                    measuredItemSteps[item.index] = item.size + spacing
                }
                val firstIdx = listState.firstVisibleItemIndex
                val fallbackStep = info.visibleItemsInfo.firstOrNull()?.let { it.size + spacing } ?: 0
                var total = listState.firstVisibleItemScrollOffset.toFloat()
                for (i in 0 until firstIdx) {
                    total += (measuredItemSteps[i] ?: fallbackStep).toFloat()
                }
                total
            },
            modifier = Modifier.fillMaxSize(),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(FAMILY_POLAROID_ITEM_SPACING_DP.dp),
        ) {
            if (plants.isEmpty()) {
                item(key = "empty") {
                    EmptyFleetCard(
                        onRestoreDemo = onRestoreDemo,
                        onAddPlant = onOpenAddPlant,
                    )
                }
            } else {
                itemsIndexed(plants, key = { _, plant -> plant.id }) { index, plant ->
                    val persona = remember(plant.id, plant.personaKey, plant.nickname, activePersonas) {
                        personaForPlant(plant, activePersonas)
                    }
                    PlantPolaroidGlassCard(
                        plant = plant,
                        persona = persona,
                        todayEpochDay = todayEpochDay,
                        slotIndex = index.toLong(),
                        onClick = { onPlantClick(plant.id) },
                        onWatered = { onWatered(plant.id) },
                        onSnoozeEvening = { onSnoozeEvening(plant.id) },
                    )
                }
            }
        }

        // Temporary live tuner on Family page (disappears permanently once frozen!).
        if (!polaroidVisualLocked) {
            if (!showVisualTuner) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 22.dp)
                        .shadow(5.dp, RoundedCornerShape(50))
                        .leafGlass(
                            shape = RoundedCornerShape(50),
                            intensity = GlassIntensity.PILL,
                            accentOverride = Gold,
                            borderWidth = 1.dp,
                            topRimGlow = false,
                        )
                        .clickable { showVisualTuner = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Polaroid- & Sticker-Regler",
                        tint = Gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Optik",
                        color = Cream,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            AnimatedVisibility(
                visible = showVisualTuner,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                FamilyPolaroidTunerPanel(
                    config = polaroidVisual,
                    onChange = onUpdatePolaroidVisual,
                    onFreeze = {
                        showVisualTuner = false
                        onLockPolaroidVisual()
                    },
                    onClose = { showVisualTuner = false },
                )
            }
        }
    }
}

@Composable
private fun FamilyPolaroidTunerPanel(
    config: PolaroidVisualConfig,
    onChange: (PolaroidVisualConfig) -> Unit,
    onFreeze: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(20.dp))
            .leafGlass(
                shape = RoundedCornerShape(20.dp),
                intensity = GlassIntensity.SUBTLE,
                accentOverride = Gold,
                borderWidth = 1.dp,
                topRimGlow = true,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Polaroid-, Sticker- & Info-Regler",
                color = GoldBright,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Regler schließen",
                tint = Sage,
                modifier = Modifier
                    .size(22.dp)
                    .clickable(onClick = onClose),
            )
        }
        Spacer(Modifier.height(4.dp))
        CompactVisualSlider(
            label = "Sticker-Länge",
            valueLabel = "${(config.tapeLengthScale * 100).roundToInt()}%",
            value = config.tapeLengthScale,
            range = PolaroidVisualConfig.MIN_TAPE_SCALE..PolaroidVisualConfig.MAX_TAPE_SCALE,
            onValueChange = { onChange(config.copy(tapeLengthScale = it)) },
        )
        CompactVisualSlider(
            label = "Sticker-Breite",
            valueLabel = "${(config.tapeWidthScale * 100).roundToInt()}%",
            value = config.tapeWidthScale,
            range = PolaroidVisualConfig.MIN_TAPE_SCALE..PolaroidVisualConfig.MAX_TAPE_SCALE,
            onValueChange = { onChange(config.copy(tapeWidthScale = it)) },
        )
        CompactVisualSlider(
            label = "Sticker-Winkel",
            valueLabel = "±${config.tapeAngleVariationDeg.roundToInt()}°",
            value = config.tapeAngleVariationDeg,
            range = 0f..PolaroidVisualConfig.MAX_ANGLE_VARIATION_DEG,
            onValueChange = { onChange(config.copy(tapeAngleVariationDeg = it)) },
        )
        CompactVisualSlider(
            label = "Polaroid-Winkel",
            valueLabel = "±${config.polaroidAngleVariationDeg.roundToInt()}°",
            value = config.polaroidAngleVariationDeg,
            range = 0f..PolaroidVisualConfig.MAX_ANGLE_VARIATION_DEG,
            onValueChange = { onChange(config.copy(polaroidAngleVariationDeg = it)) },
        )
        CompactVisualSlider(
            label = "Info-Deckkraft",
            valueLabel = "${(config.plantInfoOpacity * 100).roundToInt()}%",
            value = config.plantInfoOpacity,
            range = PolaroidVisualConfig.MIN_OPACITY..PolaroidVisualConfig.MAX_OPACITY,
            onValueChange = { onChange(config.copy(plantInfoOpacity = it)) },
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                text = "Standard",
                onClick = { onChange(PolaroidVisualConfig.Default) },
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
                height = 34.dp,
                fontSize = 12.sp,
                modifier = Modifier.weight(0.9f),
            )
            PillButton(
                text = "Einfrieren & ausblenden",
                onClick = onFreeze,
                height = 34.dp,
                fontSize = 12.sp,
                modifier = Modifier.weight(1.4f),
            )
        }
    }
}

@Composable
private fun CompactVisualSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = Cream, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(valueLabel, color = GoldBright, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.height(26.dp),
            colors = SliderDefaults.colors(
                thumbColor = Gold,
                activeTrackColor = Gold,
                inactiveTrackColor = ForestCardBorder,
            ),
        )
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
                    .padding(vertical = 5.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlantPolaroid(
                    imageRes = plant.imageRes,
                    caption = plant.nickname,
                    seed = plant.id,
                    paperWidth = 44.dp,
                    showCaption = false,
                    showTape = false,
                )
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
private fun EmptyFleetCard(
    onRestoreDemo: () -> Unit,
    onAddPlant: () -> Unit,
) {
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = ForestSurface,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        glass = true,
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
