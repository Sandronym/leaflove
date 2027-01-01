package com.leaflover.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.domain.PLANNER_VACATION
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.domain.dayOfMonthLabel
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.domain.plantsDueOnDate
import com.leaflover.app.domain.shortWateringDateLabel
import com.leaflover.app.domain.shortWeekdayLabel
import com.leaflover.app.domain.wateringCalendarDays
import com.leaflover.app.domain.wateringScheduleTimeLabel
import com.leaflover.app.ui.components.FloatingRoundButton
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.ForestDatePicker
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantPolaroid
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.components.StethoscopeIcon
import com.leaflover.app.ui.components.WateringCanIcon
import com.leaflover.app.ui.components.dateLabel
import com.leaflover.app.ui.NEIGHBOR_CALENDAR_EVENT_TITLE
import com.leaflover.app.ui.openExternalCalendarEvent
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipAmberText
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.ChipGreenText
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.LeafGreen
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val CALENDAR_DAYS_BACK = 365L
private const val CALENDAR_DAYS_AHEAD = 1095L
private val DAY_HEIGHT = 46.dp
private val MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)
private val ROOM_ORDER = listOf("Wohnzimmer", "Schlafzimmer", "Bad", "Büro", "Küche", "Flur")

// Note #5: 70% of former 14.dp card corner radius -> 9.8.dp; crescent bar +2 px wider in center.
const val PLANNER_CARD_CORNER_RADIUS_DP = 9.8f
const val PLANNER_CRESCENT_BASE_WIDTH_DP = 5f
const val PLANNER_CRESCENT_EXTRA_PX = 2f

/** Unified semantic design tokens shared between Planer cards and the "Kommende Termine" window. */
data class PlannerCategoryStyle(
    val badgeLabel: String,
    val accent: Color,
    val icon: ImageVector,
)

fun plannerCategoryStyle(kind: String): PlannerCategoryStyle = when (kind) {
    ReminderKind.WATER -> PlannerCategoryStyle(
        badgeLabel = "GIESSEN",
        accent = Gold,
        icon = Icons.Outlined.WaterDrop,
    )
    PLANNER_VACATION -> PlannerCategoryStyle(
        badgeLabel = "URLAUB",
        accent = Color(0xFF63B3D1),
        icon = Icons.Outlined.WbSunny,
    )
    ReminderKind.TREATMENT -> PlannerCategoryStyle(
        badgeLabel = "BEHANDLUNG · EXAKT",
        accent = Color(0xFFE8954A),
        icon = StethoscopeIcon,
    )
    ReminderKind.PURCHASE -> PlannerCategoryStyle(
        badgeLabel = "BESORGUNG",
        accent = Color(0xFFD9849A),
        icon = Icons.Outlined.ShoppingCart,
    )
    ReminderKind.NEIGHBOR -> PlannerCategoryStyle(
        badgeLabel = "NETTER NACHBAR",
        accent = Color(0xFF4ECDC4),
        icon = Icons.Outlined.PeopleOutline,
    )
    ReminderKind.CUTTING -> PlannerCategoryStyle(
        badgeLabel = "ABLEGER / PFLEGE",
        accent = LeafGreen,
        icon = Icons.Outlined.ContentCut,
    )
    else -> PlannerCategoryStyle(
        badgeLabel = "AUFGABE",
        accent = LeafGreen,
        icon = Icons.Outlined.ContentCut,
    )
}

/**
 * Pure width profile of the left crescent accent strip at normalized height `u in 0..1`.
 * Widest (`centerWidthPx = 5.dp + 2px`) at vertical center (`u = 0.5`), tapering smoothly
 * to `0 px` into the rounded top-left and bottom-left corners.
 */
fun plannerCrescentThicknessPx(u: Float, centerWidthPx: Float): Float {
    val clamped = u.coerceIn(0f, 1f)
    return centerWidthPx * sin(PI * clamped).toFloat().coerceAtLeast(0f).pow(0.75f)
}

/**
 * Draws a crescent ("sichelförmig") left accent strip that hugs the rounded card corners
 * and tapers smoothly to 0 px at the top and bottom corner arcs while swelling to
 * `5.dp + 2px` in the vertical middle. Assumes the parent Modifier already clips to [cornerRadiusPx].
 */
fun DrawScope.drawCrescentLeftAccentBar(
    color: Color,
    cornerRadiusPx: Float = PLANNER_CARD_CORNER_RADIUS_DP.dp.toPx(),
    centerWidthPx: Float = PLANNER_CRESCENT_BASE_WIDTH_DP.dp.toPx() + PLANNER_CRESCENT_EXTRA_PX,
) {
    val h = size.height
    if (h <= 1f || centerWidthPx <= 0.5f) return
    val r = cornerRadiusPx.coerceIn(0f, h / 2f)
    val steps = 28

    fun outerX(y: Float): Float = when {
        y < r -> {
            val dy = r - y
            r - sqrt((r * r - dy * dy).coerceAtLeast(0f))
        }
        y > h - r -> {
            val dy = y - (h - r)
            r - sqrt((r * r - dy * dy).coerceAtLeast(0f))
        }
        else -> 0f
    }

    val path = Path().apply {
        moveTo(0f, 0f)
        lineTo(outerX(0f), 0f)
        for (i in 1..steps) {
            val u = i.toFloat() / steps
            val y = h * u
            val x = outerX(y) + plannerCrescentThicknessPx(u, centerWidthPx)
            lineTo(x, y)
        }
        lineTo(0f, h)
        close()
    }
    drawPath(path = path, color = color)
}

/** Reusable compact weekday picker for preferred watering days (hosted inside "Kommende Termine"). */
@Composable
fun WateringDaysPickerBar(
    preferredWateringDays: Set<Int>,
    onSelectWateringDays: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekdayLabels = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Gießtage",
                color = Gold,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = WateringSchedule.formatDaysSummary(preferredWateringDays),
                color = Sage,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weekdayLabels.forEachIndexed { index, label ->
                val dayNumber = index + 1
                val selected = dayNumber in preferredWateringDays
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Gold else ForestSurface)
                        .border(
                            width = 1.dp,
                            color = if (selected) Gold else ForestCardBorder,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable {
                            val next = if (selected) {
                                preferredWateringDays - dayNumber
                            } else {
                                preferredWateringDays + dayNumber
                            }
                            onSelectWateringDays(next)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) OnGold else Cream.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Crisp, structured "Aufgaben / Checklist" look for the Planer tab — clearly
 * differentiated from the warm, portrait-style Family Home screen.
 */
@Composable
fun WateringPlanScreen(
    plants: List<PlantEntity>,
    reminders: List<ReminderEntity>,
    events: List<PlannerEvent>,
    vacations: List<VacationEntity>,
    preferredWateringDays: Set<Int>,
    todayEpochDay: Long,
    selectedDayEpochDay: Long,
    onSelectDay: (Long) -> Unit,
    onPlantClick: (Long) -> Unit,
    onOpenWaterPicker: (PlantEntity, Rect) -> Unit,
    onOpenReschedulePicker: (PlantEntity, Long, Rect) -> Unit,
    onEditEvent: (PlannerEvent) -> Unit,
    onNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val calendarDays = remember(today) { wateringCalendarDays(today, CALENDAR_DAYS_BACK, CALENDAR_DAYS_AHEAD) }
    val showingToday = selectedDayEpochDay == todayEpochDay
    val visiblePlants = remember(plants, selectedDayEpochDay, todayEpochDay, preferredWateringDays, vacations) {
        plantsDueOnDate(plants, selectedDayEpochDay, todayEpochDay, preferredWateringDays, vacations)
            .sortedBy { it.nextWateringEpochDay }
    }
    val waterReminderByPlantId = remember(reminders) {
        reminders
            .filter { it.kind == ReminderKind.WATER }
            .groupBy { it.plantId }
            .mapValues { (_, list) -> list.minByOrNull { it.dueAtEpochMs } }
    }
    val roomGroups = remember(visiblePlants) {
        visiblePlants.groupBy { it.room }.toList().sortedWith(
            compareBy(
                { (room, _) -> ROOM_ORDER.indexOf(room).let { if (it == -1) 99 else it } },
                { (room, _) -> room },
            ),
        )
    }
    val dayEvents = remember(events, selectedDayEpochDay, todayEpochDay, showingToday) {
        events.filter { ev ->
            ev.coversDay(selectedDayEpochDay) || (showingToday && !ev.isVacation && ev.endEpochDay < todayEpochDay)
        }
    }
    val dueTasksCount = remember(visiblePlants, dayEvents) {
        visiblePlants.size + dayEvents.count { !it.isVacation }
    }
    val headingSuffix = remember(selectedDayEpochDay, todayEpochDay) {
        when (selectedDayEpochDay) {
            todayEpochDay -> "Heute"
            todayEpochDay + 1L -> "Morgen"
            else -> shortWateringDateLabel(selectedDayEpochDay)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        CalendarDayStrip(
            days = calendarDays,
            today = today,
            selectedEpochDay = selectedDayEpochDay,
            plants = plants,
            events = events,
            vacations = vacations,
            preferredWateringDays = preferredWateringDays,
            onSelectDay = onSelectDay,
        )

        Box(Modifier.fillMaxSize().weight(1f)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                item(key = "upcoming-heading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 1.dp, bottom = 1.dp, start = 2.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(
                            text = "Anstehende · $headingSuffix",
                            modifier = Modifier.weight(1f),
                        )
                        if (dueTasksCount > 0) {
                            Text(
                                text = "$dueTasksCount fällig",
                                color = GoldBright,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                items(dayEvents, key = { "day:${it.kind}:${it.id}" }) { event ->
                    PlannerEventCard(
                        event = event,
                        todayEpochDay = todayEpochDay,
                        onEdit = { onEditEvent(event) },
                        onNotice = onNotice,
                    )
                }

                if (plants.isEmpty()) {
                    item(key = "empty") {
                        ForestCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = ForestSurface,
                            shape = RoundedCornerShape(PLANNER_CARD_CORNER_RADIUS_DP.dp),
                            contentPadding = PaddingValues(20.dp),
                        ) {
                            Text(
                                text = "Noch keine Aufgaben im Planer",
                                color = Cream,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Lege unter „Family“ eine Pflanze an oder lade die Demo-Daten.",
                                color = Sage,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else if (visiblePlants.isEmpty() && dayEvents.isEmpty()) {
                    item(key = "empty-day") {
                        ForestCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = ForestSurface,
                            shape = RoundedCornerShape(PLANNER_CARD_CORNER_RADIUS_DP.dp),
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "An diesem Tag stehen keine Pflegeaufgaben an.",
                                color = Cream,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (preferredWateringDays.isNotEmpty()) {
                                    "Gießaufträge sind auf deine Gießtage (${WateringSchedule.formatDaysSummary(preferredWateringDays)}) geblockt."
                                } else {
                                    "Tippe einen anderen Tag im Kalender an, um geplante Aufgaben zu sehen."
                                },
                                color = Sage,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                roomGroups.forEach { (room, roomPlants) ->
                    item(key = "room:$room") {
                        SectionLabel(
                            text = room,
                            icon = Icons.Outlined.Home,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                        )
                    }
                    items(roomPlants, key = { "watering:${it.id}" }) { plant ->
                        val dueAtMs = remember(plant, waterReminderByPlantId[plant.id]) {
                            waterReminderByPlantId[plant.id]?.dueAtEpochMs
                                ?: plant.snoozedUntilEpochMs
                                ?: LocalDate.ofEpochDay(plant.nextWateringEpochDay)
                                    .atTime(LocalTime.of(18, 0))
                                    .atZone(ZoneId.systemDefault())
                                    .toInstant()
                                    .toEpochMilli()
                        }
                        WateringTaskCard(
                            plant = plant,
                            dueAtEpochMs = dueAtMs,
                            todayEpochDay = todayEpochDay,
                            hasPreferredDays = preferredWateringDays.isNotEmpty(),
                            onClick = { onPlantClick(plant.id) },
                            onOpenWaterPicker = { bounds -> onOpenWaterPicker(plant, bounds) },
                            onOpenReschedulePicker = { bounds -> onOpenReschedulePicker(plant, dueAtMs, bounds) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannerEventCard(
    event: PlannerEvent,
    todayEpochDay: Long,
    onEdit: () -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val overdue = !event.isVacation && event.endEpochDay < todayEpochDay
    val style = remember(event.kind) { plannerCategoryStyle(event.kind) }
    val shape = RoundedCornerShape(PLANNER_CARD_CORNER_RADIUS_DP.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .drawBehind {
                drawCrescentLeftAccentBar(color = style.accent)
            }
            .border(1.dp, style.accent.copy(alpha = 0.45f), shape)
            .clickable(onClick = onEdit)
            .padding(start = 16.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.accent,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = style.badgeLabel,
                    color = style.accent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    text = event.title,
                    color = Cream,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp,
                )
                Text(
                    text = when {
                        event.isVacation -> "${dateLabel(event.startEpochDay)} – ${dateLabel(event.endEpochDay)}"
                        overdue -> "Überfällig seit ${dateLabel(event.startEpochDay)}"
                        event.startEpochDay == todayEpochDay -> "Heute"
                        else -> dateLabel(event.startEpochDay)
                    },
                    color = if (overdue) Gold else Sage,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                )
            }
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "Eintrag bearbeiten",
                tint = SageDim,
                modifier = Modifier.size(17.dp),
            )
        }
        if (event.isNeighbor) {
            Spacer(Modifier.height(7.dp))
            PillButton(
                text = "Termin übertragen",
                icon = Icons.Outlined.CalendarMonth,
                onClick = {
                    openExternalCalendarEvent(
                        context = context,
                        title = NEIGHBOR_CALENDAR_EVENT_TITLE,
                        description = "${event.title}\nGeplanter Gießtag: ${dateLabel(event.startEpochDay)}",
                        epochDay = event.startEpochDay,
                        onError = { onNotice("Kein externer Kalender auf diesem Gerät gefunden.") },
                    )
                },
                filled = false,
                contentColor = style.accent,
                borderColor = style.accent.copy(alpha = 0.7f),
                height = 32.dp,
                horizontalPadding = 12.dp,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

@Composable
private fun CalendarDayStrip(
    days: List<LocalDate>,
    today: LocalDate,
    selectedEpochDay: Long,
    plants: List<PlantEntity>,
    events: List<PlannerEvent>,
    vacations: List<VacationEntity>,
    preferredWateringDays: Set<Int>,
    onSelectDay: (Long) -> Unit,
) {
    val todayIndex = remember(days, today) { days.indexOf(today).coerceAtLeast(0) }
    val firstDayEpoch = remember(days) { days.firstOrNull()?.toEpochDay() ?: today.toEpochDay() }
    val selectedIndex = remember(selectedEpochDay, firstDayEpoch, days.size) {
        (selectedEpochDay - firstDayEpoch).toInt().coerceIn(0, (days.size - 1).coerceAtLeast(0))
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedIndex - 2).coerceAtLeast(0),
    )
    val scope = rememberCoroutineScope()

    // Ensure programmatically chosen days (initial next watering day or jump from "Kommende Termine") scroll into view.
    LaunchedEffect(selectedIndex) {
        val visible = listState.layoutInfo.visibleItemsInfo
        val alreadyVisible = visible.any { it.index == selectedIndex }
        if (!alreadyVisible) {
            listState.animateScrollToItem((selectedIndex - 2).coerceAtLeast(0))
        }
    }

    val todayVisible by remember(todayIndex, listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) {
                true
            } else {
                val todayItem = visible.firstOrNull { it.index == todayIndex }
                todayItem != null && todayItem.offset >= 0 &&
                    todayItem.offset + todayItem.size <= info.viewportEndOffset + 1
            }
        }
    }

    val monthLabel by remember(days, listState) {
        derivedStateOf { days[listState.firstVisibleItemIndex.coerceIn(days.indices)].format(MONTH_FORMAT) }
    }
    var pickDate by remember { mutableStateOf(false) }
    if (pickDate) {
        ForestDatePicker(
            epochDay = selectedEpochDay,
            onPick = { picked ->
                val target = picked.coerceIn(days.first().toEpochDay(), days.last().toEpochDay())
                onSelectDay(target)
                scope.launch {
                    listState.scrollToItem((target - days.first().toEpochDay() - 2).toInt().coerceAtLeast(0))
                }
            },
            onDismiss = { pickDate = false },
        )
    }

    Box(Modifier.fillMaxWidth().padding(top = 0.dp, bottom = 0.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Datum wählen") { pickDate = true }
                .padding(horizontal = 6.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(monthLabel, color = GoldBright, fontSize = 12.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = Gold, modifier = Modifier.size(15.dp))
        }
    }
    val todayEpoch = today.toEpochDay()
    val endEpoch = days.lastOrNull()?.toEpochDay() ?: todayEpoch
    // Precompute due watering days and event days ONCE -> O(1) HashSet lookup per visible day cell!
    val dueDaysSet = remember(plants, todayEpoch, endEpoch, preferredWateringDays, vacations) {
        WateringSchedule.collectScheduledDays(
            plants = plants,
            todayEpochDay = todayEpoch,
            endEpochDay = endEpoch,
            preferredDays = preferredWateringDays,
            vacations = vacations,
        )
    }
    val eventDaysSet = remember(events, days) {
        if (events.isEmpty() || days.isEmpty()) {
            emptySet()
        } else {
            val minD = days.first().toEpochDay()
            val maxD = days.last().toEpochDay()
            buildSet(events.size * 2) {
                events.forEach { ev ->
                    val s = maxOf(ev.startEpochDay, minD)
                    val e = minOf(ev.endEpochDay, maxD)
                    for (d in s..e) add(d)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(DAY_HEIGHT),
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            items(days, key = { it.toEpochDay() }) { date ->
                val epochDay = date.toEpochDay()
                val isPrefDay = preferredWateringDays.isNotEmpty() && date.dayOfWeek.value in preferredWateringDays
                CalendarDayCard(
                    date = date,
                    isToday = epochDay == todayEpoch,
                    isSelected = epochDay == selectedEpochDay,
                    isPreferredWaterDay = isPrefDay,
                    hasDue = epochDay in dueDaysSet,
                    hasEvent = epochDay in eventDaysSet,
                    onClick = { onSelectDay(epochDay) },
                )
            }
        }

        AnimatedVisibility(
            visible = !todayVisible,
            enter = slideInHorizontally { width -> width } + fadeIn(),
            exit = slideOutHorizontally { width -> width } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .height(DAY_HEIGHT)
                    .width(24.dp)
                    .clip(shape)
                    .background(Gold, shape)
                    .border(1.dp, GoldBright, shape)
                    .clickable {
                        onSelectDay(today.toEpochDay())
                        scope.launch {
                            listState.scrollToItem((todayIndex - 2).coerceAtLeast(0))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Heute",
                    color = OnGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.requiredWidth(DAY_HEIGHT).rotate(90f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCard(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    isPreferredWaterDay: Boolean,
    hasDue: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    // Note #10: Today is subtly distinct from ordinary days (soft warm tint), never louder
    // than the crisp 2.dp selection frame that highlights the active/next watering day.
    val background = when {
        isSelected && isToday -> Gold.copy(alpha = 0.22f)
        isSelected -> ForestSurfaceHigh
        isToday -> Gold.copy(alpha = 0.13f)
        isPreferredWaterDay -> ChipGreenBg.copy(alpha = 0.50f)
        else -> ForestSurface
    }
    val borderWidth = if (isSelected) 2.dp else 1.dp
    val borderColor = when {
        isSelected -> Gold
        isToday -> Gold.copy(alpha = 0.45f)
        isPreferredWaterDay -> LeafGreen.copy(alpha = 0.45f)
        else -> ForestCardBorder
    }
    Column(
        modifier = Modifier
            .width(38.dp)
            .height(DAY_HEIGHT)
            .clip(shape)
            .background(background, shape)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = shortWeekdayLabel(date),
            color = if (isToday) GoldBright else Sage,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
        )
        Text(
            text = dayOfMonthLabel(date),
            color = if (isToday) GoldBright else Cream,
            fontSize = 15.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            DayDot(if (hasDue) Gold else Color.Transparent)
            if (hasEvent) DayDot(ChipGreenText)
        }
    }
}

@Composable
private fun DayDot(color: Color) {
    Box(Modifier.size(4.dp).clip(CircleShape).background(color))
}

/** Crisp, scannable task-checklist card with crescent left status strip & tabular action footer. */
@Composable
private fun WateringTaskCard(
    plant: PlantEntity,
    dueAtEpochMs: Long,
    todayEpochDay: Long,
    hasPreferredDays: Boolean,
    onClick: () -> Unit,
    onOpenWaterPicker: (Rect) -> Unit,
    onOpenReschedulePicker: (Rect) -> Unit,
) {
    val status = remember(plant.nextWateringEpochDay, todayEpochDay, plant.waterAmountMl) {
        plantStatusInfo(
            nextWateringEpochDay = plant.nextWateringEpochDay,
            todayEpochDay = todayEpochDay,
            waterAmountMl = plant.waterAmountMl,
        )
    }
    // Non-state coordinate refs: avoids recomposing every visible card on every single scroll pixel!
    val rescheduleBounds = remember { object { var rect: Rect = Rect.Zero } }
    val waterBounds = remember { object { var rect: Rect = Rect.Zero } }
    val shape = RoundedCornerShape(PLANNER_CARD_CORNER_RADIUS_DP.dp)
    val stripColor = if (status.isThirsty) Gold else LeafGreen.copy(alpha = 0.78f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .drawBehind {
                drawCrescentLeftAccentBar(color = stripColor)
            }
            .border(1.dp, if (status.isThirsty) Gold.copy(alpha = 0.45f) else ForestCardBorder, shape)
            .clickable(onClick = onClick)
            .padding(start = 17.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlantPolaroid(
                imageRes = plant.imageRes,
                caption = plant.nickname,
                seed = plant.id,
                paperWidth = 42.dp,
                showCaption = false,
                showTape = false,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = plant.nickname,
                        color = Cream,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = WateringSchedule.intervalChipLabel(plant.waterIntervalDays, hasPreferredDays),
                        color = SageDim,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    text = status.planLabel,
                    color = if (status.isThirsty) GoldBright else Sage,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${plant.waterAmountMl} ml",
                color = if (status.isThirsty) ChipAmberText else ChipGreenText,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (status.isThirsty) ChipAmberBg else ChipGreenBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccessTime,
                    contentDescription = null,
                    tint = if (status.isThirsty) Gold else SageDim,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = wateringScheduleTimeLabel(dueAtEpochMs, todayEpochDay),
                    color = if (status.isThirsty) GoldBright else Sage,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PillButton(
                text = "Verschieben",
                onClick = { onOpenReschedulePicker(rescheduleBounds.rect) },
                modifier = Modifier.onGloballyPositioned { coords -> rescheduleBounds.rect = coords.boundsInRoot() },
                icon = Icons.Outlined.EventRepeat,
                filled = false,
                contentColor = Cream,
                borderColor = Gold.copy(alpha = 0.5f),
                height = 36.dp,
                horizontalPadding = 11.dp,
                fontSize = 12.sp,
            )
            FloatingRoundButton(
                icon = WateringCanIcon,
                contentDescription = "${plant.nickname} gießen",
                onClick = { onOpenWaterPicker(waterBounds.rect) },
                size = 38.dp,
                iconSize = 20.dp,
                shadowElevation = 3.dp,
                modifier = Modifier.onGloballyPositioned { coords -> waterBounds.rect = coords.boundsInRoot() },
            )
        }
    }
}
