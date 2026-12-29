package com.leaflover.app.data

import android.content.Context
import com.leaflover.app.domain.ALL_SHOPS_KEY
import com.leaflover.app.domain.GARDEN_SHOPS
import com.leaflover.app.domain.GardenShop
import com.leaflover.app.domain.PLANT_CATEGORY
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.ShopCategory
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.gardenShopByKey
import com.leaflover.app.domain.shopCategoryByKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Loads and manages the Austrian market catalog (products, suppliers, categories).
 * Starts with the curated assets bundled inside the APK, and persists any Backroom
 * edits, additions, deletions, or on-device scrapes locally in `filesDir/catalog/`.
 */
class ProductStore(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val productsFile = File(dir, PRODUCTS_OVERRIDE_FILE)
    private val suppliersFile = File(dir, SUPPLIERS_FILE)
    private val categoriesFile = File(dir, CATEGORIES_FILE)
    private val mutex = Mutex()

    @Volatile
    private var cachedProducts: List<ShopProduct>? = null
    @Volatile
    private var cachedSuppliers: List<GardenShop>? = null
    @Volatile
    private var cachedCategories: List<ShopCategory>? = null

    suspend fun load(): List<ShopProduct> = withContext(Dispatchers.IO) {
        cachedProducts?.let { return@withContext it }
        mutex.withLock {
            cachedProducts?.let { return@withLock it }
            val loaded = if (productsFile.exists()) {
                runCatching { decodeProducts(productsFile.readText(Charsets.UTF_8)) }.getOrNull()
            } else {
                null
            } ?: loadBundledProducts()
            cachedProducts = loaded
            loaded
        }
    }

    suspend fun loadSuppliers(): List<GardenShop> = withContext(Dispatchers.IO) {
        cachedSuppliers?.let { return@withContext it }
        mutex.withLock {
            cachedSuppliers?.let { return@withLock it }
            val loaded = if (suppliersFile.exists()) {
                runCatching { decodeGardenShops(suppliersFile.readText(Charsets.UTF_8)) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
            } else {
                null
            } ?: GARDEN_SHOPS
            cachedSuppliers = loaded
            loaded
        }
    }

    suspend fun loadCategories(): List<ShopCategory> = withContext(Dispatchers.IO) {
        cachedCategories?.let { return@withContext it }
        mutex.withLock {
            cachedCategories?.let { return@withLock it }
            val loaded = if (categoriesFile.exists()) {
                runCatching { decodeShopCategories(categoriesFile.readText(Charsets.UTF_8)) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
            } else {
                null
            } ?: defaultShopCategories()
            cachedCategories = loaded
            loaded
        }
    }

    suspend fun saveProducts(products: List<ShopProduct>): List<ShopProduct> = withContext(Dispatchers.IO) {
        mutex.withLock {
            dir.mkdirs()
            productsFile.writeText(encodeProducts(products), Charsets.UTF_8)
            cachedProducts = products
            products
        }
    }

    suspend fun saveSuppliers(suppliers: List<GardenShop>): List<GardenShop> = withContext(Dispatchers.IO) {
        mutex.withLock {
            dir.mkdirs()
            suppliersFile.writeText(encodeGardenShops(suppliers), Charsets.UTF_8)
            cachedSuppliers = suppliers
            suppliers
        }
    }

    suspend fun saveCategories(categories: List<ShopCategory>): List<ShopCategory> = withContext(Dispatchers.IO) {
        mutex.withLock {
            dir.mkdirs()
            categoriesFile.writeText(encodeShopCategories(categories), Charsets.UTF_8)
            cachedCategories = categories
            categories
        }
    }

    suspend fun resetProductsToBundled(): List<ShopProduct> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { productsFile.delete() }
            val bundled = loadBundledProducts()
            cachedProducts = bundled
            bundled
        }
    }

    fun hasCustomProductOverride(): Boolean = productsFile.exists()

    private fun loadBundledProducts(): List<ShopProduct> = runCatching {
        appContext.assets.open(BUNDLED_ASSET_NAME)
            .bufferedReader(Charsets.UTF_8)
            .use { decodeProducts(it.readText()) }
    }.getOrDefault(emptyList())

    companion object {
        const val BUNDLED_ASSET_NAME = "products.json"
        private const val DIR_NAME = "catalog"
        private const val PRODUCTS_OVERRIDE_FILE = "products_override.json"
        private const val SUPPLIERS_FILE = "suppliers.json"
        private const val CATEGORIES_FILE = "categories.json"

        fun defaultShopCategories(): List<ShopCategory> = listOf(PLANT_CATEGORY) + SHOP_CATEGORIES
    }
}

/** Picks up to [limit] bundled products matching a PlantDoc category suggestion. */
fun recommendedProductsForCategory(
    products: List<ShopProduct>,
    categoryKey: String?,
    preferredShopKey: String = ALL_SHOPS_KEY,
    limit: Int = 2,
    categories: List<ShopCategory> = ProductStore.defaultShopCategories(),
    shops: List<GardenShop> = GARDEN_SHOPS,
): List<ShopProduct> {
    if (categoryKey.isNullOrBlank() || products.isEmpty() || limit <= 0) return emptyList()
    val canonicalCategory = shopCategoryByKey(categoryKey, categories)?.key ?: return emptyList()
    val inCategory = products.filter { it.category == canonicalCategory }
    if (inCategory.isEmpty()) return emptyList()

    val preferredDomain = if (preferredShopKey != ALL_SHOPS_KEY) {
        gardenShopByKey(preferredShopKey, shops)?.domain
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
        val rawImg = if (item.isNull("image_url")) null else item.optString("image_url").trim()
        val validImg = rawImg?.takeIf { it.startsWith("http") || it.startsWith("/") }
        add(
            ShopProduct(
                category = item.optString("category"),
                title = title,
                shopName = item.optString("shop_name"),
                priceEur = if (item.isNull("price_eur")) null else item.optDouble("price_eur"),
                unitInfo = if (item.isNull("unit_info")) null else item.optString("unit_info").ifBlank { null },
                url = url,
                isAffiliate = item.optBoolean("is_affiliate"),
                imageUrl = validImg,
            ),
        )
    }
}

fun encodeGardenShops(shops: List<GardenShop>): String {
    val array = JSONArray()
    shops.forEach { shop ->
        array.put(
            JSONObject()
                .put("key", shop.key)
                .put("domain", shop.domain)
                .put("name", shop.name)
                .put("tagline", shop.tagline)
                .put("search_url_template", shop.searchUrlTemplate),
        )
    }
    return array.toString()
}

fun decodeGardenShops(json: String?): List<GardenShop> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val key = obj.optString("key").trim()
                val name = obj.optString("name").trim()
                val domain = obj.optString("domain").trim()
                val tpl = obj.optString("search_url_template").trim()
                if (key.isEmpty() || name.isEmpty() || domain.isEmpty() || !tpl.startsWith("http")) continue
                add(
                    GardenShop(
                        key = key,
                        domain = domain,
                        name = name,
                        tagline = obj.optString("tagline").trim(),
                        searchUrlTemplate = tpl,
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

fun encodeShopCategories(categories: List<ShopCategory>): String {
    val array = JSONArray()
    categories.forEach { cat ->
        array.put(
            JSONObject()
                .put("key", cat.key)
                .put("name", cat.name)
                .put("emoji", cat.emoji)
                .put("search_query", cat.searchQuery),
        )
    }
    return array.toString()
}

fun decodeShopCategories(json: String?): List<ShopCategory> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val key = obj.optString("key").trim()
                val name = obj.optString("name").trim()
                if (key.isEmpty() || name.isEmpty()) continue
                add(
                    ShopCategory(
                        key = key,
                        name = name,
                        emoji = obj.optString("emoji").trim().ifBlank { "🌿" },
                        searchQuery = obj.optString("search_query").trim().ifBlank { name },
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

fun slugifyKey(raw: String): String = raw
    .lowercase(java.util.Locale.GERMAN)
    .replace("ä", "ae")
    .replace("ö", "oe")
    .replace("ü", "ue")
    .replace("ß", "ss")
    .replace(Regex("[^a-z0-9]+"), "_")
    .trim('_')
    .take(32)
