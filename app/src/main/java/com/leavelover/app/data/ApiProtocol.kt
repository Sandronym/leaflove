package com.leavelover.app.data

/**
 * Hidden chat-scope markers used between the app and the PlantBuddy API.
 *
 * The marker travels in both the request and the response so the server can keep
 * conversations strictly separated (one history per plant, plus separate general
 * chats for PlantDoc and the fleet). It is stripped before Gemini sees the text
 * and before the app shows or stores a message.
 */
object ChatScopeMarkers {
    const val DOC_GENERAL = "doc:general"
    const val FLEET_GENERAL = "fleet:general"
    const val PLANT_PREFIX = "plant:"

    private val PLANT_SCOPE = Regex("^plant:[1-9][0-9]*$")
    private val MARKER = Regex("\\[\\[ll:([^\\]]+)\\]\\]")

    fun scopeFor(channel: ChatChannel, plantDocMode: Boolean): String = when (channel) {
        is ChatChannel.Plant -> "$PLANT_PREFIX${channel.plantId}"
        ChatChannel.General -> if (plantDocMode) DOC_GENERAL else FLEET_GENERAL
    }

    fun isValidScope(scope: String): Boolean =
        scope == DOC_GENERAL || scope == FLEET_GENERAL || PLANT_SCOPE.matches(scope)

    fun marker(scope: String): String = "[[ll:$scope]]"

    fun encodeMessage(text: String, scope: String): String =
        "${marker(scope)} ${text.trim()}"

    data class ParsedReply(
        val scope: String?,
        val text: String,
    )

    /** Extracts the first valid scope marker and removes all markers from visible text. */
    fun parseReply(raw: String): ParsedReply {
        var scope: String? = null
        val matches = MARKER.findAll(raw).toList()
        for (match in matches) {
            val candidate = match.groupValues[1].trim()
            if (scope == null && isValidScope(candidate)) {
                scope = candidate
            }
        }
        val cleaned = raw.replace(MARKER, " ").replace(Regex("\\s+"), " ").trim()
        return ParsedReply(scope = scope, text = cleaned)
    }
}
