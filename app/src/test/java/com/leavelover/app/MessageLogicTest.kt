package com.leavelover.app

import com.leavelover.app.domain.HiddenPriority
import com.leavelover.app.domain.MessageScope
import com.leavelover.app.domain.MessageScopeType
import com.leavelover.app.domain.MessageScopes
import com.leavelover.app.domain.hiddenPriorityFor
import com.leavelover.app.domain.isHealthRelevant
import com.leavelover.app.domain.normalizeGenus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageLogicTest {
    @Test
    fun genusIsDerivedFromFirstWordOfScientificName() {
        assertEquals("monstera", normalizeGenus("Monstera deliciosa"))
        assertEquals("calathea", normalizeGenus("  Calathea   orbifolia "))
        assertEquals("epipremnum", normalizeGenus("EPIPREMNUM AUREUM"))
        assertEquals("", normalizeGenus("   "))
    }

    @Test
    fun scopesCarryTypeAndKey() {
        assertEquals(MessageScope(MessageScopeType.PLANT, "7"), MessageScopes.plant(7))
        assertEquals(MessageScope(MessageScopeType.GENUS, "monstera"), MessageScopes.forGenus("Monstera deliciosa"))
        assertEquals(MessageScope(MessageScopeType.USER, "local"), MessageScopes.user())
        assertEquals("plant", MessageScopes.plant(1).type.wire)
        assertEquals("genus", MessageScopes.genus("Monstera").type.wire)
        assertEquals("user", MessageScopes.user().type.wire)
    }

    @Test
    fun healthRelevanceDetectsTypicalSymptomWords() {
        assertTrue(isHealthRelevant("Warum wird dein Blatt hier braun?"))
        assertTrue(isHealthRelevant("Meine Pflanze hat gelbe Blätter"))
        assertTrue(isHealthRelevant("Ich habe kleine Tierchen entdeckt"))
        assertTrue(isHealthRelevant("BRAUNE FLECKEN auf der Blattunterseite"))
        assertTrue(isHealthRelevant("Die Blätter rollen sich ein"))
        assertFalse(isHealthRelevant("Im Winter läuft bei mir die Heizung fast durchgehend."))
        assertFalse(isHealthRelevant("Wie oft sollte ich gießen?"))
        assertFalse(isHealthRelevant("   "))
    }

    @Test
    fun hiddenPriorityIsNormalForEverydayMessages() {
        assertEquals(HiddenPriority.NORMAL, hiddenPriorityFor("Hallo PlantDoc"))
        assertEquals(HiddenPriority.NORMAL, hiddenPriorityFor("Wie oft sollte ich gießen?"))
        assertEquals(HiddenPriority.NORMAL, hiddenPriorityFor("Hallo", healthRelevant = false))
    }

    @Test
    fun hiddenPriorityMarksHealthTopicsAndUrgentPests() {
        assertEquals(HiddenPriority.IMPORTANT, hiddenPriorityFor("Warum wird dein Blatt hier braun?"))
        assertEquals(HiddenPriority.IMPORTANT, hiddenPriorityFor("Meine Pflanze hat gelbe Blätter"))
        assertEquals(HiddenPriority.HEALTH, hiddenPriorityFor("Ich habe Schädlinge entdeckt"))
        assertEquals(HiddenPriority.HEALTH, hiddenPriorityFor("Überall Thripse an den Blättern"))
        assertEquals(HiddenPriority.HEALTH, hiddenPriorityFor("Schimmel auf der Erde"))
    }

    @Test
    fun photoQuestionWithoutKeywordsStillCountsAsHealthRelevant() {
        val priority = hiddenPriorityFor("Was hat meine Pflanze?", healthRelevant = true)
        assertEquals(HiddenPriority.IMPORTANT, priority)
    }
}
