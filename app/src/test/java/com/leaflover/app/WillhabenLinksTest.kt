package com.leaflover.app

import com.leaflover.app.domain.GARDEN_SHOPS
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.filterProducts
import com.leaflover.app.domain.gardenShopByKey
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.domain.shopProductUrl
import com.leaflover.app.domain.willhabenSearchUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WillhabenLinksTest {
    @Test
    fun willhabenSearchUrlIsOnlyUsedForPlants() {
        assertEquals(
            "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=Nematoden%20Trauerm%C3%BCcken&sort=1",
            willhabenSearchUrl("Nematoden Trauermücken"),
        )
        assertEquals(
            "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=Zimmerpflanzen&sort=1",
            willhabenSearchUrl("   "),
        )
    }

    @Test
    fun shopHasUniqueCategoriesWithoutWillhabenReferences() {
        assertEquals(6, SHOP_CATEGORIES.size)
        assertEquals(6, SHOP_CATEGORIES.map { it.key }.toSet().size)
        SHOP_CATEGORIES.forEach { item ->
            assertTrue(item.name.isNotBlank())
            assertTrue(item.searchQuery.isNotBlank())
            GARDEN_SHOPS.forEach { shop ->
                val url = shop.searchUrl(item.searchQuery)
                assertTrue(url.startsWith("https://"))
                assertFalse(url.contains("willhaben", ignoreCase = true))
                assertFalse(url.contains("amazon", ignoreCase = true))
                assertFalse(url.contains(" "))
            }
        }
    }

    @Test
    fun fourAustrianShopsAreSelectable() {
        assertEquals(4, GARDEN_SHOPS.size)
        assertEquals(4, GARDEN_SHOPS.map { it.key }.toSet().size)
        GARDEN_SHOPS.forEach { shop ->
            assertTrue(shop.name.isNotBlank())
            assertTrue(shop.tagline.isNotBlank())
            assertTrue(shop.searchUrlTemplate.contains("{q}"))
        }
        assertEquals("bellaflora", gardenShopByKey("bellaflora")?.key)
        assertEquals("biohelp", gardenShopByKey("biohelp")?.key)
        assertEquals("samen_maier", gardenShopByKey("samen_maier")?.key)
        assertEquals("gartenwelt", gardenShopByKey("gartenwelt")?.key)
        assertEquals(GARDEN_SHOPS.first().key, gardenShopByKey("unbekannt")?.key)
        assertEquals(GARDEN_SHOPS.first().key, gardenShopByKey(null)?.key)
    }

    @Test
    fun shopProductUrlUsesSelectedShopAndEncodesQuery() {
        val url = shopProductUrl("gelbtafeln", "biohelp")
        assertTrue(url.startsWith("https://shop.garten-bienen.at/store-search-result.php?keywords="))
        assertTrue(url.endsWith("Gelbtafeln"))
        assertFalse(url.contains("willhaben", ignoreCase = true))

        val bellaflora = shopProductUrl("nematoden", "bellaflora")
        assertEquals("https://www.bellaflora.at/suchergebnis?q=Nematoden", bellaflora)

        val encoded = shopProductUrl("aroid_mix", "gartenwelt")
        assertTrue(encoded.endsWith("Substrat"))
        assertFalse(encoded.contains(" "))
    }

    @Test
    fun shopLookupByKeyWorks() {
        assertNotNull(shopCategoryByKey("nematoden"))
        assertNotNull(shopCategoryByKey("gelbtafeln"))
        assertNotNull(shopCategoryByKey("aroid_mix"))
        assertNotNull(shopCategoryByKey("duenger"))
        assertNull(shopCategoryByKey("unbekannt"))
        assertNull(shopCategoryByKey(null))
    }

    @Test
    fun productsAreFilteredByCategoryAndShop() {
        fun product(category: String, shop: String, price: Double?) =
            ShopProduct(category, "Titel", shop, price, null, "https://x.at/$category/$shop")
        val all = listOf(
            product("nematoden", "garten-bienen.at", 9.0),
            product("nematoden", "gartenwelt.at", null),
            product("samen", "garten-bienen.at", 2.5),
        )
        assertEquals(2, filterProducts(all, "nematoden", null).size)
        val biohelp = filterProducts(all, "nematoden", gardenShopByKey("biohelp"))
        assertEquals(listOf("9,00 €"), biohelp.map { it.priceLabel })
        assertEquals("Preis im Shop", all[1].priceLabel)
    }
}
