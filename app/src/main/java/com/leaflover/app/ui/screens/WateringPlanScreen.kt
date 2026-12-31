package com.leaflover.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.leaflover.app.domain.shortWeekdayLabel
import com.leaflover.app.domain.wateringCalendarDays
import com.leaflover.app.domain.wateringScheduleTimeLabel
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.ForestDatePicker
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.components.StethoscopeIcon
import com.leaflover.app.ui.components.WateringCanIcon
import com.leaflover.app.ui.components.dateLabel
import com.leaflover.app.ui.components.rememberPlantPainter
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipAmberText
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.ChipGreenText
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestBgDeep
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

private const val CALENDAR_DAYS_BACK = 365L
private const val CALENDAR_DAYS_AHEAD = 1095L
private val DAY_HEIGHT = 48.dp
private val MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)
private val ROOM_ORDER = listOf("Wohnzimmer", "Schlafzimmer", "Bad", "Büro", "Küche", "Flur")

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
    onOpenRemindPicker: (PlantEntity, Long, Rect) -> Unit,
    onDeleteEvent: (PlannerEvent) -> Unit,
    onSelectWateringDays: (Set<Int>) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val calendarDays = remember(today) { wateringCalendarDays(today, CALENDAR_DAYS_BACK, CALENDAR_DAYS_AHEAD) }
    val selectedDate = remember(selectedDayEpochDay) { LocalDate.ofEpochDay(selectedDayEpochDay) }
    val showingToday = selectedDayEpochDay == todayEpochDay
    val visiblePlants = remember(plants, selectedDayEpochDay, todayEpochDay, showingToday, preferredWateringDays, vacations) {
        if (showingToday) {
            plants.sortedBy { it.nextWateringEpochDay }
        } else {
            plantsDueOnDate(plants, selectedDayEpochDay, todayEpochDay, preferredWateringDays, vacations)
        }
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
    val dayEvents = remember(events, selectedDayEpochDay) {
        events.filter { it.coversDay(selectedDayEpochDay) }
    }
    val dueTasksCount = remember(visiblePlants, dayEvents, todayEpochDay, showingToday) {
        val dueWater = if (showingToday) visiblePlants.count { it.nextWateringEpochDay <= todayEpochDay } else visiblePlants.size
        dueWater + dayEvents.count { !it.isVacation }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                item(key = "task-summary-bar") {
                    TaskBoardHeaderBar(
                        showingToday = showingToday,
                        date = selectedDate,
                        today = today,
                        openTaskCount = dueTasksCount,
                        preferredWateringDays = preferredWateringDays,
                        onSelectWateringDays = onSelectWateringDays,
                    )
                }

                items(dayEvents, key = { "day:${it.kind}:${it.id}" }) { event ->
                    PlannerEventCard(event = event, todayEpochDay = todayEpochDay, onDelete = { onDeleteEvent(event) })
                }

                if (plants.isEmpty()) {
                    item(key = "empty") {
                        ForestCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = ForestSurface,
                            shape = RoundedCornerShape(14.dp),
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
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(20.dp),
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
                            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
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
                            onOpenRemindPicker = { bounds -> onOpenRemindPicker(plant, dueAtMs, bounds) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskBoardHeaderBar(
    showingToday: Boolean,
    date: LocalDate,
    today: LocalDate,
    openTaskCount: Int,
    preferredWateringDays: Set<Int>,
    onSelectWateringDays: (Set<Int>) -> Unit,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("EE, d. MMM", Locale.GERMAN) }
    val dayTitle = when {
        showingToday -> "AUFGABEN HEUTE"
        date == today.plusDays(1) -> "MORGEN · ${date.format(formatter).uppercase(Locale.GERMAN)}"
        else -> date.format(formatter).uppercase(Locale.GERMAN)
    }
    val weekdayLabels = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestBgDeep)
            .border(1.dp, ForestCardBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = dayTitle,
                color = Cream,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f),
            )
            if (openTaskCount > 0) {
                Text(
                    text = "$openTaskCount ${if (openTaskCount == 1) "Aufgabe" else "Aufgaben"} fällig",
                    color = GoldBright,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Gießtage",
            color = Sage,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.3.sp,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            weekdayLabels.forEachIndexed { index, label ->
                val dayNumber = index + 1
                val selected = dayNumber in preferredWateringDays
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Gold else Color.Transparent)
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
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (selected) OnGold else SageDim),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        color = if (selected) GoldBright else Sage,
                        fontSize = 9.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerEventCard(event: PlannerEvent, todayEpochDay: Long, onDelete: () -> Unit) {
    val overdue = event.endEpochDay < todayEpochDay
    val shape = RoundedCornerShape(14.dp)
    val accent = when {
        event.isVacation -> GoldBright
        event.kind == ReminderKind.TREATMENT -> ChipAmberText
        else -> LeafGreen
    }
    val badgeLabel = when (event.kind) {
        PLANNER_VACATION -> "URLAUB"
        ReminderKind.TREATMENT -> "BEHANDLUNG · EXAKT"
        ReminderKind.PURCHASE -> "BESORGUNG"
        ReminderKind.CUTTING -> "ABLEGER / PFLEGE"
        else -> "AUFGABE"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .drawBehind {
                drawRect(color = accent, topLeft = Offset.Zero, size = Size(5.dp.toPx(), size.height))
            }
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(start = 17.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = when (event.kind) {
                PLANNER_VACATION -> Icons.Outlined.WbSunny
                ReminderKind.PURCHASE -> Icons.Outlined.ShoppingCart
                ReminderKind.TREATMENT -> StethoscopeIcon
                else -> Icons.Outlined.ContentCut
            },
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = badgeLabel,
                color = accent,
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
        CircleIconButton(
            icon = if (event.isVacation) Icons.Outlined.Close else Icons.Outlined.CheckCircle,
            onClick = onDelete,
            contentDescription = if (event.isVacation) "Urlaub entfernen" else "Erledigt",
            size = 34.dp,
            iconSize = 18.dp,
        )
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
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (todayIndex - 2).coerceAtLeast(0),
    )
    val scope = rememberCoroutineScope()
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

    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Datum wählen") { pickDate = true }
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(monthLabel, color = GoldBright, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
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
    val background = when {
        isToday -> Gold
        isSelected -> ForestSurfaceHigh
        isPreferredWaterDay -> ChipGreenBg.copy(alpha = 0.55f)
        else -> ForestSurface
    }
    val borderWidth = if (isSelected && !isToday) 2.dp else 1.dp
    val borderColor = when {
        isSelected && !isToday -> Gold
        isToday -> GoldBright
        isPreferredWaterDay -> LeafGreen.copy(alpha = 0.5f)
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
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = shortWeekdayLabel(date),
            color = if (isToday) OnGold.copy(alpha = 0.8f) else Sage,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = dayOfMonthLabel(date),
            color = if (isToday) OnGold else Cream,
            fontSize = 15.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            DayDot(if (hasDue) (if (isToday) OnGold else Gold) else Color.Transparent)
            if (hasEvent) DayDot(if (isToday) OnGold else ChipGreenText)
        }
    }
}

@Composable
private fun DayDot(color: Color) {
    Box(Modifier.size(4.dp).clip(CircleShape).background(color))
}

/** Crisp, scannable task-checklist card with left status strip & tabular action footer. */
@Composable
private fun WateringTaskCard(
    plant: PlantEntity,
    dueAtEpochMs: Long,
    todayEpochDay: Long,
    hasPreferredDays: Boolean,
    onClick: () -> Unit,
    onOpenWaterPicker: (Rect) -> Unit,
    onOpenRemindPicker: (Rect) -> Unit,
) {
    val status = remember(plant.nextWateringEpochDay, todayEpochDay, plant.waterAmountMl) {
        plantStatusInfo(
            nextWateringEpochDay = plant.nextWateringEpochDay,
            todayEpochDay = todayEpochDay,
            waterAmountMl = plant.waterAmountMl,
        )
    }
    // Non-state coordinate refs: avoids recomposing every visible card on every single scroll pixel!
    val remindBounds = remember { object { var rect: Rect = Rect.Zero } }
    val waterBounds = remember { object { var rect: Rect = Rect.Zero } }
    val shape = RoundedCornerShape(14.dp)
    val stripColor = if (status.isThirsty) Gold else LeafGreen.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .drawBehind {
                drawRect(color = stripColor, topLeft = Offset.Zero, size = Size(5.dp.toPx(), size.height))
            }
            .border(1.dp, if (status.isThirsty) Gold.copy(alpha = 0.45f) else ForestCardBorder, shape)
            .clickable(onClick = onClick)
            .padding(start = 17.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Cream),
            ) {
                Image(
                    painter = rememberPlantPainter(plant.imageRes, maxEdgePx = 160),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(10.dp))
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
                text = "Erinnern",
                onClick = { onOpenRemindPicker(remindBounds.rect) },
                modifier = Modifier.onGloballyPositioned { coords -> remindBounds.rect = coords.boundsInRoot() },
                icon = Icons.Outlined.AccessTime,
                filled = false,
                contentColor = Cream,
                borderColor = Gold.copy(alpha = 0.5f),
                height = 36.dp,
                horizontalPadding = 11.dp,
                fontSize = 12.sp,
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .onGloballyPositioned { coords -> waterBounds.rect = coords.boundsInRoot() }
                    .clip(CircleShape)
                    .background(ChipGreenBg, CircleShape)
                    .border(1.dp, Gold.copy(alpha = 0.7f), CircleShape)
                    .clickable { onOpenWaterPicker(waterBounds.rect) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = WateringCanIcon,
                    contentDescription = "${plant.nickname} gießen",
                    tint = GoldBright,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
