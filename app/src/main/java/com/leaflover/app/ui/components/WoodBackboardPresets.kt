package com.leaflover.app.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Six independent, generative horizontal-grain ("Querfaser") wooden backboard styles
 * matched directly to real photographed hardwood & reclaimed-timber references:
 * - True 3D cylindrical log-slicing + irregular tree-growth-year modulation
 * - Periodic 2D Perlin gradient FBM (100% mathematically seamless across 2× screen widths)
 * - 1px-crisp anisotropic horizontal capillary pores & feathery wood micro-fibers
 * - Slender uneven planks with sparse staggered multi-board butt joints & razor-thin crevices
 * - Asymmetric domain-warped knots, dead pin-knots, drying splits & weathered patina bleed
 * - Two-pass micro-height -> central-difference normal map -> matte/satin PBR raking light & crevice AO
 */
enum class WoodBackboardId(
    val key: String,
    val title: String,
    val subtitle: String,
    internal val recipe: WoodRecipe,
) {
    RUSTIC_HEARTH(
        key = "rustic_hearth",
        title = "Kamin-Eiche",
        subtitle = "Warmes geöltes Rustikal-Holz mit tiefer Maserung",
        recipe = WoodRecipe(
            seed = 109,
            plankCount = 9,
            hasPlankSeams = true,
            buttJointChance = 0.35f,
            earlywoodRgb = 0xC68B45,
            midwoodRgb = 0x7C481C,
            latewoodRgb = 0x3A1D09,
            poreRgb = 0x150803,
            altBoardTintRgb = 0x5A3011,
            altBoardProbability = 0.38f,
            logRadiusBase = 0.44f,
            logCurveAmp = 0.22f,
            ringFrequency = 11.0f,
            warpAmplitude = 0.30f,
            latewoodSharpness = 2.0f,
            poreStrength = 0.44f,
            fiberStrength = 0.34f,
            capillaryStrength = 0.42f,
            blotchStrength = 0.56f,
            crackStrength = 0.30f,
            medullaryStrength = 0.03f,
            knotChance = 0.45f,
            pinKnotChance = 0.55f,
            bumpStrength = 1.65f,
            specularStrength = 0.14f,
            aoStrength = 0.34f,
            vignetteStrength = 0.48f,
            satinFinish = true,
        ),
    ),
    LIGHT_OAK(
        key = "light_oak",
        title = "Helle Eiche",
        subtitle = "Sanftes Sand- & Naturholz mit feiner Querfaser",
        recipe = WoodRecipe(
            seed = 223,
            plankCount = 4,
            hasPlankSeams = false,
            buttJointChance = 0f,
            earlywoodRgb = 0xCEBAA2,
            midwoodRgb = 0xB8A187,
            latewoodRgb = 0x978066,
            poreRgb = 0x6F5A45,
            altBoardTintRgb = 0xC2AC92,
            altBoardProbability = 0.35f,
            logRadiusBase = 1.90f,
            logCurveAmp = 0.085f,
            ringFrequency = 22.0f,
            warpAmplitude = 0.085f,
            latewoodSharpness = 1.45f,
            poreStrength = 0.42f,
            fiberStrength = 0.40f,
            capillaryStrength = 0.52f,
            blotchStrength = 0.14f,
            crackStrength = 0.0f,
            medullaryStrength = 0.48f,
            knotChance = 0.0f,
            pinKnotChance = 0.0f,
            bumpStrength = 1.15f,
            specularStrength = 0.04f,
            aoStrength = 0.18f,
            vignetteStrength = 0.04f,
            softPlankBlend = true,
            quarterSawnPith = true,
        ),
    ),
    DARK_WALNUT(
        key = "dark_walnut",
        title = "Edler Nussbaum",
        subtitle = "Tiefes Espresso-Braun mit warmen Bernstein-Bändern",
        recipe = WoodRecipe(
            seed = 331,
            plankCount = 1,
            hasPlankSeams = false,
            buttJointChance = 0f,
            earlywoodRgb = 0xC97D32,
            midwoodRgb = 0x5B2F15,
            latewoodRgb = 0x2A1307,
            poreRgb = 0x120602,
            altBoardTintRgb = 0x492511,
            altBoardProbability = 0.0f,
            logRadiusBase = 2.80f,
            logCurveAmp = 0.022f,
            ringFrequency = 18.0f,
            warpAmplitude = 0.042f,
            latewoodSharpness = 1.35f,
            poreStrength = 0.50f,
            fiberStrength = 0.38f,
            capillaryStrength = 0.58f,
            blotchStrength = 0.44f,
            crackStrength = 0.0f,
            medullaryStrength = 0.02f,
            knotChance = 0.0f,
            pinKnotChance = 0.0f,
            bumpStrength = 1.30f,
            specularStrength = 0.12f,
            aoStrength = 0.28f,
            vignetteStrength = 0.10f,
            mineralBandStrength = 0.78f,
            satinFinish = true,
            quarterSawnPith = true,
        ),
    ),
    SMOKED_OAK(
        key = "smoked_oak",
        title = "Räuchereiche",
        subtitle = "Ruhiges, fein strukturiertes Warmbraun",
        recipe = WoodRecipe(
            seed = 443,
            plankCount = 1,
            hasPlankSeams = false,
            buttJointChance = 0f,
            earlywoodRgb = 0x8A6C4B,
            midwoodRgb = 0x6A5035,
            latewoodRgb = 0x46321E,
            poreRgb = 0x22160A,
            altBoardTintRgb = 0x5F472F,
            altBoardProbability = 0.0f,
            logRadiusBase = 1.75f,
            logCurveAmp = 0.095f,
            ringFrequency = 24.0f,
            warpAmplitude = 0.082f,
            latewoodSharpness = 1.65f,
            poreStrength = 0.56f,
            fiberStrength = 0.44f,
            capillaryStrength = 0.62f,
            blotchStrength = 0.14f,
            crackStrength = 0.02f,
            medullaryStrength = 0.06f,
            knotChance = 0.0f,
            pinKnotChance = 0.0f,
            bumpStrength = 1.95f,
            specularStrength = 0.05f,
            aoStrength = 0.34f,
            vignetteStrength = 0.07f,
            quarterSawnPith = true,
        ),
    ),
    AGED_BARNWOOD(
        key = "aged_barnwood",
        title = "Altholz Rustikal",
        subtitle = "Sonnengegerbte Dielen mit Astlöchern & Patina",
        recipe = WoodRecipe(
            seed = 557,
            plankCount = 10,
            hasPlankSeams = true,
            buttJointChance = 0.30f,
            earlywoodRgb = 0xC69B61,
            midwoodRgb = 0x956C3D,
            latewoodRgb = 0x5A3D1E,
            poreRgb = 0x211307,
            altBoardTintRgb = 0xAC824D,
            altBoardProbability = 0.44f,
            logRadiusBase = 0.36f,
            logCurveAmp = 0.25f,
            ringFrequency = 11.5f,
            warpAmplitude = 0.36f,
            latewoodSharpness = 2.15f,
            poreStrength = 0.44f,
            fiberStrength = 0.38f,
            capillaryStrength = 0.50f,
            blotchStrength = 0.28f,
            crackStrength = 0.46f,
            medullaryStrength = 0.04f,
            knotChance = 0.48f,
            pinKnotChance = 0.78f,
            bumpStrength = 1.85f,
            specularStrength = 0.04f,
            aoStrength = 0.34f,
            vignetteStrength = 0.08f,
        ),
    ),
    DRIFTWOOD_SLATE(
        key = "driftwood_slate",
        title = "Treibholz & Schiefer",
        subtitle = "Verwittertes Blaugrau gemischt mit warmen Holzbrettern",
        recipe = WoodRecipe(
            seed = 673,
            plankCount = 7,
            hasPlankSeams = true,
            buttJointChance = 0.16f,
            earlywoodRgb = 0xC08A58,
            midwoodRgb = 0x7E5A3E,
            latewoodRgb = 0x3F3935,
            poreRgb = 0x1F2124,
            altBoardTintRgb = 0x596C78,
            altBoardProbability = 0.58f,
            logRadiusBase = 0.42f,
            logCurveAmp = 0.22f,
            ringFrequency = 11.0f,
            warpAmplitude = 0.30f,
            latewoodSharpness = 1.85f,
            poreStrength = 0.50f,
            fiberStrength = 0.46f,
            capillaryStrength = 0.62f,
            blotchStrength = 0.38f,
            crackStrength = 0.24f,
            medullaryStrength = 0.03f,
            knotChance = 0.56f,
            pinKnotChance = 0.25f,
            bumpStrength = 1.75f,
            specularStrength = 0.03f,
            aoStrength = 0.32f,
            vignetteStrength = 0.08f,
            useWeatheredDriftwoodMix = true,
        ),
    );

    companion object {
        fun fromKey(key: String?): WoodBackboardId =
            entries.firstOrNull { it.key == key } ?: RUSTIC_HEARTH
    }
}

internal data class WoodRecipe(
    val seed: Int,
    val plankCount: Int,
    val hasPlankSeams: Boolean,
    val buttJointChance: Float,
    val earlywoodRgb: Int,
    val midwoodRgb: Int,
    val latewoodRgb: Int,
    val poreRgb: Int,
    val altBoardTintRgb: Int,
    val altBoardProbability: Float,
    val logRadiusBase: Float,
    val logCurveAmp: Float,
    val ringFrequency: Float,
    val warpAmplitude: Float,
    val latewoodSharpness: Float,
    val poreStrength: Float,
    val fiberStrength: Float,
    val capillaryStrength: Float,
    val blotchStrength: Float,
    val crackStrength: Float,
    val medullaryStrength: Float,
    val knotChance: Float,
    val pinKnotChance: Float,
    val bumpStrength: Float,
    val specularStrength: Float,
    val aoStrength: Float,
    val vignetteStrength: Float,
    val useWeatheredDriftwoodMix: Boolean = false,
    val softPlankBlend: Boolean = false,
    val mineralBandStrength: Float = 0f,
    val satinFinish: Boolean = false,
    val quarterSawnPith: Boolean = false,
)

private data class WoodKnot(
    val u: Float,
    val pv: Float,
    val radiusU: Float,
    val radiusV: Float,
    val warmHeart: Boolean,
    val deadHole: Boolean,
    val crackAngle: Float,
    val streakLen: Float,
)

/** Each horizontal plank row can be 1 full-length board or 2 distinct boards meeting at a subtle butt joint. */
private data class BoardSegment(
    val seed: Int,
    val uShift: Float,
    val vShift: Float,
    val pithY: Float,
    val pithZ: Float,
    val curvePhase: Float,
    val ringScale: Float,
    val toneShift: Float,
    val warmShift: Float,
    val slateBias: Float, // 0 = warm ochre timber .. 1 = cool weathered blue-grey slate timber
    val isDarkBoard: Boolean,
    val knots: List<WoodKnot>,
)

private data class PlankRow(
    val vStart: Float,
    val vEnd: Float,
    val hasJoint: Boolean,
    val jointA: Float,
    val jointB: Float,
    val segA: BoardSegment,
    val segB: BoardSegment,
)

// 16 evenly distributed 2D unit gradient vectors for artifact-free periodic Perlin gradient noise
private val GRAD_X = FloatArray(16) { i -> cos(i * (2.0 * PI / 16.0)).toFloat() }
private val GRAD_Y = FloatArray(16) { i -> sin(i * (2.0 * PI / 16.0)).toFloat() }

/**
 * Pure Kotlin, zero-asset photorealistic procedural wood pixel synthesizer.
 *
 * Pass 1: Synthesizes physically grounded albedo + micro-height buffer (`H`) using:
 * - True 3D cylindrical log-slicing (`r = sqrt((pv - pithY)² + pithZ(u)²)`) + irregular growth-year table
 * - Periodic 2D Perlin gradient FBM (mathematically seamless across `x ∈ [0, width)`)
 * - Pixel-crisp 1px horizontal capillary pores & feathery micro-fibers ("Querfaser")
 * - Slender uneven planks with sparse staggered butt joints & razor-thin 1-2px crevices
 * - Asymmetric resinous knots, dark weathered pin-knots, drying check-cracks & weathered driftwood bleed
 *
 * Pass 2: Computes periodic central-difference surface normals `N = normalize(-dH/dx, -dH/dy, 1)`
 * and shades with subtle directional raking light, species-accurate matte/satin sheen, and crevice AO.
 */
fun generateWoodPixels(
    preset: WoodBackboardId,
    width: Int,
    height: Int,
): IntArray {
    val w = width.coerceAtLeast(8)
    val h = height.coerceAtLeast(8)
    val r = preset.recipe
    val total = w * h
    val rBuf = FloatArray(total)
    val gBuf = FloatArray(total)
    val bBuf = FloatArray(total)
    val hBuf = FloatArray(total)
    val roughBuf = FloatArray(total)

    val plankCount = r.plankCount.coerceAtLeast(1)

    // Irregular tree-growth-year modulation table (destroys mathematical periodicity in rings!)
    val yearTable = FloatArray(128)
    run {
        var acc = 0f
        for (i in yearTable.indices) {
            val yearWidth = 0.62f + hash01(r.seed * 19 + i, 701) * 0.84f
            acc += yearWidth
            yearTable[i] = acc
        }
        val scale = yearTable.size.toFloat() / acc
        for (i in yearTable.indices) yearTable[i] *= scale
    }

    // Uneven natural plank widths (±16% variation) with sparse, realistic staggered butt joints
    val rawWeights = FloatArray(plankCount) { p ->
        if (plankCount == 1) 1f else 0.84f + hash01(r.seed * 37 + p, 13) * 0.32f
    }
    val weightSum = rawWeights.sum()
    var vCursor = 0f
    val rows = Array(plankCount) { p ->
        val vStart = vCursor
        vCursor += rawWeights[p] / weightSum
        val vEnd = if (p == plankCount - 1) 1f else vCursor
        val rowSeed = r.seed * 97 + p * 251
        val hasJoint = r.hasPlankSeams && r.buttJointChance > 0f && hash01(rowSeed, 19) < r.buttJointChance
        val jointA = 0.10f + hash01(rowSeed, 21) * 0.36f
        val jointB = (jointA + 0.45f + hash01(rowSeed, 22) * 0.14f) % 1f
        val segA = createBoardSegment(rowSeed + 1, p, 0, r)
        val segB = if (hasJoint) createBoardSegment(rowSeed + 503, p, 1, r) else segA
        PlankRow(vStart, vEnd, hasJoint, jointA, jointB, segA, segB)
    }

    val er = ((r.earlywoodRgb shr 16) and 0xFF).toFloat()
    val eg = ((r.earlywoodRgb shr 8) and 0xFF).toFloat()
    val eb = (r.earlywoodRgb and 0xFF).toFloat()

    val mr = ((r.midwoodRgb shr 16) and 0xFF).toFloat()
    val mg = ((r.midwoodRgb shr 8) and 0xFF).toFloat()
    val mb = (r.midwoodRgb and 0xFF).toFloat()

    val lr = ((r.latewoodRgb shr 16) and 0xFF).toFloat()
    val lg = ((r.latewoodRgb shr 8) and 0xFF).toFloat()
    val lb = (r.latewoodRgb and 0xFF).toFloat()

    val pr = ((r.poreRgb shr 16) and 0xFF).toFloat()
    val pg = ((r.poreRgb shr 8) and 0xFF).toFloat()
    val pb = (r.poreRgb and 0xFF).toFloat()

    val ar = ((r.altBoardTintRgb shr 16) and 0xFF).toFloat()
    val ag = ((r.altBoardTintRgb shr 8) and 0xFF).toFloat()
    val ab = (r.altBoardTintRgb and 0xFF).toFloat()

    val invW = 1f / w.toFloat()
    val invH = 1f / h.toFloat()
    val twoPi = (2.0 * PI).toFloat()

    // PASS 1: Physically grounded wood albedo + micro-height synthesis
    var rowIdx = 0
    for (y in 0 until h) {
        val v = (y + 0.5f) * invH
        while (rowIdx < plankCount - 1 && v >= rows[rowIdx].vEnd) rowIdx++
        val row = rows[rowIdx]
        val rowSpan = (row.vEnd - row.vStart).coerceAtLeast(0.01f)
        val pvBase = ((v - row.vStart) / rowSpan).coerceIn(0f, 1f)
        val rowOff = y * w

        // Overhead gallery warmth (especially rich & cozy on Kamin-Eiche like Image 7)
        val vyNorm = (v - 0.48f) * 2f
        val verticalLight = 1f - r.vignetteStrength * (vyNorm * vyNorm * 0.72f)

        // Pixel-scale vertical coordinates for razor-crisp 1px horizontal capillaries & fibers
        val yPx = y.toFloat()

        for (x in 0 until w) {
            val u = x * invW

            // Tiny organic micro-wobble along horizontal plank seams (±0.4px)
            val edgeWobble = if (r.hasPlankSeams && plankCount > 1) {
                periodicGradNoise(u, rowIdx * 2.3f, 10, r.seed + 901) * 0.0055f
            } else {
                0f
            }
            val pv = (pvBase + edgeWobble).coerceIn(0f, 1f)

            // Active board segment (independent boards left & right when this row has a butt joint!)
            val seg: BoardSegment
            var buttJointFactor = 0f
            var endGrainDarken = 0f
            if (row.hasJoint) {
                val inSegB = isBetweenCircular(u, row.jointA, row.jointB)
                seg = if (inSegB) row.segB else row.segA
                val dA = abs(wrapDelta(u - row.jointA))
                val dB = abs(wrapDelta(u - row.jointB))
                val dJoint = min(dA, dB)
                // Razor-thin 1.2px fitted butt joint (never a thick brick outline!)
                if (dJoint < 0.0014f) {
                    buttJointFactor = smoothstep(0.0014f, 0.0002f, dJoint)
                }
                if (dJoint < 0.011f) {
                    endGrainDarken = smoothstep(0.011f, 0.001f, dJoint) * 0.11f
                }
            } else {
                seg = row.segA
            }

            // Razor-thin 1–1.8px natural wood plank seam (not a dark drawn border!)
            var seamDepth = 0f
            var edgePatina = 0f
            if (plankCount > 1) {
                val edgeDist = min(pv, 1f - pv)
                val seamBand = (1.35f / (rowSpan * h)).coerceIn(0.012f, 0.036f)
                if (r.hasPlankSeams) {
                    if (edgeDist < seamBand) {
                        // Slight organic wear breakup along the seam so it feels hand-fitted
                        val seamWear = 0.78f + 0.22f * periodicGradNoise(u, rowIdx * 4.1f, 24, r.seed + 713)
                        seamDepth = smoothstep(seamBand, seamBand * 0.12f, edgeDist) * seamWear
                    }
                    if (edgeDist < seamBand * 3.0f) {
                        edgePatina = smoothstep(seamBand * 3.0f, seamBand * 0.4f, edgeDist) * 0.085f
                    }
                } else if (r.softPlankBlend) {
                    // Ultra-faint furniture-grade laminated oak transition (barely visible, like Image 1)
                    if (edgeDist < seamBand * 0.85f) {
                        seamDepth = smoothstep(seamBand * 0.85f, 0f, edgeDist) * 0.08f
                    }
                }
            }

            val s = seg.seed
            val uBoard = wrap01(u + seg.uShift)

            // 1. Multi-octave periodic Perlin gradient domain warp
            val yMacro = pv * (if (plankCount == 1) 4.2f else 1.75f) + seg.vShift
            val gw1 = periodicGradNoise(uBoard, yMacro, 3, s + 17)
            val gw2 = periodicGradNoise(uBoard, yMacro * 2.1f, 6, s + 41) * 0.46f
            val gw3 = periodicGradNoise(uBoard, yMacro * 4.3f, 12, s + 73) * 0.18f
            val macroWarp = (gw1 + gw2 + gw3) * r.warpAmplitude

            // 2. Asymmetric domain-warped knots, dead pin-knots, tannin streaks & radial split
            var knotDeflect = 0f
            var knotMask = 0f
            var knotCollar = 0f
            var knotCrack = 0f
            var knotStreak = 0f
            var knotWarmHeart = false
            var knotDeadHole = false
            var knotRings = 0f
            if (seg.knots.isNotEmpty()) {
                for (k in seg.knots.indices) {
                    val kn = seg.knots[k]
                    val du = wrapDelta(u - kn.u)
                    val dv = pv - kn.pv
                    val kWarp = periodicGradNoise(uBoard, pv * 7.5f + k * 3.1f, 16, s + 211) * 0.24f
                    val nx = du / kn.radiusU
                    val ny = (dv + kWarp * kn.radiusV) / kn.radiusV
                    val dist2 = nx * nx + ny * ny
                    if (dist2 < 14f) {
                        val influence = exp(-dist2 * 0.44f)
                        knotDeflect += (if (dv >= 0f) 1f else -1f) * influence * (if (kn.deadHole) 0.18f else 0.28f)

                        // Organic dark resin/tannin streak bleeding horizontally along wood fibers
                        val streak = exp(-abs(du) / kn.streakLen) * exp(-(ny * ny) * 1.35f)
                        if (streak > knotStreak) knotStreak = streak

                        if (dist2 < 1.60f) {
                            val d = sqrt(dist2)
                            val ang = atan2(ny, nx)
                            val angularIrreg = 1f + 0.15f * sin(ang * 2f + kn.crackAngle) +
                                0.09f * cos(ang * 3f - kn.crackAngle * 1.7f)
                            val dWarped = d / angularIrreg
                            val mask = smoothstep(1.04f, 0.52f, dWarped)
                            if (mask > knotMask) {
                                knotMask = mask
                                knotWarmHeart = kn.warmHeart
                                knotDeadHole = kn.deadHole
                                val barkSide = 0.52f + 0.48f * cos(ang + kn.crackAngle)
                                knotCollar = smoothstep(1.18f, 0.88f, dWarped) *
                                    smoothstep(0.60f, 0.86f, dWarped) * barkSide
                                knotRings = 0.5f + 0.5f * sin(dWarped * 6.8f + kWarp * 4.5f)
                                val radialSplit = abs(sin((ang - kn.crackAngle) * 1.5f))
                                knotCrack = smoothstep(0.15f, 0.0f, radialSplit) *
                                    smoothstep(0.75f, 0.08f, dWarped)
                            }
                        }
                    }
                }
            }

            // 3. TRUE 3D CYLINDRICAL LOG-SLICING -> Parabolic Cathedral Flames + Tight Straight Edge Grain
            val trunkWave = sin((uBoard + gw1 * 0.15f) * twoPi * 1f + seg.curvePhase) * r.logCurveAmp +
                cos((uBoard + gw2 * 0.11f) * twoPi * 2f - seg.curvePhase) * (r.logCurveAmp * 0.40f)
            val dyLog = (pv - seg.pithY) * (if (plankCount == 1) 1.50f else 0.88f) + macroWarp + knotDeflect
            val dzLog = (seg.pithZ + trunkWave).coerceAtLeast(0.06f)
            val radialDist = sqrt(dyLog * dyLog + dzLog * dzLog)

            val rawRingPos = radialDist * r.ringFrequency * seg.ringScale
            val modulatedPos = sampleYearTable(yearTable, rawRingPos)
            val ringFrac = modulatedPos - floor(modulatedPos)

            val latewood = if (ringFrac < 0.78f) {
                (ringFrac / 0.78f).pow(r.latewoodSharpness)
            } else {
                ((1f - ringFrac) / 0.22f).pow(0.72f)
            }.coerceIn(0f, 1f)

            // 4. Multi-scale Anisotropic Wood Fibers + RAZOR-CRISP 1px HORIZONTAL CAPILLARY STRANDS!
            val fiberWarp = macroWarp * 3.8f + knotDeflect * 6.0f
            val yFib1 = v * 155f + seg.vShift * 13f + fiberWarp
            val yFib2 = v * 330f + seg.vShift * 23f + fiberWarp * 1.3f
            val f1 = periodicGradNoise(uBoard, yFib1, 14, s + 101)
            val f2 = periodicGradNoise(uBoard, yFib2, 28, s + 137)

            // True 1-pixel-tall crisp horizontal wood fibers & needle-thin open pores (photo crispness!)
            val capY1 = yPx * 0.68f + seg.vShift * 31f + fiberWarp * 1.6f
            val capY2 = yPx * 1.08f + seg.vShift * 53f + fiberWarp * 0.9f
            val capStrand = periodicGradNoise(uBoard, capY1, 18, s + 173) // long crisp horizontal hair-fibers
            val capTick = periodicGradNoise(uBoard, capY2, 64, s + 199)   // short open wood capillary pores
            val fiberGrain = f1 * 0.42f + f2 * 0.28f + capStrand * 0.30f

            // Ring-porous dark needle-thin open vessel pores (crisp 1px dark horizontal ticks!)
            val earlywoodBias = 1.0f - latewood * 0.50f
            val poreLong = if (capTick < -0.14f) ((-0.14f - capTick) / 0.42f).coerceIn(0f, 1f) else 0f
            val poreMedium = if (f2 < -0.20f) ((-0.20f - f2) / 0.42f).coerceIn(0f, 1f) else 0f
            val poreDepth = (poreLong * 0.68f + poreMedium * 0.32f) * earlywoodBias * r.poreStrength

            // Silvery dry-brushed 1px fiber highlights (authentic tactile sheen on raw/weathered wood!)
            val dryFiberHighlight = if (capStrand > 0.22f) {
                ((capStrand - 0.22f) / 0.44f).coerceIn(0f, 1f) * r.capillaryStrength * 0.22f
            } else {
                0f
            }

            // 5. Organic Heartwood Mineral Bands & Weathered Tannin Clouds
            val yBlotch = v * (if (plankCount == 1) 11f else 18f) + seg.vShift * 2.4f + macroWarp * 1.1f
            val bl1 = periodicGradNoise(uBoard, yBlotch, 4, s + 307)
            val bl2 = periodicGradNoise(uBoard, yBlotch * 2.2f, 8, s + 349) * 0.48f
            val blotch = (bl1 + bl2) * 0.50f

            val mineralBand = if (r.mineralBandStrength > 0f) {
                // Wide flowing dark-chocolate & glowing amber horizontal bands (Edler Nussbaum!)
                val mb1 = periodicGradNoise(uBoard, v * 15f + macroWarp * 1.2f, 2, s + 389)
                val mb2 = periodicGradNoise(uBoard, v * 34f + macroWarp * 1.5f, 5, s + 409) * 0.45f
                (mb1 + mb2) * r.mineralBandStrength
            } else {
                0f
            }

            // 6. Quarter-Sawn Medullary Ray Flecks (signature horizontal-cross flecks in Helle Eiche!)
            val medullary = if (r.medullaryStrength > 0f) {
                val rayBand = periodicGradNoise(uBoard, v * 38f, 56, s + 457)
                val rayMask = periodicGradNoise(uBoard, v * 8.5f, 12, s + 487)
                if (rayBand > 0.20f && rayMask > 0.02f) {
                    ((rayBand - 0.20f) / 0.44f).coerceIn(0f, 1f) *
                        ((rayMask - 0.02f) / 0.50f).coerceIn(0f, 1f) *
                        r.medullaryStrength * (1f - latewood * 0.35f)
                } else {
                    0f
                }
            } else {
                0f
            }

            // 7. Grain-Following Drying Check-Cracks (Altholz, Kamin-Eiche, Treibholz)
            var crackDepth = 0f
            if (r.crackStrength > 0f) {
                val ck1 = periodicGradNoise(uBoard, pv * 24f + fiberWarp * 0.52f, 10, s + 521)
                val ckMask = periodicGradNoise(uBoard, pv * 4.2f, 5, s + 547)
                val ridge = 1f - abs(ck1) * 11.5f
                if (ridge > 0f && ckMask > 0.14f) {
                    crackDepth = ridge.pow(2.4f) *
                        ((ckMask - 0.14f) / 0.42f).coerceIn(0f, 1f) *
                        r.crackStrength
                }
            }

            // Combine into organic timber tone coordinate [0 = deep pore/latewood .. 1 = bright earlywood]
            var tone = 0.77f - latewood * 0.52f
            tone += fiberGrain * r.fiberStrength
            tone += capStrand * r.capillaryStrength * 0.18f
            tone += blotch * r.blotchStrength
            tone += mineralBand * 0.60f
            tone += seg.toneShift + medullary * 0.60f + dryFiberHighlight
            tone -= poreDepth * 0.74f
            tone -= knotStreak * 0.22f
            tone -= edgePatina + endGrainDarken
            tone = tone.coerceIn(0f, 1f)

            // 4-stop organic timber color ramp
            var cr: Float
            var cg: Float
            var cb: Float
            when {
                tone < 0.24f -> {
                    val t = tone / 0.24f
                    cr = lerpF(pr, lr, t)
                    cg = lerpF(pg, lg, t)
                    cb = lerpF(pb, lb, t)
                }

                tone < 0.62f -> {
                    val t = (tone - 0.24f) / 0.38f
                    cr = lerpF(lr, mr, t)
                    cg = lerpF(lg, mg, t)
                    cb = lerpF(lb, mb, t)
                }

                else -> {
                    val t = (tone - 0.62f) / 0.38f
                    cr = lerpF(mr, er, t)
                    cg = lerpF(mg, eg, t)
                    cb = lerpF(mb, eb, t)
                }
            }

            cr *= (1f + seg.warmShift * 0.07f)
            cb *= (1f - seg.warmShift * 0.08f)

            // Weathered Driftwood & Slate organic color bleed (Image 6!):
            // Grey weathered patina streaks naturally through warm ochre planks AND warm wood peeks
            // through cool slate-blue boards along raised horizontal fibers!
            if (r.useWeatheredDriftwoodMix) {
                val weatherStreak = periodicGradNoise(uBoard, yFib1 * 0.65f, 8, s + 619) * 0.32f +
                    capStrand * 0.18f
                val localSlate = (seg.slateBias + weatherStreak + edgePatina * 1.4f).coerceIn(0.08f, 0.94f)
                val lumScale = 0.48f + tone * 0.76f
                // Chalky pale weathered dry-brush highlights on grey streaks
                val chalk = if (capStrand > 0.18f && localSlate > 0.45f) (capStrand - 0.18f) * 32f else 0f
                cr = lerpF(cr, ar * lumScale + chalk, localSlate)
                cg = lerpF(cg, ag * lumScale + chalk * 1.03f, localSlate)
                cb = lerpF(cb, ab * lumScale + chalk * 1.08f, localSlate)
            } else if (seg.isDarkBoard) {
                val darkMix = 0.30f
                val lumScale = 0.56f + tone * 0.62f
                cr = lerpF(cr, ar * lumScale, darkMix)
                cg = lerpF(cg, ag * lumScale, darkMix)
                cb = lerpF(cb, ab * lumScale, darkMix)
            }

            // Pale silvery oak medullary ray flecks
            if (medullary > 0.01f) {
                cr = lerpF(cr, er * 1.08f, medullary * 0.58f)
                cg = lerpF(cg, eg * 1.07f, medullary * 0.58f)
                cb = lerpF(cb, eb * 1.04f, medullary * 0.52f)
            }

            // Blend knots: dead charcoal pin-knots (Image 5) OR weathered amber split-heart knots (Image 6/7)
            if (knotCollar > 0.01f) {
                cr = lerpF(cr, pr, knotCollar * 0.78f)
                cg = lerpF(cg, pg, knotCollar * 0.78f)
                cb = lerpF(cb, pb, knotCollar * 0.78f)
            }
            if (knotMask > 0.01f) {
                val kr: Float
                val kg: Float
                val kb: Float
                if (knotDeadHole) {
                    // Deep pitch-dark dead alpine pin-knot hole (signature of Image 5!)
                    kr = pr * 0.65f
                    kg = pg * 0.65f
                    kb = pb * 0.65f
                } else if (knotWarmHeart) {
                    // Iconic warm terracotta-ochre rustic knot heart (Image 6!)
                    kr = lerpF(mr, er, 0.45f + knotRings * 0.42f) * 1.06f
                    kg = lerpF(mg, eg, 0.32f + knotRings * 0.34f)
                    kb = lerpF(mb, eb, 0.18f + knotRings * 0.20f)
                } else {
                    kr = lerpF(pr, lr, knotRings * 0.48f)
                    kg = lerpF(pg, lg, knotRings * 0.48f)
                    kb = lerpF(pb, lb, knotRings * 0.48f)
                }
                cr = lerpF(cr, kr, knotMask * 0.90f)
                cg = lerpF(cg, kg, knotMask * 0.90f)
                cb = lerpF(cb, kb, knotMask * 0.90f)
            }

            // Darken razor-thin crevices (cracks, knot splits, plank gaps)
            val creviceDark = (1f - crackDepth * 0.85f) *
                (1f - knotCrack * 0.88f) *
                (1f - seamDepth * 0.76f) *
                (1f - buttJointFactor * 0.68f)

            val idx = rowOff + x
            rBuf[idx] = cr * creviceDark * verticalLight
            gBuf[idx] = cg * creviceDark * verticalLight
            bBuf[idx] = cb * creviceDark * verticalLight

            // Micro-Height Map focused on HIGH-FREQUENCY tactile features (fibers, 1px pores, cracks,
            // crisp plank lips) — keeping macro ring relief subtle so matte wood NEVER looks like embossed plastic!
            val heightVal = 0.55f +
                latewood * 0.045f +
                fiberGrain * 0.14f +
                capStrand * 0.18f -
                poreDepth * 0.52f -
                crackDepth * 0.76f -
                knotCrack * 0.72f -
                (if (knotDeadHole) knotMask * 0.65f else knotMask * 0.12f) -
                seamDepth * 0.68f -
                buttJointFactor * 0.60f
            hBuf[idx] = heightVal
            roughBuf[idx] = (0.76f - latewood * 0.20f + poreDepth * 0.25f + crackDepth * 0.30f)
                .coerceIn(0.32f, 0.98f)
        }
    }

    // PASS 2: Periodic Central-Difference Normal Map -> Tactile Micro-Lighting + Crevice AO (100% Seamless!)
    val pixels = IntArray(total)
    val lx = 0.14f
    val ly = -0.60f
    val lz = 0.788f
    val hx = lx * 0.53f
    val hy = ly * 0.53f
    val hz = (lz + 1f) * 0.53f
    val bumpScale = r.bumpStrength
    val specGain = r.specularStrength
    val aoGain = r.aoStrength

    for (y in 0 until h) {
        val rowOff = y * w
        val yUp = if (y > 0) (y - 1) * w else rowOff
        val yDn = if (y < h - 1) (y + 1) * w else rowOff

        for (x in 0 until w) {
            val xL = if (x > 0) x - 1 else w - 1
            val xR = if (x < w - 1) x + 1 else 0
            val idx = rowOff + x

            val dhdx = (hBuf[rowOff + xR] - hBuf[rowOff + xL]) * bumpScale
            val dhdy = (hBuf[yDn + x] - hBuf[yUp + x]) * bumpScale

            val invLen = 1f / sqrt(dhdx * dhdx + dhdy * dhdy + 1f)
            val nx = -dhdx * invLen
            val ny = -dhdy * invLen
            val nz = invLen

            val ndl = (nx * lx + ny * ly + nz * lz).coerceAtLeast(0f)
            val diffuse = 0.78f + ndl * 0.30f

            val ndh = (nx * hx + ny * hy + nz * hz).coerceAtLeast(0f)
            val shininess = if (r.satinFinish) 22f else 10f
            val spec = ndh.pow(shininess) * (1f - roughBuf[idx]) * specGain

            val localAvgH = (hBuf[rowOff + xL] + hBuf[rowOff + xR] + hBuf[yUp + x] + hBuf[yDn + x]) * 0.25f
            val cavity = (localAvgH - hBuf[idx]).coerceIn(0f, 0.5f)
            val ao = 1f - cavity * aoGain * 2.1f

            // Subtle natural photographic micro-grain eliminates any digital smoothness
            val filmGrain = (hash01(idx, r.seed + 997) - 0.5f) * 5.0f

            val shade = (diffuse * ao).coerceIn(0.42f, 1.20f)
            val specAdd = spec * 190f
            val ir = (rBuf[idx] * shade + specAdd * 1.04f + filmGrain).toInt().coerceIn(0, 255)
            val ig = (gBuf[idx] * shade + specAdd * 0.96f + filmGrain).toInt().coerceIn(0, 255)
            val ib = (bBuf[idx] * shade + specAdd * 0.84f + filmGrain).toInt().coerceIn(0, 255)
            pixels[idx] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
        }
    }

    return pixels
}

private fun createBoardSegment(
    segSeed: Int,
    plankIndex: Int,
    segmentSlot: Int,
    r: WoodRecipe,
): BoardSegment {
    val uShift = hash01(segSeed, 1)
    val vShift = hash01(segSeed, 2) * 4.2f
    val pithY = if (r.quarterSawnPith) {
        if ((plankIndex % 2) == 0) -1.05f - hash01(segSeed, 3) * 0.85f else 2.05f + hash01(segSeed, 3) * 0.85f
    } else {
        -0.15f + hash01(segSeed, 3) * 1.30f
    }
    val pithZ = r.logRadiusBase * (0.76f + hash01(segSeed, 4) * 0.56f)
    val curvePhase = hash01(segSeed, 5) * (2.0 * PI).toFloat()
    val ringScale = 0.84f + hash01(segSeed, 6) * 0.34f
    val toneShift = (hash01(segSeed, 7) - 0.5f) * (if (r.plankCount > 1) 0.18f else 0.05f)
    val warmShift = (hash01(segSeed, 8) - 0.5f) * 2f

    // For Driftwood Slate, assign each board a continuous weathered slate bias (some blue-grey, some mixed, some warm!)
    val slateBias = if (r.useWeatheredDriftwoodMix) {
        when ((plankIndex + segmentSlot) % 3) {
            0 -> 0.72f + hash01(segSeed, 9) * 0.16f // cool weathered slate-blue board
            1 -> 0.42f + hash01(segSeed, 9) * 0.24f // mixed weathered charcoal-ochre board
            else -> 0.18f + hash01(segSeed, 9) * 0.22f // warm cinnamon wood with weathered grey grain edges
        }
    } else {
        0f
    }
    val isDarkBoard = !r.useWeatheredDriftwoodMix && hash01(segSeed, 10) < r.altBoardProbability

    val knots = buildList {
        if (r.knotChance > 0f && hash01(segSeed, 11) < r.knotChance) {
            val ku = hash01(segSeed, 12)
            val kpv = 0.24f + hash01(segSeed, 13) * 0.52f
            val radU = if (r.useWeatheredDriftwoodMix) {
                0.017f + hash01(segSeed, 14) * 0.014f
            } else {
                0.013f + hash01(segSeed, 14) * 0.016f
            }
            val radV = if (r.useWeatheredDriftwoodMix) {
                0.18f + hash01(segSeed, 15) * 0.12f
            } else {
                0.14f + hash01(segSeed, 15) * 0.12f
            }
            val warmHeart = if (r.useWeatheredDriftwoodMix) {
                hash01(segSeed, 16) > 0.22f
            } else {
                hash01(segSeed, 16) > 0.72f
            }
            add(
                WoodKnot(
                    u = ku,
                    pv = kpv,
                    radiusU = radU,
                    radiusV = radV,
                    warmHeart = warmHeart,
                    deadHole = false,
                    crackAngle = hash01(segSeed, 17) * (2.0 * PI).toFloat(),
                    streakLen = 0.032f + hash01(segSeed, 18) * 0.050f,
                ),
            )
        }
        // Small dark dead pin-knots / weathered twig holes (authentic alpine barnwood & rustic oak!)
        if (r.pinKnotChance > 0f) {
            for (pk in 0 until 2) {
                val pks = segSeed * 29 + pk * 71
                if (hash01(pks, 30) < r.pinKnotChance * 0.65f) {
                    add(
                        WoodKnot(
                            u = hash01(pks, 31),
                            pv = 0.18f + hash01(pks, 32) * 0.64f,
                            radiusU = 0.0055f + hash01(pks, 33) * 0.0055f,
                            radiusV = 0.075f + hash01(pks, 34) * 0.065f,
                            warmHeart = false,
                            deadHole = true,
                            crackAngle = hash01(pks, 35) * (2.0 * PI).toFloat(),
                            streakLen = 0.018f + hash01(pks, 36) * 0.025f,
                        ),
                    )
                }
            }
        }
    }

    return BoardSegment(
        seed = segSeed,
        uShift = uShift,
        vShift = vShift,
        pithY = pithY,
        pithZ = pithZ,
        curvePhase = curvePhase,
        ringScale = ringScale,
        toneShift = toneShift,
        warmShift = warmShift,
        slateBias = slateBias,
        isDarkBoard = isDarkBoard,
        knots = knots,
    )
}

/**
 * True horizontally periodic 2D Perlin Gradient Noise using quintic Hermite smoothing.
 * Wraps integer grid coordinate `ix` modulo [freqU] -> 100% mathematically seamless at u=0 / u=1.
 */
private fun periodicGradNoise(u: Float, y: Float, freqU: Int, seed: Int): Float {
    val fu = freqU.coerceAtLeast(1)
    val sx = u * fu
    val x0 = floor(sx).toInt()
    val y0 = floor(y).toInt()
    val fx = sx - x0
    val fy = y - y0

    val ix0 = ((x0 % fu) + fu) % fu
    val ix1 = (ix0 + 1) % fu
    val iy0 = y0
    val iy1 = y0 + 1

    val ux = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f)
    val uy = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f)

    val d00 = gradDot(ix0, iy0, seed, fx, fy)
    val d10 = gradDot(ix1, iy0, seed, fx - 1f, fy)
    val d01 = gradDot(ix0, iy1, seed, fx, fy - 1f)
    val d11 = gradDot(ix1, iy1, seed, fx - 1f, fy - 1f)

    val nx0 = d00 + (d10 - d00) * ux
    val nx1 = d01 + (d11 - d01) * ux
    return nx0 + (nx1 - nx0) * uy
}

private fun gradDot(ix: Int, iy: Int, seed: Int, dx: Float, dy: Float): Float {
    var h = ix * 374761393 + iy * 668265263 + seed * 1442695041
    h = (h xor (h ushr 13)) * 1274126177
    val g = (h xor (h ushr 16)) and 15
    return GRAD_X[g] * dx + GRAD_Y[g] * dy
}

private fun sampleYearTable(table: FloatArray, x: Float): Float {
    val n = table.size
    val pos = abs(x)
    val i0 = floor(pos).toInt()
    val frac = pos - i0
    val cycles = i0 / n
    val idx0 = i0 % n
    val idx1 = (idx0 + 1) % n
    val v0 = table[idx0]
    val v1 = if (idx1 == 0) table[n - 1] + 1f else table[idx1]
    return cycles * table[n - 1] + v0 + (v1 - v0) * frac
}

private fun isBetweenCircular(u: Float, a: Float, b: Float): Boolean =
    if (a <= b) u in a..b else (u >= a || u <= b)

private fun hash01(x: Int, y: Int): Float {
    var h = x * 374761393 + y * 668265263 + 1013904223
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

private fun wrap01(v: Float): Float {
    val m = v % 1f
    return if (m < 0f) m + 1f else m
}

private fun wrapDelta(d: Float): Float {
    var x = d
    if (x > 0.5f) x -= 1f
    if (x < -0.5f) x += 1f
    return x
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
