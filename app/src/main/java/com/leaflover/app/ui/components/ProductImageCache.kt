package com.leaflover.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Lightweight zero-dependency image cache (memory LRU + disk cache) for scraped
 * Austrian shop product thumbnails. Downsamples bitmaps to <= 220px edge to keep
 * memory footprint minimal.
 */
object ProductImageCache {
    private const val MAX_CACHE_KB = 6 * 1024 // 6 MB in-memory bitmap cache
    private const val MAX_THUMB_PX = 220
    private const val DIR_NAME = "product_images"

    private val memoryCache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun peek(url: String): Bitmap? = memoryCache.get(url)

    fun clearCache(context: Context) {
        memoryCache.evictAll()
        runCatching {
            File(context.applicationContext.cacheDir, DIR_NAME).deleteRecursively()
        }
    }

    suspend fun load(context: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        memoryCache.get(cleanUrl)?.let { return@withContext it }

        if (cleanUrl.startsWith("/")) {
            val localFile = File(cleanUrl)
            if (!localFile.exists() || !localFile.isFile) return@withContext null
            val bytes = runCatching { localFile.readBytes() }.getOrNull() ?: return@withContext null
            val bitmap = decodeDownsampled(bytes, MAX_THUMB_PX) ?: return@withContext null
            memoryCache.put(cleanUrl, bitmap)
            return@withContext bitmap
        }

        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return@withContext null

        val cacheDir = File(context.applicationContext.cacheDir, DIR_NAME).apply { mkdirs() }
        val diskFile = File(cacheDir, sha256Hex(cleanUrl) + ".img")

        val bytes = if (diskFile.exists() && diskFile.length() > 0L) {
            runCatching { diskFile.readBytes() }.getOrNull()
        } else {
            val downloaded = downloadBytes(cleanUrl)
            if (downloaded != null && downloaded.isNotEmpty()) {
                runCatching { diskFile.writeBytes(downloaded) }
            }
            downloaded
        } ?: return@withContext null

        val bitmap = decodeDownsampled(bytes, MAX_THUMB_PX) ?: run {
            // Corrupt/HTML response cached on disk -> clean up.
            runCatching { diskFile.delete() }
            return@withContext null
        }
        memoryCache.put(cleanUrl, bitmap)
        bitmap
    }

    private fun downloadBytes(urlString: String, redirectsLeft: Int = 3): ByteArray? = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LeafLoverAndroid/1.9")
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

    private fun decodeDownsampled(bytes: ByteArray, maxEdge: Int): Bitmap? = runCatching {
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
            BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }.getOrNull()

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
