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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.LineageCodec
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.FloatingGlassLogoButton
import com.leaflover.app.ui.components.FloatingHausmeisterButton
import com.leaflover.app.ui.components.FloatingRoundButton
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.PlantPolaroid
import com.leaflover.app.ui.components.SeamlessWoodBackboard
import com.leaflover.app.ui.components.SwipePhysicsConfig
import com.leaflover.app.ui.components.WateringCanIcon
import com.leaflover.app.ui.components.WoodBackboardId
import com.leaflover.app.ui.components.computePolaroidMetrics
import com.leaflover.app.ui.components.rememberLeafPagerFlingBehavior
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass
import kotlinx.coroutines.launch

// S24 exact vertical math (2340 px / 143 mm = 16.364 px/mm -> 5.4545 dp/mm at 3x):
// v1.23.1 had 72.7 dp top & bottom wood gaps around the 296.6 dp paper (stage height 442 dp).
// Shift Polaroid UP by 5 mm (27.3 dp -> 45.4 dp top gap) and crop wood bottom 7 mm closer (38.2 dp -> 34.5 dp bottom gap).
const val PLANT_DETAIL_POLAROID_WIDTH_DP = 252f
const val PLANT_POLAROID_TOP_PAPER_GAP_DP = 45.4f
const val PLANT_POLAROID_BOTTOM_PAPER_GAP_DP = 34.5f
const val PLANT_STORY_HEIGHT_DP = 376.5f
private val PLANT_STORY_HEIGHT = PLANT_STORY_HEIGHT_DP.dp

/** Vertical placement of the detail Polaroid inside the wooden story stage. */
data class PlantPolaroidStageSpacing(
    val topPaddingDp: Float,
    val topPaperGapDp: Float,
    val bottomPaperGapDp: Float,
)

/**
 * Places the detail Polaroid 5 mm higher on the wooden stage and crops the wood 7 mm closer
 * underneath the Polaroid paper, compensating for the top tape overhang.
 */
fun plantPolaroidStageSpacing(
    stageHeightDp: Float = PLANT_STORY_HEIGHT_DP,
    paperWidthDp: Float = PLANT_DETAIL_POLAROID_WIDTH_DP,
): PlantPolaroidStageSpacing {
    val metrics = computePolaroidMetrics(paperWidthDp)
    val topGap = PLANT_POLAROID_TOP_PAPER_GAP_DP
    val topPadding = topGap - metrics.tapeOverhangTopDp
    val bottomGap = stageHeightDp - (topGap + metrics.paperHeightDp)
    return PlantPolaroidStageSpacing(
        topPaddingDp = topPadding,
        topPaperGapDp = topGap,
        bottomPaperGapDp = bottomGap,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantDetailScreen(
    plant: PlantEntity,
    allPlants: List<PlantEntity>,
    todayEpochDay: Long,
    preferredWateringDays: Set<Int>,
    swipePhysics: SwipePhysicsConfig = SwipePhysicsConfig.Default,
    woodBackboard: WoodBackboardId = WoodBackboardId.RUSTIC_HEARTH,
    onBack: () -> Unit,
    onOpenBackroom: () -> Unit = {},
    onOpenPlant: (Long) -> Unit,
    onOpenChat: () -> Unit,
    onOpenWaterPicker: (PlantEntity, Rect) -> Unit,
    onNotice: (String) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pagerScope = rememberCoroutineScope()
    // Non-state ref: updated on layout/scroll without triggering Compose recompositions.
    val waterButtonBounds = remember { object { var rect: Rect = Rect.Zero } }
    val hasPreferredDays = preferredWateringDays.isNotEmpty()

    val orderedPlants = remember(allPlants, plant) {
        if (allPlants.any { it.id == plant.id }) allPlants else listOf(plant) + allPlants
    }
    val selectedIndex = remember(orderedPlants, plant.id) {
        orderedPlants.indexOfFirst { it.id == plant.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { orderedPlants.size },
    )
    val pagerFling = rememberLeafPagerFlingBehavior(pagerState, swipePhysics)

    // Sync external plant changes (e.g. tapping a mother/child plant in Lineage) into smooth side-slide.
    LaunchedEffect(selectedIndex) {
        if (pagerState.currentPage != selectedIndex && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(
                page = selectedIndex,
                animationSpec = swipePhysics.snapSpringSpec(),
            )
        }
    }

    // Sync finished swipes back to the active detailPlantId so Back, Edit, Chat & Watering stay aligned.
    LaunchedEffect(pagerState, orderedPlants) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val settledPlant = orderedPlants.getOrNull(page)
            if (settledPlant != null && settledPlant.id != plant.id) {
                onOpenPlant(settledPlant.id)
            }
        }
    }

    val currentPlant = orderedPlants.getOrNull(pagerState.currentPage) ?: plant
    // Per-page vertical scroll offsets so the continuous wood backboard scrolls vertically
    // in lockstep with whichever plant page is currently active (read only in graphicsLayer!).
    val pageScrollStates = remember { mutableStateMapOf<Long, androidx.compose.foundation.ScrollState>() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        // Full-width seamless 2×-screen-width wooden backboard rises behind the status bar,
        // gliding horizontally across plant side-slides and vertically with the active scroll.
        SeamlessWoodBackboard(
            woodId = woodBackboard,
            scrollPagesProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(PLANT_STORY_HEIGHT)
                .graphicsLayer {
                    val activeId = orderedPlants.getOrNull(pagerState.currentPage)?.id
                    val scrollY = activeId?.let { pageScrollStates[it]?.value } ?: 0
                    translationY = -scrollY.toFloat()
                },
        )

        HorizontalPager(
            state = pagerState,
            flingBehavior = pagerFling,
            beyondViewportPageCount = 1,
            key = { orderedPlants[it].id },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val pagePlant = orderedPlants[page]
            val pageScrollState = rememberScrollState()
            pageScrollStates[pagePlant.id] = pageScrollState

            PlantDetailPageContent(
                plant = pagePlant,
                scrollState = pageScrollState,
                allPlants = allPlants,
                hasPreferredDays = hasPreferredDays,
                onJumpToPlant = { targetId ->
                    val targetIdx = orderedPlants.indexOfFirst { it.id == targetId }
                    if (targetIdx >= 0) {
                        pagerScope.launch {
                            pagerState.animateScrollToPage(
                                page = targetIdx,
                                animationSpec = swipePhysics.snapSpringSpec(),
                            )
                        }
                    }
                    onOpenPlant(targetId)
                },
                onShareLineage = {
                    val shareText = LineageCodec.encodeShareText(pagePlant, allPlants)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "LeafLover Stammbaum: ${pagePlant.nickname}")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "Stammbaum teilen"))
                    }.onFailure {
                        onNotice("Teilen ist auf diesem Gerät nicht verfügbar.")
                    }
                },
                onEdit = {
                    if (pagePlant.id != plant.id) onOpenPlant(pagePlant.id)
                    onEdit()
                },
            )
        }

        // Headerless plant view: floating glass smiley returns to Family, long-press opens Backroom.
        FloatingGlassLogoButton(
            onClick = onBack,
            onLongPress = onOpenBackroom,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 8.dp),
        )

        // Bottom-right floating action stack:
        // Uniform frosted glass action buttons built from the general theme palette.
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FloatingHausmeisterButton()
            FloatingRoundButton(
                icon = WateringCanIcon,
                contentDescription = "${currentPlant.nickname} gießen",
                onClick = { onOpenWaterPicker(currentPlant, waterButtonBounds.rect) },
                modifier = Modifier.onGloballyPositioned { coords -> waterButtonBounds.rect = coords.boundsInRoot() },
            )
            FloatingRoundButton(
                icon = Icons.Outlined.ChatBubbleOutline,
                contentDescription = "Mit ${currentPlant.nickname} chatten",
                onClick = {
                    if (currentPlant.id != plant.id) onOpenPlant(currentPlant.id)
                    onOpenChat()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantDetailPageContent(
    plant: PlantEntity,
    scrollState: androidx.compose.foundation.ScrollState,
    allPlants: List<PlantEntity>,
    hasPreferredDays: Boolean,
    onJumpToPlant: (Long) -> Unit,
    onShareLineage: () -> Unit,
    onEdit: () -> Unit,
) {
    var careExpanded by rememberSaveable(plant.id) { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(bottom = 132.dp),
        ) {
            // Reserve the wooden story stage; the actual Polaroid is painted in the non-scrolling
            // sibling overlay below so Android's overscroll stretch can never deform it.
            Spacer(Modifier.height(PLANT_STORY_HEIGHT))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp),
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
                onOpenPlant = onJumpToPlant,
                onShare = onShareLineage,
            )
            }
        }

        // Larger Polaroid pinned directly onto the wooden backboard: translated in lockstep with
        // the wood scroll and kept outside the vertical scroll container to stay glued to the wood
        // even while overscroll stretch affects the scrollable fields below. The paper body is
        // vertically centered so the wooden gap above equals the wooden gap below.
        val stageSpacing = plantPolaroidStageSpacing()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PLANT_STORY_HEIGHT)
                .graphicsLayer { translationY = -scrollState.value.toFloat() }
                .padding(top = stageSpacing.topPaddingDp.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            PlantPolaroid(
                imageRes = plant.heroImageRes,
                caption = plant.nickname,
                seed = plant.id,
                paperWidth = PLANT_DETAIL_POLAROID_WIDTH_DP.dp,
                showCaption = true,
                showTape = true,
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
            .leafGlass(
                shape = RoundedCornerShape(50),
                intensity = GlassIntensity.PILL,
                borderWidth = 0.8.dp,
                topRimGlow = false,
            )
            .padding(horizontal = 9.dp, vertical = 4.5.dp),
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

    ForestCard(modifier = Modifier.fillMaxWidth(), glass = true) {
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
                    PlantPolaroid(
                        imageRes = node.imageRes,
                        caption = node.name,
                        seed = node.linkedPlantId ?: node.name.hashCode().toLong(),
                        paperWidth = 48.dp,
                        showCaption = false,
                        showTape = false,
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
        glass = true,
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
