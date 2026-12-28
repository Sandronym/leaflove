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
        searchQuery = "Nematoden Trauermücken",
    ),
    ShopItem(
        key = "gelbtafeln",
        name = "Gelbtafeln Set",
        price = "4,50 €",
        emoji = "🟨",
        searchQuery = "Gelbtafeln Zimmerpflanzen",
    ),
    ShopItem(
        key = "aroid_mix",
        name = "Aroid-Mix Substrat",
        price = "12,90 €",
        emoji = "🌱",
        searchQuery = "Aroid Mix Substrat",
    ),
    ShopItem(
        key = "duenger",
        name = "Grünpflanzendünger",
        price = "7,90 €",
        emoji = "🧴",
        searchQuery = "Grünpflanzendünger",
    ),
)

fun shopItemByKey(key: String?): ShopItem? = SHOP_ITEMS.firstOrNull { it.key == key }

fun willhabenSearchUrl(query: String): String {
    val trimmed = query.trim().ifEmpty { "Zimmerpflanzen Zubehör" }
    val encoded = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
    return "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=$encoded&sort=1"
}
