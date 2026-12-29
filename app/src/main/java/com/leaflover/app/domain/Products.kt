package com.leaflover.app.domain

import java.util.Locale

/** A product from the curated scrape of the Austrian shops. */
data class ShopProduct(
    val category: String,
    val title: String,
    val shopName: String,
    val priceEur: Double?,
    val unitInfo: String?,
    val url: String,
    val isAffiliate: Boolean = false,
    val imageUrl: String? = null,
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

private val SEARCH_CATEGORY_SYNONYMS: Map<String, List<String>> = mapOf(
    "nematoden" to listOf("trauermücken", "trauermuecken", "mücken", "muecken", "fliegen", "larven", "nematoden", "schädlinge", "schaedlinge", "bodenschädlinge"),
    "gelbtafeln" to listOf("trauermücken", "trauermuecken", "fliegen", "mücken", "muecken", "gelbtafel", "gelbtafeln", "gelbsticker", "klebefalle", "falle", "weiße fliege"),
    "raubmilben" to listOf("thripse", "thrips", "spinnmilben", "milben", "raubmilben", "nützlinge", "nuetzlinge", "schädlinge", "schaedlinge", "gespinst"),
    "substrat" to listOf("erde", "substrat", "umtopfen", "aroid", "perlit", "pon", "granulat", "blähton", "blaehton", "orchideenerde", "kakteenerde", "kokos", "luftig", "staunässe"),
    "duenger" to listOf("dünger", "duenger", "nährstoffe", "naehrstoffe", "wachstum", "gelbe blätter", "gelbe blaetter", "flüssigdünger", "bio", "grünpflanzen", "blüten"),
    "samen" to listOf("samen", "saatgut", "anzucht", "aussaat", "kräuter", "kraeuter", "blumen", "keimen"),
    "pflanzen" to listOf("pflanze", "pflanzen", "zimmerpflanze", "monstera", "calathea", "orchidee", "ficus", "palme", "farn", "kaktus", "sukkulent", "grünpflanze", "blühpflanze"),
)

private val GERMAN_STOPWORDS = setOf(
    "der", "die", "das", "den", "dem", "des",
    "ein", "eine", "einen", "einem", "einer",
    "und", "oder", "fuer", "gegen", "mit", "bei",
    "von", "vom", "auf", "aus", "im", "in", "am", "an",
    "zu", "zum", "zur", "ist", "sind", "hat", "haben",
    "was", "wie", "hilfe", "bitte", "mein", "meine", "meiner",
)

private fun foldGerman(text: String): String = text
    .lowercase(Locale.GERMAN)
    .replace("ä", "ae")
    .replace("ö", "oe")
    .replace("ü", "ue")
    .replace("ß", "ss")

/** Fast offline ranking across all bundled Market products with German plant-care synonyms. */
fun searchProductsLocally(
    products: List<ShopProduct>,
    query: String,
    limit: Int = 20,
): List<ShopProduct> {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || products.isEmpty()) return emptyList()
    val foldedQuery = foldGerman(trimmed)
    val rawTokens = Regex("[a-z0-9]+").findAll(foldedQuery).map { it.value }.filter { it.length >= 2 }.toList()
    if (rawTokens.isEmpty()) return emptyList()
    val tokens = rawTokens.filterNot { it in GERMAN_STOPWORDS }.ifEmpty { rawTokens }

    val boostedCategories = SEARCH_CATEGORY_SYNONYMS.entries
        .filter { (_, hints) ->
            hints.any { hint ->
                val foldedHint = foldGerman(hint)
                foldedQuery.contains(foldedHint) || tokens.any { tok ->
                    tok.length >= 3 && (foldedHint.contains(tok) || tok.contains(foldedHint))
                }
            }
        }
        .map { it.key }
        .toSet()

    return products
        .mapNotNull { product ->
            val titleFolded = foldGerman(product.title)
            val shopFolded = foldGerman(product.shopName)
            val unitFolded = foldGerman(product.unitInfo.orEmpty())
            val catFolded = foldGerman(shopCategoryByKey(product.category)?.name ?: product.category)

            var score = 0
            if (titleFolded.contains(foldedQuery)) score += 30
            tokens.forEach { token ->
                when {
                    titleFolded.contains(token) -> score += 12
                    catFolded.contains(token) -> score += 8
                    unitFolded.contains(token) -> score += 5
                    shopFolded.contains(token) -> score += 4
                }
            }
            if (product.category in boostedCategories) score += 14
            if (score <= 0) null else product to score
        }
        .sortedWith(
            compareByDescending<Pair<ShopProduct, Int>> { it.second }
                .thenBy { it.first.priceEur == null }
                .thenBy { it.first.priceEur ?: Double.MAX_VALUE },
        )
        .take(limit)
        .map { it.first }
}
