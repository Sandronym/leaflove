package com.leaflover.app.data

import android.content.Context
import com.leaflover.app.domain.ALL_SHOPS_KEY
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.gardenShopByKey
import com.leaflover.app.domain.shopCategoryByKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Loads the curated Austrian market products bundled inside the APK assets. */
class ProductStore(context: Context) {
    private val appContext = context.applicationContext
    @Volatile
    private var cached: List<ShopProduct>? = null

    suspend fun load(): List<ShopProduct> = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val loaded = runCatching {
            appContext.assets.open(BUNDLED_ASSET_NAME)
                .bufferedReader(Charsets.UTF_8)
                .use { decodeProducts(it.readText()) }
        }.getOrDefault(emptyList())
        cached = loaded
        loaded
    }

    companion object {
        const val BUNDLED_ASSET_NAME = "products.json"
    }
}

/** Picks up to [limit] bundled products matching a PlantDoc category suggestion. */
fun recommendedProductsForCategory(
    products: List<ShopProduct>,
    categoryKey: String?,
    preferredShopKey: String = ALL_SHOPS_KEY,
    limit: Int = 2,
): List<ShopProduct> {
    if (categoryKey.isNullOrBlank() || products.isEmpty() || limit <= 0) return emptyList()
    val canonicalCategory = shopCategoryByKey(categoryKey)?.key ?: return emptyList()
    val inCategory = products.filter { it.category == canonicalCategory }
    if (inCategory.isEmpty()) return emptyList()

    val preferredDomain = if (preferredShopKey != ALL_SHOPS_KEY) {
        gardenShopByKey(preferredShopKey)?.domain
    } else {
        null
    }
    val preferred = preferredDomain?.let { domain -> inCategory.filter { it.shopName == domain } }.orEmpty()
    val pool = if (preferred.isNotEmpty()) preferred else inCategory

    val sorted = pool.sortedWith(
        compareBy<ShopProduct>(
            { it.priceEur == null },
            { it.priceEur ?: Double.MAX_VALUE },
        ),
    )
    // Prefer distinct shops when showing multiple cards.
    val picked = mutableListOf<ShopProduct>()
    val seenShops = mutableSetOf<String>()
    for (item in sorted) {
        if (picked.size >= limit) break
        if (seenShops.add(item.shopName)) picked.add(item)
    }
    if (picked.size < limit) {
        for (item in sorted) {
            if (picked.size >= limit) break
            if (item !in picked) picked.add(item)
        }
    }
    return picked
}

fun encodeProducts(products: List<ShopProduct>): String {
    val array = JSONArray()
    products.forEach { product ->
        array.put(
            JSONObject()
                .put("category", product.category)
                .put("title", product.title)
                .put("shop_name", product.shopName)
                .put("price_eur", product.priceEur ?: JSONObject.NULL)
                .put("unit_info", product.unitInfo ?: JSONObject.NULL)
                .put("url", product.url)
                .put("image_url", product.imageUrl ?: JSONObject.NULL)
                .put("is_affiliate", product.isAffiliate),
        )
    }
    return array.toString()
}

fun decodeProducts(json: String?): List<ShopProduct> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching { parseProducts(JSONArray(json)) }.getOrDefault(emptyList())
}

fun parseProducts(array: JSONArray?): List<ShopProduct> = buildList {
    if (array == null) return@buildList
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val title = item.optString("title").trim()
        val url = item.optString("url").trim()
        if (title.isEmpty() || !url.startsWith("http")) continue
        add(
            ShopProduct(
                category = item.optString("category"),
                title = title,
                shopName = item.optString("shop_name"),
                priceEur = if (item.isNull("price_eur")) null else item.optDouble("price_eur"),
                unitInfo = if (item.isNull("unit_info")) null else item.optString("unit_info").ifBlank { null },
                url = url,
                isAffiliate = item.optBoolean("is_affiliate"),
                imageUrl = if (item.isNull("image_url")) null else item.optString("image_url").trim().takeIf { it.startsWith("http") },
            ),
        )
    }
}
