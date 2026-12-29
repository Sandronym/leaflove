package com.leaflover.app.ui.screens

import com.leaflover.app.domain.speciesLabel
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ExpandMore
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.domain.PLANNER_VACATION
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.ui.components.ForestDatePicker
import com.leaflover.app.ui.components.FloatingRoundButton
import com.leaflover.app.ui.components.NewEntryDialog
import com.leaflover.app.domain.splitUpcoming
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ShoppingCart
import com.leaflover.app.ui.components.StethoscopeIcon
import com.leaflover.app.ui.components.dateLabel
import com.leaflover.app.ui.theme.ChipGreenText
import com.leaflover.app.domain.dayOfMonthLabel
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.domain.plantsDueOnDate
import com.leaflover.app.domain.shortWeekdayLabel
import com.leaflover.app.domain.wateringCalendarDays
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.components.rememberPlantPainter
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val CALENDAR_DAYS_BACK = 365L
private const val CALENDAR_DAYS_AHEAD = 1095L
private val DAY_HEIGHT = 48.dp
private val MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)
private val ROOM_ORDER = listOf("Wohnzimmer", "Schlafzimmer", "Bad", "Büro", "Küche", "Flur")

@Composable
fun WateringPlanScreen(
    plants: List<PlantEntity>,
    events: List<PlannerEvent>,
    todayEpochDay: Long,
    onPlantClick: (Long) -> Unit,
    onWatered: (Long) -> Unit,
    onSnoozeEvening: (Long) -> Unit,
    onSnoozeLater: (Long) -> Unit,
    onOpenReminders: () -> Unit,
    onAddVacation: (Long, Long) -> Unit,
    onRecordWatering: (plantId: Long, epochDay: Long, ml: Int) -> Unit,
    onAddEntry: (plantId: Long, kind: String, note: String, epochDays: List<Long>) -> Unit,
    onDeleteEvent: (PlannerEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val calendarDays = remember(today) { wateringCalendarDays(today, CALENDAR_DAYS_BACK, CALENDAR_DAYS_AHEAD) }
    var selectedDayEpochDay by rememberSaveable { mutableStateOf(todayEpochDay) }
    val selectedDate = remember(selectedDayEpochDay) { LocalDate.ofEpochDay(selectedDayEpochDay) }
    val showingToday = selectedDayEpochDay == todayEpochDay
    val visiblePlants = remember(plants, selectedDayEpochDay, todayEpochDay, showingToday) {
        if (showingToday) plants else plantsDueOnDate(plants, selectedDayEpochDay, todayEpochDay)
    }
    val roomGroups = remember(visiblePlants) {
        visiblePlants.groupBy { it.room }.toList().sortedWith(
            compareBy(
                { (room, _) -> ROOM_ORDER.indexOf(room).let { if (it == -1) 99 else it } },
                { (room, _) -> room },
            ),
        )
    }
    // Dates appear on their own day; today also lists what is coming up.
    val dayEvents = remember(events, selectedDayEpochDay) {
        events.filter { it.coversDay(selectedDayEpochDay) }
    }
    val (upcoming, longTerm) = remember(events, todayEpochDay) { splitUpcoming(events, todayEpochDay) }
    var addOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        ScreenHeader(
            title = "Planer",
            modifier = Modifier.statusBarsPadding(),
        )
        CalendarDayStrip(
            days = calendarDays,
            today = today,
            selectedEpochDay = selectedDayEpochDay,
            plants = plants,
            events = events,
            onSelectDay = { selectedDayEpochDay = it },
        )

        Box(Modifier.fillMaxSize().weight(1f)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!showingToday) {
                item(key = "selected-day") {
                    SelectedDaySummary(
                        date = selectedDate,
                        today = today,
                        dueCount = visiblePlants.size,
                    )
                }
            }

            if (!showingToday) {
                items(dayEvents, key = { "day:${it.kind}:${it.id}" }) { event ->
                    PlannerEventCard(event = event, todayEpochDay = todayEpochDay, onDelete = { onDeleteEvent(event) })
                }
            }

            if (plants.isEmpty()) {
                item(key = "empty") {
                    ForestCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = ForestSurface,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Text(
                            text = "Noch keine Pflanzen im Planer",
                            color = Cream,
                            fontSize = 17.sp,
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
            } else if (visiblePlants.isEmpty()) {
                item(key = "empty-day") {
                    ForestCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = ForestSurface,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Text(
                            text = "An diesem Tag muss keine Pflanze gegossen werden.",
                            color = Cream,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tippe einen anderen Tag im Kalender an oder wische nach links, um weitere Tage zu sehen.",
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
                    WateringPlantCard(
                        plant = plant,
                        todayEpochDay = todayEpochDay,
                        onClick = { onPlantClick(plant.id) },
                        onWatered = { onWatered(plant.id) },
                        onSnoozeEvening = { onSnoozeEvening(plant.id) },
                        onSnoozeLater = { onSnoozeLater(plant.id) },
                    )
                }
            }
        }

            if (showingToday) {
                eventSection("Kommende (bis 14 Tage)", upcoming, todayEpochDay, onDeleteEvent)
                eventSection("Langzeit", longTerm, todayEpochDay, onDeleteEvent)
            }
        }
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FloatingRoundButton(
                icon = Icons.Outlined.Add,
                contentDescription = "Neuer Eintrag",
                onClick = { addOpen = true },
                filled = true,
            )
            FloatingRoundButton(
                icon = Icons.Outlined.CalendarMonth,
                contentDescription = "Nächste Gießungen",
                onClick = onOpenReminders,
            )
        }
        }
    }

    if (addOpen) {
        NewEntryDialog(
            plants = plants,
            todayEpochDay = todayEpochDay,
            startEpochDay = selectedDayEpochDay,
            onDismiss = { addOpen = false },
            onWatered = onRecordWatering,
            onEntry = onAddEntry,
            onVacation = onAddVacation,
        )
    }
}

private fun LazyListScope.eventSection(
    title: String,
    events: List<PlannerEvent>,
    todayEpochDay: Long,
    onDelete: (PlannerEvent) -> Unit,
) {
    if (events.isEmpty()) return
    item(key = "section:$title") {
        SectionLabel(text = title, icon = Icons.Outlined.CalendarMonth, modifier = Modifier.padding(top = 8.dp, start = 2.dp))
    }
    items(events, key = { "$title:${it.kind}:${it.id}" }) { event ->
        PlannerEventCard(event = event, todayEpochDay = todayEpochDay, onDelete = { onDelete(event) })
    }
}

@Composable
private fun PlannerEventCard(event: PlannerEvent, todayEpochDay: Long, onDelete: () -> Unit) {
    val overdue = event.endEpochDay < todayEpochDay
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = ForestSurface,
        borderColor = Gold.copy(alpha = 0.45f),
        contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = when (event.kind) {
                    PLANNER_VACATION -> Icons.Outlined.WbSunny
                    ReminderKind.PURCHASE -> Icons.Outlined.ShoppingCart
                    ReminderKind.TREATMENT -> StethoscopeIcon
                    else -> Icons.Outlined.ContentCut
                },
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title, color = Cream, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
                Text(
                    text = when {
                        event.isVacation -> "${dateLabel(event.startEpochDay)} – ${dateLabel(event.endEpochDay)}"
                        overdue -> "Überfällig seit ${dateLabel(event.startEpochDay)}"
                        event.startEpochDay == todayEpochDay -> "Heute"
                        else -> dateLabel(event.startEpochDay)
                    },
                    color = if (overdue) Gold else Sage,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            CircleIconButton(
                icon = if (event.isVacation) Icons.Outlined.Close else Icons.Outlined.CheckCircle,
                onClick = onDelete,
                contentDescription = if (event.isVacation) "Urlaub entfernen" else "Erledigt",
                size = 36.dp,
                iconSize = 18.dp,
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
                CalendarDayCard(
                    date = date,
                    isToday = date == today,
                    isSelected = epochDay == selectedEpochDay,
                    hasDue = plantsDueOnDate(plants, epochDay, today.toEpochDay()).isNotEmpty(),
                    hasEvent = events.any { it.coversDay(epochDay) },
                    onClick = { onSelectDay(date.toEpochDay()) },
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
    hasDue: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(11.dp)
    val background = when {
        isToday -> Gold
        isSelected -> ForestSurfaceHigh
        else -> ForestSurface
    }
    val borderWidth = when {
        isSelected && !isToday -> 2.dp
        isToday -> 1.dp
        else -> 1.dp
    }
    val borderColor = when {
        isSelected && !isToday -> Gold
        isToday -> GoldBright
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

@Composable
private fun SelectedDaySummary(
    date: LocalDate,
    today: LocalDate,
    dueCount: Int,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN) }
    val isTomorrow = date == today.plusDays(1)
    val title = when {
        isTomorrow -> "Morgen · ${date.format(formatter)}"
        else -> date.format(formatter).replaceFirstChar { it.uppercase() }
    }
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = ForestSurface,
        borderColor = Gold.copy(alpha = 0.6f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = GoldBright,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (dueCount == 0) "Keine Pflanze fällig" else {
                        "$dueCount ${if (dueCount == 1) "Pflanze" else "Pflanzen"} müssen gegossen werden"
                    },
                    color = Sage,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun WateringPlantCard(
    plant: PlantEntity,
    todayEpochDay: Long,
    onClick: () -> Unit,
    onWatered: () -> Unit,
    onSnoozeEvening: () -> Unit,
    onSnoozeLater: () -> Unit,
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
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Cream),
            ) {
                Image(
                    painter = rememberPlantPainter(plant.imageRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${plant.nickname} (${speciesLabel(plant.scientificName).substringBefore(" ")})",
                    color = Cream,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 23.sp,
                )
                Text(
                    text = status.planLabel,
                    color = if (status.isThirsty) Gold else Sage,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${plant.waterAmountMl} ml",
                color = Gold,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                text = "Gegossen",
                onClick = onWatered,
                modifier = Modifier.weight(1.15f),
                icon = Icons.Outlined.CheckCircle,
                filled = true,
                containerColor = ChipGreenBg,
                contentColor = GoldBright,
                height = 42.dp,
                horizontalPadding = 4.dp,
                fontSize = 13.sp,
            )
            PillButton(
                text = "18:00",
                onClick = onSnoozeEvening,
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.AccessTime,
                filled = false,
                contentColor = GoldBright,
                borderColor = Gold.copy(alpha = 0.55f),
                height = 42.dp,
                horizontalPadding = 4.dp,
                fontSize = 13.sp,
            )
            PillButton(
                text = "Später",
                onClick = onSnoozeLater,
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.AccessTime,
                filled = false,
                contentColor = Cream,
                borderColor = ForestCardBorder,
                height = 42.dp,
                horizontalPadding = 4.dp,
                fontSize = 13.sp,
            )
        }
    }
}
