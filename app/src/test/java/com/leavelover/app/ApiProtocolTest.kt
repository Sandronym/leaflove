package com.leavelover.app

import com.leavelover.app.data.ChatChannel
import com.leavelover.app.data.ChatScopeMarkers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiProtocolTest {
    @Test
    fun scopeForKeepsPlantAndGeneralChatsSeparate() {
        assertEquals(
            "plant:7",
            ChatScopeMarkers.scopeFor(ChatChannel.Plant(7, "Monstera deliciosa"), false),
        )
        assertEquals(
            "plant:7",
            ChatScopeMarkers.scopeFor(ChatChannel.Plant(7, "Monstera deliciosa"), true),
        )
        assertEquals(
            "doc:general",
            ChatScopeMarkers.scopeFor(ChatChannel.General, plantDocMode = true),
        )
        assertEquals(
            "fleet:general",
            ChatScopeMarkers.scopeFor(ChatChannel.General, plantDocMode = false),
        )
    }

    @Test
    fun markerEncodingPutsHiddenScopeBeforeMessage() {
        val wire = ChatScopeMarkers.encodeMessage("  Blatt wird braun  ", "plant:3")
        assertEquals("[[ll:plant:3]] Blatt wird braun", wire)
        assertEquals("[[ll:doc:general]]", ChatScopeMarkers.marker("doc:general"))
    }

    @Test
    fun validScopesAreAcceptedAndUnsafeValuesRejected() {
        assertTrue(ChatScopeMarkers.isValidScope("plant:1"))
        assertTrue(ChatScopeMarkers.isValidScope("plant:123"))
        assertTrue(ChatScopeMarkers.isValidScope("doc:general"))
        assertTrue(ChatScopeMarkers.isValidScope("fleet:general"))
        assertFalse(ChatScopeMarkers.isValidScope("plant:0"))
        assertFalse(ChatScopeMarkers.isValidScope("plant:-1"))
        assertFalse(ChatScopeMarkers.isValidScope("plant:abc"))
        assertFalse(ChatScopeMarkers.isValidScope("doc:other"))
        assertFalse(ChatScopeMarkers.isValidScope(""))
    }

    @Test
    fun parseReplyExtractsScopeAndRemovesMarkerFromVisibleText() {
        val parsed = ChatScopeMarkers.parseReply("[[ll:plant:12]] Hallo Brian")
        assertEquals("plant:12", parsed.scope)
        assertEquals("Hallo Brian", parsed.text)
    }

    @Test
    fun parseReplyDropsInvalidMarkersAndKeepsVisibleText() {
        val parsed = ChatScopeMarkers.parseReply("[[ll:plant:0]] Hallo [[ll:doc:general]] Welt")
        assertEquals("doc:general", parsed.scope)
        assertEquals("Hallo Welt", parsed.text)

        val noScope = ChatScopeMarkers.parseReply("[[ll:kaputt]] Antwort ohne Scope")
        assertNull(noScope.scope)
        assertEquals("Antwort ohne Scope", noScope.text)
    }
}
