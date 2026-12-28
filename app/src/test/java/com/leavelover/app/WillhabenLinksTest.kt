package com.leavelover.app

import com.leavelover.app.domain.GARDEN_SHOPS
import com.leavelover.app.domain.SHOP_ITEMS
import com.leavelover.app.domain.gardenShopByKey
import com.leavelover.app.domain.shopItemByKey
import com.leavelover.app.domain.shopProductUrl
import com.leavelover.app.domain.willhabenSearchUrl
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
    fun shopHasFourUniqueItemsWithoutWillhabenReferences() {
        assertEquals(4, SHOP_ITEMS.size)
        assertEquals(4, SHOP_ITEMS.map { it.key }.toSet().size)
        SHOP_ITEMS.forEach { item ->
            assertTrue(item.name.isNotBlank())
            assertTrue(item.price.isNotBlank())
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
        assertTrue(encoded.contains("Aroid-Mix"))
        assertFalse(encoded.contains(" "))
    }

    @Test
    fun shopLookupByKeyWorks() {
        assertNotNull(shopItemByKey("nematoden"))
        assertNotNull(shopItemByKey("gelbtafeln"))
        assertNotNull(shopItemByKey("aroid_mix"))
        assertNotNull(shopItemByKey("duenger"))
        assertNull(shopItemByKey("unbekannt"))
        assertNull(shopItemByKey(null))
    }
}
