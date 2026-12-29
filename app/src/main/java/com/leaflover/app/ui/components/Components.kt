package com.leaflover.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import android.graphics.BitmapFactory
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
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
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import java.util.Locale

enum class MainTab(val label: String, val headerTitle: String, val icon: ImageVector) {
    FAMILY("Family", "Family", Icons.Outlined.LocalFlorist),
    PLANNER("Planer", "Planer", Icons.Outlined.CalendarMonth),
    DOC("Doc", "Plant Doc", StethoscopeIcon),
    MARKET("Market", "Market", Icons.Outlined.ShoppingCart),
}

/** Opens the settings; shown as a gear button top right in every screen header. */
val LocalOpenSettings = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the Hausmeister feedback notes chat; shown directly left of the settings gear. */
val LocalOpenHausmeister = staticCompositionLocalOf<() -> Unit> { {} }

enum class StatusTone { GREEN, AMBER }

/** Painter for a bundled picture name or for the path of the user's own photo. */
@Composable
fun rememberPlantPainter(imageRes: String): Painter {
    val context = LocalContext.current
    if (imageRes.startsWith("/")) {
        val photo = remember(imageRes) {
            runCatching { BitmapFactory.decodeFile(imageRes) }.getOrNull()?.let { BitmapPainter(it.asImageBitmap()) }
        }
        return photo ?: painterResource(R.drawable.plant_generic)
    }
    val resId = remember(imageRes, context) {
        val id = if (imageRes.isBlank()) 0 else {
            context.resources.getIdentifier(imageRes, "drawable", context.packageName)
        }
        if (id != 0) id else R.drawable.plant_generic
    }
    return painterResource(resId)
}

@Composable
fun LogoMark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.logo_gold),
        contentDescription = "LeafLover",
        modifier = modifier,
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
            painter = rememberPlantPainter(imageRes),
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
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor, shape)
            .border(borderWidth, borderColor, shape)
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
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor, CircleShape)
            .border(1.dp, borderColor, CircleShape)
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

/** Small round button that floats above the content, bottom right. */
@Composable
fun FloatingRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val bg = when {
        filled && enabled -> Gold
        filled -> ForestSurfaceHigh
        else -> ForestSurfaceHigh
    }
    val border = when {
        filled && enabled -> GoldBright
        enabled -> Gold.copy(alpha = 0.6f)
        else -> ForestCardBorder
    }
    val tint = when {
        filled && enabled -> OnGold
        enabled -> Gold
        else -> SageDim
    }
    Box(
        modifier = modifier
            .shadow(6.dp, CircleShape)
            .size(48.dp)
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(1.dp, border, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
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
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(ForestBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoMark(Modifier.size(42.dp))
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.06f to Color.Black,
                                0.90f to Color.Black,
                                1.0f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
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
            CircleIconButton(
                icon = Icons.Outlined.Handyman,
                onClick = LocalOpenHausmeister.current,
                contentDescription = "Hausmeister",
            )
            Spacer(Modifier.width(8.dp))
            CircleIconButton(
                icon = Icons.Outlined.Settings,
                onClick = LocalOpenSettings.current,
                contentDescription = "Einstellungen",
            )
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
            .clip(RoundedCornerShape(50))
            .background(ForestSurfaceHigh.copy(alpha = 0.94f))
            .border(1.dp, ForestCardBorder, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    showHausmeister: Boolean = true,
    showSettings: Boolean = true,
    showDivider: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth().background(ForestBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    onClick = onBack,
                    contentDescription = "Zurück",
                )
            } else {
                LogoMark(Modifier.size(42.dp))
            }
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
            if (showHausmeister) {
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    icon = Icons.Outlined.Handyman,
                    onClick = LocalOpenHausmeister.current,
                    contentDescription = "Hausmeister",
                )
            }
            if (showSettings) {
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    icon = Icons.Outlined.Settings,
                    onClick = LocalOpenSettings.current,
                    contentDescription = "Einstellungen",
                )
            }
        }
        if (showDivider) HorizontalDivider(color = ForestDivider, thickness = 1.dp)
    }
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

@Composable
fun AppBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ForestHeader)
            .drawBehind {
                drawLine(
                    color = ForestDivider,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MainTab.entries.forEach { tab ->
                val selectedTab = tab == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(tab) }
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selectedTab) Gold else SageDim,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selectedTab) GoldBright else SageDim,
                        fontSize = 11.sp,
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
                    .clip(RoundedCornerShape(26.dp))
                    .background(ForestSurface)
                    .border(1.dp, ForestCardBorder, RoundedCornerShape(26.dp))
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
