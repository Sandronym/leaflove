package com.leaflover.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun colorSchemeFor(themeId: AppThemeId) = with(themeId.palette) {
    if (themeId.isLight) {
        lightColorScheme(
            primary = gold,
            onPrimary = onGold,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = goldBright,
            secondary = leafGreen,
            onSecondary = onGold,
            tertiary = goldBright,
            onTertiary = onGold,
            background = bg,
            onBackground = cream,
            surface = surface,
            onSurface = cream,
            surfaceVariant = card,
            onSurfaceVariant = sage,
            outline = cardBorder,
            outlineVariant = divider,
            error = danger,
            onError = onGold,
            scrim = Color(0x99000000),
        )
    } else {
        darkColorScheme(
            primary = gold,
            onPrimary = onGold,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = goldBright,
            secondary = leafGreen,
            onSecondary = bg,
            tertiary = goldBright,
            onTertiary = onGold,
            background = bg,
            onBackground = cream,
            surface = surface,
            onSurface = cream,
            surfaceVariant = card,
            onSurfaceVariant = sage,
            outline = cardBorder,
            outlineVariant = divider,
            error = danger,
            onError = bg,
            scrim = Color(0xCC000000),
        )
    }
}

private val BotanicalTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

private val BotanicalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun LeafLoverTheme(
    themeId: AppThemeId = AppThemeId.BOTANICAL_FOREST,
    lookControlsOverride: LeafLookControls? = null,
    content: @Composable () -> Unit,
) {
    ActivePalette = themeId.palette
    val lookControls = remember(themeId, lookControlsOverride) {
        lookControlsOverride ?: leafLookControlsFor(themeId)
    }
    CompositionLocalProvider(LocalLeafLook provides lookControls) {
        MaterialTheme(
            colorScheme = colorSchemeFor(themeId),
            typography = BotanicalTypography,
            shapes = BotanicalShapes,
            content = content,
        )
    }
}
