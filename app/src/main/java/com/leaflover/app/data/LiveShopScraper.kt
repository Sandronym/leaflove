package com.leaflover.app.data

import com.leaflover.app.domain.GardenShop
import com.leaflover.app.domain.ShopCategory
import com.leaflover.app.domain.ShopProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ScrapeResult(
    val mergedProducts: List<ShopProduct>,
    val addedCount: Int,
    val updatedCount: Int,
    val fetchedCount: Int,
    val logs: List<String>,
)

/**
 * Lightweight on-device Austrian garden shop scraper triggered from the Backroom.
 * Extracts Schema.org JSON-LD Product entries and HTML product cards directly over HTTPS,
 * merging fresh prices/images into the local catalog without losing admin customizations.
 */
class LiveShopScraper(
    private val connectTimeoutMs: Int = 7_000,
    private val readTimeoutMs: Int = 10_000,
) {
    suspend fun scrapeIntoCatalog(
        existing: List<ShopProduct>,
        shops: List<GardenShop>,
        categories: List<ShopCategory>,
        targetShop: GardenShop? = null,
        targetCategory: ShopCategory? = null,
        onStatus: (String) -> Unit = {},
    ): ScrapeResult = withContext(Dispatchers.IO) {
        val activeShops = targetShop?.let { listOf(it) } ?: shops
        val activeCategories = targetCategory?.let { listOf(it) } ?: categories.take(6)
        val fetched = mutableListOf<ShopProduct>()
        val logs = mutableListOf<String>()

        for (shop in activeShops) {
            var shopFound = 0
            for (cat in activeCategories) {
                val url = shop.searchUrl(cat.searchQuery)
                onStatus("Scrape ${shop.name} · ${cat.name}…")
                val html = fetchHtml(url)
                if (html.isNullOrBlank()) continue
                val items = extractProductsFromHtml(
                    html = html,
                    baseUrl = url,
                    shopDomain = shop.domain,
                    categoryKey = cat.key,
                    limit = 8,
                )
                fetched += items
                shopFound += items.size
            }
            logs += if (shopFound > 0) {
                "${shop.name}: $shopFound Treffer geladen"
            } else {
                "${shop.name}: keine neuen Karten erkannt"
            }
        }

        val merged = mergeScrapedProducts(existing, fetched)
        ScrapeResult(
            mergedProducts = merged.products,
            addedCount = merged.added,
            updatedCount = merged.updated,
            fetchedCount = fetched.size,
            logs = logs,
        )
    }

    private fun fetchHtml(urlString: String): String? = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) LeafLover/1.10")
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            setRequestProperty("Accept-Language", "de-AT,de;q=0.9")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val maxChars = 450_000
                val sb = StringBuilder()
                val buf = CharArray(4096)
                while (sb.length < maxChars) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    sb.append(buf, 0, read)
                }
                sb.toString()
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

data class MergeOutcome(
    val products: List<ShopProduct>,
    val added: Int,
    val updated: Int,
)

fun mergeScrapedProducts(
    existing: List<ShopProduct>,
    scraped: List<ShopProduct>,
): MergeOutcome {
    val byUrl = LinkedHashMap<String, ShopProduct>(existing.size + scraped.size)
    existing.forEach { byUrl[it.url] = it }
    var added = 0
    var updated = 0
    for (item in scraped) {
        val prev = byUrl[item.url]
        if (prev == null) {
            byUrl[item.url] = item
            added++
        } else {
            val nextPrice = item.priceEur ?: prev.priceEur
            val nextImg = prev.imageUrl ?: item.imageUrl
            if (nextPrice != prev.priceEur || nextImg != prev.imageUrl) {
                byUrl[item.url] = prev.copy(priceEur = nextPrice, imageUrl = nextImg)
                updated++
            }
        }
    }
    return MergeOutcome(byUrl.values.toList(), added = added, updated = updated)
}

private val JSON_LD_REGEX = Regex(
    """<script[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val ANCHOR_PRODUCT_REGEX = Regex(
    """<a[^>]+href=["']([^"'#]+)["'][^>]*>(.*?)</a>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val IMG_SRC_REGEX = Regex(
    """(?:data-src|data-lazy-src|src)=["']([^"']+\.(?:jpg|jpeg|png|webp)[^"']*)["']""",
    RegexOption.IGNORE_CASE,
)
private val PRICE_REGEX = Regex("""(\d{1,4})[.,](\d{2})\s*(?:€|EUR)""", RegexOption.IGNORE_CASE)
private val HTML_TAG_REGEX = Regex("""<[^>]+>""")

/** Pure HTML parser extracting Schema.org JSON-LD Products and fallback product anchor blocks. */
fun extractProductsFromHtml(
    html: String,
    baseUrl: String,
    shopDomain: String,
    categoryKey: String,
    limit: Int = 10,
): List<ShopProduct> {
    val results = mutableListOf<ShopProduct>()
    val seenUrls = mutableSetOf<String>()

    fun resolveUrl(raw: String?): String? {
        val cleaned = raw?.trim()?.replace("&amp;", "&").orEmpty()
        if (cleaned.isEmpty() || cleaned.startsWith("javascript:") || cleaned.startsWith("data:")) return null
        return runCatching { URL(URL(baseUrl), cleaned).toString() }.getOrNull()
    }

    fun inspectJsonNode(node: Any?) {
        if (results.size >= limit || node == null) return
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) inspectJsonNode(node.opt(i))
            }
            is JSONObject -> {
                val type = node.optString("@type").lowercase()
                if (type == "product") {
                    val title = cleanHtmlText(node.optString("name"))
                    val url = resolveUrl(node.optString("url")) ?: baseUrl
                    if (title.length >= 4 && seenUrls.add(url)) {
                        val offers = node.opt("offers")
                        val offerObj = when (offers) {
                            is JSONObject -> offers
                            is JSONArray -> offers.optJSONObject(0)
                            else -> null
                        }
                        val price = offerObj?.optString("price")
                            ?.replace(",", ".")
                            ?.toDoubleOrNull()
                            ?.takeIf { it in 0.5..9999.0 }
                        val rawImg = when (val img = node.opt("image")) {
                            is String -> img
                            is JSONArray -> img.optString(0)
                            is JSONObject -> img.optString("url")
                            else -> null
                        }
                        results += ShopProduct(
                            category = categoryKey,
                            title = title.take(120),
                            shopName = shopDomain,
                            priceEur = price,
                            unitInfo = null,
                            url = url,
                            imageUrl = resolveUrl(rawImg),
                        )
                    }
                }
                node.opt("@graph")?.let { inspectJsonNode(it) }
                node.opt("itemListElement")?.let { inspectJsonNode(it) }
                node.opt("item")?.let { inspectJsonNode(it) }
            }
        }
    }

    JSON_LD_REGEX.findAll(html).forEach { match ->
        if (results.size >= limit) return@forEach
        val body = match.groupValues[1].trim()
        runCatching {
            if (body.startsWith("[")) inspectJsonNode(JSONArray(body))
            else inspectJsonNode(JSONObject(body))
        }
    }

    if (results.size < limit) {
        ANCHOR_PRODUCT_REGEX.findAll(html).forEach { match ->
            if (results.size >= limit) return@forEach
            val href = match.groupValues[1]
            val inner = match.groupValues[2]
            if (!inner.contains("<img", ignoreCase = true)) return@forEach
            val resolved = resolveUrl(href) ?: return@forEach
            if (!resolved.contains(shopDomain, ignoreCase = true)) return@forEach
            val title = cleanHtmlText(inner)
            if (title.length < 6 || title.length > 140) return@forEach
            val priceMatch = PRICE_REGEX.find(inner)
            val price = priceMatch?.let { "${it.groupValues[1]}.${it.groupValues[2]}".toDoubleOrNull() }
            val img = IMG_SRC_REGEX.find(inner)?.groupValues?.getOrNull(1)?.let(::resolveUrl)
            if ((price != null || img != null) && seenUrls.add(resolved)) {
                results += ShopProduct(
                    category = categoryKey,
                    title = title.take(120),
                    shopName = shopDomain,
                    priceEur = price,
                    unitInfo = null,
                    url = resolved,
                    imageUrl = img,
                )
            }
        }
    }

    return results
}

private fun cleanHtmlText(raw: String): String = HTML_TAG_REGEX.replace(raw, " ")
    .replace("&amp;", "&")
    .replace("&nbsp;", " ")
    .replace("&quot;", "\"")
    .replace("&#8211;", "–")
    .replace(Regex("\\s+"), " ")
    .trim()
