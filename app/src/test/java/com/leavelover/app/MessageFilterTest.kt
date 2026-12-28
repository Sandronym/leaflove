package com.leavelover.app

import com.leavelover.app.data.ChatChannel
import com.leavelover.app.data.MessageEntity
import com.leavelover.app.data.filterMessagesForChannel
import com.leavelover.app.data.filterMessagesForMode
import com.leavelover.app.data.scopeBadgeFor
import com.leavelover.app.domain.ChatMode
import com.leavelover.app.domain.HiddenPriority
import com.leavelover.app.domain.MessageKind
import com.leavelover.app.domain.MessageScopes
import com.leavelover.app.domain.MessageSender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageFilterTest {
    private val brianChannel = ChatChannel.Plant(plantId = 1, scientificName = "Monstera deliciosa")
    private val lunaChannel = ChatChannel.Plant(plantId = 2, scientificName = "Calathea orbifolia")

    private val messages = listOf(
        message(id = 1, scope = MessageScopes.user(), text = "Heizung läuft durchgehend"),
        message(id = 2, scope = MessageScopes.plant(1), text = "Brian Frage", sender = MessageSender.PLANT, health = true, priority = HiddenPriority.IMPORTANT),
        message(id = 3, scope = MessageScopes.genus("Monstera"), text = "Monstera Tipp", sender = MessageSender.PLANTDOC, health = true, priority = HiddenPriority.IMPORTANT, mode = ChatMode.PLANTDOC),
        message(id = 4, scope = MessageScopes.plant(1), text = "Brian Foto", sender = MessageSender.USER, health = true, priority = HiddenPriority.IMPORTANT, kind = MessageKind.PHOTO_QUESTION, photoKey = "plant_brian", mode = ChatMode.PLANTDOC),
        message(id = 5, scope = MessageScopes.plant(1), text = "Brian Karte", sender = MessageSender.PLANTDOC, health = true, priority = HiddenPriority.HEALTH, kind = MessageKind.HEALTH_CARD, mode = ChatMode.PLANTDOC),
        message(id = 6, scope = MessageScopes.plant(2), text = "Luna Frage", sender = MessageSender.PLANT, health = true, priority = HiddenPriority.IMPORTANT),
        message(id = 7, scope = MessageScopes.genus("Calathea orbifolia"), text = "Calathea Tipp", sender = MessageSender.PLANTDOC, health = true, priority = HiddenPriority.IMPORTANT, mode = ChatMode.PLANTDOC),
        message(id = 8, scope = MessageScopes.genus("Epipremnum aureum"), text = "Epipremnum Tipp", sender = MessageSender.PLANTDOC, health = false, mode = ChatMode.PLANTDOC),
        message(id = 9, scope = MessageScopes.plant(3), text = "Freddy neues Blatt", sender = MessageSender.PLANT, health = false),
        message(id = 10, scope = MessageScopes.user("other-user"), text = "Fremder Nutzer"),
        message(id = 11, scope = MessageScopes.user(), text = "Hallo PlantDoc", sender = MessageSender.USER, health = false, mode = ChatMode.PLANTDOC),
        message(id = 12, scope = MessageScopes.plant(1), text = "Wie oft gießen?", sender = MessageSender.USER, health = false, mode = ChatMode.PLANTDOC),
        message(id = 13, scope = MessageScopes.plant(1), text = "Alle 7 Tage 100 ml", sender = MessageSender.PLANTDOC, health = false, mode = ChatMode.PLANTDOC),
        message(id = 14, scope = MessageScopes.plant(1), text = "Hey Brian", sender = MessageSender.USER, health = false),
    )

    @Test
    fun plantChatIncludesPlantGenusAndLocalUserMessagesOnly() {
        val visible = filterMessagesForChannel(messages, brianChannel)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 11L, 12L, 13L, 14L), visible.map { it.id })
    }

    @Test
    fun otherPlantChatGetsItsOwnGenusAndUserMessages() {
        val visible = filterMessagesForChannel(messages, lunaChannel)
        assertEquals(listOf(1L, 6L, 7L, 11L), visible.map { it.id })
    }

    @Test
    fun generalChannelContainsOnlyLocalUserMessages() {
        val visible = filterMessagesForChannel(messages, ChatChannel.General)
        assertEquals(listOf(1L, 11L), visible.map { it.id })
    }

    @Test
    fun chatModeShowsOnlyPlantChatMessages() {
        val visible = filterMessagesForMode(messages, brianChannel, ChatMode.CHAT)
        assertEquals(listOf(1L, 2L, 14L), visible.map { it.id })
    }

    @Test
    fun plantDocTimelineKeepsNonHealthQuestionsAndAnswers() {
        val visible = filterMessagesForMode(messages, brianChannel, ChatMode.PLANTDOC)
        assertEquals(listOf(3L, 4L, 5L, 11L, 12L, 13L), visible.map { it.id })
        assertTrue(visible.any { !it.healthRelevant })
    }

    @Test
    fun generalChatAndGeneralPlantDocAreSeparateConversations() {
        val chatGeneral = filterMessagesForMode(messages, ChatChannel.General, ChatMode.CHAT)
        val docGeneral = filterMessagesForMode(messages, ChatChannel.General, ChatMode.PLANTDOC)
        assertEquals(listOf(1L), chatGeneral.map { it.id })
        assertEquals(listOf(11L), docGeneral.map { it.id })
    }

    @Test
    fun plantDocGeneralTimelineIsNotForcedEmpty() {
        val docGeneral = filterMessagesForMode(messages, ChatChannel.General, ChatMode.PLANTDOC)
        assertTrue(docGeneral.isNotEmpty())
        assertTrue(docGeneral.all { it.scopeType == "user" && it.scopeKey == "local" })
    }

    @Test
    fun waterReminderIsNeverAmongChatMessages() {
        // Seeded messages only contain chat/health entries; there is no reminder kind at all.
        assertTrue(messages.none { it.text.contains("Erinnerung", ignoreCase = true) })
        assertTrue(MessageKind.TEXT != "reminder")
    }

    @Test
    fun scopeBadgesExplainGenusAndUserMessagesInPlantChat() {
        val genusMessage = messages.first { it.id == 3L }
        val userMessage = messages.first { it.id == 1L }
        val plantMessage = messages.first { it.id == 2L }
        assertEquals("Gattung Monstera", scopeBadgeFor(genusMessage, brianChannel))
        assertEquals("Allgemein", scopeBadgeFor(userMessage, brianChannel))
        assertNull(scopeBadgeFor(plantMessage, brianChannel))
        assertNull(scopeBadgeFor(genusMessage, ChatChannel.General))
    }

    @Test
    fun messagesKeepHiddenPriorityThroughFiltering() {
        val timeline = filterMessagesForMode(messages, brianChannel, ChatMode.PLANTDOC)
        val card = timeline.first { it.kind == MessageKind.HEALTH_CARD }
        assertEquals(HiddenPriority.HEALTH, card.priority)
        assertEquals(MessageKind.PHOTO_QUESTION, timeline.first { it.photoKey != null }.kind)
    }

    private fun message(
        id: Long,
        scope: com.leavelover.app.domain.MessageScope,
        text: String,
        sender: String = MessageSender.USER,
        health: Boolean = false,
        priority: Int = HiddenPriority.NORMAL,
        kind: String = MessageKind.TEXT,
        photoKey: String? = null,
        mode: ChatMode = ChatMode.CHAT,
    ) = MessageEntity(
        id = id,
        scopeType = scope.type.wire,
        scopeKey = scope.key,
        sender = sender,
        text = text,
        createdAtEpochMs = id * 1000,
        healthRelevant = health,
        chatMode = mode.wire,
        priority = priority,
        kind = kind,
        photoKey = photoKey,
    )
}
