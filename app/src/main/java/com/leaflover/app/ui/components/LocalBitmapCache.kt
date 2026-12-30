package com.leaflover.app.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared, off-main-thread LRU cache for local user photos (plant avatars, hero images,
 * chat attachments, Hausmeister screenshots).
 *
 * Prevents UI-thread jank and memory churn by:
 * - Downsampling with [BitmapFactory.Options.inSampleSize] to the requested display edge
 * - Caching decoded [ImageBitmap] instances (16 MB cap) so scrolling never re-decodes
 * - Deduplicating concurrent decodes and remembering missing paths to avoid repeated disk stats
 * - Supporting background preloading right after Room loads the plant list
 */
object LocalBitmapCache {
    private const val MAX_CACHE_KB = 16 * 1024 // 16 MB shared bitmap cache
    private val decodeSemaphore = Semaphore(3)
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val memoryCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

    private val inFlight = ConcurrentHashMap<String, Deferred<ImageBitmap?>>()
    private val missingPaths = ConcurrentHashMap<String, Long>()
    private const val MISSING_TTL_MS = 10_000L

    private fun cacheKey(path: String, maxEdgePx: Int): String = "$path@$maxEdgePx"

    fun peek(path: String, maxEdgePx: Int): ImageBitmap? =
        memoryCache.get(cacheKey(path, maxEdgePx))

    fun clear() {
        memoryCache.evictAll()
        missingPaths.clear()
    }

    suspend fun load(path: String, maxEdgePx: Int): ImageBitmap? {
        val cleanPath = path.removePrefix("file://").trim()
        if (cleanPath.isEmpty()) return null
        val key = cacheKey(cleanPath, maxEdgePx)
        memoryCache.get(key)?.let { return it }

        val now = System.currentTimeMillis()
        missingPaths[cleanPath]?.let { failedAt ->
            if (now - failedAt < MISSING_TTL_MS) return null
            missingPaths.remove(cleanPath)
        }

        val existing = inFlight[key]
        if (existing != null) return existing.await()

        val created = preloadScope.async {
            decodeSemaphore.withPermit {
                memoryCache.get(key)?.let { return@withPermit it }
                val file = File(cleanPath)
                if (!file.exists() || !file.isFile) {
                    missingPaths[cleanPath] = System.currentTimeMillis()
                    return@withPermit null
                }
                val decoded = decodeFileDownsampled(file.absolutePath, maxEdgePx) ?: return@withPermit null
                memoryCache.put(key, decoded)
                decoded
            }
        }
        val winner = inFlight.putIfAbsent(key, created) ?: created
        if (winner !== created) {
            created.cancel()
            return winner.await()
        }
        return try {
            winner.await()
        } finally {
            inFlight.remove(key, winner)
        }
    }

    /** Gently pre-warms local plant photos off the UI thread so Family, Planer & Detail open with 0ms decode lag. */
    fun preload(entries: Collection<Pair<String, Int>>) {
        val targets = entries
            .map { (p, edge) -> p.removePrefix("file://").trim() to edge }
            .filter { (p, edge) -> p.startsWith("/") && peek(p, edge) == null }
            .distinct()
            .take(24)
        if (targets.isEmpty()) return
        preloadScope.launch {
            targets.forEach { (path, edge) ->
                runCatching { load(path, edge) }
            }
        }
    }

    private fun decodeFileDownsampled(filePath: String, maxEdgePx: Int): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return@runCatching null
        val targetEdge = maxEdgePx.coerceAtLeast(64)
        var sample = 1
        while (longest / (sample * 2) >= targetEdge) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(filePath, opts)?.asImageBitmap()
    }.getOrNull()
}
