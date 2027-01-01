package com.leaflover.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.plantStatusInfo
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.domain.wateringCountdownLabel
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.CreamMuted
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.LeafLookControls
import com.leaflover.app.ui.theme.LocalLeafLook
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.leafGlass
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The 5 thumbnail-aligned Polaroid masking/washi-tape arrangements matching the revised
 * reference sheet (positions 1, 2, 3a, 3b and 5) while honouring "immer genau zwei Klebebänder":
 * 1. TOP_CENTER: two overlapping tangential strips centred on the top edge (max. 1/3 width)
 * 2. TOP_CORNERS: two radial strips across the top-left & top-right corners
 * 3. DIAG_TL_BR: diagonal balance — radial top-left corner + tangential bottom-right corner
 * 4. DIAG_TR_BL: mirrored diagonal balance — radial top-right + tangential bottom-left
 * 5. TOP_EDGE_PAIR: two tangential strips along the top edge with asymmetric lengths
 *
 * Every arrangement uses EXACTLY two delicate strips whose long axis follows the radial or
 * tangential direction around the paper center (max. ±5° deviation), never sits on the bare
 * mid-sides, leaves the chin caption/emoji completely free, keeps at least one third of every
 * strip outside the paper, and keeps tape length within ~20–31 % of the paper edge.
 */
enum class PolaroidTapeLayout {
    TOP_CENTER,
    TOP_CORNERS,
    DIAG_TL_BR,
    DIAG_TR_BL,
    TOP_EDGE_PAIR,
}

/** Tiny procedural botanical ornament drawn next to the handwritten caption on the Polaroid chin. */
enum class PolaroidOrnament {
    LEAF_SPRIG,
    BOTANICAL_HEART,
    SPROUT,
}

@Immutable
data class PolaroidStyle(
    val rotationDegrees: Float,
    val tapeLayout: PolaroidTapeLayout,
    val tapeAngleJitter: Float,
    val ornament: PolaroidOrnament,
    val paperWarmthShift: Float,
    val tapeJitterX: Float = 0f,
    val tapeJitterY: Float = 0f,
    val tapeLengthScale: Float = 1f,
    val tapeEndSeed: Float = 0f,
)

/** One procedural washi/masking tape strip, expressed relative to the Polaroid paper size. */
@Immutable
data class PolaroidTapeStrip(
    val centerXFrac: Float,
    val centerYFrac: Float,
    val lengthScale: Float,
    val thicknessScale: Float,
    val angleDeg: Float,
    val patterned: Boolean,
    val endSeed: Float,
    val radial: Boolean,
)

const val POLAROID_ASPECT_HEIGHT_PER_WIDTH = 1.177f
// ~20–31 % of the paper edge width per the revised tape design rules.
const val POLAROID_TAPE_LENGTH_BASE = 0.33f
const val POLAROID_TAPE_THICKNESS_BASE = 0.112f
const val POLAROID_BOTTOM_OVERHANG_FACTOR = 0.115f
const val POLAROID_TAPE_MAX_ANGLE_DEVIATION_DEG = 5f
const val POLAROID_CAPTION_LEFT = 0.04f
const val POLAROID_CAPTION_RIGHT = 0.96f
const val POLAROID_CAPTION_TOP = 0.975f
const val POLAROID_CAPTION_BOTTOM = 1.135f

/** Outward Polaroid halo: dark, and reduced to 60% of its former reach with zero alpha at the end. */
const val POLAROID_HALO_DISTANCE_SCALE = 0.60f
const val POLAROID_HALO_LAYER_COUNT = 3
val PolaroidHaloColor = Color(0xFF120D09)

fun polaroidHaloExtentPx(shadowElevationPx: Float): Float =
    (shadowElevationPx * 0.55f * POLAROID_HALO_LAYER_COUNT * 0.42f * POLAROID_HALO_DISTANCE_SCALE)
        .coerceAtLeast(0f)

fun polaroidHaloLayerAlpha(layer: Int, baseAlpha: Float = 0.22f): Float =
    if (layer >= POLAROID_HALO_LAYER_COUNT) {
        0f
    } else {
        baseAlpha * (POLAROID_HALO_LAYER_COUNT - layer) / POLAROID_HALO_LAYER_COUNT
    }

/** Corner of a tape strip in paper-width units (x: 0..1, y: 0..1.177). */
data class PolaroidTapeCorner(val x: Float, val y: Float)

private fun normalizeTapeAxisDeg(deg: Float): Float {
    var a = deg % 180f
    if (a <= -90f) a += 180f
    if (a > 90f) a -= 180f
    return a
}

/** Ideal radial axis through the paper center at the given strip center, normalized to (-90°..90°]. */
fun polaroidTapeRadialAxisDeg(centerXFrac: Float, centerYFrac: Float): Float {
    val cx = centerXFrac
    val cy = centerYFrac * POLAROID_ASPECT_HEIGHT_PER_WIDTH
    val dx = cx - 0.5f
    val dy = cy - POLAROID_ASPECT_HEIGHT_PER_WIDTH / 2f
    if (abs(dx) < 1e-6f && abs(dy) < 1e-6f) return 0f
    val deg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
    return normalizeTapeAxisDeg(deg)
}

/** Ideal tangential axis (perpendicular to the radius from the paper center) at a strip center. */
fun polaroidTapeTangentialAxisDeg(centerXFrac: Float, centerYFrac: Float): Float =
    normalizeTapeAxisDeg(polaroidTapeRadialAxisDeg(centerXFrac, centerYFrac) + 90f)

private fun axisDiffDeg(a: Float, b: Float): Float {
    val d = abs((a - b) % 180f)
    return minOf(d, 180f - d)
}

/** Minimum angular deviation of a strip's long axis from its ideal radial or tangential axis. */
fun polaroidTapeAxisDeviationDeg(strip: PolaroidTapeStrip): Float {
    val radial = polaroidTapeRadialAxisDeg(strip.centerXFrac, strip.centerYFrac)
    val tangential = normalizeTapeAxisDeg(radial + 90f)
    return minOf(axisDiffDeg(strip.angleDeg, radial), axisDiffDeg(strip.angleDeg, tangential))
}

/** Rotated corners of [strip] in paper-width units for geometry checks & tests. */
fun polaroidTapeStripCorners(strip: PolaroidTapeStrip): List<PolaroidTapeCorner> {
    val cx = strip.centerXFrac
    val cy = strip.centerYFrac * POLAROID_ASPECT_HEIGHT_PER_WIDTH
    val halfLength = POLAROID_TAPE_LENGTH_BASE * strip.lengthScale / 2f
    val halfThickness = POLAROID_TAPE_THICKNESS_BASE * strip.thicknessScale / 2f
    val radians = strip.angleDeg * (Math.PI / 180.0)
    val cosA = kotlin.math.cos(radians).toFloat()
    val sinA = kotlin.math.sin(radians).toFloat()
    return listOf(
        -halfLength to -halfThickness,
        halfLength to -halfThickness,
        halfLength to halfThickness,
        -halfLength to halfThickness,
    ).map { (lx, ly) ->
        PolaroidTapeCorner(
            x = cx + lx * cosA - ly * sinA,
            y = cy + lx * sinA + ly * cosA,
        )
    }
}

private fun polygonSignedDoubleArea(points: List<PolaroidTapeCorner>): Float {
    if (points.size < 3) return 0f
    var sum = 0f
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        sum += a.x * b.y - b.x * a.y
    }
    return sum
}

private fun polygonArea(points: List<PolaroidTapeCorner>): Float =
    kotlin.math.abs(polygonSignedDoubleArea(points)) / 2f

private fun clipPolygonHalfPlane(
    points: List<PolaroidTapeCorner>,
    distance: (PolaroidTapeCorner) -> Float,
    keepPositive: Boolean,
): List<PolaroidTapeCorner> {
    if (points.isEmpty()) return emptyList()
    val out = ArrayList<PolaroidTapeCorner>(points.size + 2)
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        val da = distance(a)
        val db = distance(b)
        val inA = if (keepPositive) da >= 0f else da <= 0f
        val inB = if (keepPositive) db >= 0f else db <= 0f
        if (inA) out.add(a)
        if (inA != inB) {
            val denom = da - db
            val t = if (kotlin.math.abs(denom) > 1e-6f) da / denom else 0f
            out.add(PolaroidTapeCorner(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
        }
    }
    return out
}

private fun clipPolygonToRect(
    points: List<PolaroidTapeCorner>,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
): List<PolaroidTapeCorner> {
    var current = points
    current = clipPolygonHalfPlane(current, { it.x - left }, keepPositive = true)
    current = clipPolygonHalfPlane(current, { it.x - right }, keepPositive = false)
    current = clipPolygonHalfPlane(current, { it.y - top }, keepPositive = true)
    current = clipPolygonHalfPlane(current, { it.y - bottom }, keepPositive = false)
    return current
}

/** Fraction of the tape strip's area lying outside the Polaroid paper rectangle. */
fun polaroidTapeOutsidePaperFraction(strip: PolaroidTapeStrip): Float {
    val corners = polaroidTapeStripCorners(strip)
    val totalArea = polygonArea(corners)
    if (totalArea <= 1e-6f) return 0f
    val inside = polygonArea(
        clipPolygonToRect(corners, 0f, 0f, 1f, POLAROID_ASPECT_HEIGHT_PER_WIDTH),
    )
    return ((totalArea - inside) / totalArea).coerceIn(0f, 1f)
}

/** True when the tape strip overlaps the protected caption/emoji area on the Polaroid chin. */
fun polaroidTapeOverlapsCaption(strip: PolaroidTapeStrip): Boolean {
    val corners = polaroidTapeStripCorners(strip)
    val overlap = clipPolygonToRect(
        corners,
        POLAROID_CAPTION_LEFT,
        POLAROID_CAPTION_TOP,
        POLAROID_CAPTION_RIGHT,
        POLAROID_CAPTION_BOTTOM,
    )
    return polygonArea(overlap) > 1e-6f
}

/**
 * Proportional geometry for a Polaroid of any [paperWidthDp] — guarantees crisp scaling
 * from tiny 44dp thumbnails up to 240dp+ detail hero frames.
 */
@Immutable
data class PolaroidMetrics(
    val paperWidthDp: Float,
    val paperHeightDp: Float,
    val sidePaddingDp: Float,
    val topPaddingDp: Float,
    val photoSizeDp: Float,
    val chinHeightDp: Float,
    val cornerRadiusDp: Float,
    val photoCornerRadiusDp: Float,
    val captionFontSp: Float,
    val ornamentSizeDp: Float,
    val tapeOverhangTopDp: Float,
    val tapeOverhangSideDp: Float,
    val shadowElevationDp: Float,
)

fun computePolaroidMetrics(paperWidthDp: Float): PolaroidMetrics {
    val w = paperWidthDp.coerceAtLeast(32f)
    val side = w * 0.072f
    val top = w * 0.076f
    val photo = (w - side * 2f).coerceAtLeast(16f)
    val chin = w * 0.245f
    val height = top + photo + chin
    return PolaroidMetrics(
        paperWidthDp = w,
        paperHeightDp = height,
        sidePaddingDp = side,
        topPaddingDp = top,
        photoSizeDp = photo,
        chinHeightDp = chin,
        // 65 % of the former corner radius for a crisper, more photographic print edge.
        cornerRadiusDp = (w * 0.056f * 0.65f).coerceIn(1.6f, 9.1f),
        photoCornerRadiusDp = (w * 0.022f).coerceIn(1f, 5f),
        captionFontSp = (w * 0.125f).coerceIn(8.5f, 22f),
        ornamentSizeDp = (w * 0.125f).coerceIn(7f, 22f),
        tapeOverhangTopDp = w * 0.115f,
        tapeOverhangSideDp = w * 0.115f,
        // Deeper outward elevation so each print visibly lifts off the wooden backboard.
        shadowElevationDp = (w * 0.105f).coerceIn(4f, 24f),
    )
}

/**
 * Deterministic pseudo-random Polaroid rotation, tape position, angle jitter & caption ornament
 * derived from [seed] (typically `plant.id`).
 *
 * Consecutive IDs cycle smoothly across all 5 tape layouts and varied left/right/upright rotations
 * so adjacent cards in the Family list never look identical, while remaining 100% stable across
 * recompositions and scrolling. The 5-variant cycle guarantees the same variant never repeats
 * with fewer than two other variants between (in fact four other variants lie between repeats).
 */
fun polaroidStyleFor(seed: Long): PolaroidStyle {
    val h1 = splitMix64(seed * 0x9E3779B97F4A7C15UL.toLong() + 0x517CC1B727220A95L)
    val h2 = splitMix64(h1 + 0x94D049BB133111EBUL.toLong())
    val h3 = splitMix64(h2 + 0xBF58476D1CE4E5B9UL.toLong())
    val h4 = splitMix64(h3 + 0x2545F4914F6CDD1DUL.toLong())
    val h5 = splitMix64(h4 + 0x6A09E667F3BCC909UL.toLong())

    // A straight 5-cycle uses every variant once per block of 5 and leaves 4 other variants
    // between any repeat (well above the required minimum of 2 others).
    val layoutIndex = Math.floorMod(seed, PolaroidTapeLayout.entries.size.toLong()).toInt()
    val tapeLayout = PolaroidTapeLayout.entries[layoutIndex]

    val u1 = ((h1 ushr 11) and 0x1FFFFFL).toFloat() / 0x1FFFFFL.toFloat() // 0..1
    val u2 = ((h2 ushr 11) and 0x1FFFFFL).toFloat() / 0x1FFFFFL.toFloat() // 0..1
    val u3 = ((h3 ushr 11) and 0x1FFFFFL).toFloat() / 0x1FFFFFL.toFloat() // 0..1

    val rotation = when (tapeLayout) {
        PolaroidTapeLayout.TOP_CENTER -> -(0.8f + u1 * 1.8f) // -0.8° .. -2.6°
        PolaroidTapeLayout.TOP_CORNERS -> 1.8f + u1 * 2.6f // +1.8° .. +4.4°
        PolaroidTapeLayout.DIAG_TL_BR -> {
            val mag = 2.2f + u1 * 2.2f
            if ((h2 and 1L) == 0L) -mag else mag // ±2.2° .. ±4.4°
        }
        PolaroidTapeLayout.DIAG_TR_BL -> {
            val mag = 2.2f + u1 * 2.2f
            if ((h2 and 1L) == 0L) mag else -mag // mirrored sign to v1.23
        }
        PolaroidTapeLayout.TOP_EDGE_PAIR -> -(1.8f + u1 * 2.4f) // -1.8° .. -4.2°
    }

    // Within the ±5° axis tolerance; strip construction scales this further below 5°.
    val tapeJitter = (u2 - 0.5f) * 9.2f // -4.6° .. +4.6°
    val ornament = PolaroidOrnament.entries[(abs(h3) % PolaroidOrnament.entries.size).toInt()]
    val warmthShift = (u3 - 0.5f) * 0.14f // subtle organic paper tone variation
    val u4 = ((h4 ushr 11) and 0x1FFFFFL).toFloat() / 0x1FFFFFL.toFloat()
    val u5 = ((h5 ushr 11) and 0x1FFFFFL).toFloat() / 0x1FFFFFL.toFloat()

    return PolaroidStyle(
        rotationDegrees = rotation,
        tapeLayout = tapeLayout,
        tapeAngleJitter = tapeJitter,
        ornament = ornament,
        paperWarmthShift = warmthShift,
        tapeJitterX = (u4 - 0.5f) * 2f, // -1..1 arbitrary placement
        tapeJitterY = (u5 - 0.5f) * 2f,
        tapeLengthScale = 0.94f + u4 * 0.10f,
        tapeEndSeed = u5,
    )
}

/**
 * Returns EXACTLY two washi/masking tape strips for [style].
 * Each strip's angle is computed from the radial or tangential axis through its own center
 * and then offset by at most ±5°. Strips stay delicate and hug the top or corner edges (never
 * the bare mid-sides), never cover the chin caption/emoji, keep at least 1/3 of their area
 * outside the paper, and radial strips are clearly shorter than tangential strips.
 */
fun polaroidTapeStrips(style: PolaroidStyle): List<PolaroidTapeStrip> {
    val jx = style.tapeJitterX
    val jy = abs(style.tapeJitterY)
    val len = style.tapeLengthScale
    val j = style.tapeAngleJitter
    val s1 = style.tapeEndSeed
    val s2 = (style.tapeEndSeed + 0.37f) % 1f

    fun makeStrip(
        cx: Float,
        cy: Float,
        lengthScale: Float,
        thicknessScale: Float,
        radial: Boolean,
        angleOffset: Float,
        patterned: Boolean,
        endSeed: Float,
    ): PolaroidTapeStrip {
        val x = cx.coerceIn(0.02f, 0.98f)
        val y = cy.coerceIn(0f, 1f)
        val axis = if (radial) {
            polaroidTapeRadialAxisDeg(x, y)
        } else {
            polaroidTapeTangentialAxisDeg(x, y)
        }
        return PolaroidTapeStrip(
            centerXFrac = x,
            centerYFrac = y,
            lengthScale = lengthScale.coerceIn(0.6f, 1.2f),
            thicknessScale = thicknessScale,
            angleDeg = normalizeTapeAxisDeg(axis + angleOffset),
            patterned = patterned,
            endSeed = endSeed,
            radial = radial,
        )
    }

    fun radialStrip(cx: Float, cy: Float, angleOffset: Float, patterned: Boolean, endSeed: Float): PolaroidTapeStrip =
        makeStrip(
            cx = cx,
            cy = cy,
            lengthScale = 0.61f,
            thicknessScale = 0.68f,
            radial = true,
            angleOffset = angleOffset,
            patterned = patterned,
            endSeed = endSeed,
        )

    return when (style.tapeLayout) {
        PolaroidTapeLayout.TOP_CENTER -> listOf(
            makeStrip(
                cx = 0.465f + jx * 0.012f,
                cy = 0.004f + jy * 0.0025f,
                lengthScale = 0.72f * len,
                thicknessScale = 0.68f,
                radial = false,
                angleOffset = j * 0.80f,
                patterned = false,
                endSeed = s1,
            ),
            makeStrip(
                cx = 0.535f - jx * 0.012f,
                cy = 0.005f + jy * 0.0025f,
                lengthScale = 0.80f * len,
                thicknessScale = 0.66f,
                radial = false,
                angleOffset = -j * 0.80f,
                patterned = false,
                endSeed = s2,
            ),
        )

        PolaroidTapeLayout.TOP_CORNERS -> listOf(
            radialStrip(
                cx = 0.032f + jx * 0.008f,
                cy = 0.020f + jy * 0.006f,
                angleOffset = j * 0.85f,
                patterned = false,
                endSeed = s1,
            ),
            radialStrip(
                cx = 0.968f - jx * 0.008f,
                cy = 0.020f + jy * 0.006f,
                angleOffset = -j * 0.85f,
                patterned = true,
                endSeed = s2,
            ),
        )

        PolaroidTapeLayout.DIAG_TL_BR -> listOf(
            radialStrip(
                cx = 0.032f + jx * 0.008f,
                cy = 0.020f + jy * 0.006f,
                angleOffset = j * 0.85f,
                patterned = false,
                endSeed = s1,
            ),
            makeStrip(
                cx = 0.975f - jx * 0.004f,
                cy = 1.0f, // pinned to the bottom edge so the caption guard is never touched
                lengthScale = 0.74f,
                thicknessScale = 0.68f,
                radial = false,
                angleOffset = -j * 0.70f,
                patterned = false,
                endSeed = s2,
            ),
        )

        PolaroidTapeLayout.DIAG_TR_BL -> listOf(
            radialStrip(
                cx = 0.968f - jx * 0.008f,
                cy = 0.020f + jy * 0.006f,
                angleOffset = -j * 0.85f,
                patterned = true,
                endSeed = s1,
            ),
            makeStrip(
                cx = 0.025f + jx * 0.004f,
                cy = 1.0f, // pinned to the bottom edge so the caption guard is never touched
                lengthScale = 0.74f,
                thicknessScale = 0.68f,
                radial = false,
                angleOffset = j * 0.70f,
                patterned = false,
                endSeed = s2,
            ),
        )

        PolaroidTapeLayout.TOP_EDGE_PAIR -> listOf(
            makeStrip(
                cx = 0.30f + jx * 0.015f,
                cy = 0.003f + jy * 0.0025f,
                lengthScale = 0.78f * len,
                thicknessScale = 0.68f,
                radial = false,
                angleOffset = j * 0.80f,
                patterned = false,
                endSeed = s1,
            ),
            makeStrip(
                cx = 0.70f - jx * 0.015f,
                cy = 0.004f + jy * 0.0025f,
                lengthScale = 0.90f * len,
                thicknessScale = 0.66f,
                radial = false,
                angleOffset = -j * 0.80f,
                patterned = false,
                endSeed = s2,
            ),
        )
    }}

private fun splitMix64(x: Long): Long {
    var z = x + -7046029254386353131L
    z = (z xor (z ushr 30)) * -4658895280553007687L
    z = (z xor (z ushr 27)) * -7723592293110705685L
    return z xor (z ushr 31)
}

/**
 * Size-agnostic, 100% code-based Polaroid frame with deterministic random tilt,
 * procedural torn-edge masking/washi tape (5 positions, always exactly 2 radial/tangential
 * strips within ±5°), warm instant-film paper shading, and italic serif caption + ornament.
 *
 * Works cleanly at any [paperWidth] — from compact 44dp thumbnails to 220dp+ hero portraits.
 */
@Composable
fun PlantPolaroid(
    imageRes: String,
    caption: String,
    seed: Long,
    paperWidth: Dp,
    modifier: Modifier = Modifier,
    showCaption: Boolean = paperWidth >= 72.dp,
    showTape: Boolean = paperWidth >= 56.dp,
    styleOverride: PolaroidStyle? = null,
    onClick: (() -> Unit)? = null,
) {
    val look = LocalLeafLook.current
    val style = remember(seed, styleOverride) { styleOverride ?: polaroidStyleFor(seed) }
    val metrics = remember(paperWidth) { computePolaroidMetrics(paperWidth.value) }
    val density = LocalDensity.current
    val maxEdgePx = remember(paperWidth, density.density) {
        (paperWidth.value * density.density * 1.45f).roundToInt().coerceIn(144, 960)
    }

    val topOverhang = if (showTape) metrics.tapeOverhangTopDp.dp else (metrics.paperWidthDp * 0.05f).dp
    val sideOverhang = if (showTape) metrics.tapeOverhangSideDp.dp else (metrics.paperWidthDp * 0.05f).dp
    val bottomOverhang = (metrics.paperWidthDp * POLAROID_BOTTOM_OVERHANG_FACTOR).dp

    val paperTopColor = remember(look.polaroidPaper, style.paperWarmthShift) {
        if (style.paperWarmthShift >= 0f) {
            lerp(look.polaroidPaper, look.tapeBase, style.paperWarmthShift.coerceIn(0f, 0.14f))
        } else {
            lerp(look.polaroidPaper, Color.White, (-style.paperWarmthShift).coerceIn(0f, 0.14f))
        }
    }
    val paperBottomColor = look.polaroidPaperShade
    val paperShape = remember(metrics.cornerRadiusDp) { RoundedCornerShape(metrics.cornerRadiusDp.dp) }
    val photoShape = remember(metrics.photoCornerRadiusDp) { RoundedCornerShape(metrics.photoCornerRadiusDp.dp) }

    Box(
        modifier = modifier
            .width(metrics.paperWidthDp.dp + sideOverhang * 2)
            .height(metrics.paperHeightDp.dp + topOverhang + bottomOverhang)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .padding(top = topOverhang)
                .width(metrics.paperWidthDp.dp)
                .height(metrics.paperHeightDp.dp)
                .graphicsLayer {
                    rotationZ = style.rotationDegrees
                },
        ) {
            // 0. Dark outward halo that fades to transparent by 60% of the former reach.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val r = metrics.cornerRadiusDp.dp.toPx()
                        val extent = polaroidHaloExtentPx(metrics.shadowElevationDp.dp.toPx())
                        val ringCount = (POLAROID_HALO_LAYER_COUNT - 1).coerceAtLeast(1)
                        for (i in POLAROID_HALO_LAYER_COUNT downTo 1) {
                            val alpha = polaroidHaloLayerAlpha(i)
                            if (alpha <= 0f) continue
                            val s = extent * i / ringCount
                            drawRoundRect(
                                color = PolaroidHaloColor.copy(alpha = alpha),
                                topLeft = Offset(-s, -s),
                                size = Size(size.width + s * 2f, size.height + s * 2f),
                                cornerRadius = CornerRadius(r + s, r + s),
                            )
                        }
                    },
            )

            // 1. Polaroid Paper Body + Inset Photograph + Handwritten Chin
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = metrics.shadowElevationDp.dp,
                        shape = paperShape,
                        ambientColor = Color.Black.copy(alpha = if (look.isLight) 0.34f else 0.72f),
                        spotColor = Color.Black.copy(alpha = if (look.isLight) 0.42f else 0.86f),
                    )
                    .clip(paperShape)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to paperTopColor,
                                0.72f to paperTopColor,
                                1.0f to paperBottomColor,
                            ),
                        ),
                    )
                    .border(0.75.dp, look.polaroidEdge, paperShape)
                    .padding(
                        start = metrics.sidePaddingDp.dp,
                        end = metrics.sidePaddingDp.dp,
                        top = metrics.topPaddingDp.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(metrics.photoSizeDp.dp)
                        .clip(photoShape)
                        .background(Color(0xFF1C2922))
                        .border(0.6.dp, look.polaroidPhotoInsetBorder, photoShape),
                ) {
                    Image(
                        painter = rememberPlantPainter(imageRes, maxEdgePx = maxEdgePx),
                        contentDescription = caption.ifBlank { null },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Subtle warm vintage film vignette inside photo edges
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.09f),
                                        0.16f to Color.Transparent,
                                        0.86f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.14f),
                                    ),
                                )
                            },
                    )
                }

                if (showCaption && caption.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(metrics.chinHeightDp.dp)
                            .padding(horizontal = (metrics.paperWidthDp * 0.02f).dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = caption,
                            color = look.polaroidInk,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium,
                            fontSize = metrics.captionFontSp.sp,
                            lineHeight = (metrics.captionFontSp * 1.12f).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width((metrics.paperWidthDp * 0.03f).dp))
                        PolaroidOrnamentMark(
                            ornament = style.ornament,
                            accent = look.botanicalAccent,
                            modifier = Modifier.size(metrics.ornamentSizeDp.dp),
                        )
                    }
                }
            }

            // 2. Procedural Translucent Masking / Washi Tape Overlay (rotates organically with the Polaroid)
            if (showTape) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = false },
                ) {
                    val w = size.width
                    val h = size.height
                    val tapeThick = w * POLAROID_TAPE_THICKNESS_BASE
                    polaroidTapeStrips(style).forEach { strip ->
                        drawWashiTape(
                            center = Offset(w * strip.centerXFrac, h * strip.centerYFrac),
                            length = w * POLAROID_TAPE_LENGTH_BASE * strip.lengthScale,
                            thickness = tapeThick * strip.thicknessScale,
                            angleDeg = strip.angleDeg,
                            look = look,
                            patterned = strip.patterned,
                            endSeed = strip.endSeed,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Draws a realistic semi-translucent masking or botanical washi tape strip with subtly torn
 * serrated ends, adhesive sheen, and grounded micro-shadow. Scales cleanly to any pixel size.
 */
private fun DrawScope.drawWashiTape(
    center: Offset,
    length: Float,
    thickness: Float,
    angleDeg: Float,
    look: LeafLookControls,
    patterned: Boolean,
    endSeed: Float,
) {
    val halfW = length / 2f
    val halfH = thickness / 2f
    val toothDepth = (thickness * 0.16f).coerceAtLeast(1.2f)
    val teeth = 6
    // Deterministic irregular tear profile per strip (arbitrary torn tape ends).
    fun tearNoise(i: Int, salt: Int): Float {
        val v = kotlin.math.sin((i + 1) * 12.9898 + salt * 7.233 + endSeed * 37.719) * 43758.5453
        return (v - kotlin.math.floor(v)).toFloat() // 0..1
    }

    val rightEndShift = (tearNoise(17, 1) - 0.5f) * toothDepth * 0.9f
    val leftEndShift = (tearNoise(19, 2) - 0.5f) * toothDepth * 0.9f

    val tapePath = Path().apply {
        // Left torn edge (bottom -> top)
        moveTo(-halfW + leftEndShift, -halfH)
        // Top slightly organic straight edge
        lineTo(halfW + rightEndShift, -halfH)
        // Right serrated/torn short edge (top -> bottom)
        for (i in 0 until teeth) {
            val frac = (i + 1f) / teeth
            val yEnd = -halfH + frac * thickness
            val yMid = -halfH + (i + 0.52f + (tearNoise(i, 3) - 0.5f) * 0.16f) * (thickness / teeth)
            val depth = toothDepth * (0.35f + tearNoise(i, 4) * 1.15f)
            lineTo(halfW + rightEndShift - depth, yMid)
            lineTo(halfW + rightEndShift * (0.45f + frac * 0.55f), yEnd)
        }
        // Bottom edge
        lineTo(-halfW + leftEndShift * 0.8f, halfH)
        // Left serrated/torn short edge (bottom -> top)
        for (i in teeth - 1 downTo 0) {
            val yTop = -halfH + i * (thickness / teeth)
            val yMid = -halfH + (i + 0.50f + (tearNoise(i, 5) - 0.5f) * 0.16f) * (thickness / teeth)
            val depth = toothDepth * (0.35f + tearNoise(i, 6) * 1.15f)
            lineTo(-halfW + leftEndShift + depth, yMid)
            lineTo(-halfW + leftEndShift * (i.toFloat() / teeth), yTop)
        }
        close()
    }

    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        // Subtle shadow directly underneath the tape strip
        withTransform({
            translate(left = 0f, top = thickness * 0.10f)
        }) {
            drawPath(
                path = tapePath,
                color = Color.Black.copy(alpha = if (look.isLight) 0.11f else 0.22f),
            )
        }

        // Translucent masking/washi tape base with delicate center fiber highlight
        val tapeFill = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to look.tapeBase.copy(alpha = 0.72f),
                0.45f to lerp(look.tapeBase, Color.White, 0.22f).copy(alpha = 0.84f),
                1.0f to look.tapeBase.copy(alpha = 0.74f),
            ),
            startY = -halfH,
            endY = halfH,
        )
        drawPath(path = tapePath, brush = tapeFill)

        // Optional botanical leaf-sprig washi print (Variation 2!)
        if (patterned) {
            clipPath(tapePath) {
                val leafColor = look.botanicalAccent.copy(alpha = 0.65f)
                val warmDot = lerp(look.glassHighlight, Gold, 0.45f).copy(alpha = 0.70f)
                val stemStroke = Stroke(width = (thickness * 0.08f).coerceAtLeast(0.8f), cap = StrokeCap.Round)

                // Delicate vine running along the tape
                val vine = Path().apply {
                    moveTo(-halfW * 0.85f, halfH * 0.12f)
                    quadraticTo(-halfW * 0.25f, -halfH * 0.35f, halfW * 0.2f, halfH * 0.15f)
                    quadraticTo(halfW * 0.55f, halfH * 0.42f, halfW * 0.85f, -halfH * 0.08f)
                }
                drawPath(vine, color = leafColor, style = stemStroke)

                // Tiny botanical leaves & warm berries along the vine
                val leafOffsets = listOf(
                    Triple(-halfW * 0.52f, -halfH * 0.22f, -28f),
                    Triple(-halfW * 0.12f, halfH * 0.26f, 34f),
                    Triple(halfW * 0.26f, -halfH * 0.24f, -24f),
                    Triple(halfW * 0.58f, halfH * 0.24f, 28f),
                )
                leafOffsets.forEach { (lx, ly, rot) ->
                    withTransform({
                        translate(left = lx, top = ly)
                        rotate(degrees = rot, pivot = Offset.Zero)
                    }) {
                        drawOval(
                            color = leafColor,
                            topLeft = Offset(-thickness * 0.22f, -thickness * 0.11f),
                            size = Size(thickness * 0.44f, thickness * 0.22f),
                        )
                    }
                }
                drawCircle(color = warmDot, radius = thickness * 0.10f, center = Offset(-halfW * 0.32f, halfH * 0.24f))
                drawCircle(color = warmDot, radius = thickness * 0.09f, center = Offset(halfW * 0.08f, -halfH * 0.22f))
                drawCircle(color = warmDot, radius = thickness * 0.10f, center = Offset(halfW * 0.44f, -halfH * 0.18f))
            }
        }

        // Subtle crisp translucent highlight on the tape edges
        drawPath(
            path = tapePath,
            color = Color.White.copy(alpha = 0.22f),
            style = Stroke(width = (thickness * 0.055f).coerceAtLeast(0.6f)),
        )
    }
}

/** Crisp procedural botanical ornament (leaf sprig / green heart / sprout) for the Polaroid chin. */
@Composable
private fun PolaroidOrnamentMark(
    ornament: PolaroidOrnament,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val lightAccent = remember(accent) { lerp(accent, Color(0xFFA7D996), 0.35f) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (ornament) {
            PolaroidOrnament.LEAF_SPRIG -> {
                val stroke = Stroke(width = (w * 0.09f).coerceAtLeast(1f), cap = StrokeCap.Round)
                val stem = Path().apply {
                    moveTo(w * 0.18f, h * 0.86f)
                    quadraticTo(w * 0.46f, h * 0.52f, w * 0.82f, h * 0.18f)
                }
                drawPath(stem, color = accent, style = stroke)
                // Four tiny paired leaves along the diagonal sprig
                val leaves = listOf(
                    Triple(Offset(w * 0.34f, h * 0.52f), -55f, lightAccent),
                    Triple(Offset(w * 0.52f, h * 0.66f), 25f, accent),
                    Triple(Offset(w * 0.54f, h * 0.32f), -50f, accent),
                    Triple(Offset(w * 0.72f, h * 0.44f), 22f, lightAccent),
                    Triple(Offset(w * 0.80f, h * 0.20f), -22f, accent),
                )
                leaves.forEach { (pos, rot, col) ->
                    withTransform({
                        translate(pos.x, pos.y)
                        rotate(rot, pivot = Offset.Zero)
                    }) {
                        drawOval(
                            color = col,
                            topLeft = Offset(-w * 0.18f, -h * 0.095f),
                            size = Size(w * 0.36f, h * 0.19f),
                        )
                    }
                }
            }

            PolaroidOrnament.BOTANICAL_HEART -> {
                val heart = Path().apply {
                    moveTo(w * 0.50f, h * 0.86f)
                    cubicTo(w * 0.14f, h * 0.62f, w * 0.08f, h * 0.30f, w * 0.28f, h * 0.20f)
                    cubicTo(w * 0.40f, h * 0.14f, w * 0.48f, h * 0.24f, w * 0.50f, h * 0.32f)
                    cubicTo(w * 0.52f, h * 0.24f, w * 0.60f, h * 0.14f, w * 0.72f, h * 0.20f)
                    cubicTo(w * 0.92f, h * 0.30f, w * 0.86f, h * 0.62f, w * 0.50f, h * 0.86f)
                    close()
                }
                drawPath(
                    path = heart,
                    brush = Brush.verticalGradient(listOf(lightAccent, accent)),
                )
            }

            PolaroidOrnament.SPROUT -> {
                val stroke = Stroke(width = (w * 0.10f).coerceAtLeast(1f), cap = StrokeCap.Round)
                drawLine(
                    color = accent,
                    start = Offset(w * 0.50f, h * 0.88f),
                    end = Offset(w * 0.50f, h * 0.42f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                withTransform({
                    translate(w * 0.32f, h * 0.40f)
                    rotate(-34f, pivot = Offset.Zero)
                }) {
                    drawOval(
                        color = lightAccent,
                        topLeft = Offset(-w * 0.24f, -h * 0.13f),
                        size = Size(w * 0.48f, h * 0.26f),
                    )
                }
                withTransform({
                    translate(w * 0.68f, h * 0.36f)
                    rotate(34f, pivot = Offset.Zero)
                }) {
                    drawOval(
                        color = accent,
                        topLeft = Offset(-w * 0.24f, -h * 0.13f),
                        size = Size(w * 0.48f, h * 0.26f),
                    )
                }
            }
        }
    }
}

/**
 * Signature Polaroid + Botanical Frosted Glass Plant Card for the Family screen.
 *
 * The tilted, tape-pinned [PlantPolaroid] overlaps the left edge of a frosted glass card
 * with subtle top-rim specular glow, persona tagline, frosted status pill, and quick
 * watering/snooze actions whenever the plant is thirsty.
 */
@Composable
fun PlantPolaroidGlassCard(
    plant: PlantEntity,
    persona: PlantPersona,
    todayEpochDay: Long,
    onClick: () -> Unit,
    onWatered: () -> Unit,
    onSnoozeEvening: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = remember(plant.nextWateringEpochDay, todayEpochDay, plant.waterAmountMl) {
        plantStatusInfo(
            nextWateringEpochDay = plant.nextWateringEpochDay,
            todayEpochDay = todayEpochDay,
            waterAmountMl = plant.waterAmountMl,
        )
    }
    val warmMoodLabel = remember(status, plant.waterAmountMl) {
        when {
            status.daysUntilWatering < 0 -> "Durstig · Heute ${plant.waterAmountMl} ml"
            status.daysUntilWatering == 0L -> "Freut sich über Wasser · ${plant.waterAmountMl} ml"
            else -> wateringCountdownLabel(status.daysUntilWatering)
        }
    }
    val speciesAndRoom = remember(plant.scientificName, plant.germanName, plant.room) {
        val sp = speciesLabel(plant.scientificName, plant.germanName)
        if (plant.room.isNotBlank()) "$sp · ${plant.room}" else sp
    }
    val personaEmoji = remember(persona.key, status.isThirsty) {
        if (status.isThirsty) "💧" else personaMoodGlyph(persona.key)
    }

    val cardShape = RoundedCornerShape(22.dp)
    val pillShape = RoundedCornerShape(10.dp)
    val look = LocalLeafLook.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Scales proportionally to any phone or tablet width!
        val polaroidWidth = (maxWidth * 0.31f).coerceIn(102.dp, 128.dp)
        val metrics = remember(polaroidWidth) { computePolaroidMetrics(polaroidWidth.value) }
        val cardStartInset = (polaroidWidth * 0.30f)
        val contentStartPadding = polaroidWidth - cardStartInset + metrics.tapeOverhangSideDp.dp + 12.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        ) {
            // Back layer: Botanical Frosted Glass Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = cardStartInset,
                        top = (metrics.tapeOverhangTopDp * 0.85f).dp,
                        bottom = 6.dp,
                    )
                    .heightIn(min = (metrics.paperHeightDp * 0.88f).dp)
                    .leafGlass(
                        shape = cardShape,
                        intensity = GlassIntensity.CARD,
                        accentOverride = Gold,
                        borderWidth = 1.dp,
                        topRimGlow = true,
                    )
                    .padding(top = 14.dp, bottom = 14.dp, end = 14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = contentStartPadding),
                ) {
                    Text(
                        text = plant.nickname,
                        color = Cream,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 25.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = speciesAndRoom,
                        color = Gold,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${persona.label} $personaEmoji",
                        color = if (status.isThirsty) GoldBright else Cream.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(7.dp))
                    // Frosted Glass Status Pill
                    Box(
                        modifier = Modifier
                            .leafGlass(
                                shape = pillShape,
                                intensity = GlassIntensity.PILL,
                                accentOverride = Gold,
                                borderWidth = 0.8.dp,
                                topRimGlow = false,
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = warmMoodLabel,
                            color = if (status.isThirsty) GoldBright else Cream.copy(alpha = if (look.isLight) 0.95f else 0.90f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (status.isThirsty) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillButton(
                            text = "Gegossen",
                            onClick = onWatered,
                            icon = Icons.Outlined.WaterDrop,
                            height = 36.dp,
                            horizontalPadding = 14.dp,
                            fontSize = 12.5.sp,
                        )
                        PillButton(
                            text = "18:00",
                            onClick = onSnoozeEvening,
                            icon = Icons.Outlined.AccessTime,
                            filled = false,
                            contentColor = GoldBright,
                            borderColor = Gold.copy(alpha = 0.65f),
                            height = 36.dp,
                            horizontalPadding = 13.dp,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }

            // Front overlapping layer: Tilted Polaroid pinned with procedural Washi/Masking Tape
            PlantPolaroid(
                imageRes = plant.imageRes,
                caption = plant.nickname,
                seed = plant.id,
                paperWidth = polaroidWidth,
                showCaption = true,
                showTape = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(1f),
            )
        }
    }
}

private fun personaMoodGlyph(personaKey: String): String = when (personaKey.lowercase()) {
    "dramatisch" -> "🎭"
    "herzlich" -> "☀️"
    "trocken" -> "🌵"
    "coach" -> "⚡"
    "schuechtern" -> "🌸"
    "philosophisch" -> "☀️"
    "royal" -> "👑"
    "verspielt" -> "✨"
    "cool" -> "😎"
    "poetisch" -> "🌙"
    "detektiv" -> "🔍"
    "grummelig" -> "🌿"
    else -> "☀️"
}
