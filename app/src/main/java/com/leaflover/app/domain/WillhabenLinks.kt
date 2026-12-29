package com.leaflover.app.domain

import java.net.URLEncoder

data class ShopCategory(
    val key: String,
    val name: String,
    val emoji: String,
    val searchQuery: String,
)

/** Keys match the product categories of the server's scraper. */
val SHOP_CATEGORIES = listOf(
    ShopCategory("nematoden", "Nematoden", "🪱", "Nematoden"),
    ShopCategory("gelbtafeln", "Gelbtafeln", "🟨", "Gelbtafeln"),
    ShopCategory("raubmilben", "Raubmilben", "🐞", "Raubmilben"),
    ShopCategory("substrat", "Substrat", "🌱", "Substrat"),
    ShopCategory("duenger", "Dünger", "🧴", "Dünger"),
    ShopCategory("samen", "Samen", "🌾", "Samen"),
)

/** Plants come from Willhaben instead of the scraped shops. */
val PLANT_CATEGORY = ShopCategory("pflanzen", "Pflanzen", "🪴", "Zimmerpflanzen")

const val WILLHABEN_KEY = "willhaben"

/** Setting value for "show products of every shop". */
const val ALL_SHOPS_KEY = "all"

val GARDEN_SHOPS = listOf(
    GardenShop(
        key = "bellaflora",
        domain = "bellaflora.at",
        name = "Bellaflora",
        tagline = "Österreichische Gartenkette · Bio & Regionales",
        searchUrlTemplate = "https://www.bellaflora.at/suchergebnis?q={q}",
    ),
    GardenShop(
        key = "biohelp",
        domain = "garten-bienen.at",
        name = "biohelp Garten & Bienen",
        tagline = "Wiener Bio-Pflanzenschutz & Nützlinge",
        searchUrlTemplate = "https://shop.garten-bienen.at/store-search-result.php?keywords={q}",
    ),
    GardenShop(
        key = "samen_maier",
        domain = "samen-maier.at",
        name = "Samen Maier",
        tagline = "Österreichisches BIO-Saatgut & Gartenzubehör",
        searchUrlTemplate = "https://www.samen-maier.at/?s={q}&post_type=product",
    ),
    GardenShop(
        key = "gartenwelt",
        domain = "gartenwelt.at",
        name = "Gartenwelt Trapp",
        tagline = "Gärtnerei & Gartencenter am Wallersee",
        searchUrlTemplate = "https://www.gartenwelt.at/suche?q={q}",
    ),
)

data class GardenShop(
    val key: String,
    /** Shop name as stored with scraped products. */
    val domain: String,
    val name: String,
    val tagline: String,
    val searchUrlTemplate: String,
) {
    fun searchUrl(query: String): String {
        val trimmed = query.trim().ifEmpty { "Zimmerpflanzen Zubehör" }
        val encoded = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
        return searchUrlTemplate.replace("{q}", encoded)
    }
}

/** Older chat messages still carry the former key "aroid_mix". */
fun shopCategoryByKey(
    key: String?,
    categories: List<ShopCategory> = SHOP_CATEGORIES + PLANT_CATEGORY,
): ShopCategory? {
    val current = if (key == "aroid_mix") "substrat" else key
    return categories.firstOrNull { it.key == current }
        ?: (SHOP_CATEGORIES + PLANT_CATEGORY).firstOrNull { it.key == current }
}

fun gardenShopByKey(
    key: String?,
    shops: List<GardenShop> = GARDEN_SHOPS,
): GardenShop? = shops.firstOrNull { it.key == key }
    ?: GARDEN_SHOPS.firstOrNull { it.key == key }
    ?: shops.firstOrNull()
    ?: GARDEN_SHOPS.firstOrNull()

/** Product search link in the selected Austrian shop (never Willhaben). */
fun shopProductUrl(productKey: String?, shopKey: String?): String {
    val item = shopCategoryByKey(productKey) ?: SHOP_CATEGORIES.first()
    val shop = gardenShopByKey(shopKey) ?: GARDEN_SHOPS.first()
    return shop.searchUrl(item.searchQuery)
}

/** Willhaben leads the plant results unless one particular garden shop is chosen. */
fun showsWillhaben(
    categoryKey: String,
    shopKey: String,
    shops: List<GardenShop> = GARDEN_SHOPS,
): Boolean = categoryKey == PLANT_CATEGORY.key && shops.none { it.key == shopKey }

/** Willhaben is used exclusively for searching plants and plant cuttings. */
fun willhabenSearchUrl(query: String): String {
    val trimmed = query.trim().ifEmpty { "Zimmerpflanzen" }
    val encoded = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
    return "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=$encoded&sort=1"
}
