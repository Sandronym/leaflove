package com.leavelover.app

import com.leavelover.app.domain.SHOP_ITEMS
import com.leavelover.app.domain.shopItemByKey
import com.leavelover.app.domain.willhabenSearchUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WillhabenLinksTest {
    @Test
    fun searchUrlUsesPreselectedKeywordAndSortFilter() {
        assertEquals(
            "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=Nematoden%20Trauerm%C3%BCcken&sort=1",
            willhabenSearchUrl("Nematoden Trauermücken"),
        )
    }

    @Test
    fun emptyQueryFallsBackToGeneralPlantAccessorySearch() {
        assertEquals(
            "https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword=Zimmerpflanzen%20Zubeh%C3%B6r&sort=1",
            willhabenSearchUrl("   "),
        )
    }

    @Test
    fun shopContainsFourUniqueItemsWithValidLinks() {
        assertEquals(4, SHOP_ITEMS.size)
        assertEquals(4, SHOP_ITEMS.map { it.key }.toSet().size)
        SHOP_ITEMS.forEach { item ->
            assertTrue(item.name.isNotBlank())
            assertTrue(item.price.isNotBlank())
            val url = willhabenSearchUrl(item.searchQuery)
            assertTrue(url.startsWith("https://www.willhaben.at/iad/kaufen-und-verkaufen/marktplatz?keyword="))
            assertTrue(url.endsWith("&sort=1"))
            assertTrue(!url.contains(" "))
        }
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
