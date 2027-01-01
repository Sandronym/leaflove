package com.leaflover.app

import com.leaflover.app.data.AiLearnedSkill
import com.leaflover.app.data.AiRuleKeys
import com.leaflover.app.data.AiSkillTarget
import com.leaflover.app.data.BackroomAuth
import com.leaflover.app.data.BackroomChatEntry
import com.leaflover.app.data.BackroomConfig
import com.leaflover.app.data.buildBackroomPromptAddendum
import com.leaflover.app.data.decodeBackroomChat
import com.leaflover.app.data.decodeBackroomConfig
import com.leaflover.app.data.decodeGardenShops
import com.leaflover.app.data.decodeProducts
import com.leaflover.app.data.decodeShopCategories
import com.leaflover.app.data.defaultUnifiedRules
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
    fun backroomConfigRoundTripsUnifiedRulesAndMigratesLegacyJson() {
        assertFalse(BackroomConfig().hideApiKeyInUserSettings)
        assertFalse(decodeBackroomConfig("{}").hideApiKeyInUserSettings)
        assertTrue(BackroomConfig().showDocTab)
        assertTrue(decodeBackroomConfig("{}").showDocTab)
        assertTrue(BackroomConfig().skills.isNotEmpty())

        val original = BackroomConfig(
            skills = listOf(
                AiLearnedSkill(1L, "Planer-Termine", AiSkillTarget.BOTH, "Darf Termine setzen.", false, AiRuleKeys.CREATE_REMINDERS),
                AiLearnedSkill(2L, "Haustier-Check", AiSkillTarget.DOC, "Immer auf Katzen-Giftigkeit prüfen.", true),
                AiLearnedSkill(3L, "Humorvoll", AiSkillTarget.PLANTS, "Etwas frecher antworten.", false),
            ),
            hideApiKeyInUserSettings = true,
            showHausmeisterButton = false,
            showDocTab = false,
            adminCredentialHash = BackroomAuth.hashCredentials("admin", "custom42"),
        )
        val encoded = encodeBackroomConfig(original)
        val decoded = decodeBackroomConfig(encoded)
        assertEquals(original, decoded)
        assertFalse(decoded.showDocTab)
        assertFalse(decoded.isCapabilityEnabled(AiRuleKeys.CREATE_REMINDERS))

        // Legacy v1.10.0 migration test
        val legacyJson = """
            {
              "capabilities": {"doc_product_recommendations": false, "extended_botany_depth": true},
              "skills": [{"id": 1, "title": "Alte Regel", "target": "doc", "instruction": "Alt", "enabled": true}]
            }
        """.trimIndent()
        val migrated = decodeBackroomConfig(legacyJson)
        assertFalse(migrated.isCapabilityEnabled(AiRuleKeys.PRODUCT_RECOMMENDATIONS))
        assertTrue(migrated.isCapabilityEnabled(AiRuleKeys.EXTENDED_BOTANY))
        assertTrue(migrated.skills.any { it.title == "Alte Regel" })
    }

    @Test
    fun backroomChatRoundTripsJson() {
        val chat = listOf(
            BackroomChatEntry(1L, true, "Erlaube Pflanzen Dünger-Tipps", 1700000000000L, null),
            BackroomChatEntry(2L, false, "Übernommen.", 1700000005000L, "+Regel: Dünger-Tipps"),
        )
        assertEquals(chat, decodeBackroomChat(encodeBackroomChat(chat)))
    }

    @Test
    fun promptAddendumFiltersByTargetAndUnifiedRules() {
        val base = defaultUnifiedRules().map { r ->
            when (r.systemKey) {
                AiRuleKeys.CREATE_REMINDERS, AiRuleKeys.PRODUCT_RECOMMENDATIONS -> r.copy(enabled = false)
                AiRuleKeys.EXTENDED_BOTANY -> r.copy(enabled = true)
                else -> r
            }
        }
        val cfg = BackroomConfig(
            skills = base + listOf(
                AiLearnedSkill(101L, "Doc-Regel", AiSkillTarget.DOC, "Nur organische Mittel nennen.", true),
                AiLearnedSkill(102L, "Pflanzen-Regel", AiSkillTarget.PLANTS, "Kurz in Wiener Schmäh grüßen.", true),
                AiLearnedSkill(103L, "Beide-Regel", AiSkillTarget.BOTH, "Wasserhärte berücksichtigen.", true),
                AiLearnedSkill(104L, "Ausgeschaltet", AiSkillTarget.BOTH, "Nicht einfügen.", false),
            ),
        )
        val docPrompt = buildBackroomPromptAddendum(cfg, forPlantChat = false)
        assertTrue(docPrompt.contains("Doc-Regel"))
        assertTrue(docPrompt.contains("Beide-Regel"))
        assertFalse(docPrompt.contains("Pflanzen-Regel"))
        assertTrue(docPrompt.contains("KEINE Einträge in \"reminders\""))
        assertTrue(docPrompt.contains("product_category"))
        assertTrue(docPrompt.contains("Substrat-pH"))

        val plantPrompt = buildBackroomPromptAddendum(cfg, forPlantChat = true)
        assertTrue(plantPrompt.contains("Pflanzen-Regel"))
        assertTrue(plantPrompt.contains("Beide-Regel"))
        assertFalse(plantPrompt.contains("Doc-Regel"))
        assertTrue(plantPrompt.contains("Ich-Perspektive"))
        // Disabled product/reminder capabilities now apply to plant chat too.
        assertTrue(plantPrompt.contains("KEINE Einträge in \"reminders\""))
        assertTrue(plantPrompt.contains("Setze \"product_category\" immer auf null"))
    }

    @Test
    fun sharedDiagnosisAndProductRulesDefaultToBothAndMigrateFromDoc() {
        val defaults = defaultUnifiedRules().associateBy { it.systemKey }
        assertEquals(AiSkillTarget.BOTH, defaults[AiRuleKeys.PRODUCT_RECOMMENDATIONS]?.target)
        assertEquals(AiSkillTarget.BOTH, defaults[AiRuleKeys.PHOTO_DIAGNOSIS]?.target)
        assertTrue(defaultUnifiedRules().filter { it.systemKey in setOf(AiRuleKeys.PRODUCT_RECOMMENDATIONS, AiRuleKeys.PHOTO_DIAGNOSIS) }.all { it.target == AiSkillTarget.BOTH })

        // Older v1.21 configs targeted diagnosis/product recommendations at DOC only.
        val legacy = """
            {
              "unified_rules_v2": true,
              "skills": [
                {"id": 3, "title": "Produktempfehlungen", "target": "doc", "instruction": "Produkte zeigen.", "enabled": true, "system_key": "product_recommendations"},
                {"id": 4, "title": "Foto-Diagnose", "target": "doc", "instruction": "Health-Card zeigen.", "enabled": true, "system_key": "photo_diagnosis"},
                {"id": 9, "title": "Nur Doc", "target": "doc", "instruction": "Bleibt Doc.", "enabled": true}
              ]
            }
        """.trimIndent()
        val migrated = decodeBackroomConfig(legacy)
        assertEquals(AiSkillTarget.BOTH, migrated.skills.first { it.systemKey == AiRuleKeys.PRODUCT_RECOMMENDATIONS }.target)
        assertEquals(AiSkillTarget.BOTH, migrated.skills.first { it.systemKey == AiRuleKeys.PHOTO_DIAGNOSIS }.target)
        assertEquals(AiSkillTarget.DOC, migrated.skills.first { it.title == "Nur Doc" }.target)
        assertTrue(migrated.isCapabilityEnabled(AiRuleKeys.PRODUCT_RECOMMENDATIONS, forPlantChat = true))
        assertTrue(migrated.isCapabilityEnabled(AiRuleKeys.PHOTO_DIAGNOSIS, forPlantChat = true))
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
        assertEquals("/local/custom_photo.jpg", merged.products[0].imageUrl)
        assertEquals(11.99, merged.products[0].priceEur ?: 0.0, 0.001)
    }

    @Test
    fun parseBackroomTrainerJsonExtractsUnifiedRuleActions() {
        val raw = """
            ```json
            {
              "reply": "Verstanden, ich habe die Regel angelegt und Regel 7 aktiviert.",
              "add_skills": [
                {
                  "title": "Haustier-Warnung",
                  "target": "doc",
                  "instruction": "Warne bei giftigen Pflanzen explizit für Katzen und Hunde."
                }
              ],
              "toggle_rules": [
                {"id": 7, "enabled": true},
                {"id": 3, "enabled": false}
              ],
              "delete_rule_ids": [9]
            }
            ```
        """.trimIndent()
        val parsed = parseBackroomTrainerJson(raw)
        assertNotNull(parsed.reply)
        assertEquals(1, parsed.addedSkills.size)
        assertEquals(AiSkillTarget.DOC, parsed.addedSkills[0].target)
        assertEquals("Haustier-Warnung", parsed.addedSkills[0].title)
        assertEquals(mapOf(7L to true, 3L to false), parsed.toggleRuleIds)
        assertEquals(listOf(9L), parsed.deleteRuleIds)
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
