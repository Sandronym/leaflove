package com.leaflover.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

enum class AiSkillTarget(val wire: String, val label: String) {
    DOC("doc", "Plant Doc"),
    PLANTS("plants", "Pflanzen"),
    BOTH("both", "Doc & Pflanzen");

    companion object {
        fun fromWire(value: String?): AiSkillTarget =
            entries.firstOrNull { it.wire.equals(value?.trim(), ignoreCase = true) } ?: BOTH
    }
}

data class BackroomCapabilities(
    val docCreateReminders: Boolean = true,
    val docProductRecommendations: Boolean = true,
    val docPhotoDiagnosis: Boolean = true,
    val plantCreateReminders: Boolean = true,
    val plantProactiveTips: Boolean = true,
    val extendedBotanyDepth: Boolean = false,
)

data class AiLearnedSkill(
    val id: Long,
    val title: String,
    val target: AiSkillTarget,
    val instruction: String,
    val enabled: Boolean = true,
)

data class BackroomChatEntry(
    val id: Long,
    val fromAdmin: Boolean,
    val text: String,
    val createdAtEpochMs: Long,
    val badge: String? = null,
)

data class BackroomConfig(
    val capabilities: BackroomCapabilities = BackroomCapabilities(),
    val skills: List<AiLearnedSkill> = emptyList(),
    val hideApiKeyInUserSettings: Boolean = false,
    val showHausmeisterButton: Boolean = true,
    val adminCredentialHash: String = BackroomAuth.DEFAULT_CREDENTIAL_HASH,
)

object BackroomAuth {
    private const val SALT = "leaflover-backroom-v1::"

    // SHA-256 of "$SALT" + "admin:fffssias"
    val DEFAULT_CREDENTIAL_HASH: String = hashCredentials("admin", "fffssias")

    fun hashCredentials(username: String, password: String): String {
        val normalizedUser = username.trim().lowercase(Locale.ROOT)
        val input = "$SALT$normalizedUser:$password"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verify(username: String, password: String, expectedHash: String = DEFAULT_CREDENTIAL_HASH): Boolean {
        if (username.isBlank() || password.isEmpty()) return false
        val actual = hashCredentials(username, password)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }
}

/**
 * Persistent storage for Backroom service configuration, AI capability flags,
 * learned Doc/Plant skills, and the admin AI training chat log.
 */
class BackroomStore(context: Context) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val configFile = File(dir, CONFIG_FILE)
    private val chatFile = File(dir, CHAT_FILE)
    private val mutex = Mutex()

    private val _config = MutableStateFlow(loadConfigSync())
    val config: StateFlow<BackroomConfig> = _config.asStateFlow()

    private val _trainerChat = MutableStateFlow(loadChatSync())
    val trainerChat: StateFlow<List<BackroomChatEntry>> = _trainerChat.asStateFlow()

    private fun loadConfigSync(): BackroomConfig = runCatching {
        if (configFile.exists()) decodeBackroomConfig(configFile.readText(Charsets.UTF_8)) else BackroomConfig()
    }.getOrDefault(BackroomConfig())

    private fun loadChatSync(): List<BackroomChatEntry> = runCatching {
        if (chatFile.exists()) decodeBackroomChat(chatFile.readText(Charsets.UTF_8)) else emptyList()
    }.getOrDefault(emptyList())

    suspend fun updateConfig(transform: (BackroomConfig) -> BackroomConfig): BackroomConfig =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val updated = transform(_config.value)
                dir.mkdirs()
                configFile.writeText(encodeBackroomConfig(updated), Charsets.UTF_8)
                _config.value = updated
                updated
            }
        }

    suspend fun addSkill(title: String, target: AiSkillTarget, instruction: String): AiLearnedSkill? {
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isEmpty()) return null
        val cleanTitle = title.trim().ifBlank { cleanInstruction.take(42) }
        var created: AiLearnedSkill? = null
        updateConfig { cfg ->
            val nextId = (cfg.skills.maxOfOrNull { it.id } ?: 0L) + 1L
            val skill = AiLearnedSkill(
                id = nextId,
                title = cleanTitle,
                target = target,
                instruction = cleanInstruction,
                enabled = true,
            )
            created = skill
            cfg.copy(skills = cfg.skills + skill)
        }
        return created
    }

    suspend fun toggleSkill(id: Long, enabled: Boolean) {
        updateConfig { cfg ->
            cfg.copy(skills = cfg.skills.map { if (it.id == id) it.copy(enabled = enabled) else it })
        }
    }

    suspend fun deleteSkill(id: Long) {
        updateConfig { cfg ->
            cfg.copy(skills = cfg.skills.filterNot { it.id == id })
        }
    }

    suspend fun appendChat(fromAdmin: Boolean, text: String, badge: String? = null): BackroomChatEntry? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = _trainerChat.value
                val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
                val entry = BackroomChatEntry(
                    id = nextId,
                    fromAdmin = fromAdmin,
                    text = clean,
                    createdAtEpochMs = System.currentTimeMillis(),
                    badge = badge,
                )
                val updated = (current + entry).takeLast(80)
                dir.mkdirs()
                chatFile.writeText(encodeBackroomChat(updated), Charsets.UTF_8)
                _trainerChat.value = updated
                entry
            }
        }
    }

    suspend fun clearTrainerChat() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                dir.mkdirs()
                chatFile.writeText("[]", Charsets.UTF_8)
                _trainerChat.value = emptyList()
            }
        }
    }

    companion object {
        private const val DIR_NAME = "backroom"
        private const val CONFIG_FILE = "config.json"
        private const val CHAT_FILE = "trainer_chat.json"
    }
}

fun encodeBackroomConfig(config: BackroomConfig): String {
    val caps = JSONObject()
        .put("doc_create_reminders", config.capabilities.docCreateReminders)
        .put("doc_product_recommendations", config.capabilities.docProductRecommendations)
        .put("doc_photo_diagnosis", config.capabilities.docPhotoDiagnosis)
        .put("plant_create_reminders", config.capabilities.plantCreateReminders)
        .put("plant_proactive_tips", config.capabilities.plantProactiveTips)
        .put("extended_botany_depth", config.capabilities.extendedBotanyDepth)

    val skillsArray = JSONArray()
    config.skills.forEach { s ->
        skillsArray.put(
            JSONObject()
                .put("id", s.id)
                .put("title", s.title)
                .put("target", s.target.wire)
                .put("instruction", s.instruction)
                .put("enabled", s.enabled),
        )
    }

    return JSONObject()
        .put("capabilities", caps)
        .put("skills", skillsArray)
        .put("hide_api_key_in_user_settings", config.hideApiKeyInUserSettings)
        .put("show_hausmeister_button", config.showHausmeisterButton)
        .put("admin_credential_hash", config.adminCredentialHash)
        .toString()
}

fun decodeBackroomConfig(json: String?): BackroomConfig {
    if (json.isNullOrBlank()) return BackroomConfig()
    return runCatching {
        val root = JSONObject(json)
        val capsObj = root.optJSONObject("capabilities")
        val caps = if (capsObj != null) {
            BackroomCapabilities(
                docCreateReminders = capsObj.optBoolean("doc_create_reminders", true),
                docProductRecommendations = capsObj.optBoolean("doc_product_recommendations", true),
                docPhotoDiagnosis = capsObj.optBoolean("doc_photo_diagnosis", true),
                plantCreateReminders = capsObj.optBoolean("plant_create_reminders", true),
                plantProactiveTips = capsObj.optBoolean("plant_proactive_tips", true),
                extendedBotanyDepth = capsObj.optBoolean("extended_botany_depth", false),
            )
        } else {
            BackroomCapabilities()
        }
        val skillsArray = root.optJSONArray("skills")
        val skills = buildList {
            if (skillsArray != null) {
                for (i in 0 until skillsArray.length()) {
                    val obj = skillsArray.optJSONObject(i) ?: continue
                    val instruction = obj.optString("instruction").trim()
                    if (instruction.isEmpty()) continue
                    val title = obj.optString("title").trim().ifBlank { instruction.take(42) }
                    add(
                        AiLearnedSkill(
                            id = obj.optLong("id", (i + 1).toLong()),
                            title = title,
                            target = AiSkillTarget.fromWire(obj.optString("target")),
                            instruction = instruction,
                            enabled = obj.optBoolean("enabled", true),
                        ),
                    )
                }
            }
        }
        BackroomConfig(
            capabilities = caps,
            skills = skills,
            hideApiKeyInUserSettings = root.optBoolean("hide_api_key_in_user_settings", false),
            showHausmeisterButton = root.optBoolean("show_hausmeister_button", true),
            adminCredentialHash = root.optString("admin_credential_hash").trim()
                .ifBlank { BackroomAuth.DEFAULT_CREDENTIAL_HASH },
        )
    }.getOrDefault(BackroomConfig())
}

fun encodeBackroomChat(entries: List<BackroomChatEntry>): String {
    val array = JSONArray()
    entries.forEach { entry ->
        array.put(
            JSONObject()
                .put("id", entry.id)
                .put("from_admin", entry.fromAdmin)
                .put("text", entry.text)
                .put("created_at", entry.createdAtEpochMs)
                .put("badge", entry.badge ?: JSONObject.NULL),
        )
    }
    return array.toString()
}

fun decodeBackroomChat(json: String?): List<BackroomChatEntry> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val text = obj.optString("text").trim()
                if (text.isEmpty()) continue
                add(
                    BackroomChatEntry(
                        id = obj.optLong("id", (i + 1).toLong()),
                        fromAdmin = obj.optBoolean("from_admin", false),
                        text = text,
                        createdAtEpochMs = obj.optLong("created_at", 0L),
                        badge = if (obj.isNull("badge")) null else obj.optString("badge").trim().ifBlank { null },
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

/** Builds prompt instructions for Gemini reflecting Backroom capability flags and learned skills. */
fun buildBackroomPromptAddendum(
    config: BackroomConfig,
    forPlantChat: Boolean,
): String = buildString {
    val caps = config.capabilities
    val activeSkills = config.skills.filter { skill ->
        skill.enabled && when (skill.target) {
            AiSkillTarget.BOTH -> true
            AiSkillTarget.DOC -> !forPlantChat
            AiSkillTarget.PLANTS -> forPlantChat
        }
    }
    val rules = mutableListOf<String>()
    if (!forPlantChat) {
        if (!caps.docCreateReminders) rules += "Erstelle KEINE Einträge in \"reminders\" (immer [])."
        if (!caps.docProductRecommendations) rules += "Setze \"product_category\" immer auf null (keine Produktempfehlungen)."
        if (!caps.docPhotoDiagnosis) rules += "Setze \"health_card\" immer auf null."
    } else {
        if (!caps.plantCreateReminders) rules += "Erstelle KEINE Einträge in \"reminders\" (immer [])."
        if (caps.plantProactiveTips) rules += "Darfst bei passender Gelegenheit kurze, hilfreiche Pflegetipps aus der Ich-Perspektive einstreuen."
    }
    if (caps.extendedBotanyDepth) {
        rules += "Nutze bei Bedarf tiefere botanische Details (Substrat-pH, Luftfeuchte, Licht-Lux, Schädlingszyklen)."
    }
    activeSkills.forEach { skill ->
        rules += "[Angelernte Fähigkeit – ${skill.title}]: ${skill.instruction}"
    }
    if (rules.isNotEmpty()) {
        appendLine()
        appendLine("Zusätzliche Service-Regeln & angelernte Fähigkeiten:")
        rules.forEach { appendLine("- $it") }
    }
}
