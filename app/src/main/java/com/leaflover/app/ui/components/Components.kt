package com.leaflover.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.leaflover.app.R
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.painter.BitmapPainter
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipAmberText
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.ChipGreenText
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCard
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.LeafGreen
import com.leaflover.app.ui.theme.LocalLeafLook
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass
import com.leaflover.app.ui.theme.settingsGearTint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

enum class MainTab(val label: String, val headerTitle: String, val icon: ImageVector) {
    FAMILY("Family", "Family", Icons.Outlined.LocalFlorist),
    PLANNER("Planer", "Planer", Icons.Outlined.CalendarMonth),
    DOC("Doc", "Plant Doc", StethoscopeIcon),
    MARKET("Market", "Market", Icons.Outlined.ShoppingCart),
}

/** Opens the settings; shown as a gear button top right in every screen header. */
val LocalOpenSettings = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the Hausmeister feedback notes chat; shown as topmost floating button. */
val LocalOpenHausmeister = staticCompositionLocalOf<() -> Unit> { {} }

/** Controls whether the floating Hausmeister button is visible (configurable in Backroom). */
val LocalShowHausmeister = staticCompositionLocalOf { true }

/** Opens the protected Backroom login when long-pressing the LeafLover mascot in any uniform header. */
val LocalOpenBackroom = staticCompositionLocalOf<() -> Unit> { {} }

enum class StatusTone { GREEN, AMBER }

/** Zero-allocation static lookup for bundled plant drawables (avoids reflection via getIdentifier). */
private fun bundledPlantDrawableRes(imageRes: String): Int = when (imageRes) {
    "plant_brian" -> R.drawable.plant_brian
    "hero_brian" -> R.drawable.hero_brian
    "plant_freddy" -> R.drawable.plant_freddy
    "plant_luna" -> R.drawable.plant_luna
    "plant_generic", "" -> R.drawable.plant_generic
    else -> R.drawable.plant_generic
}

/**
 * Painter for a bundled picture name or a local user photo path.
 * Never decodes bitmaps on the UI thread: checks [LocalBitmapCache] in O(1) first and
 * decodes downsampled copies off-thread on cache miss.
 */
@Composable
fun rememberPlantPainter(
    imageRes: String,
    maxEdgePx: Int = 480,
): Painter {
    if (imageRes.startsWith("/")) {
        val cached = LocalBitmapCache.peek(imageRes, maxEdgePx)
        val loaded by produceState(initialValue = cached, key1 = imageRes, key2 = maxEdgePx) {
            if (value == null) {
                value = LocalBitmapCache.load(imageRes, maxEdgePx)
            }
        }
        val bitmap = loaded
        if (bitmap != null) {
            return remember(bitmap) { BitmapPainter(bitmap) }
        }
        return painterResource(R.drawable.plant_generic)
    }
    if (imageRes.startsWith("http://") || imageRes.startsWith("https://")) {
        val context = LocalContext.current
        val edge = maxEdgePx.coerceIn(160, 640)
        val cached = ProductImageCache.peek(imageRes, edge)
        val loaded by produceState(initialValue = cached, key1 = imageRes, key2 = edge) {
            if (value == null) {
                value = ProductImageCache.load(context, imageRes, edge)
            }
        }
        val bitmap = loaded
        if (bitmap != null) {
            return remember(bitmap) { BitmapPainter(bitmap) }
        }
        return painterResource(R.drawable.plant_generic)
    }
    return painterResource(bundledPlantDrawableRes(imageRes))
}

/**
 * Animated LeafLover mascot matching `logo_gold.png`.
 * - Gently blinks on its own every ~16s
 * - On tap: closes both eyes into happy curved arcs and happily wiggles the top leaves
 * - On long-press (when provided): triggers haptic feedback and opens the Backroom login
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogoMark(
    modifier: Modifier = Modifier,
    interactive: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
) {
    val accent = Gold
    val fillSheen = Gold.copy(alpha = 0.08f)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val eyeClose = remember { Animatable(0f) } // 0 = open oval eyes, 1 = happy closed arcs
    val leafWiggle = remember { Animatable(0f) } // degrees around stem base
    val bounceScale = remember { Animatable(1f) }
    var reactionNonce by remember { mutableIntStateOf(0) }

    // Subtle spontaneous blink paused automatically whenever the app is not RESUMED (0 background wakeups).
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(interactive, lifecycleOwner) {
        if (!interactive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(17_500L)
                if (eyeClose.value < 0.05f) {
                    eyeClose.animateTo(1f, tween(95))
                    delay(80L)
                    eyeClose.animateTo(0f, tween(130))
                }
            }
        }
    }

    // Happy reaction on tap: both eyes close with satisfied arcs & leaves wiggle joyfully.
    LaunchedEffect(reactionNonce) {
        if (reactionNonce == 0) return@LaunchedEffect
        launch {
            eyeClose.snapTo(0f)
            eyeClose.animateTo(1f, tween(105, easing = FastOutSlowInEasing))
            delay(380L)
            eyeClose.animateTo(0f, tween(160, easing = FastOutSlowInEasing))
        }
        launch {
            bounceScale.animateTo(1.07f, tween(110, easing = FastOutSlowInEasing))
            bounceScale.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
        launch {
            leafWiggle.animateTo(-15f, tween(85, easing = FastOutSlowInEasing))
            leafWiggle.animateTo(15f, tween(100, easing = FastOutSlowInEasing))
            leafWiggle.animateTo(-10f, tween(90, easing = FastOutSlowInEasing))
            leafWiggle.animateTo(8f, tween(85, easing = FastOutSlowInEasing))
            leafWiggle.animateTo(-4f, tween(70, easing = FastOutSlowInEasing))
            leafWiggle.animateTo(0f, tween(80, easing = FastOutSlowInEasing))
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val gestureMod = if (interactive || onClick != null || onLongPress != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                reactionNonce++
                onClick?.invoke()
            },
            onLongClick = onLongPress?.let { open ->
                {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        leafWiggle.animateTo(10f, tween(60))
                        leafWiggle.animateTo(0f, tween(80))
                    }
                    open()
                }
            },
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = bounceScale.value
                scaleY = bounceScale.value
            }
            .then(gestureMod)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val strokePx = (w * 0.048f).coerceAtLeast(1.8f)
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val eyeStroke = Stroke(width = strokePx * 0.92f, cap = StrokeCap.Round)
                val stemPivot = Offset(w * 0.50f, h * 0.37f)

                // Precompute all static geometry once per layout size (zero per-frame Path allocations).
                val stemPath = Path().apply {
                    moveTo(w * 0.51f, h * 0.39f)
                    quadraticTo(w * 0.50f, h * 0.33f, w * 0.495f, h * 0.31f)
                }
                val leftLeaf = Path().apply {
                    moveTo(w * 0.495f, h * 0.31f)
                    cubicTo(w * 0.32f, h * 0.31f, w * 0.24f, h * 0.19f, w * 0.255f, h * 0.06f)
                    cubicTo(w * 0.40f, h * 0.06f, w * 0.505f, h * 0.16f, w * 0.495f, h * 0.31f)
                    close()
                }
                val vein = Path().apply {
                    moveTo(w * 0.49f, h * 0.30f)
                    quadraticTo(w * 0.43f, h * 0.22f, w * 0.365f, h * 0.165f)
                }
                val rightLeaf = Path().apply {
                    moveTo(w * 0.505f, h * 0.31f)
                    cubicTo(w * 0.51f, h * 0.19f, w * 0.59f, h * 0.12f, w * 0.705f, h * 0.13f)
                    cubicTo(w * 0.705f, h * 0.25f, w * 0.625f, h * 0.315f, w * 0.505f, h * 0.31f)
                    close()
                }
                val headPath = Path().apply {
                    moveTo(w * 0.35f, h * 0.355f)
                    cubicTo(w * 0.18f, h * 0.38f, w * 0.12f, h * 0.52f, w * 0.135f, h * 0.66f)
                    cubicTo(w * 0.145f, h * 0.755f, w * 0.21f, h * 0.815f, w * 0.28f, h * 0.835f)
                    lineTo(w * 0.28f, h * 0.94f)
                    lineTo(w * 0.415f, h * 0.855f)
                    lineTo(w * 0.63f, h * 0.855f)
                    cubicTo(w * 0.795f, h * 0.855f, w * 0.875f, h * 0.74f, w * 0.875f, h * 0.60f)
                    cubicTo(w * 0.875f, h * 0.455f, w * 0.785f, h * 0.365f, w * 0.645f, h * 0.355f)
                }
                val leftEye = Offset(w * 0.375f, h * 0.57f)
                val rightEye = Offset(w * 0.625f, h * 0.57f)
                val dynamicArc = Path()
                val dynamicSmile = Path()

                onDrawBehind {
                    rotate(degrees = leafWiggle.value, pivot = stemPivot) {
                        drawPath(stemPath, color = accent, style = stroke)
                        drawPath(leftLeaf, color = fillSheen)
                        drawPath(leftLeaf, color = accent, style = stroke)
                        drawPath(vein, color = accent, style = stroke)
                        drawPath(rightLeaf, color = fillSheen)
                        drawPath(rightLeaf, color = accent, style = stroke)
                    }
                    drawPath(headPath, color = accent, style = stroke)

                    val close = eyeClose.value.coerceIn(0f, 1f)
                    if (close < 0.62f) {
                        val openRatio = (1f - close / 0.62f).coerceIn(0.15f, 1f)
                        val rx = w * 0.036f
                        val ry = h * 0.044f * openRatio
                        val eyeSize = Size(rx * 2f, ry * 2f)
                        drawOval(color = accent, topLeft = Offset(leftEye.x - rx, leftEye.y - ry), size = eyeSize)
                        drawOval(color = accent, topLeft = Offset(rightEye.x - rx, rightEye.y - ry), size = eyeSize)
                    } else {
                        val arcLift = h * 0.032f * ((close - 0.62f) / 0.38f).coerceIn(0.35f, 1f)
                        val halfSpan = w * 0.052f
                        dynamicArc.reset()
                        dynamicArc.moveTo(leftEye.x - halfSpan, leftEye.y + arcLift * 0.35f)
                        dynamicArc.quadraticTo(leftEye.x, leftEye.y - arcLift * 1.15f, leftEye.x + halfSpan, leftEye.y + arcLift * 0.35f)
                        drawPath(dynamicArc, color = accent, style = eyeStroke)
                        dynamicArc.reset()
                        dynamicArc.moveTo(rightEye.x - halfSpan, rightEye.y + arcLift * 0.35f)
                        dynamicArc.quadraticTo(rightEye.x, rightEye.y - arcLift * 1.15f, rightEye.x + halfSpan, rightEye.y + arcLift * 0.35f)
                        drawPath(dynamicArc, color = accent, style = eyeStroke)
                    }

                    val smileExtra = close * w * 0.014f
                    dynamicSmile.reset()
                    dynamicSmile.moveTo(w * 0.415f - smileExtra, h * 0.665f)
                    dynamicSmile.quadraticTo(w * 0.50f, h * (0.735f + close * 0.015f), w * 0.585f + smileExtra, h * 0.665f)
                    drawPath(dynamicSmile, color = accent, style = stroke)
                }
            },
    )
}

@Composable
fun PlantAvatar(
    imageRes: String,
    size: Dp,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    borderWidth: Dp = 2.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Cream, CircleShape)
            .then(
                if (borderColor != null) {
                    Modifier.border(borderWidth, borderColor, CircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = rememberPlantPainter(imageRes, maxEdgePx = 240),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (borderColor != null) borderWidth else 0.dp)
                .clip(CircleShape),
        )
    }
}

@Composable
fun ForestCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = ForestCard,
    borderColor: Color = ForestCardBorder,
    borderWidth: Dp = 1.dp,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    glass: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaceMod = if (glass) {
        Modifier.leafGlass(
            shape = shape,
            intensity = GlassIntensity.SUBTLE,
            borderWidth = borderWidth,
            topRimGlow = true,
        )
    } else {
        Modifier
            .clip(shape)
            .background(backgroundColor, shape)
            .border(borderWidth, borderColor, shape)
    }
    Column(
        modifier = modifier
            .then(surfaceMod)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    containerColor: Color = if (filled) Gold else Color.Transparent,
    contentColor: Color = if (filled) OnGold else Gold,
    borderColor: Color = if (filled) Color.Transparent else Gold,
    enabled: Boolean = true,
    height: Dp = 42.dp,
    horizontalPadding: Dp = 16.dp,
    fontSize: TextUnit = 14.sp,
    maxLines: Int = 1,
) {
    val shape = RoundedCornerShape(50)
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = modifier
            .heightIn(min = height)
            .clip(shape)
            .background(containerColor.copy(alpha = containerColor.alpha * alpha), shape)
            .then(
                if (filled) {
                    Modifier
                } else {
                    Modifier.border(1.dp, borderColor.copy(alpha = alpha), shape)
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = alpha),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentColor.copy(alpha = alpha),
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = maxLines,
            textAlign = TextAlign.Center,
            lineHeight = if (maxLines > 1) 17.sp else 16.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun StatusChip(
    text: String,
    icon: ImageVector,
    tone: StatusTone,
    modifier: Modifier = Modifier,
) {
    val bg = if (tone == StatusTone.GREEN) ChipGreenBg else ChipAmberBg
    val fg = if (tone == StatusTone.GREEN) ChipGreenText else ChipAmberText
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = Gold,
    backgroundColor: Color = ForestSurface,
    borderColor: Color = ForestCardBorder,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    shadowElevation: Dp = 0.dp,
) {
    Box(
        modifier = modifier
            .then(if (shadowElevation > 0.dp) Modifier.shadow(shadowElevation, CircleShape) else Modifier)
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor, CircleShape)
            .then(if (borderColor.alpha > 0f) Modifier.border(1.dp, borderColor, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Unified circular frosted-glass action button built purely from the active theme scheme
 * (`LocalLeafLook` + general palette tokens) — zero legacy fills or ad-hoc color overrides.
 * Used uniformly for Watering, Send, Chat, Add, Search, Calendar, and Frontroom Hausmeister.
 */
@Composable
fun FloatingRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp,
    shadowElevation: Dp = 6.dp,
    onLongClick: (() -> Unit)? = null,
) {
    FloatingRoundButtonSurface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = size,
        shadowElevation = shadowElevation,
        onLongClick = onLongClick,
    ) { iconTint ->
        Icon(icon, contentDescription, tint = iconTint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Shared circular frosted-glass surface & semantic icon tint for all round theme action buttons
 * (including morphing animated icons such as the stationary bottom tab FAB).
 */
@Composable
fun FloatingRoundButtonSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    shadowElevation: Dp = 6.dp,
    onLongClick: (() -> Unit)? = null,
    content: @Composable (iconTint: Color) -> Unit,
) {
    val iconTint = if (enabled) Gold else SageDim
    val gestureModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { if (enabled) onClick() },
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(enabled = enabled, onClick = onClick)
    }
    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled || onLongClick != null) 1f else 0.62f }
            .then(if (shadowElevation > 0.dp) Modifier.shadow(shadowElevation, CircleShape) else Modifier)
            .size(size)
            .leafGlass(
                shape = CircleShape,
                intensity = GlassIntensity.PILL,
                accentOverride = Gold,
                borderWidth = 1.dp,
                topRimGlow = false,
            )
            .then(gestureModifier),
        contentAlignment = Alignment.Center,
    ) {
        content(iconTint)
    }
}

/** Floating frosted-glass smiley circle used on the headerless plant detail screen. */
@Composable
fun FloatingGlassLogoButton(
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .shadow(7.dp, CircleShape)
            .size(50.dp)
            .leafGlass(
                shape = CircleShape,
                intensity = GlassIntensity.CARD,
                accentOverride = Gold,
                borderWidth = 1.dp,
                topRimGlow = true,
            ),
        contentAlignment = Alignment.Center,
    ) {
        LogoMark(
            modifier = Modifier.size(38.dp),
            interactive = true,
            onClick = onClick,
            onLongPress = onLongPress,
        )
    }
}

/** Topmost floating caretaker button used across Frontroom screens (bottom-right cluster). */
@Composable
fun FloatingHausmeisterButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = LocalOpenHausmeister.current,
) {
    if (LocalShowHausmeister.current) {
        FloatingRoundButton(
            icon = Icons.Outlined.Handyman,
            contentDescription = "Hausmeister",
            onClick = onClick,
            modifier = modifier,
        )
    }
}

/**
 * Uniform stationary header shared by all 4 main tabs.
 * Logo and right-side buttons remain fixed while only the tab title slides in/out
 * through a transparent edge gradient once the swipe settles (debounced switch).
 */
@Composable
fun SharedMainHeader(
    selectedTab: MainTab,
    onLogoClick: (() -> Unit)? = null,
    onLogoLongPress: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(ForestBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoMark(
                modifier = Modifier.size(42.dp),
                interactive = true,
                onClick = onLogoClick,
                onLongPress = onLogoLongPress,
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val enterOffset: (Int) -> Int = { full -> if (forward) (full * 0.55f).toInt() else -(full * 0.55f).toInt() }
                        val exitOffset: (Int) -> Int = { full -> if (forward) -(full * 0.55f).toInt() else (full * 0.55f).toInt() }
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing), enterOffset) + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing), exitOffset) + fadeOut(tween(180)))
                    },
                    label = "mainTabHeaderTitle",
                ) { tab ->
                    Text(
                        text = tab.headerTitle,
                        color = Cream,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 31.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            HeaderSettingsButton()
        }
        HorizontalDivider(color = ForestDivider, thickness = 1.dp)
    }
}

/** Narrow status pill that stays put while the list scrolls underneath. */
@Composable
fun FloatingStatus(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Cream,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .leafGlass(shape = RoundedCornerShape(50), intensity = GlassIntensity.PILL, topRimGlow = false)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/**
 * Uniform LeafLover screen header used across all app screens (except Backroom & Hausmeister).
 * - By default shows the animated LeafLover smiley on the far left (short-tap = back, long-press = Backroom),
 *   optional leading content (e.g. round plant avatar in Plant Chat), bold title, and a minimal Settings gear on the right.
 *   The Hausmeister button is a topmost floating action button instead of part of the header.
 * - Pass [useBackArrow] = true only for dedicated exception screens (e.g. Hausmeister).
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    useBackArrow: Boolean = false,
    showHausmeister: Boolean = true,
    showSettings: Boolean = true,
    showDivider: Boolean = true,
    leadingAfterLogo: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val openBackroom = LocalOpenBackroom.current
    Column(modifier = modifier.fillMaxWidth().background(ForestBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (useBackArrow && onBack != null) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    onClick = onBack,
                    contentDescription = "Zurück",
                )
            } else {
                LogoMark(
                    modifier = Modifier.size(42.dp),
                    interactive = true,
                    onClick = onBack,
                    onLongPress = openBackroom,
                )
            }
            leadingAfterLogo()
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                color = Cream,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 31.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
            if (showSettings) {
                Spacer(Modifier.width(8.dp))
                HeaderSettingsButton()
            }
        }
        if (showDivider) HorizontalDivider(color = ForestDivider, thickness = 1.dp)
    }
}

/** Minimal header gear: no card background or border, only subtly lifted from the header. */
@Composable
fun HeaderSettingsButton() {
    CircleIconButton(
        icon = Icons.Outlined.Settings,
        onClick = LocalOpenSettings.current,
        contentDescription = "Einstellungen",
        tint = settingsGearTint(ForestHeader, LeafGreen),
        backgroundColor = Color.Transparent,
        borderColor = Color.Transparent,
        shadowElevation = 3.dp,
    )
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = Gold,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(Locale.GERMAN),
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
    }
}

fun Modifier.dashedBorder(
    color: Color,
    radius: Dp,
    strokeWidth: Dp = 1.dp,
    dashLength: Dp = 8.dp,
    gapLength: Dp = 6.dp,
): Modifier = drawBehind {
    val strokePx = strokeWidth.toPx()
    val stroke = Stroke(
        width = strokePx,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), gapLength.toPx()), 0f),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(strokePx / 2f, strokePx / 2f),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = stroke,
    )
}

// S24 exact bottom-bar active tab frame (5.4545 dp/mm):
// Top edge stays fixed at 5.dp; frame grows +1 mm (5.45 dp) top + +2 mm (10.91 dp) bottom downward (+16.4 dp total),
// and shrinks 2 mm (10.91 dp) on both left & right (3.dp -> 13.9.dp horizontal inset), with icon & label centered.
const val BOTTOM_BAR_TOP_OFFSET_DP = 5f
const val BOTTOM_BAR_ACTIVE_HEIGHT_DP = 57.4f
const val BOTTOM_BAR_TAB_HORIZONTAL_INSET_DP = 13.9f

@Composable
fun AppBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<MainTab> = MainTab.entries,
) {
    val look = LocalLeafLook.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ForestHeader)
            .drawBehind {
                drawLine(
                    brush = Brush.horizontalGradient(
                        0.0f to ForestDivider,
                        0.5f to look.glassHighlight.copy(alpha = if (look.isLight) 0.45f else 0.28f),
                        1.0f to ForestDivider,
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = BOTTOM_BAR_TOP_OFFSET_DP.dp, bottom = 1.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selectedTab = tab == selected
                val itemShape = RoundedCornerShape(13.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = BOTTOM_BAR_TAB_HORIZONTAL_INSET_DP.dp)
                        .height(BOTTOM_BAR_ACTIVE_HEIGHT_DP.dp)
                        .then(
                            if (selectedTab) {
                                Modifier.leafGlass(
                                    shape = itemShape,
                                    intensity = GlassIntensity.PILL,
                                    borderWidth = 0.8.dp,
                                    topRimGlow = false,
                                )
                            } else {
                                Modifier.clip(itemShape)
                            },
                        )
                        .clickable { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selectedTab) Gold else SageDim,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = tab.label,
                        color = if (selectedTab) GoldBright else SageDim,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = if (selectedTab) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
fun ForestDialog(
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .leafGlass(
                        shape = RoundedCornerShape(26.dp),
                        intensity = GlassIntensity.SUBTLE,
                        borderWidth = 1.dp,
                        topRimGlow = true,
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Text(
                    text = title,
                    color = Cream,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 26.sp,
                )
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

@Composable
fun ForestTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label, color = Sage) },
        placeholder = if (placeholder != null) {
            { Text(placeholder, color = SageDim) }
        } else {
            null
        },
        singleLine = singleLine,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Cream,
            unfocusedTextColor = Cream,
            focusedContainerColor = ForestBg,
            unfocusedContainerColor = ForestBg,
            focusedBorderColor = Gold,
            unfocusedBorderColor = ForestCardBorder,
            cursorColor = Gold,
            focusedLabelColor = Gold,
            unfocusedLabelColor = Sage,
        ),
    )
}

@Composable
fun GoldSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Gold,
            checkedBorderColor = Gold,
            uncheckedThumbColor = Sage,
            uncheckedTrackColor = ForestSurfaceHigh,
            uncheckedBorderColor = ForestCardBorder,
        ),
    )
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Cream, fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp)
            if (subtitle != null) {
                Text(subtitle, color = Sage, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}
