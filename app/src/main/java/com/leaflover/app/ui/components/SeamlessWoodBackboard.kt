package com.leaflover.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.leaflover.app.ui.theme.LocalLeafLook
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

/**
 * Wraps an unbounded pager page-position [scrollPages] into a seamless periodic offset in
 * `[0, periodPages)` (default `periodPages = 2f`, i.e., repeating seamlessly every 2 screens).
 */
fun seamlessTexturePhase(scrollPages: Float, periodPages: Float = 2f): Float {
    val p = periodPages.coerceAtLeast(1f)
    val mod = scrollPages % p
    return if (mod < 0f) mod + p else mod
}

/**
 * Evaluates a strictly periodic wood-grain displacement (`f(u) == f(u + period)`) so left and
 * right boundaries tile with zero discontinuity across infinite side-sliding.
 */
internal fun periodicWoodWave(
    u: Float,
    period: Float,
    phaseA: Float,
    phaseB: Float,
    amplitude: Float,
): Float {
    val t = TWO_PI * (u / period)
    return (
        sin(t * 1f + phaseA) * 0.46f +
            sin(t * 2f + phaseB) * 0.30f +
            cos(t * 3f + phaseA * 1.3f) * 0.16f +
            sin(t * 5f + phaseB * 0.7f) * 0.08f
        ) * amplitude
}

/**
 * Procedural, theme-harmonized wooden backboard behind the plant detail Polaroid.
 *
 * Uses a **2× screen-width seamless periodic texture** so swiping left/right across plants
 * glides continuously across one unbroken wooden gallery wall that repeats only every 2 plants
 * with mathematically zero seam.
 *
 * Reads [scrollPagesProvider] exclusively during the draw phase -> zero recompositions while swiping!
 */
@Composable
fun SeamlessWoodBackboard(
    scrollPagesProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val look = LocalLeafLook.current
    val base = look.woodBase
    val grain = look.woodGrain
    val warmHighlight = remember(base, look.glassHighlight, look.isLight) {
        lerp(base, look.glassHighlight, if (look.isLight) 0.34f else 0.16f)
    }
    val plankTones = remember(base, grain, warmHighlight) {
        listOf(
            lerp(base, warmHighlight, 0.10f),
            lerp(base, grain, 0.12f),
            lerp(base, warmHighlight, 0.04f),
            lerp(base, grain, 0.18f),
        )
    }
    val reusablePath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val period = w * 2f // Repeats every 2 full plant screens!
        val phasePx = seamlessTexturePhase(scrollPagesProvider(), periodPages = 2f) * w

        // 1. Four horizontal wooden planks spanning full width with subtle tone variation
        val plankCount = plankTones.size
        val plankH = h / plankCount
        for (p in 0 until plankCount) {
            val top = p * plankH
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to lerp(plankTones[p], warmHighlight, 0.08f),
                        0.5f to plankTones[p],
                        1.0f to lerp(plankTones[p], grain, 0.16f),
                    ),
                    startY = top,
                    endY = top + plankH,
                ),
                topLeft = Offset(0f, top),
                size = Size(w, plankH + 1f),
            )
        }

        // 2. Seamless periodic wood-grain lines (strict integer harmonics over period = 2 * w)
        val steps = 40
        val dx = w / steps
        val grainLinesPerPlank = 6
        for (p in 0 until plankCount) {
            val plankTop = p * plankH
            for (lineIdx in 0 until grainLinesPerPlank) {
                val baseY = plankTop + (lineIdx + 0.5f) * (plankH / grainLinesPerPlank)
                val phaseA = p * 1.9f + lineIdx * 0.85f
                val phaseB = p * 0.7f + lineIdx * 1.45f
                val amp = plankH * (0.075f + (lineIdx % 3) * 0.032f)
                val strokeAlpha = if (lineIdx % 2 == 0) 0.24f else 0.13f
                val strokeColor = if (lineIdx == 2) warmHighlight.copy(alpha = 0.12f) else grain.copy(alpha = strokeAlpha)
                val strokeWidth = if (lineIdx % 3 == 0) 2.2f else 1.3f

                reusablePath.reset()
                for (s in 0..steps) {
                    val x = s * dx
                    val u = (x + phasePx) % period
                    val y = (baseY + periodicWoodWave(u, period, phaseA, phaseB, amp))
                        .coerceIn(plankTop + 1f, plankTop + plankH - 1f)
                    if (s == 0) reusablePath.moveTo(x, y) else reusablePath.lineTo(x, y)
                }
                drawPath(
                    path = reusablePath,
                    color = strokeColor,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        // 3. Periodic vertical plank butt-joints & subtle wood knots across the 2W seamless span
        val joints = listOf(
            // (plankIndex, normalizedU in [0, 1) of period=2W)
            0 to 0.18f,
            0 to 0.69f,
            1 to 0.42f,
            1 to 0.91f,
            2 to 0.27f,
            2 to 0.76f,
            3 to 0.09f,
            3 to 0.58f,
        )
        joints.forEach { (p, normU) ->
            val rawX = ((normU * period - phasePx) % period + period) % period
            if (rawX in -4f..(w + 4f)) {
                val top = p * plankH
                drawLine(
                    color = grain.copy(alpha = 0.34f),
                    start = Offset(rawX, top),
                    end = Offset(rawX, top + plankH),
                    strokeWidth = 1.6f,
                )
                drawLine(
                    color = warmHighlight.copy(alpha = 0.12f),
                    start = Offset(rawX + 1.5f, top),
                    end = Offset(rawX + 1.5f, top + plankH),
                    strokeWidth = 1.0f,
                )
            }
        }

        val knots = listOf(
            // (plankIndex, normalizedU in [0, 1), yFrac, rxFrac, ryFrac)
            Triple(0, 0.33f, 0.52f),
            Triple(1, 0.79f, 0.44f),
            Triple(2, 0.14f, 0.60f),
            Triple(2, 0.61f, 0.38f),
            Triple(3, 0.46f, 0.55f),
        )
        knots.forEach { (p, normU, yFrac) ->
            val rawX = ((normU * period - phasePx) % period + period) % period
            val rx = plankH * 0.42f
            val ry = plankH * 0.15f
            if (rawX in (-rx * 1.5f)..(w + rx * 1.5f)) {
                val cy = p * plankH + plankH * yFrac
                // Outer ring
                drawOval(
                    color = grain.copy(alpha = 0.22f),
                    topLeft = Offset(rawX - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.6f),
                )
                // Inner core
                drawOval(
                    color = grain.copy(alpha = 0.30f),
                    topLeft = Offset(rawX - rx * 0.46f, cy - ry * 0.48f),
                    size = Size(rx * 0.92f, ry * 0.96f),
                )
            }
        }

        // 4. Horizontal tongue-and-groove bevel seams between planks
        for (p in 1 until plankCount) {
            val seamY = p * plankH
            drawLine(
                color = grain.copy(alpha = 0.48f),
                start = Offset(0f, seamY),
                end = Offset(w, seamY),
                strokeWidth = 2.0f,
            )
            drawLine(
                color = warmHighlight.copy(alpha = 0.14f),
                start = Offset(0f, seamY + 1.8f),
                end = Offset(w, seamY + 1.8f),
                strokeWidth = 1.1f,
            )
        }

        // 5. Soft gallery overhead light + subtle vignette + crisp bottom wooden edge shadow
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to warmHighlight.copy(alpha = if (look.isLight) 0.26f else 0.16f),
                    0.65f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = if (look.isLight) 0.08f else 0.24f),
                ),
                center = Offset(w * 0.5f, h * 0.22f),
                radius = w * 0.85f,
            ),
            size = Size(w, h),
        )
        // Bottom shelf bevel highlight + soft drop shadow into the screen background
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.78f to Color.Transparent,
                    0.96f to Color.Black.copy(alpha = if (look.isLight) 0.14f else 0.34f),
                    1.0f to Color.Black.copy(alpha = if (look.isLight) 0.22f else 0.50f),
                ),
            ),
            size = Size(w, h),
        )
        drawLine(
            color = warmHighlight.copy(alpha = 0.24f),
            start = Offset(0f, h - 2.5f),
            end = Offset(w, h - 2.5f),
            strokeWidth = 1.2f,
        )
    }
}
