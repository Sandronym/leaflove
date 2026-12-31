package com.leaflover.app.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Six independent, generative horizontal-grain ("Querfaser") wooden backboard styles
 * selectable independently of the active app theme.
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
            seed = 107,
            plankCount = 6,
            hasPlankSeams = true,
            buttJointsPerPlank = 1,
            earlywoodRgb = 0xBD8545,
            midwoodRgb = 0x7A481E,
            latewoodRgb = 0x3A1D09,
            poreRgb = 0x1A0B03,
            altBoardTintRgb = 0x623614,
            altBoardProbability = 0.38f,
            ringDensity = 4.6f,
            warpStrength = 0.58f,
            cathedralStrength = 0.08f,
            ringSharpness = 1.65f,
            fiberIntensity = 0.42f,
            microGrainIntensity = 0.28f,
            blotchIntensity = 0.48f,
            knotCountPerPlank = 2,
            crackIntensity = 0.26f,
            medullaryIntensity = 0.04f,
            vignetteStrength = 0.42f,
        ),
    ),
    LIGHT_OAK(
        key = "light_oak",
        title = "Helle Eiche",
        subtitle = "Sanftes Sand- & Naturholz mit feiner Querfaser",
        recipe = WoodRecipe(
            seed = 211,
            plankCount = 1,
            hasPlankSeams = false,
            buttJointsPerPlank = 0,
            earlywoodRgb = 0xCCB9A1,
            midwoodRgb = 0xB59F86,
            latewoodRgb = 0x957E65,
            poreRgb = 0x75604B,
            altBoardTintRgb = 0xBFA98F,
            altBoardProbability = 0.0f,
            ringDensity = 16.0f,
            warpStrength = 0.28f,
            cathedralStrength = 0.045f,
            ringSharpness = 1.25f,
            fiberIntensity = 0.46f,
            microGrainIntensity = 0.30f,
            blotchIntensity = 0.16f,
            knotCountPerPlank = 0,
            crackIntensity = 0.0f,
            medullaryIntensity = 0.26f,
            vignetteStrength = 0.08f,
            fineStripeBias = 0.55f,
        ),
    ),
    DARK_WALNUT(
        key = "dark_walnut",
        title = "Edler Nussbaum",
        subtitle = "Tiefes Espresso-Braun mit warmen Bernstein-Bändern",
        recipe = WoodRecipe(
            seed = 317,
            plankCount = 1,
            hasPlankSeams = false,
            buttJointsPerPlank = 0,
            earlywoodRgb = 0xBA7434,
            midwoodRgb = 0x5B3116,
            latewoodRgb = 0x2B1408,
            poreRgb = 0x150803,
            altBoardTintRgb = 0x4A2611,
            altBoardProbability = 0.0f,
            ringDensity = 8.5f,
            warpStrength = 0.16f,
            cathedralStrength = 0.018f,
            ringSharpness = 1.35f,
            fiberIntensity = 0.44f,
            microGrainIntensity = 0.32f,
            blotchIntensity = 0.62f,
            knotCountPerPlank = 0,
            crackIntensity = 0.0f,
            medullaryIntensity = 0.03f,
            vignetteStrength = 0.16f,
            fineStripeBias = 0.72f,
        ),
    ),
    SMOKED_OAK(
        key = "smoked_oak",
        title = "Räuchereiche",
        subtitle = "Ruhiges, fein strukturiertes Warmbraun",
        recipe = WoodRecipe(
            seed = 431,
            plankCount = 1,
            hasPlankSeams = false,
            buttJointsPerPlank = 0,
            earlywoodRgb = 0x886A4A,
            midwoodRgb = 0x6B5136,
            latewoodRgb = 0x4A3621,
            poreRgb = 0x2D1F11,
            altBoardTintRgb = 0x5F472F,
            altBoardProbability = 0.0f,
            ringDensity = 15.0f,
            warpStrength = 0.30f,
            cathedralStrength = 0.04f,
            ringSharpness = 1.45f,
            fiberIntensity = 0.50f,
            microGrainIntensity = 0.36f,
            blotchIntensity = 0.22f,
            knotCountPerPlank = 0,
            crackIntensity = 0.04f,
            medullaryIntensity = 0.06f,
            vignetteStrength = 0.12f,
            fineStripeBias = 0.58f,
        ),
    ),
    AGED_BARNWOOD(
        key = "aged_barnwood",
        title = "Altholz Rustikal",
        subtitle = "Sonnengegerbte Dielen mit Astlöchern & Patina",
        recipe = WoodRecipe(
            seed = 547,
            plankCount = 7,
            hasPlankSeams = true,
            buttJointsPerPlank = 1,
            earlywoodRgb = 0xC1945A,
            midwoodRgb = 0x926839,
            latewoodRgb = 0x5A3C1E,
            poreRgb = 0x251609,
            altBoardTintRgb = 0xA87D49,
            altBoardProbability = 0.45f,
            ringDensity = 5.0f,
            warpStrength = 0.66f,
            cathedralStrength = 0.09f,
            ringSharpness = 1.75f,
            fiberIntensity = 0.44f,
            microGrainIntensity = 0.32f,
            blotchIntensity = 0.28f,
            knotCountPerPlank = 2,
            crackIntensity = 0.34f,
            medullaryIntensity = 0.04f,
            vignetteStrength = 0.12f,
        ),
    ),
    DRIFTWOOD_SLATE(
        key = "driftwood_slate",
        title = "Treibholz & Schiefer",
        subtitle = "Verwittertes Blaugrau gemischt mit warmen Holzbrettern",
        recipe = WoodRecipe(
            seed = 659,
            plankCount = 6,
            hasPlankSeams = true,
            buttJointsPerPlank = 1,
            earlywoodRgb = 0xB38356,
            midwoodRgb = 0x765840,
            latewoodRgb = 0x3F3935,
            poreRgb = 0x232426,
            altBoardTintRgb = 0x586A75,
            altBoardProbability = 0.50f,
            ringDensity = 4.8f,
            warpStrength = 0.56f,
            cathedralStrength = 0.075f,
            ringSharpness = 1.60f,
            fiberIntensity = 0.48f,
            microGrainIntensity = 0.34f,
            blotchIntensity = 0.36f,
            knotCountPerPlank = 2,
            crackIntensity = 0.22f,
            medullaryIntensity = 0.03f,
            vignetteStrength = 0.14f,
            useCoolAlternatePlanks = true,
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
    val buttJointsPerPlank: Int,
    val earlywoodRgb: Int,
    val midwoodRgb: Int,
    val latewoodRgb: Int,
    val poreRgb: Int,
    val altBoardTintRgb: Int,
    val altBoardProbability: Float,
    val ringDensity: Float,
    val warpStrength: Float,
    val cathedralStrength: Float,
    val ringSharpness: Float,
    val fiberIntensity: Float,
    val microGrainIntensity: Float,
    val blotchIntensity: Float,
    val knotCountPerPlank: Int,
    val crackIntensity: Float,
    val medullaryIntensity: Float,
    val vignetteStrength: Float,
    val useCoolAlternatePlanks: Boolean = false,
    val fineStripeBias: Float = 0.25f,
)

private data class WoodKnot(
    val u: Float,
    val pv: Float,
    val radiusU: Float,
    val radiusV: Float,
    val darkCore: Boolean,
)

private data class PlankParams(
    val uShift: Float,
    val vShift: Float,
    val toneShift: Float,
    val isAlternate: Boolean,
    val buttJointU: Float?,
    val knots: List<WoodKnot>,
    val ringScale: Float,
)

/**
 * Pure Kotlin, zero-asset generative wood pixel synthesizer.
 *
 * Produces an ARGB_8888 pixel buffer of size `[width] x [height]` whose horizontal grain
 * ("Querfaser") is **mathematically periodic across `x ∈ [0, width)`**, guaranteeing
 * completely invisible wrap-around across 2× screen widths at any resolution.
 */
fun generateWoodPixels(
    preset: WoodBackboardId,
    width: Int,
    height: Int,
): IntArray {
    val w = width.coerceAtLeast(8)
    val h = height.coerceAtLeast(8)
    val r = preset.recipe
    val pixels = IntArray(w * h)
    val plankCount = r.plankCount.coerceAtLeast(1)

    // Precompute deterministic per-plank parameters so adjacent boards feel authentically varied
    val planks = Array(plankCount) { p ->
        val ps = r.seed * 73 + p * 197
        val uShift = hashFloat(ps, 1)
        val vShift = hashFloat(ps, 2) * 3.5f
        val toneShift = (hashFloat(ps, 3) - 0.5f) * 0.22f
        val isAlt = if (r.useCoolAlternatePlanks) {
            (p % 2 == 0) || hashFloat(ps, 4) < r.altBoardProbability * 0.55f
        } else {
            hashFloat(ps, 4) < r.altBoardProbability
        }
        val buttU = if (r.hasPlankSeams && r.buttJointsPerPlank > 0) {
            0.09f + hashFloat(ps, 5) * 0.82f
        } else {
            null
        }
        val knots = buildList {
            for (k in 0 until r.knotCountPerPlank) {
                val ks = ps * 31 + k * 89
                if (hashFloat(ks, 10) > 0.28f) {
                    val ku = (0.11f + k * 0.48f + hashFloat(ks, 11) * 0.34f) % 1f
                    val kpv = 0.24f + hashFloat(ks, 12) * 0.52f
                    val radU = 0.018f + hashFloat(ks, 13) * 0.020f
                    val radV = 0.14f + hashFloat(ks, 14) * 0.14f
                    add(
                        WoodKnot(
                            u = ku,
                            pv = kpv,
                            radiusU = radU,
                            radiusV = radV,
                            darkCore = if (r.useCoolAlternatePlanks) hashFloat(ks, 15) > 0.65f else hashFloat(ks, 15) > 0.35f,
                        ),
                    )
                }
            }
        }
        val ringScale = 0.88f + hashFloat(ps, 6) * 0.26f
        PlankParams(uShift, vShift, toneShift, isAlt, buttU, knots, ringScale)
    }

    val er = (r.earlywoodRgb shr 16) and 0xFF
    val eg = (r.earlywoodRgb shr 8) and 0xFF
    val eb = r.earlywoodRgb and 0xFF

    val mr = (r.midwoodRgb shr 16) and 0xFF
    val mg = (r.midwoodRgb shr 8) and 0xFF
    val mb = r.midwoodRgb and 0xFF

    val lr = (r.latewoodRgb shr 16) and 0xFF
    val lg = (r.latewoodRgb shr 8) and 0xFF
    val lb = r.latewoodRgb and 0xFF

    val pr = (r.poreRgb shr 16) and 0xFF
    val pg = (r.poreRgb shr 8) and 0xFF
    val pb = r.poreRgb and 0xFF

    val ar = (r.altBoardTintRgb shr 16) and 0xFF
    val ag = (r.altBoardTintRgb shr 8) and 0xFF
    val ab = r.altBoardTintRgb and 0xFF

    val invW = 1f / w.toFloat()
    val invH = 1f / h.toFloat()
    val twoPi = (2.0 * PI).toFloat()

    // Integer horizontal frequencies -> 100% mathematically seamless periodic wrap across u ∈ [0, 1)!
    // Low horizontal frequency + high vertical frequency creates authentic long straight Querfaser!
    val warpFreqU = 3
    val blotchFreqU = 6
    val fiberFreqU = 14
    val poreFreqU = 26
    val microFreqU = 44
    val medFreqU = 54

    for (y in 0 until h) {
        val v = (y + 0.5f) * invH
        val plankFloat = v * plankCount
        val pIdx = min(plankCount - 1, floor(plankFloat).toInt())
        val pv = plankFloat - pIdx
        val plank = planks[pIdx]
        val pSeed = r.seed + pIdx * 131

        // Organic bevelled plank seam (softer & more natural than hard black rectangles)
        var seamShade = 1f
        if (r.hasPlankSeams && plankCount > 1) {
            val edgeDist = min(pv, 1f - pv)
            if (edgeDist < 0.032f) {
                seamShade = 0.34f + (edgeDist / 0.032f) * 0.66f
            } else if (pv in 0.032f..0.068f) {
                seamShade = 1.05f
            }
        }

        // Subtle overhead gallery warmth
        val vyDist = (v - 0.46f) * 2f
        val verticalLight = 1f - r.vignetteStrength * (vyDist * vyDist * 0.68f)

        val rowOffset = y * w
        // Scale vertical fiber coordinates by overall height proportion so 1-plank & 7-plank presets
        // share similarly crisp, realistic wood fiber density!
        val vScale = 1f / plankCount.toFloat()
        val yWorld = pv * (2.6f * (6f / plankCount).coerceIn(1f, 3.2f)) + plank.vShift
        val yStripe = v * 28f + plank.vShift * 3.1f
        val yFiber = v * 175f + plank.vShift * 11f
        val yPore = v * 340f + plank.vShift * 19f
        val yMicro = v * 520f + plank.vShift * 29f
        val yBlotch = v * (if (plankCount == 1) 18f else 26f) + plank.vShift * 2.1f

        for (x in 0 until w) {
            val u = x * invW
            val uPlank = wrap01(u + plank.uShift)

            // 1. Knot flow deflection + knot core blend
            var knotDeflect = 0f
            var knotMask = 0f
            var knotRingVal = 0f
            var knotRim = 0f
            var knotDark = true
            if (plank.knots.isNotEmpty()) {
                for (k in plank.knots.indices) {
                    val knot = plank.knots[k]
                    val du = wrapDelta(u - knot.u)
                    val dv = pv - knot.pv
                    val nx = du / knot.radiusU
                    val ny = dv / knot.radiusV
                    val dist2 = nx * nx + ny * ny
                    if (dist2 < 10f) {
                        val influence = exp(-dist2 * 0.52f)
                        knotDeflect += (if (dv >= 0f) 1f else -1f) * influence * 0.72f
                        if (dist2 < 1.35f) {
                            val d = sqrt(dist2)
                            val mask = smoothstep(1.12f, 0.48f, d)
                            if (mask > knotMask) {
                                knotMask = mask
                                knotRingVal = 0.5f + 0.5f * sin(d * 15f)
                                // Thin dark ring outlining rustic knots
                                knotRim = smoothstep(1.22f, 0.94f, d) * smoothstep(0.66f, 0.92f, d)
                                knotDark = knot.darkCore
                            }
                        }
                    }
                }
            }

            // 2. Long, gentle periodic domain warp (stretched horizontally for true lumber grain!)
            val w1 = periodicNoise(uPlank, yWorld, warpFreqU, pSeed + 11)
            val w2 = periodicNoise(uPlank, yWorld * 2.0f, warpFreqU * 2, pSeed + 23) * 0.45f
            val w3 = periodicNoise(uPlank, yWorld * 4.0f, warpFreqU * 4, pSeed + 37) * 0.18f
            val warp = (w1 + w2 + w3) * 0.61f

            val cathedralArch = sin((uPlank + warp * 0.10f) * twoPi * 2f) * r.cathedralStrength
            val ringCoord = (pv + cathedralArch) * r.ringDensity * plank.ringScale +
                warp * r.warpStrength +
                knotDeflect
            val ringFrac = ringCoord - floor(ringCoord)
            // Asymmetric earlywood (broad warm) vs latewood (crisp narrow dark grain line)
            val rawRing = if (ringFrac < 0.78f) ringFrac / 0.78f else (1f - ringFrac) / 0.22f
            val ringValue = rawRing.coerceIn(0f, 1f).pow(r.ringSharpness)

            // 3. Long horizontal heartwood bands (critical for Walnut & Oak continuous planks!)
            val band = periodicNoise(uPlank, yStripe + warp * 0.45f, 4, pSeed + 41)

            // 4. Multi-scale fine horizontal wood fibers & micro-pores ("Querfaser")
            val fiber1 = periodicNoise(uPlank, yFiber + warp * 1.4f, fiberFreqU, pSeed + 53)
            val fiber2 = periodicNoise(uPlank, yPore + warp * 1.8f, poreFreqU, pSeed + 71)
            val micro = periodicNoise(uPlank, yMicro, microFreqU, pSeed + 83)
            val fiberMix = fiber1 * 0.50f + fiber2 * 0.34f + micro * 0.16f

            // Sharp dark open wood pores (tiny dark horizontal pin-dashes like real oak/walnut!)
            val poreSpike = if (fiber2 < 0.18f) (0.18f - fiber2) / 0.18f else 0f

            // 5. Organic heartwood / weathering mottling streaks
            val blotch1 = periodicNoise(uPlank, yBlotch, blotchFreqU, pSeed + 97)
            val blotch2 = periodicNoise(uPlank, yBlotch * 2.1f, blotchFreqU * 2, pSeed + 109) * 0.42f
            val blotch = ((blotch1 + blotch2) / 1.42f).coerceIn(0f, 1f)

            // 6. Optional delicate cross-grain medullary rays (signature of Helle Eiche!)
            val medullary = if (r.medullaryIntensity > 0f) {
                val m = periodicNoise(uPlank, v * 58f, medFreqU, pSeed + 149)
                if (m > 0.74f) ((m - 0.74f) / 0.26f) * r.medullaryIntensity else 0f
            } else {
                0f
            }

            // 7. Optional subtle rustic horizontal check-cracks / splits
            var crackDarken = 1f
            if (r.crackIntensity > 0f) {
                val c = periodicNoise(uPlank, pv * 38f + warp * 0.5f, 14, pSeed + 193)
                if (c > 0.92f) {
                    val t = ((c - 0.92f) / 0.08f).coerceIn(0f, 1f)
                    crackDarken = 1f - t * r.crackIntensity * 1.45f
                }
            }

            // 8. Soft weathered vertical butt-joint per plank (wrapped periodically in u!)
            var jointShade = 1f
            val buttU = plank.buttJointU
            if (buttU != null) {
                val jDist = abs(wrapDelta(u - buttU))
                if (jDist < 0.0018f) {
                    jointShade = 0.40f
                } else if (jDist < 0.0038f) {
                    jointShade = 0.84f
                }
            }

            // Blend ring structure with straight horizontal stripe bands + crisp micro-fibers
            val ringWeight = (1f - r.fineStripeBias * 0.55f) * 0.62f
            var tone = 0.82f - ringValue * ringWeight
            tone = lerpF(tone, band * 0.95f, r.fineStripeBias * 0.52f)
            tone += (fiberMix - 0.5f) * r.fiberIntensity
            tone += (micro - 0.5f) * r.microGrainIntensity
            tone -= poreSpike * (0.24f + r.microGrainIntensity * 0.45f)
            tone += (blotch - 0.5f) * r.blotchIntensity
            tone += plank.toneShift + medullary
            tone = tone.coerceIn(0f, 1f)

            // 4-stop rich timber color ramp
            var cr: Float
            var cg: Float
            var cb: Float
            when {
                tone < 0.25f -> {
                    val t = tone / 0.25f
                    cr = lerpF(pr, lr, t)
                    cg = lerpF(pg, lg, t)
                    cb = lerpF(pb, lb, t)
                }

                tone < 0.62f -> {
                    val t = (tone - 0.25f) / 0.37f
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

            // Alternate plank tint (gives Driftwood Slate weathered blue-grey vs warm wood planks,
            // and Honey/Rustic Oak natural board-to-board diversity!)
            if (plank.isAlternate) {
                val altMix = if (r.useCoolAlternatePlanks) {
                    (0.58f + (1f - blotch) * 0.28f).coerceIn(0f, 0.88f)
                } else {
                    0.28f
                }
                val altScale = 0.52f + tone * 0.70f
                cr = lerpF(cr, ar * altScale, altMix)
                cg = lerpF(cg, ag * altScale, altMix)
                cb = lerpF(cb, ab * altScale, altMix)
            }

            // Blend rustic knot center + subtle dark outline ring
            if (knotRim > 0.01f) {
                cr = lerpF(cr, pr.toFloat(), knotRim * 0.65f)
                cg = lerpF(cg, pg.toFloat(), knotRim * 0.65f)
                cb = lerpF(cb, pb.toFloat(), knotRim * 0.65f)
            }
            if (knotMask > 0.01f) {
                val kr: Float
                val kg: Float
                val kb: Float
                if (knotDark) {
                    kr = lerpF(pr, lr, knotRingVal * 0.60f)
                    kg = lerpF(pg, lg, knotRingVal * 0.60f)
                    kb = lerpF(pb, lb, knotRingVal * 0.60f)
                } else {
                    kr = lerpF(mr, er, 0.42f + knotRingVal * 0.45f)
                    kg = lerpF(mg, eg, 0.34f + knotRingVal * 0.38f)
                    kb = lerpF(mb, eb, 0.24f + knotRingVal * 0.28f)
                }
                cr = lerpF(cr, kr, knotMask * 0.86f)
                cg = lerpF(cg, kg, knotMask * 0.86f)
                cb = lerpF(cb, kb, knotMask * 0.86f)
            }

            val finalShade = (seamShade * jointShade * crackDarken * verticalLight).coerceIn(0.18f, 1.12f)
            val ir = (cr * finalShade).toInt().coerceIn(0, 255)
            val ig = (cg * finalShade).toInt().coerceIn(0, 255)
            val ib = (cb * finalShade).toInt().coerceIn(0, 255)
            pixels[rowOffset + x] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
        }
    }

    return pixels
}

/**
 * Horizontally periodic 2D value noise over integer horizontal frequency [freqU].
 * Because `ix0` and `ix1` wrap modulo [freqU], `periodicNoise(0f, y, ...)` is bit-for-bit
 * identical to `periodicNoise(1f, y, ...)`.
 */
private fun periodicNoise(u: Float, y: Float, freqU: Int, seed: Int): Float {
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

    val ux = fx * fx * (3f - 2f * fx)
    val uy = fy * fy * (3f - 2f * fy)

    val n00 = latticeHash(ix0, iy0, seed)
    val n10 = latticeHash(ix1, iy0, seed)
    val n01 = latticeHash(ix0, iy1, seed)
    val n11 = latticeHash(ix1, iy1, seed)

    val nx0 = n00 + (n10 - n00) * ux
    val nx1 = n01 + (n11 - n01) * ux
    return nx0 + (nx1 - nx0) * uy
}

private fun latticeHash(x: Int, y: Int, seed: Int): Float {
    var h = x * 374761393 + y * 668265263 + seed * 1442695041
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

private fun hashFloat(seed: Int, salt: Int): Float = latticeHash(seed, salt, 9137)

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

private fun lerpF(a: Int, b: Int, t: Float): Float = a + (b - a) * t
private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
