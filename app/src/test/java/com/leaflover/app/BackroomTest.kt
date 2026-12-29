package com.leaflover.app

import com.leaflover.app.data.AiLearnedSkill
import com.leaflover.app.data.AiSkillTarget
import com.leaflover.app.data.BackroomAuth
import com.leaflover.app.data.BackroomCapabilities
import com.leaflover.app.data.BackroomChatEntry
import com.leaflover.app.data.BackroomConfig
import com.leaflover.app.data.buildBackroomPromptAddendum
import com.leaflover.app.data.decodeBackroomChat
import com.leaflover.app.data.decodeBackroomConfig
import com.leaflover.app.data.decodeGardenShops
import com.leaflover.app.data.decodeProducts
import com.leaflover.app.data.decodeShopCategories
import com.leaflover.app.data.encodeBackroomChat
import com.leaflover.app.data.encodeBackroomConfig
import com.leaflover.app.data.encodeGardenShops
import com.leaflover.app.data.encodeProducts
import com.leaflover.app.data.encodeShopCategories
import com.leaflover.app.data.extractProductsFromHtml
import com.leaflover.app.data.mergeScrapedProducts
import com.leaflover.app.data.parseBackroomTrainerJson
import com.leaflover.app.data.slugifyKey
import com.leaflover.app.domain.GardenShop
import com.leaflover.app.domain.ShopCategory
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.ui.theme.AppThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackroomTest {

    @Test
    fun backroomAuthVerifiesDefaultAdminCredentials() {
        assertTrue(BackroomAuth.verify("admin", "fffssias"))
        assertTrue(BackroomAuth.verify("  ADMIN ", "fffssias"))
        assertFalse(BackroomAuth.verify("admin", "wrong"))
        assertFalse(BackroomAuth.verify("user", "fffssias"))
        assertFalse(BackroomAuth.verify("", "fffssias"))
        assertFalse(BackroomAuth.verify("admin", ""))
    }

    @Test
    fun backroomAuthSupportsCustomPasswordHash() {
        val customHash = BackroomAuth.hashCredentials("admin", "neuesPass99")
        assertTrue(BackroomAuth.verify("admin", "neuesPass99", customHash))
        assertFalse(BackroomAuth.verify("admin", "fffssias", customHash))
    }

    @Test
    fun backroomConfigRoundTripsJson() {
        assertFalse(BackroomConfig().hideApiKeyInUserSettings)
        assertFalse(decodeBackroomConfig("{}").hideApiKeyInUserSettings)

        val original = BackroomConfig(
            capabilities = BackroomCapabilities(
                docCreateReminders = false,
                docProductRecommendations = true,
                docPhotoDiagnosis = false,
                plantCreateReminders = true,
                plantProactiveTips = false,
                extendedBotanyDepth = true,
            ),
            skills = listOf(
                AiLearnedSkill(1L, "Haustier-Check", AiSkillTarget.DOC, "Immer auf Katzen-Giftigkeit prüfen.", true),
                AiLearnedSkill(2L, "Humorvoll", AiSkillTarget.PLANTS, "Etwas frecher antworten.", false),
            ),
            hideApiKeyInUserSettings = true,
            showHausmeisterButton = false,
            adminCredentialHash = BackroomAuth.hashCredentials("admin", "custom42"),
        )
        val encoded = encodeBackroomConfig(original)
        val decoded = decodeBackroomConfig(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun backroomChatRoundTripsJson() {
        val chat = listOf(
            BackroomChatEntry(1L, true, "Erlaube Pflanzen Dünger-Tipps", 1700000000000L, null),
            BackroomChatEntry(2L, false, "Übernommen.", 1700000005000L, "+Skill: Dünger-Tipps"),
        )
        assertEquals(chat, decodeBackroomChat(encodeBackroomChat(chat)))
    }

    @Test
    fun promptAddendumFiltersByTargetAndCapabilities() {
        val cfg = BackroomConfig(
            capabilities = BackroomCapabilities(
                docCreateReminders = false,
                docProductRecommendations = false,
                docPhotoDiagnosis = true,
                plantCreateReminders = false,
                plantProactiveTips = true,
                extendedBotanyDepth = true,
            ),
            skills = listOf(
                AiLearnedSkill(1L, "Doc-Regel", AiSkillTarget.DOC, "Nur organische Mittel nennen.", true),
                AiLearnedSkill(2L, "Pflanzen-Regel", AiSkillTarget.PLANTS, "Kurz in Wiener Schmäh grüßen.", true),
                AiLearnedSkill(3L, "Beide-Regel", AiSkillTarget.BOTH, "Wasserhärte berücksichtigen.", true),
                AiLearnedSkill(4L, "Ausgeschaltet", AiSkillTarget.BOTH, "Nicht einfügen.", false),
            ),
        )
        val docPrompt = buildBackroomPromptAddendum(cfg, forPlantChat = false)
        assertTrue(docPrompt.contains("Doc-Regel"))
        assertTrue(docPrompt.contains("Beide-Regel"))
        assertFalse(docPrompt.contains("Pflanzen-Regel"))
        assertFalse(docPrompt.contains("Ausgeschaltet"))
        assertTrue(docPrompt.contains("KEINE Einträge in \"reminders\""))
        assertTrue(docPrompt.contains("product_category"))
        assertTrue(docPrompt.contains("Substrat-pH"))

        val plantPrompt = buildBackroomPromptAddendum(cfg, forPlantChat = true)
        assertTrue(plantPrompt.contains("Pflanzen-Regel"))
        assertTrue(plantPrompt.contains("Beide-Regel"))
        assertFalse(plantPrompt.contains("Doc-Regel"))
        assertTrue(plantPrompt.contains("Ich-Perspektive"))
    }

    @Test
    fun catalogCodecsSupportLocalImagesSuppliersAndCategories() {
        val products = listOf(
            ShopProduct(
                category = "uebertoepfe",
                title = "Keramik-Übertopf Salbei",
                shopName = "dehner.at",
                priceEur = 14.90,
                unitInfo = "15 cm",
                url = "https://www.dehner.at/p/keramik-salbei",
                imageUrl = "/data/user/0/com.leavelover.app/files/product_images/prod_1.jpg",
            ),
        )
        assertEquals(products, decodeProducts(encodeProducts(products)))

        val shops = listOf(
            GardenShop("dehner", "dehner.at", "Dehner AT", "Gartencenter", "https://www.dehner.at/search?q={q}"),
        )
        assertEquals(shops, decodeGardenShops(encodeGardenShops(shops)))

        val cats = listOf(
            ShopCategory("uebertoepfe", "Übertöpfe", "🪴", "Keramik Übertopf"),
        )
        assertEquals(cats, decodeShopCategories(encodeShopCategories(cats)))

        assertEquals("uebertoepfe_keramik", slugifyKey("Übertöpfe & Keramik!"))
    }

    @Test
    fun scraperExtractsJsonLdAndHtmlCardsAndPreservesAdminImages() {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {
              "@type": "Product",
              "name": "Bio Zimmerpflanzen Substrat 10L",
              "url": "/p/bio-substrat-10l",
              "image": "/img/substrat.jpg",
              "offers": {"price": "11,99"}
            }
            </script>
            </head><body>
            <a href="https://www.bellaflora.at/p/neemoel-spray">
              <img data-src="https://www.bellaflora.at/media/neem.webp" />
              <span>Neemöl Pflanzenschutz Spray 500 ml 14,50 €</span>
            </a>
            </body></html>
        """.trimIndent()

        val extracted = extractProductsFromHtml(
            html = html,
            baseUrl = "https://www.bellaflora.at/search?q=substrat",
            shopDomain = "bellaflora.at",
            categoryKey = "substrat",
        )
        assertEquals(2, extracted.size)
        assertEquals("Bio Zimmerpflanzen Substrat 10L", extracted[0].title)
        assertEquals(11.99, extracted[0].priceEur ?: 0.0, 0.001)
        assertEquals("https://www.bellaflora.at/img/substrat.jpg", extracted[0].imageUrl)
        assertEquals(14.50, extracted[1].priceEur ?: 0.0, 0.001)

        val existing = listOf(
            extracted[0].copy(priceEur = 9.99, imageUrl = "/local/custom_photo.jpg"),
        )
        val merged = mergeScrapedProducts(existing, extracted)
        assertEquals(1, merged.added)
        assertEquals(1, merged.updated)
        assertEquals(2, merged.products.size)
        // Custom admin image must be preserved while fresh price is updated.
        assertEquals("/local/custom_photo.jpg", merged.products[0].imageUrl)
        assertEquals(11.99, merged.products[0].priceEur ?: 0.0, 0.001)
    }

    @Test
    fun parseBackroomTrainerJsonExtractsSkillsAndCapabilityFlags() {
        val raw = """
            ```json
            {
              "reply": "Verstanden, ich habe die Regel angelegt und tiefere Botanik aktiviert.",
              "add_skills": [
                {
                  "title": "Haustier-Warnung",
                  "target": "doc",
                  "instruction": "Warne bei giftigen Pflanzen explizit für Katzen und Hunde."
                }
              ],
              "capabilities": {
                "extended_botany_depth": true,
                "doc_product_recommendations": false,
                "unknown_key": true
              }
            }
            ```
        """.trimIndent()
        val parsed = parseBackroomTrainerJson(raw)
        assertNotNull(parsed.reply)
        assertEquals(1, parsed.addedSkills.size)
        assertEquals(AiSkillTarget.DOC, parsed.addedSkills[0].target)
        assertEquals("Haustier-Warnung", parsed.addedSkills[0].title)
        assertEquals(mapOf("extended_botany_depth" to true, "doc_product_recommendations" to false), parsed.capabilityUpdates)
    }

    @Test
    fun themeCatalogHasSixThemesWithSafeFallback() {
        assertEquals(6, AppThemeId.entries.size)
        assertEquals(AppThemeId.BOTANICAL_FOREST, AppThemeId.fromKey(null))
        assertEquals(AppThemeId.BOTANICAL_FOREST, AppThemeId.fromKey("nonexistent"))
        assertEquals(AppThemeId.SUNLIT_GREENHOUSE, AppThemeId.fromKey("sunlit_greenhouse"))
        assertTrue(AppThemeId.SUNLIT_GREENHOUSE.isLight)
        assertFalse(AppThemeId.BOTANICAL_FOREST.isLight)
    }
}
