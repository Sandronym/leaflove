package com.leaflover.app.data

import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.MessageScope
import com.leaflover.app.domain.MessageScopeType
import com.leaflover.app.domain.MessageScopes
import com.leaflover.app.domain.normalizeGenus

/** A chat view is either the user's general channel or one plant (plant + genus + user). */
sealed interface ChatChannel {
    data object General : ChatChannel
    data class Plant(val plantId: Long, val scientificName: String) : ChatChannel
}

fun PlantEntity.toChatChannel(): ChatChannel = ChatChannel.Plant(id, scientificName)

/** All scopes that belong to a plant conversation, including its genus and the local user. */
fun messageScopesForPlant(plantId: Long, scientificName: String): List<MessageScope> = listOf(
    MessageScopes.plant(plantId),
    MessageScope(MessageScopeType.GENUS, normalizeGenus(scientificName)),
    MessageScopes.user(),
)

fun MessageEntity.hasScope(scope: MessageScope): Boolean =
    scopeType == scope.type.wire && scopeKey == scope.key

fun filterMessagesForChannel(
    messages: List<MessageEntity>,
    channel: ChatChannel,
): List<MessageEntity> = when (channel) {
    ChatChannel.General -> messages.filter { it.hasScope(MessageScopes.user()) }
    is ChatChannel.Plant -> {
        val allowed = messageScopesForPlant(channel.plantId, channel.scientificName)
        messages.filter { message -> allowed.any { message.hasScope(it) } }
    }
}

/**
 * Messages of the selected context for one chat surface. Chat and PlantDoc keep
 * separate timelines, but each timeline shows every message sent in that mode
 * (not only health-keyword entries), so normal questions and answers stay visible.
 */
fun filterMessagesForMode(
    messages: List<MessageEntity>,
    channel: ChatChannel,
    mode: ChatMode,
): List<MessageEntity> = filterMessagesForChannel(messages, channel)
    .filter { it.chatMode == mode.wire }

/** Small optional caption that makes genus/user messages inside a plant chat transparent. */
fun scopeBadgeFor(message: MessageEntity, channel: ChatChannel): String? = when (channel) {
    is ChatChannel.Plant -> when (message.scopeType) {
        MessageScopeType.GENUS.wire -> "Gattung ${message.scopeKey.replaceFirstChar { it.uppercase() }}"
        MessageScopeType.USER.wire -> "Allgemein"
        else -> null
    }
    ChatChannel.General -> null
}

/**
 * PlantDoc has one timeline. It also keeps earlier questions asked inside a
 * plant's chat and the former general chat, so nothing disappears.
 */
fun docMessages(messages: List<MessageEntity>): List<MessageEntity> = messages.filter {
    it.chatMode == ChatMode.PLANTDOC.wire || it.hasScope(MessageScopes.user())
}

fun plantChatMessages(messages: List<MessageEntity>, plant: PlantEntity): List<MessageEntity> =
    filterMessagesForMode(messages, plant.toChatChannel(), ChatMode.CHAT)
        .filterNot { it.hasScope(MessageScopes.user()) }
