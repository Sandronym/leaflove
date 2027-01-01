package com.leaflover.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.leaflover.app.ui.theme.ForestBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

/** Height of the fast fade from the wooden shelf's bottom edge into the screen background. */
const val WOOD_BOTTOM_FADE_DP = 10f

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
 * Wraps an unbounded vertical scroll offset [scrollYPx] into `[0, periodPx)` for seamless
 * infinite tiling of the rotated vertical wood backboard on the Family screen.
 */
fun seamlessVerticalOffsetPx(scrollYPx: Float, periodPx: Float): Float {
    val p = periodPx.coerceAtLeast(1f)
    val mod = scrollYPx % p
    return if (mod < 0f) mod + p else mod
}

/** Kept for periodic math utility tests. */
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
 * Memory-bounded cache of procedurally synthesized seamless horizontal wood tiles.
 * Zero APK image assets — textures are generated off-UI-thread in code and cached in RAM.
 */
object WoodTextureCache {
    private data class CacheKey(
        val preset: WoodBackboardId,
        val width: Int,
        val height: Int,
    )

    // Keep up to ~12 MB (~2 crisp 1152×420 hero tiles + all 6 Settings swatches)
    private val cache = object : LruCache<CacheKey, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: CacheKey, value: Bitmap): Int = value.byteCount
    }

    fun peek(preset: WoodBackboardId, width: Int, height: Int): Bitmap? =
        cache.get(CacheKey(preset, width, height))

    suspend fun getOrGenerate(
        preset: WoodBackboardId,
        width: Int,
        height: Int,
    ): Bitmap {
        val key = CacheKey(preset, width, height)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            cache.get(key)?.let { return@withContext it }
            val pixels = generateWoodPixels(preset, width, height)
            val bmp = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
            cache.put(key, bmp)
            bmp
        }
    }

    /** Pre-warms the full-res hero tile for [preset] off the UI thread so PlantDetail opens instantly. */
    suspend fun preloadHero(preset: WoodBackboardId) {
        getOrGenerate(preset, HERO_TILE_WIDTH, HERO_TILE_HEIGHT)
    }

    const val HERO_TILE_WIDTH = 1152
    const val HERO_TILE_HEIGHT = 420
    const val SWATCH_WIDTH = 280
    const val SWATCH_HEIGHT = 104
}

/**
 * Procedural, resolution-independent horizontal-grain wooden backboard behind the plant detail Polaroid.
 *
 * Synthesizes a mathematically seamless tile in code (0 KB bundled assets) and maps it across
 * **2× screen width** using a GPU `BitmapShader(TileMode.REPEAT, TileMode.CLAMP)`, so swiping
 * left/right across plants glides effortlessly at 120fps across an endless wooden gallery wall
 * repeating only every 2 plants with zero visible seam.
 *
 * Reads [scrollPagesProvider] exclusively in the draw phase -> zero recompositions while swiping!
 */
@Composable
fun SeamlessWoodBackboard(
    woodId: WoodBackboardId,
    scrollPagesProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val cached = WoodTextureCache.peek(
        woodId,
        WoodTextureCache.HERO_TILE_WIDTH,
        WoodTextureCache.HERO_TILE_HEIGHT,
    )
    val bitmap by produceState(initialValue = cached, key1 = woodId) {
        if (value == null) {
            value = WoodTextureCache.getOrGenerate(
                preset = woodId,
                width = WoodTextureCache.HERO_TILE_WIDTH,
                height = WoodTextureCache.HERO_TILE_HEIGHT,
            )
        }
    }

    val shaderPaint = remember(bitmap) {
        val bmp = bitmap ?: return@remember null
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
        }
    }
    val shaderMatrix = remember { Matrix() }
    val fallbackColor = remember(woodId) { Color(0xFF000000 or woodId.recipe.midwoodRgb.toLong()) }

    Canvas(modifier = modifier) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val bmp = bitmap
        val paint = shaderPaint

        if (bmp != null && paint != null) {
            // Map tile width strictly to 2× screen width so texture repeats seamlessly every 2 plants!
            val periodPx = w * 2f
            val scaleX = periodPx / bmp.width.toFloat()
            val scaleY = h / bmp.height.toFloat()
            val phasePx = seamlessTexturePhase(scrollPagesProvider(), periodPages = 2f) * w

            shaderMatrix.reset()
            shaderMatrix.setScale(scaleX, scaleY)
            shaderMatrix.postTranslate(-phasePx, 0f)
            paint.shader.setLocalMatrix(shaderMatrix)

            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
            }
        } else {
            drawRect(color = fallbackColor)
        }

        // Subtle overhead gallery spotlight (kept neutral at the bottom so the fast fade stays clean).
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.09f),
                    0.68f to Color.Transparent,
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.5f, h * 0.26f),
                radius = w * 0.88f,
            ),
            size = Size(w, h),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = 0.14f),
                    0.08f to Color.Transparent,
                    1.0f to Color.Transparent,
                ),
            ),
            size = Size(w, h),
        )
        // Rapid 10dp fade from the wooden bottom edge into the screen background.
        val fadePx = WOOD_BOTTOM_FADE_DP.dp.toPx().coerceIn(0f, h)
        if (fadePx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ForestBg),
                    startY = h - fadePx,
                    endY = h,
                ),
                topLeft = Offset(0f, h - fadePx),
                size = Size(w, fadePx),
            )
        }
    }
}

/**
 * Procedural, resolution-independent VERTICAL-grain ("Stehend") wooden backboard for the Family
 * screen. Reuses the exact cached hero tile rotated 90° so the seamless periodic axis runs
 * vertically and tiles infinitely in 1:1 lockstep with the scrolling plant list (0 extra RAM,
 * 0 recompositions while scrolling).
 */
@Composable
fun SeamlessVerticalWoodBackboard(
    woodId: WoodBackboardId,
    scrollYPxProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val cached = WoodTextureCache.peek(
        woodId,
        WoodTextureCache.HERO_TILE_WIDTH,
        WoodTextureCache.HERO_TILE_HEIGHT,
    )
    val bitmap by produceState(initialValue = cached, key1 = woodId) {
        if (value == null) {
            value = WoodTextureCache.getOrGenerate(
                preset = woodId,
                width = WoodTextureCache.HERO_TILE_WIDTH,
                height = WoodTextureCache.HERO_TILE_HEIGHT,
            )
        }
    }

    val shaderPaint = remember(bitmap) {
        val bmp = bitmap ?: return@remember null
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
        }
    }
    val shaderMatrix = remember { Matrix() }
    val fallbackColor = remember(woodId) { Color(0xFF000000 or woodId.recipe.midwoodRgb.toLong()) }

    Canvas(modifier = modifier) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val bmp = bitmap
        val paint = shaderPaint

        if (bmp != null && paint != null) {
            // Rotate bitmap +90° so its periodic horizontal grain axis runs vertically (Y)
            // and its cross-plank height fills the full screen width (X) with true proportions.
            val scaleAcross = w / bmp.height.toFloat()
            val periodY = bmp.width.toFloat() * scaleAcross
            val phaseY = seamlessVerticalOffsetPx(scrollYPxProvider(), periodY)

            shaderMatrix.reset()
            shaderMatrix.setRotate(90f)
            shaderMatrix.postTranslate(bmp.height.toFloat(), 0f)
            shaderMatrix.postScale(scaleAcross, scaleAcross)
            shaderMatrix.postTranslate(0f, -phaseY)
            paint.shader.setLocalMatrix(shaderMatrix)

            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
            }
        } else {
            drawRect(color = fallbackColor)
        }

        // Subtle gallery vignette under header & above footer so wood frames the cards cleanly.
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = 0.16f),
                    0.05f to Color.Transparent,
                    0.95f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.16f),
                ),
            ),
            size = Size(w, h),
        )
    }
}

/**
 * Compact live-generated horizontal wood preview swatch for the Settings picker.
 */
@Composable
fun WoodPresetSwatch(
    woodId: WoodBackboardId,
    modifier: Modifier = Modifier,
) {
    val cached = WoodTextureCache.peek(
        woodId,
        WoodTextureCache.SWATCH_WIDTH,
        WoodTextureCache.SWATCH_HEIGHT,
    )
    val bitmap by produceState(initialValue = cached, key1 = woodId) {
        if (value == null) {
            value = WoodTextureCache.getOrGenerate(
                preset = woodId,
                width = WoodTextureCache.SWATCH_WIDTH,
                height = WoodTextureCache.SWATCH_HEIGHT,
            )
        }
    }
    val paint = remember(bitmap) {
        val bmp = bitmap ?: return@remember null
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
        }
    }
    val matrix = remember { Matrix() }
    val fallbackColor = remember(woodId) { Color(0xFF000000 or woodId.recipe.midwoodRgb.toLong()) }

    if (bitmap == null || paint == null) {
        Box(modifier = modifier.background(fallbackColor))
    } else {
        Canvas(modifier = modifier) {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val bmp = bitmap ?: return@Canvas
            matrix.reset()
            matrix.setScale(w / bmp.width.toFloat(), h / bmp.height.toFloat())
            paint.shader.setLocalMatrix(matrix)
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
            }
        }
    }
}
