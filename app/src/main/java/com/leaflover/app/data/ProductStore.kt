package com.leaflover.app.data

import android.content.Context
import com.leaflover.app.domain.ShopProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Keeps the last product list on the device so the shop also works offline. */
class ProductStore(context: Context) {
    private val file = File(context.filesDir, "shop_products.json")

    suspend fun load(): List<ShopProduct> = withContext(Dispatchers.IO) {
        if (file.exists()) decodeProducts(file.readText()) else emptyList()
    }

    suspend fun save(products: List<ShopProduct>) = withContext(Dispatchers.IO) {
        file.writeText(encodeProducts(products))
    }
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
            ),
        )
    }
}
