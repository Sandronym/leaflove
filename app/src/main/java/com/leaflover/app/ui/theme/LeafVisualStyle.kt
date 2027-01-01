package com.leaflover.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Master visual control tokens for LeafLover's code-based Botanical Glass & Polaroid look.
 *
 * Adjusting just these few control colors re-themes every glass panel, specular rim glow,
 * Polaroid paper frame, caption ink, and masking/washi tape across the entire app —
 * independent of component size.
 */
@Immutable
data class LeafLookControls(
    /** 1. Primary tint of frosted botanical glass panels. */
    val glassTint: Color,
    /** 2. Luminous specular highlight for top-rim glow & subtle diagonal sheen. */
    val glassHighlight: Color,
    /** 3. Translucent outer glass border stroke. */
    val glassBorder: Color,
    /** 4. Warm instant-film Polaroid paper tone. */
    val polaroidPaper: Color,
    /** 5. Handwritten-style ink on the Polaroid bottom chin. */
    val polaroidInk: Color,
    /** 6. Semi-translucent masking / washi tape base color. */
    val tapeBase: Color,
    /** 7. Botanical accent for patterned washi tape & Polaroid leaf/heart ornament. */
    val botanicalAccent: Color,
    /** 8. Theme-harmonized wooden backboard base color behind detail Polaroids. */
    val woodBase: Color = Color(0xFF3E2F23),
    /** 9. Theme-harmonized wood grain fiber & plank shading color. */
    val woodGrain: Color = Color(0xFF231A13),
    /** Light vs. dark theme curve for alpha & shadow balancing. */
    val isLight: Boolean = false,
) {
    /** Slightly warmer paper tone toward the bottom edge of a Polaroid frame. */
    val polaroidPaperShade: Color
        get() = lerp(polaroidPaper, tapeBase, 0.22f)

    /** Subtle warm hairline border around the Polaroid outer paper edge. */
    val polaroidEdge: Color
        get() = if (isLight) Color(0x2E3B3529) else Color(0x26FFFFFF)

    /** Soft inset hairline framing the photograph inside the Polaroid. */
    val polaroidPhotoInsetBorder: Color
        get() = Color(0x241B241E)
}

/**
 * Derives a cohesive [LeafLookControls] set from any [AppThemeId] using only a handful of
 * control colors, ensuring all dark themes and the sunlit light theme stay harmonious.
 */
fun leafLookControlsFor(themeId: AppThemeId): LeafLookControls = when (themeId) {
    AppThemeId.BOTANICAL_FOREST -> LeafLookControls(
        glassTint = Color(0xFF28513E),
        glassHighlight = Color(0xFFD9EDC4),
        glassBorder = Color(0xFF8FB8A2),
        polaroidPaper = Color(0xFFF4F0E5),
        polaroidInk = Color(0xFF1D2821),
        tapeBase = Color(0xFFDFD5B5),
        botanicalAccent = Color(0xFF5D9265),
        woodBase = Color(0xFF433325),
        woodGrain = Color(0xFF231A12),
        isLight = false,
    )

    AppThemeId.MIDNIGHT_MOSS -> LeafLookControls(
        glassTint = Color(0xFF293B31),
        glassHighlight = Color(0xFFF0C7A8),
        glassBorder = Color(0xFF8BA493),
        polaroidPaper = Color(0xFFF4EFE6),
        polaroidInk = Color(0xFF1F241F),
        tapeBase = Color(0xFFDFD0B5),
        botanicalAccent = Color(0xFF6B9C74),
        woodBase = Color(0xFF3A2C23),
        woodGrain = Color(0xFF1E1612),
        isLight = false,
    )

    AppThemeId.TERRACOTTA_ATELIER -> LeafLookControls(
        glassTint = Color(0xFF423127),
        glassHighlight = Color(0xFFF5CCA8),
        glassBorder = Color(0xFFA88F7E),
        polaroidPaper = Color(0xFFF6EFE5),
        polaroidInk = Color(0xFF271D17),
        tapeBase = Color(0xFFE3D3B7),
        botanicalAccent = Color(0xFF6D9B74),
        woodBase = Color(0xFF543929),
        woodGrain = Color(0xFF2B1C13),
        isLight = false,
    )

    AppThemeId.NORDIC_SAGE -> LeafLookControls(
        glassTint = Color(0xFF21414B),
        glassHighlight = Color(0xFFD9EED6),
        glassBorder = Color(0xFF84AAB2),
        polaroidPaper = Color(0xFFF2F3EC),
        polaroidInk = Color(0xFF19272C),
        tapeBase = Color(0xFFDAD7BC),
        botanicalAccent = Color(0xFF58A48C),
        woodBase = Color(0xFF394243),
        woodGrain = Color(0xFF1E2628),
        isLight = false,
    )

    AppThemeId.ORCHID_TWILIGHT -> LeafLookControls(
        glassTint = Color(0xFF392B44),
        glassHighlight = Color(0xFFF3D5C8),
        glassBorder = Color(0xFFA28EB0),
        polaroidPaper = Color(0xFFF5F0EE),
        polaroidInk = Color(0xFF231A29),
        tapeBase = Color(0xFFE0D2C0),
        botanicalAccent = Color(0xFF6EA385),
        woodBase = Color(0xFF46323B),
        woodGrain = Color(0xFF24181E),
        isLight = false,
    )

    AppThemeId.SUNLIT_GREENHOUSE -> LeafLookControls(
        glassTint = Color(0xFF4D7B61),
        glassHighlight = Color(0xFFFFFFFF),
        glassBorder = Color(0xFF7FA58E),
        polaroidPaper = Color(0xFFFDFBF6),
        polaroidInk = Color(0xFF1C2C22),
        tapeBase = Color(0xFFE1D5B3),
        botanicalAccent = Color(0xFF3E7F5B),
        woodBase = Color(0xFFCDB492),
        woodGrain = Color(0xFF9E815D),
        isLight = true,
    )
}

/** Active visual style controls provided by [LeafLoverTheme]. */
val LocalLeafLook = staticCompositionLocalOf {
    leafLookControlsFor(AppThemeId.BOTANICAL_FOREST)
}

enum class GlassIntensity {
    /** Very restrained frosted sheen for secondary cards, headers, and chat bubbles. */
    SUBTLE,

    /** Signature botanical frosted glass card (e.g. Polaroid plant card, hero stage). */
    CARD,

    /** Compact translucent pill/chip/input bar with crisp specular rim. */
    PILL,
}

const val LEAF_GLASS_WOOD_DARK_BASE_ALPHA = 0.48f
const val LEAF_GLASS_WOOD_LIGHT_BASE_ALPHA = 0.62f

/**
 * Pure code-based, size-agnostic frosted glass surface modifier.
 *
 * Uses cached Canvas gradients + a soft top-rim specular glow + directional translucent edge
 * border (zero blur shaders -> silky 60/120fps scrolling with negligible GPU/battery impact).
 * Set [translucentOverWood] to true when placing glass cards over a wooden backboard so the
 * wood grain shines softly through in the active color scheme.
 */
fun Modifier.leafGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    intensity: GlassIntensity = GlassIntensity.SUBTLE,
    accentOverride: Color? = null,
    borderWidth: Dp = 1.dp,
    topRimGlow: Boolean = intensity != GlassIntensity.PILL,
    translucentOverWood: Boolean = false,
    woodBaseAlphaOverride: Float? = null,
): Modifier = composed {
    val look = LocalLeafLook.current
    val baseBg = ForestSurface
    val tint = if (accentOverride != null) {
        lerp(look.glassTint, accentOverride, if (look.isLight) 0.24f else 0.30f)
    } else {
        look.glassTint
    }
    val highlight = if (accentOverride != null) {
        lerp(look.glassHighlight, accentOverride, 0.35f)
    } else {
        look.glassHighlight
    }
    val borderBase = if (accentOverride != null) {
        lerp(look.glassBorder, accentOverride, 0.55f)
    } else {
        look.glassBorder
    }

    this
        .clip(shape)
        .drawWithCache {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val outline = shape.createOutline(size, layoutDirection, this)
            val strokePx = borderWidth.toPx()

            val (topLeftAlpha, bottomRightAlpha, sheenAlpha, glowAlpha, borderTopAlpha, borderBottomAlpha) =
                if (look.isLight) {
                    when (intensity) {
                        GlassIntensity.CARD -> if (translucentOverWood) {
                            GlassAlphas(0.14f, 0.07f, 0.34f, 0.28f, 0.50f, 0.24f)
                        } else {
                            GlassAlphas(0.16f, 0.08f, 0.42f, 0.34f, 0.48f, 0.22f)
                        }
                        GlassIntensity.SUBTLE -> GlassAlphas(0.10f, 0.04f, 0.32f, 0.22f, 0.36f, 0.16f)
                        GlassIntensity.PILL -> GlassAlphas(0.12f, 0.06f, 0.28f, 0.16f, 0.42f, 0.20f)
                    }
                } else {
                    when (intensity) {
                        GlassIntensity.CARD -> if (translucentOverWood) {
                            GlassAlphas(0.36f, 0.18f, 0.10f, 0.24f, 0.56f, 0.22f)
                        } else {
                            GlassAlphas(0.56f, 0.28f, 0.12f, 0.26f, 0.52f, 0.18f)
                        }
                        GlassIntensity.SUBTLE -> GlassAlphas(0.26f, 0.12f, 0.06f, 0.14f, 0.32f, 0.11f)
                        GlassIntensity.PILL -> GlassAlphas(0.38f, 0.18f, 0.08f, 0.12f, 0.38f, 0.14f)
                    }
                }

            val baseFill = if (look.isLight) {
                val alpha = when {
                    translucentOverWood && intensity == GlassIntensity.CARD ->
                        (woodBaseAlphaOverride ?: LEAF_GLASS_WOOD_LIGHT_BASE_ALPHA).coerceIn(0.08f, 0.98f)
                    intensity == GlassIntensity.CARD -> 0.90f
                    else -> 0.86f
                }
                baseBg.copy(alpha = alpha)
            } else {
                val alpha = when {
                    translucentOverWood && intensity == GlassIntensity.CARD ->
                        (woodBaseAlphaOverride ?: LEAF_GLASS_WOOD_DARK_BASE_ALPHA).coerceIn(0.08f, 0.98f)
                    intensity == GlassIntensity.CARD -> 0.72f
                    else -> 0.82f
                }
                baseBg.copy(alpha = alpha)
            }

            val tintGradient = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to tint.copy(alpha = topLeftAlpha),
                    0.52f to tint.copy(alpha = (topLeftAlpha + bottomRightAlpha) * 0.48f),
                    1.0f to tint.copy(alpha = bottomRightAlpha),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            )

            val sheenGradient = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to highlight.copy(alpha = sheenAlpha),
                    0.38f to highlight.copy(alpha = sheenAlpha * 0.25f),
                    1.0f to Color.Transparent,
                ),
                start = Offset(w * 0.15f, 0f),
                end = Offset(w * 0.85f, h * 0.85f),
            )

            val topGlowBrush = if (topRimGlow) {
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to highlight.copy(alpha = glowAlpha),
                        0.55f to highlight.copy(alpha = glowAlpha * 0.28f),
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(w * 0.52f, 0f),
                    radius = (w * 0.48f).coerceAtLeast(h * 0.42f),
                )
            } else {
                null
            }

            val borderBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to borderBase.copy(alpha = borderTopAlpha),
                    0.35f to highlight.copy(alpha = borderTopAlpha * 0.85f),
                    0.75f to borderBase.copy(alpha = borderBottomAlpha),
                    1.0f to borderBase.copy(alpha = borderBottomAlpha * 0.75f),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            )

            val rimPath: Path? = when (outline) {
                is Outline.Generic -> outline.path
                else -> null
            }

            onDrawBehind {
                // 1. Grounded translucent base so readability stays high on any screen
                drawRect(color = baseFill)
                // 2. Botanical frosted glass tint gradient
                drawRect(brush = tintGradient)
                // 3. Soft diagonal specular glass reflection
                drawRect(brush = sheenGradient)
                // 4. Subtle top-edge specular glow (signature highlight from mockup)
                if (topGlowBrush != null) {
                    drawRect(
                        brush = topGlowBrush,
                        topLeft = Offset.Zero,
                        size = Size(w, (h * 0.45f).coerceAtLeast(18f)),
                    )
                }
                // 5. Crisp directional glass border
                if (strokePx > 0f) {
                    val half = strokePx / 2f
                    when (outline) {
                        is Outline.Rectangle -> drawRect(
                            brush = borderBrush,
                            topLeft = Offset(half, half),
                            size = Size(w - strokePx, h - strokePx),
                            style = Stroke(width = strokePx),
                        )

                        is Outline.Rounded -> {
                            val rr = outline.roundRect
                            drawRoundRect(
                                brush = borderBrush,
                                topLeft = Offset(half, half),
                                size = Size(w - strokePx, h - strokePx),
                                cornerRadius = CornerRadius(
                                    x = (rr.topLeftCornerRadius.x - half).coerceAtLeast(0f),
                                    y = (rr.topLeftCornerRadius.y - half).coerceAtLeast(0f),
                                ),
                                style = Stroke(width = strokePx),
                            )
                        }

                        is Outline.Generic -> if (rimPath != null) {
                            drawPath(
                                path = rimPath,
                                brush = borderBrush,
                                style = Stroke(width = strokePx),
                            )
                        }
                    }
                }
            }
        }
}

private data class GlassAlphas(
    val topLeft: Float,
    val bottomRight: Float,
    val sheen: Float,
    val topGlow: Float,
    val borderTop: Float,
    val borderBottom: Float,
)
