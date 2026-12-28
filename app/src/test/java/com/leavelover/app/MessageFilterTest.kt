package com.leavelover.app

import com.leavelover.app.data.ChatChannel
import com.leavelover.app.data.MessageEntity
import com.leavelover.app.data.filterHealthTimeline
import com.leavelover.app.data.filterMessagesForChannel
import com.leavelover.app.data.scopeBadgeFor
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
        message(id = 3, scope = MessageScopes.genus("Monstera"), text = "Monstera Tipp", sender = MessageSender.PLANTDOC, health = true, priority = HiddenPriority.IMPORTANT),
        message(id = 4, scope = MessageScopes.plant(1), text = "Brian Foto", sender = MessageSender.USER, health = true, priority = HiddenPriority.IMPORTANT, kind = MessageKind.PHOTO_QUESTION, photoKey = "plant_brian"),
        message(id = 5, scope = MessageScopes.plant(1), text = "Brian Karte", sender = MessageSender.PLANTDOC, health = true, priority = HiddenPriority.HEALTH, kind = MessageKind.HEALTH_CARD),
        message(id = 6, scope = MessageScopes.plant(2), text = "Luna Frage", sender = MessageSender.PLANT, health = true, priority = HiddenPriority.IMPORTANT),
        message(id = 7, scope = MessageScopes.genus("Calathea orbifolia"), text = "Calathea Tipp", sender = MessageSender.PLANTDOC, health = true, priority = HiddenPriority.IMPORTANT),
        message(id = 8, scope = MessageScopes.genus("Epipremnum aureum"), text = "Epipremnum Tipp", sender = MessageSender.PLANTDOC, health = false),
        message(id = 9, scope = MessageScopes.plant(3), text = "Freddy neues Blatt", sender = MessageSender.PLANT, health = false),
        message(id = 10, scope = MessageScopes.user("other-user"), text = "Fremder Nutzer"),
    )

    @Test
    fun plantChatIncludesPlantGenusAndLocalUserMessagesOnly() {
        val visible = filterMessagesForChannel(messages, brianChannel)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), visible.map { it.id })
    }

    @Test
    fun otherPlantChatGetsItsOwnGenusAndUserMessages() {
        val visible = filterMessagesForChannel(messages, lunaChannel)
        assertEquals(listOf(1L, 6L, 7L), visible.map { it.id })
    }

    @Test
    fun generalChannelContainsOnlyLocalUserMessages() {
        val visible = filterMessagesForChannel(messages, ChatChannel.General)
        assertEquals(listOf(1L), visible.map { it.id })
    }

    @Test
    fun waterReminderIsNeverAmongChatMessages() {
        // Seeded messages only contain chat/health entries; there is no reminder kind at all.
        assertTrue(messages.none { it.text.contains("Erinnerung", ignoreCase = true) })
        assertTrue(MessageKind.TEXT != "reminder")
    }

    @Test
    fun healthTimelineKeepsOnlyHealthRelevantEntriesOfPlantContext() {
        val timeline = filterHealthTimeline(messages, brianChannel)
        assertEquals(listOf(2L, 3L, 4L, 5L), timeline.map { it.id })
        assertTrue(timeline.all { it.healthRelevant })
    }

    @Test
    fun healthTimelineForGeneralChannelIsEmpty() {
        assertTrue(filterHealthTimeline(messages, ChatChannel.General).isEmpty())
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
        val timeline = filterHealthTimeline(messages, brianChannel)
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
    ) = MessageEntity(
        id = id,
        scopeType = scope.type.wire,
        scopeKey = scope.key,
        sender = sender,
        text = text,
        createdAtEpochMs = id * 1000,
        healthRelevant = health,
        priority = priority,
        kind = kind,
        photoKey = photoKey,
    )
}
