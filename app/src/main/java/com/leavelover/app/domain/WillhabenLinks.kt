package com.leavelover.app.domain

import java.net.URLEncoder

data class ShopItem(
    val key: String,
    val name: String,
    val price: String,
    val emoji: String,
    val searchQuery: String,
)

val SHOP_ITEMS = listOf(
    ShopItem(
        key = "nematoden",
        name = "Nematoden (gegen Trauermücken)",
        price = "9,90 €",
        emoji = "🪱",
        searchQuery = "Nematoden",
    ),
    ShopItem(
        key = "gelbtafeln",
        name = "Gelbtafeln Set",
        price = "4,50 €",
        emoji = "🟨",
        searchQuery = "Gelbtafeln",
    ),
    ShopItem(
        key = "aroid_mix",
        name = "Aroid-Mix Substrat",
        price = "12,90 €",
        emoji = "🌱",
        searchQuery = "Aroid-Mix",
    ),
    ShopItem(
        key = "duenger",
        name = "Grünpflanzendünger",
        price = "7,90 €",
        emoji = "🧴",
        searchQuery = "Dünger",
    ),
)

val GARDEN_SHOPS = listOf(
    GardenShop(
        key = "bellaflora",
        name = "Bellaflora",
        tagline = "Österreichische Gartenkette · Bio & Regionales",
        searchUrlTemplate = "https://www.bellaflora.at/suchergebnis?q={q}",
    ),
    GardenShop(
        key = "biohelp",
        name = "biohelp Garten & Bienen",
        tagline = "Wiener Bio-Pflanzenschutz & Nützlinge",
        searchUrlTemplate = "https://shop.garten-bienen.at/store-search-result.php?keywords={q}",
    ),
    GardenShop(
        key = "samen_maier",
        name = "Samen Maier",
        tagline = "Österreichisches BIO-Saatgut & Gartenzubehör",
        searchUrlTemplate = "https://www.samen-maier.at/?s={q}&post_type=product",
    ),
    GardenShop(
        key = "gartenwelt",
        name = "Gartenwelt Trapp",
        tagline = "Gärtnerei & Gartencenter am Wallersee",
        searchUrlTemplate = "https://www.gartenwelt.at/suche?q={q}",
    ),
)

data class GardenShop(
    val key: String,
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

fun shopItemByKey(key: String?): ShopItem? = SHOP_ITEMS.firstOrNull { it.key == key }

fun gardenShopByKey(key: String?): GardenShop? =
    GARDEN_SHOPS.firstOrNull { it.key == key } ?: GARDEN_SHOPS.firstOrNull()

/** Product search link in the selected Austrian shop (never Willhaben). */
fun shopProductUrl(productKey: String?, shopKey: String?): String {
    val item = shopItemByKey(productKey) ?: SHOP_ITEMS.first()
    val shop = gardenShopByKey(shopKey) ?: GARDEN_SHOPS.first()
    return shop.searchUrl(item.searchQuery)
}

/** Willhaben is used exclusively for searching plants and plant cuttings. */
fun willhabenSearchUrl(query: String): String {
    val trimmed = query.trim().ifEmpty { "Zimmerpflanzen" }
    val encoded = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
    return "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=$encoded&sort=1"
}
