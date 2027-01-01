package com.leaflover.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.defaultSnoozeTargetEpochMs
import com.leaflover.app.domain.roundToWaterStep
import com.leaflover.app.domain.shortWateringDateLabel
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-screen anchored overlays where the Confirm button sits at the EXACT
 * screen coordinates of the trigger button so the user can double-tap the
 * same spot to confirm immediately.
 */
sealed interface AnchoredOverlay {
    val plant: PlantEntity
    val anchorBounds: Rect

    data class WaterAmount(
        override val plant: PlantEntity,
        override val anchorBounds: Rect,
        val isCircularButton: Boolean = true,
    ) : AnchoredOverlay

    data class RemindDateTime(
        override val plant: PlantEntity,
        val currentDueAtEpochMs: Long?,
        override val anchorBounds: Rect,
    ) : AnchoredOverlay
}

@Composable
fun AnchoredOverlayHost(
    overlay: AnchoredOverlay?,
    overlayRootOrigin: Offset,
    todayEpochDay: Long,
    onConfirmWater: (plantId: Long, ml: Int) -> Unit,
    onConfirmRemind: (plantId: Long, targetEpochMs: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = overlay != null) { onDismiss() }

    AnimatedVisibility(
        visible = overlay != null,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(120)),
    ) {
        val current = overlay ?: return@AnimatedVisibility
        when (current) {
            is AnchoredOverlay.WaterAmount -> AnchoredWaterOverlay(
                overlay = current,
                rootOrigin = overlayRootOrigin,
                onConfirm = { ml ->
                    onConfirmWater(current.plant.id, ml)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )

            is AnchoredOverlay.RemindDateTime -> AnchoredRemindOverlay(
                overlay = current,
                rootOrigin = overlayRootOrigin,
                todayEpochDay = todayEpochDay,
                onConfirm = { targetMs ->
                    onConfirmRemind(current.plant.id, targetMs)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun AnchoredWaterOverlay(
    overlay: AnchoredOverlay.WaterAmount,
    rootOrigin: Offset,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedMl by remember(overlay.plant.id, overlay.anchorBounds) {
        mutableIntStateOf(roundToWaterStep(overlay.plant.waterAmountMl))
    }
    AnchoredWheelScaffold(
        anchorBounds = overlay.anchorBounds,
        rootOrigin = rootOrigin,
        onDismiss = onDismiss,
        confirmButton = { widthDp, heightDp ->
            val shape = if (overlay.isCircularButton) CircleShape else RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .size(width = widthDp, height = heightDp)
                    .shadow(10.dp, shape)
                    .clip(shape)
                    .background(Gold, shape)
                    .border(2.dp, GoldBright, shape)
                    .clickable { onConfirm(selectedMl) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Gießen bestätigen",
                    tint = OnGold,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        panelContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = WateringCanIcon,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${overlay.plant.nickname} gegossen",
                        color = Cream,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$selectedMl ml",
                    color = GoldBright,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            WaterAmountWheel(
                ml = selectedMl,
                onChange = { selectedMl = it },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Erneut tippen zum Bestätigen · 50 ml Schritte",
                color = Sage,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun AnchoredRemindOverlay(
    overlay: AnchoredOverlay.RemindDateTime,
    rootOrigin: Offset,
    todayEpochDay: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val defaultZdt = remember(overlay.plant.id, overlay.currentDueAtEpochMs, overlay.anchorBounds) {
        val defaultMs = defaultSnoozeTargetEpochMs(overlay.currentDueAtEpochMs, System.currentTimeMillis(), zone)
        Instant.ofEpochMilli(defaultMs).atZone(zone)
    }
    var epochDay by remember(defaultZdt) { mutableLongStateOf(defaultZdt.toLocalDate().toEpochDay()) }
    var hour by remember(defaultZdt) { mutableIntStateOf(defaultZdt.hour) }
    var minute by remember(defaultZdt) { mutableIntStateOf(defaultZdt.minute) }

    val targetEpochMs = remember(epochDay, hour, minute) {
        LocalDate.ofEpochDay(epochDay)
            .atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    AnchoredWheelScaffold(
        anchorBounds = overlay.anchorBounds,
        rootOrigin = rootOrigin,
        onDismiss = onDismiss,
        confirmButton = { widthDp, heightDp ->
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .size(width = widthDp, height = heightDp)
                    .shadow(10.dp, shape)
                    .clip(shape)
                    .background(Gold, shape)
                    .border(2.dp, GoldBright, shape)
                    .clickable { onConfirm(targetEpochMs) },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = OnGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "OK",
                        color = OnGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        },
        panelContent = {
            val previewTime = String.format(Locale.GERMAN, "%02d:%02d", hour, minute)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${overlay.plant.nickname} verschieben",
                    color = Cream,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${shortWateringDateLabel(epochDay)} · $previewTime",
                    color = GoldBright,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            DateWheel(
                epochDay = epochDay,
                onChange = { epochDay = it },
                minEpochDay = todayEpochDay,
                maxEpochDay = todayEpochDay + 365L,
            )
            Spacer(Modifier.height(8.dp))
            TimeWheel(
                hour = hour,
                minute = minute,
                onChange = { h, m ->
                    hour = h
                    minute = m
                },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Erneut tippen zum Bestätigen",
                color = Sage,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun AnchoredWheelScaffold(
    anchorBounds: Rect,
    rootOrigin: Offset,
    onDismiss: () -> Unit,
    confirmButton: @Composable (widthDp: androidx.compose.ui.unit.Dp, heightDp: androidx.compose.ui.unit.Dp) -> Unit,
    panelContent: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val dismissSource = remember { MutableInteractionSource() }
    val consumeSource = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(interactionSource = dismissSource, indication = null, onClick = onDismiss),
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val gapPx = with(density) { 12.dp.toPx() }
        val edgeMarginPx = with(density) { 20.dp.toPx() }

        val hasValidAnchor = anchorBounds.width > 1f && anchorBounds.height > 1f
        val relLeft = if (hasValidAnchor) anchorBounds.left - rootOrigin.x else (maxWidthPx - with(density) { 52.dp.toPx() }) / 2f
        val relTop = if (hasValidAnchor) anchorBounds.top - rootOrigin.y else maxHeightPx * 0.68f
        val relBottom = if (hasValidAnchor) anchorBounds.bottom - rootOrigin.y else relTop + with(density) { 48.dp.toPx() }
        val btnWidthDp = if (hasValidAnchor) with(density) { anchorBounds.width.toDp() } else 52.dp
        val btnHeightDp = if (hasValidAnchor) with(density) { anchorBounds.height.toDp() } else 48.dp

        var panelSize by remember { mutableStateOf(IntSize.Zero) }

        val panelTopPx = remember(relTop, relBottom, panelSize.height, maxHeightPx) {
            val h = panelSize.height.toFloat()
            if (h <= 0f) {
                (relTop - with(density) { 220.dp.toPx() }).coerceAtLeast(edgeMarginPx)
            } else {
                val above = relTop - gapPx - h
                val below = relBottom + gapPx
                when {
                    above >= edgeMarginPx -> above
                    below + h <= maxHeightPx - edgeMarginPx -> below
                    else -> ((maxHeightPx - h) / 2f).coerceAtLeast(edgeMarginPx)
                }
            }
        }

        // Wheel panel placed right above (or below if near top) the anchored button.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .offset { IntOffset(0, panelTopPx.roundToInt()) }
                .onSizeChanged { panelSize = it }
                .clickable(interactionSource = consumeSource, indication = null, onClick = {}),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .background(ForestSurface, RoundedCornerShape(22.dp))
                    .border(1.dp, Gold.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                panelContent()
            }
        }

        // Confirm button anchored at the EXACT coordinates of the trigger button.
        Box(
            modifier = Modifier.offset {
                IntOffset(relLeft.roundToInt(), relTop.roundToInt())
            },
        ) {
            confirmButton(btnWidthDp, btnHeightDp)
        }
    }
}
