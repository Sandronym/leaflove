package com.leaflover.app.domain

import java.util.Locale

/** A product from the server's daily scrape of the Austrian shops. */
data class ShopProduct(
    val category: String,
    val title: String,
    val shopName: String,
    val priceEur: Double?,
    val unitInfo: String?,
    val url: String,
    val isAffiliate: Boolean = false,
) {
    val priceLabel: String
        get() = priceEur?.let { String.format(Locale.GERMANY, "%.2f €", it) } ?: "Preis im Shop"
}

fun filterProducts(
    products: List<ShopProduct>,
    categoryKey: String,
    shop: GardenShop?,
): List<ShopProduct> = products.filter {
    it.category == categoryKey && (shop == null || it.shopName == shop.domain)
}
