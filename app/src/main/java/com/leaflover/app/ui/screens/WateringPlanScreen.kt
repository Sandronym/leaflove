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
import com.leaflover.app.data.PlantEntity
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

private val ROOM_ORDER = listOf("Wohnzimmer", "Schlafzimmer", "Bad", "Büro", "Küche", "Flur")

@Composable
fun WateringPlanScreen(
    plants: List<PlantEntity>,
    todayEpochDay: Long,
    onPlantClick: (Long) -> Unit,
    onWatered: (Long) -> Unit,
    onSnoozeEvening: (Long) -> Unit,
    onSnoozeLater: (Long) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenVacationCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val calendarDays = remember(today) { wateringCalendarDays(today) }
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
    val dueDays = remember(plants) { plants.map { it.nextWateringEpochDay }.toSet() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        ScreenHeader(
            title = "Gießplan",
            modifier = Modifier.statusBarsPadding(),
        ) {
            CircleIconButton(
                icon = Icons.Outlined.NotificationsNone,
                onClick = onOpenReminders,
                contentDescription = "Erinnerungen",
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "week") {
                CalendarDayStrip(
                    days = calendarDays,
                    today = today,
                    selectedEpochDay = selectedDayEpochDay,
                    dueDays = dueDays,
                    onSelectDay = { selectedDayEpochDay = it },
                    onJumpToToday = { selectedDayEpochDay = todayEpochDay },
                )
            }

            if (!showingToday) {
                item(key = "selected-day") {
                    SelectedDaySummary(
                        date = selectedDate,
                        today = today,
                        dueCount = visiblePlants.size,
                    )
                }
            }

            item(key = "vacation") {
                ForestCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenVacationCheck,
                    backgroundColor = ForestSurface,
                    borderColor = Gold.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(14.dp),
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
                                imageVector = Icons.Outlined.WbSunny,
                                contentDescription = null,
                                tint = Gold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Urlaubs-Check: 1 Woche weg?",
                                color = GoldBright,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp,
                            )
                            Text(
                                text = "Prüfe, wer vor deiner Abreise noch Wasser braucht",
                                color = Sage,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = Gold,
                        )
                    }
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
                            text = "Noch keine Pflanzen im Gießplan",
                            color = Cream,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Lege unter „Flotte“ eine Pflanze an oder lade die Demo-Daten.",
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
    }
}

@Composable
private fun CalendarDayStrip(
    days: List<LocalDate>,
    today: LocalDate,
    selectedEpochDay: Long,
    dueDays: Set<Long>,
    onSelectDay: (Long) -> Unit,
    onJumpToToday: () -> Unit,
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp),
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(days, key = { it.toEpochDay() }) { date ->
                CalendarDayCard(
                    date = date,
                    isToday = date == today,
                    isSelected = date.toEpochDay() == selectedEpochDay,
                    hasDue = date.toEpochDay() in dueDays,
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
                    .height(62.dp)
                    .width(30.dp)
                    .clip(shape)
                    .background(Gold, shape)
                    .border(1.dp, GoldBright, shape)
                    .clickable {
                        onJumpToToday()
                        scope.launch {
                            listState.animateScrollToItem(todayIndex)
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
                    modifier = Modifier.rotate(90f),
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
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val background = when {
        isToday -> Gold
        isSelected -> ForestSurfaceHigh
        else -> ForestSurface
    }
    val borderWidth = when {
        isSelected && !isToday -> 3.dp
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
            .width(66.dp)
            .height(78.dp)
            .clip(shape)
            .background(background, shape)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = shortWeekdayLabel(date),
            color = if (isToday) OnGold.copy(alpha = 0.8f) else Sage,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = dayOfMonthLabel(date),
            color = if (isToday) OnGold else Cream,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                    when {
                        hasDue && isToday -> OnGold
                        hasDue -> Gold
                        else -> Color.Transparent
                    },
                ),
        )
    }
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
