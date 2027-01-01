package com.leaflover.app.data

import android.content.Context
import com.leaflover.app.domain.PLANT_PERSONAS
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.sanitizePersonaLabel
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

/** Well-known rule keys for executable app capabilities (all editable & deletable as normal rules). */
object AiRuleKeys {
    const val CREATE_REMINDERS = "create_reminders"
    const val CREATE_PLANTS = "create_plants"
    const val PRODUCT_RECOMMENDATIONS = "product_recommendations"
    const val PHOTO_DIAGNOSIS = "photo_diagnosis"
    const val PROACTIVE_TIPS = "proactive_tips"
    const val EXTENDED_BOTANY = "extended_botany"
    const val TOXICITY_CHECK = "toxicity_check"
}

/** Unified rule & capability entry for PlantDoc and talking plants. */
data class AiLearnedSkill(
    val id: Long,
    val title: String,
    val target: AiSkillTarget,
    val instruction: String,
    val enabled: Boolean = true,
    val systemKey: String? = null,
)

data class BackroomChatEntry(
    val id: Long,
    val fromAdmin: Boolean,
    val text: String,
    val createdAtEpochMs: Long,
    val badge: String? = null,
)

data class BackroomConfig(
    val skills: List<AiLearnedSkill> = defaultUnifiedRules(),
    val personas: List<PlantPersona> = PLANT_PERSONAS,
    val hideApiKeyInUserSettings: Boolean = false,
    val showHausmeisterButton: Boolean = true,
    val showDocTab: Boolean = true,
    val adminCredentialHash: String = BackroomAuth.DEFAULT_CREDENTIAL_HASH,
) {
    fun isCapabilityEnabled(systemKey: String, forPlantChat: Boolean? = null): Boolean {
        val matches = skills.filter { skill ->
            skill.systemKey == systemKey && when (forPlantChat) {
                null -> true
                true -> skill.target == AiSkillTarget.BOTH || skill.target == AiSkillTarget.PLANTS
                false -> skill.target == AiSkillTarget.BOTH || skill.target == AiSkillTarget.DOC
            }
        }
        return matches.any { it.enabled }
    }
}

fun defaultUnifiedRules(): List<AiLearnedSkill> = listOf(
    AiLearnedSkill(
        id = 1L,
        title = "Planer-Termine anlegen",
        target = AiSkillTarget.BOTH,
        instruction = "Darf konkrete Planer-Termine (Beschneidung, Abschneidung, Abwischen, Düngen, Spritzen, Umtopfen, Behandlung) im Kalender anlegen.",
        enabled = true,
        systemKey = AiRuleKeys.CREATE_REMINDERS,
    ),
    AiLearnedSkill(
        id = 2L,
        title = "Pflanzen & Ableger anlegen",
        target = AiSkillTarget.BOTH,
        instruction = "Darf neue Pflanzen und Ableger (mit korrektem Stammbaum zur Mutterpflanze) direkt in der Family anlegen und Stammbäume aktualisieren.",
        enabled = true,
        systemKey = AiRuleKeys.CREATE_PLANTS,
    ),
    AiLearnedSkill(
        id = 3L,
        title = "Produktempfehlungen zeigen",
        target = AiSkillTarget.BOTH,
        instruction = "Darf passende Market-Kategorien und Artikel direkt unter Diagnosen und Pflegefragen empfehlen.",
        enabled = true,
        systemKey = AiRuleKeys.PRODUCT_RECOMMENDATIONS,
    ),
    AiLearnedSkill(
        id = 4L,
        title = "Foto-Diagnose & Health-Cards",
        target = AiSkillTarget.BOTH,
        instruction = "Darf strukturierte Diagnose-Karten bei Symptomen, Schädlingen und Pflanzenfotos erzeugen (stets mit KI-Hinweis ohne Gewähr).",
        enabled = true,
        systemKey = AiRuleKeys.PHOTO_DIAGNOSIS,
    ),
    AiLearnedSkill(
        id = 5L,
        title = "Giftigkeit für Haustiere prüfen",
        target = AiSkillTarget.BOTH,
        instruction = "Prüft bei jeder Pflanzenart und Frage aktiv, ob die Pflanze für Katzen, Hunde oder Kinder giftig ist, und warnt klar (ohne Gewähr).",
        enabled = true,
        systemKey = AiRuleKeys.TOXICITY_CHECK,
    ),
    AiLearnedSkill(
        id = 6L,
        title = "Proaktive Pflegetipps",
        target = AiSkillTarget.PLANTS,
        instruction = "Pflanzen dürfen bei passender Gelegenheit kurze, charmante Pflegetipps aus der Ich-Perspektive einstreuen.",
        enabled = true,
        systemKey = AiRuleKeys.PROACTIVE_TIPS,
    ),
    AiLearnedSkill(
        id = 7L,
        title = "Erweiterte Botanik-Tiefe",
        target = AiSkillTarget.BOTH,
        instruction = "Nutzt bei Bedarf tiefere botanische Fachdetails (Substrat-pH, Licht-Lux, Luftfeuchte, Schädlingszyklen).",
        enabled = false,
        systemKey = AiRuleKeys.EXTENDED_BOTANY,
    ),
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
 * Persistent storage for Backroom service configuration, unified AI rules & capabilities,
 * and the admin AI training chat log.
 */
class BackroomStore(context: Context) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val configFile = File(dir, CONFIG_FILE)
    private val chatFile = File(dir, CHAT_FILE)
    private val mutex = Mutex()

    private val _config = MutableStateFlow(BackroomConfig())
    val config: StateFlow<BackroomConfig> = _config.asStateFlow()

    private val _trainerChat = MutableStateFlow<List<BackroomChatEntry>>(emptyList())
    val trainerChat: StateFlow<List<BackroomChatEntry>> = _trainerChat.asStateFlow()
    @Volatile
    private var loaded = false

    /** Loads Backroom config and trainer chat off the UI thread (safe to call multiple times). */
    suspend fun preload() {
        if (loaded) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!loaded) {
                    _config.value = loadConfigSync()
                    _trainerChat.value = loadChatSync()
                    loaded = true
                }
            }
        }
    }

    private fun ensureLoadedLocked() {
        if (!loaded) {
            _config.value = loadConfigSync()
            _trainerChat.value = loadChatSync()
            loaded = true
        }
    }

    private fun loadConfigSync(): BackroomConfig = runCatching {
        if (configFile.exists()) decodeBackroomConfig(configFile.readText(Charsets.UTF_8)) else BackroomConfig()
    }.getOrDefault(BackroomConfig())

    private fun loadChatSync(): List<BackroomChatEntry> = runCatching {
        if (chatFile.exists()) decodeBackroomChat(chatFile.readText(Charsets.UTF_8)) else emptyList()
    }.getOrDefault(emptyList())

    suspend fun updateConfig(transform: (BackroomConfig) -> BackroomConfig): BackroomConfig =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
                val updated = transform(_config.value)
                dir.mkdirs()
                configFile.writeText(encodeBackroomConfig(updated), Charsets.UTF_8)
                _config.value = updated
                updated
            }
        }

    suspend fun addSkill(
        title: String,
        target: AiSkillTarget,
        instruction: String,
        systemKey: String? = null,
    ): AiLearnedSkill? {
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
                systemKey = systemKey,
            )
            created = skill
            cfg.copy(skills = cfg.skills + skill)
        }
        return created
    }

    suspend fun updateSkill(
        id: Long,
        title: String,
        target: AiSkillTarget,
        instruction: String,
    ): AiLearnedSkill? {
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isEmpty()) return null
        val cleanTitle = title.trim().ifBlank { cleanInstruction.take(42) }
        var edited: AiLearnedSkill? = null
        updateConfig { cfg ->
            cfg.copy(
                skills = cfg.skills.map { existing ->
                    if (existing.id == id) {
                        existing.copy(
                            title = cleanTitle,
                            target = target,
                            instruction = cleanInstruction,
                        ).also { edited = it }
                    } else {
                        existing
                    }
                },
            )
        }
        return edited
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

    suspend fun upsertPersona(persona: PlantPersona): PlantPersona? {
        val cleanLabel = sanitizePersonaLabel(persona.label, fallback = "")
        val cleanStyle = persona.promptStyle.trim()
        if (cleanLabel.isEmpty() || cleanStyle.isEmpty()) return null
        val key = persona.key.trim().ifBlank {
            slugifyKey(cleanLabel).ifBlank { "persona_${System.currentTimeMillis() % 100000}" }
        }
        val normalized = persona.copy(
            key = key,
            label = cleanLabel,
            promptStyle = cleanStyle.take(700),
            speechTraits = persona.speechTraits.trim().take(360),
            exampleLines = persona.exampleLines.map { it.trim() }.filter { it.isNotEmpty() }.take(8),
            sourceHint = persona.sourceHint?.trim()?.take(80)?.ifBlank { null },
        )
        updateConfig { cfg ->
            val exists = cfg.personas.any { it.key.equals(key, ignoreCase = true) }
            val next = if (exists) {
                cfg.personas.map { if (it.key.equals(key, ignoreCase = true)) normalized else it }
            } else {
                listOf(normalized) + cfg.personas
            }
            cfg.copy(personas = next)
        }
        return normalized
    }

    suspend fun deletePersona(key: String): Boolean {
        var deleted = false
        updateConfig { cfg ->
            val next = cfg.personas.filterNot { it.key.equals(key, ignoreCase = true) }
            if (next.isEmpty() || next.size == cfg.personas.size) {
                cfg
            } else {
                deleted = true
                cfg.copy(personas = next)
            }
        }
        return deleted
    }

    suspend fun resetDefaultPersonas() {
        updateConfig { cfg ->
            val customOnly = cfg.personas.filter { it.isCustom }
            val defaultKeys = PLANT_PERSONAS.map { it.key }.toSet()
            val preservedCustom = customOnly.filter { it.key !in defaultKeys }
            cfg.copy(personas = preservedCustom + PLANT_PERSONAS)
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
    val skillsArray = JSONArray()
    config.skills.forEach { s ->
        skillsArray.put(
            JSONObject()
                .put("id", s.id)
                .put("title", s.title)
                .put("target", s.target.wire)
                .put("instruction", s.instruction)
                .put("enabled", s.enabled)
                .put("system_key", s.systemKey ?: JSONObject.NULL),
        )
    }

    val personasArray = JSONArray()
    config.personas.forEach { p ->
        val examplesArr = JSONArray()
        p.exampleLines.forEach { examplesArr.put(it) }
        personasArray.put(
            JSONObject()
                .put("key", p.key)
                .put("label", p.label)
                .put("prompt_style", p.promptStyle)
                .put("speech_traits", p.speechTraits)
                .put("example_lines", examplesArr)
                .put("source_hint", p.sourceHint ?: JSONObject.NULL)
                .put("is_custom", p.isCustom),
        )
    }

    return JSONObject()
        .put("unified_rules_v2", true)
        .put("skills", skillsArray)
        .put("personas", personasArray)
        .put("hide_api_key_in_user_settings", config.hideApiKeyInUserSettings)
        .put("show_hausmeister_button", config.showHausmeisterButton)
        .put("show_doc_tab", config.showDocTab)
        .put("admin_credential_hash", config.adminCredentialHash)
        .toString()
}

fun decodeBackroomConfig(json: String?): BackroomConfig {
    if (json.isNullOrBlank()) return BackroomConfig()
    return runCatching {
        val root = JSONObject(json)
        val isUnified = root.optBoolean("unified_rules_v2", false)
        val skillsArray = root.optJSONArray("skills")
        val rawSkills = buildList {
            if (skillsArray != null) {
                for (i in 0 until skillsArray.length()) {
                    val obj = skillsArray.optJSONObject(i) ?: continue
                    val instruction = obj.optString("instruction").trim()
                    if (instruction.isEmpty()) continue
                    val title = obj.optString("title").trim().ifBlank { instruction.take(42) }
                    val sysKey = if (obj.isNull("system_key")) null else obj.optString("system_key").trim().ifBlank { null }
                    add(
                        AiLearnedSkill(
                            id = obj.optLong("id", (i + 1).toLong()),
                            title = title,
                            target = AiSkillTarget.fromWire(obj.optString("target")),
                            instruction = instruction,
                            enabled = obj.optBoolean("enabled", true),
                            systemKey = sysKey,
                        ),
                    )
                }
            }
        }

        // Earlier builds only allowed diagnosis/product recommendations in PlantDoc.
        // Plant chats now cover those capabilities too, so migrate existing rules to BOTH.
        val normalizedSkills = rawSkills.map { skill ->
            val plantSharedRule = skill.systemKey == AiRuleKeys.PRODUCT_RECOMMENDATIONS ||
                skill.systemKey == AiRuleKeys.PHOTO_DIAGNOSIS
            if (skill.target == AiSkillTarget.DOC && plantSharedRule) {
                skill.copy(target = AiSkillTarget.BOTH)
            } else {
                skill
            }
        }

        val finalSkills = if (isUnified) {
            normalizedSkills
        } else {
            // Migrate legacy v1.10.0 capabilities + skills into unified rules list.
            val capsObj = root.optJSONObject("capabilities")
            val defaults = defaultUnifiedRules().map { rule ->
                val enabled = when (rule.systemKey) {
                    AiRuleKeys.CREATE_REMINDERS ->
                        capsObj?.optBoolean("doc_create_reminders", true) != false ||
                            capsObj?.optBoolean("plant_create_reminders", true) != false
                    AiRuleKeys.PRODUCT_RECOMMENDATIONS -> capsObj?.optBoolean("doc_product_recommendations", true) ?: true
                    AiRuleKeys.PHOTO_DIAGNOSIS -> capsObj?.optBoolean("doc_photo_diagnosis", true) ?: true
                    AiRuleKeys.PROACTIVE_TIPS -> capsObj?.optBoolean("plant_proactive_tips", true) ?: true
                    AiRuleKeys.EXTENDED_BOTANY -> capsObj?.optBoolean("extended_botany_depth", false) ?: false
                    else -> rule.enabled
                }
                rule.copy(enabled = enabled)
            }
            var nextId = (defaults.maxOfOrNull { it.id } ?: 0L) + 1L
            val migratedCustom = normalizedSkills.map { it.copy(id = nextId++) }
            defaults + migratedCustom
        }

        val personasArray = root.optJSONArray("personas")
        val decodedPersonas = buildList {
            if (personasArray != null) {
                for (i in 0 until personasArray.length()) {
                    val obj = personasArray.optJSONObject(i) ?: continue
                    val key = obj.optString("key").trim()
                    val rawLabel = obj.optString("label").trim()
                    val label = sanitizePersonaLabel(rawLabel, fallback = "")
                    val style = obj.optString("prompt_style").trim()
                    if (key.isEmpty() || label.isEmpty() || style.isEmpty()) continue
                    val exArr = obj.optJSONArray("example_lines")
                    val examples = buildList {
                        if (exArr != null) {
                            for (j in 0 until exArr.length()) {
                                val line = exArr.optString(j).trim()
                                if (line.isNotEmpty()) add(line)
                            }
                        }
                    }
                    val sourceHint = if (obj.isNull("source_hint")) null else obj.optString("source_hint").trim().ifBlank { null }
                    add(
                        PlantPersona(
                            key = key,
                            label = label,
                            promptStyle = style,
                            speechTraits = obj.optString("speech_traits").trim(),
                            exampleLines = examples,
                            sourceHint = sourceHint,
                            isCustom = obj.optBoolean("is_custom", false),
                        ),
                    )
                }
            }
        }

        BackroomConfig(
            skills = finalSkills,
            personas = decodedPersonas.ifEmpty { PLANT_PERSONAS },
            hideApiKeyInUserSettings = root.optBoolean("hide_api_key_in_user_settings", false),
            showHausmeisterButton = root.optBoolean("show_hausmeister_button", true),
            showDocTab = root.optBoolean("show_doc_tab", true),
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

/** Builds prompt instructions for Gemini reflecting the unified active rules & capabilities. */
fun buildBackroomPromptAddendum(
    config: BackroomConfig,
    forPlantChat: Boolean,
): String = buildString {
    val applicable = config.skills.filter { skill ->
        when (skill.target) {
            AiSkillTarget.BOTH -> true
            AiSkillTarget.DOC -> !forPlantChat
            AiSkillTarget.PLANTS -> forPlantChat
        }
    }
    val activeRules = applicable.filter { it.enabled }
    val disabledRules = applicable.filter { !it.enabled }

    val directives = mutableListOf<String>()
    if (!config.isCapabilityEnabled(AiRuleKeys.CREATE_REMINDERS, forPlantChat)) {
        directives += "FÄHIGKEIT DEAKTIVIERT: Erstelle KEINE Einträge in \"reminders\" (immer []). Wenn der Nutzer darum bittet, erkläre freundlich dass du dafür aktuell nicht freigeschaltet bist und setze \"out_of_scope\": true."
    }
    if (!config.isCapabilityEnabled(AiRuleKeys.CREATE_PLANTS, forPlantChat)) {
        directives += "FÄHIGKEIT DEAKTIVIERT: Erstelle KEINE Einträge in \"create_plants\" (immer []). Wenn der Nutzer darum bittet, erkläre freundlich dass du dafür aktuell nicht freigeschaltet bist und setze \"out_of_scope\": true."
    }
    if (!config.isCapabilityEnabled(AiRuleKeys.PRODUCT_RECOMMENDATIONS, forPlantChat)) {
        directives += "FÄHIGKEIT DEAKTIVIERT: Setze \"product_category\" immer auf null (keine Produktempfehlungen)."
    }
    if (!config.isCapabilityEnabled(AiRuleKeys.PHOTO_DIAGNOSIS, forPlantChat)) {
        directives += "FÄHIGKEIT DEAKTIVIERT: Setze \"health_card\" immer auf null."
    }
    activeRules.forEach { rule ->
        directives += "[Aktive Regel – ${rule.title}]: ${rule.instruction}"
    }
    disabledRules.filter { it.systemKey == null }.forEach { rule ->
        directives += "[Inaktive Regel – NICHT anwenden]: ${rule.title}"
    }

    if (directives.isNotEmpty()) {
        appendLine()
        appendLine("Aktive Regeln & Fähigkeiten (verbindlich einhalten):")
        directives.forEach { appendLine("- $it") }
    }
}
