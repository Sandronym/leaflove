package com.leaflover.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.SageDim
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged

private val ROW_HEIGHT = 34.dp
private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)
private val MONTHS = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")

/** Day, month and year wheels; the weekday on the left follows along. */
@Composable
fun DateWheel(
    epochDay: Long,
    onChange: (Long) -> Unit,
    minEpochDay: Long,
    maxEpochDay: Long,
    modifier: Modifier = Modifier,
) {
    val date = LocalDate.ofEpochDay(epochDay)
    val minYear = LocalDate.ofEpochDay(minEpochDay).year
    val maxYear = LocalDate.ofEpochDay(maxEpochDay).year
    fun emit(year: Int, month: Int, day: Int) {
        val length = YearMonth.of(year, month).lengthOfMonth()
        val picked = LocalDate.of(year, month, minOf(day, length)).toEpochDay()
        onChange(picked.coerceIn(minEpochDay, maxEpochDay))
    }
    Box(modifier.fillMaxWidth().height(ROW_HEIGHT * 3), contentAlignment = Alignment.Center) {
        // Highlight of the chosen row.
        Box(
            Modifier
                .fillMaxWidth()
                .height(ROW_HEIGHT)
                .clip(RoundedCornerShape(10.dp))
                .background(ForestSurfaceHigh),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = date.format(WEEKDAY),
                color = GoldBright,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(92.dp),
            )
            Wheel(
                count = date.lengthOfMonth(),
                selected = date.dayOfMonth - 1,
                label = { "${it + 1}." },
                onSelect = { emit(date.year, date.monthValue, it + 1) },
                width = 46.dp,
            )
            Wheel(
                count = 12,
                selected = date.monthValue - 1,
                label = { MONTHS[it] },
                onSelect = { emit(date.year, it + 1, date.dayOfMonth) },
                width = 52.dp,
            )
            Wheel(
                count = maxYear - minYear + 1,
                selected = date.year - minYear,
                label = { "${minYear + it}" },
                onSelect = { emit(minYear + it, date.monthValue, date.dayOfMonth) },
                width = 58.dp,
            )
        }
    }
}

@Composable
private fun Wheel(
    count: Int,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
    width: Dp,
) {
    // One empty row above and below, so the first visible row is the centred one.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, (count - 1).coerceAtLeast(0)))
    val fling = rememberSnapFlingBehavior(state, SnapPosition.Start)
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() }
    val currentCount by rememberUpdatedState(count)
    val centred by remember(state, rowPx) {
        derivedStateOf {
            val extra = if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0
            (state.firstVisibleItemIndex + extra).coerceIn(0, (currentCount - 1).coerceAtLeast(0))
        }
    }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().collect {
            if (it != currentSelected) currentOnSelect(it)
        }
    }
    LaunchedEffect(selected, count, state.isScrollInProgress) {
        if (!state.isScrollInProgress && state.firstVisibleItemIndex != selected) {
            state.scrollToItem(selected.coerceIn(0, count - 1))
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = fling,
        modifier = Modifier.width(width).height(ROW_HEIGHT * 3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { Box(Modifier.height(ROW_HEIGHT)) }
        items(count) { index ->
            Box(Modifier.height(ROW_HEIGHT), contentAlignment = Alignment.Center) {
                Text(
                    text = label(index),
                    color = if (index == centred) Cream else SageDim,
                    fontSize = if (index == centred) 17.sp else 14.sp,
                    fontWeight = if (index == centred) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item { Box(Modifier.height(ROW_HEIGHT)) }
    }
}
