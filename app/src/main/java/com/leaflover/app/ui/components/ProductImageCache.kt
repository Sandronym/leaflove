package com.leaflover.app.ui.components

import android.content.Context
import android.graphics.Bitmap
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
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, thermal- and battery-friendly image cache (memory LRU + disk cache)
 * for Austrian shop product thumbnails:
 * - Caches [ImageBitmap] directly (avoids repeated `asImageBitmap()` per recomposition)
 * - Caps concurrent network downloads to 4 via [Semaphore] (prevents modem/CPU spikes)
 * - Deduplicates in-flight URLs and negative-caches broken URLs for 15 minutes
 * - Decodes cached disk files directly without allocating intermediate byte arrays
 * - Supports low-concurrency background preloading for the visible Market category
 */
object ProductImageCache {
    private const val MAX_CACHE_KB = 8 * 1024 // 8 MB in-memory ImageBitmap cache
    private const val MAX_THUMB_PX = 240
    private const val DIR_NAME = "product_images"
    private const val FAILED_URL_TTL_MS = 15 * 60 * 1000L

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val networkSemaphore = Semaphore(4)
    private val preloadSemaphore = Semaphore(2)

    private val memoryCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

    private val inFlight = ConcurrentHashMap<String, Deferred<ImageBitmap?>>()
    private val failedUrls = ConcurrentHashMap<String, Long>()

    private fun cacheKey(url: String, maxEdgePx: Int): String =
        if (maxEdgePx == MAX_THUMB_PX) url else "$url@$maxEdgePx"

    fun peek(url: String, maxEdgePx: Int = MAX_THUMB_PX): ImageBitmap? =
        memoryCache.get(cacheKey(url.trim(), maxEdgePx))

    fun clearCache(context: Context) {
        memoryCache.evictAll()
        failedUrls.clear()
        runCatching {
            File(context.applicationContext.cacheDir, DIR_NAME).deleteRecursively()
        }
    }

    suspend fun load(context: Context, url: String, maxEdgePx: Int = MAX_THUMB_PX): ImageBitmap? {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return null
        val key = cacheKey(cleanUrl, maxEdgePx)
        memoryCache.get(key)?.let { return it }

        val now = System.currentTimeMillis()
        failedUrls[cleanUrl]?.let { failedAt ->
            if (now - failedAt < FAILED_URL_TTL_MS) return null
            failedUrls.remove(cleanUrl)
        }

        val existing = inFlight[key]
        if (existing != null) return existing.await()

        val appContext = context.applicationContext
        val created = ioScope.async {
            memoryCache.get(key)?.let { return@async it }
            if (cleanUrl.startsWith("/")) {
                val localFile = File(cleanUrl)
                if (!localFile.exists() || !localFile.isFile) {
                    failedUrls[cleanUrl] = System.currentTimeMillis()
                    return@async null
                }
                val decoded = decodeFileDownsampled(localFile.absolutePath, maxEdgePx) ?: return@async null
                memoryCache.put(key, decoded)
                return@async decoded
            }

            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return@async null

            val cacheDir = File(appContext.cacheDir, DIR_NAME).apply { mkdirs() }
            val diskFile = File(cacheDir, sha256Hex(cleanUrl) + ".img")

            if (diskFile.exists() && diskFile.length() > 0L) {
                val fromDisk = decodeFileDownsampled(diskFile.absolutePath, maxEdgePx)
                if (fromDisk != null) {
                    memoryCache.put(key, fromDisk)
                    return@async fromDisk
                }
                runCatching { diskFile.delete() }
            }

            val downloaded = networkSemaphore.withPermit { downloadBytes(cleanUrl) }
            if (downloaded == null || downloaded.isEmpty()) {
                failedUrls[cleanUrl] = System.currentTimeMillis()
                return@async null
            }
            val decoded = decodeDownsampled(downloaded, maxEdgePx)
            if (decoded == null) {
                failedUrls[cleanUrl] = System.currentTimeMillis()
                return@async null
            }
            runCatching { diskFile.writeBytes(downloaded) }
            memoryCache.put(key, decoded)
            decoded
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

    /** Downloads and returns raw image bytes (using disk cache if already fetched). */
    suspend fun fetchCachedFile(context: Context, url: String): File? {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return null
        load(context, cleanUrl, maxEdgePx = 640) ?: return null
        val diskFile = File(File(context.applicationContext.cacheDir, DIR_NAME), sha256Hex(cleanUrl) + ".img")
        return diskFile.takeIf { it.exists() && it.length() > 0L }
    }

    /**
     * Gently pre-warms up to [limit] product thumbnails off the UI thread.
     * Disk-cached thumbnails are decoded immediately; network fetches stay throttled.
     */
    fun preload(context: Context, urls: Collection<String>, limit: Int = 10) {
        val appContext = context.applicationContext
        val candidates = urls.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && peek(it) == null }
            .distinct()
            .take(limit)
            .toList()
        if (candidates.isEmpty()) return
        ioScope.launch {
            candidates.forEach { url ->
                preloadSemaphore.withPermit {
                    runCatching { load(appContext, url) }
                }
            }
        }
    }

    private fun downloadBytes(urlString: String, redirectsLeft: Int = 3): ByteArray? = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LeafLoverAndroid/1.15 (https://github.com/Sandronym/leaflove)")
            setRequestProperty("Accept", "image/webp,image/*,*/*;q=0.8")
        }
        try {
            val code = conn.responseCode
            if (code in 300..399 && redirectsLeft > 0) {
                val loc = conn.getHeaderField("Location")?.trim()
                if (!loc.isNullOrBlank()) {
                    val nextUrl = URL(URL(urlString), loc).toString()
                    return@runCatching downloadBytes(nextUrl, redirectsLeft - 1)
                }
            }
            if (code !in 200..299) return@runCatching null
            val contentType = conn.contentType.orEmpty().lowercase()
            if (contentType.isNotBlank() && !contentType.startsWith("image/") && !contentType.contains("octet-stream")) {
                return@runCatching null
            }
            conn.inputStream.use { input ->
                val maxBytes = 2 * 1024 * 1024
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(chunk)
                    if (n <= 0) break
                    total += n
                    if (total > maxBytes) return@runCatching null
                    buffer.write(chunk, 0, n)
                }
                buffer.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun decodeFileDownsampled(filePath: String, maxEdge: Int): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return@runCatching null
        var sample = 1
        while (longest / (sample * 2) >= maxEdge) sample *= 2
        BitmapFactory.decodeFile(
            filePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            },
        )?.asImageBitmap()
    }.getOrNull()

    private fun decodeDownsampled(bytes: ByteArray, maxEdge: Int): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return@runCatching null
        var sample = 1
        while (longest / (sample * 2) >= maxEdge) sample *= 2
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            },
        )?.asImageBitmap()
    }.getOrNull()

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
