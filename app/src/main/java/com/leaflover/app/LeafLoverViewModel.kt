package com.leaflover.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leaflover.app.data.AiLearnedSkill
import com.leaflover.app.data.AiRuleKeys
import com.leaflover.app.data.AiSkillTarget
import com.leaflover.app.data.AppSettings
import com.leaflover.app.data.BackroomAuth
import com.leaflover.app.data.BackroomChatEntry
import com.leaflover.app.data.BackroomConfig
import com.leaflover.app.data.BackroomStore
import com.leaflover.app.data.GeminiApiClient
import com.leaflover.app.data.GeminiHealth
import com.leaflover.app.data.HausmeisterEntry
import com.leaflover.app.data.HausmeisterStore
import com.leaflover.app.data.LeafLoverRepository
import com.leaflover.app.data.LiveShopScraper
import com.leaflover.app.data.MarketAiSearchResult
import com.leaflover.app.data.MessageEntity
import com.leaflover.app.data.NameTakenException
import com.leaflover.app.data.NewPlantDraft
import com.leaflover.app.data.PhotoPlantRecognition
import com.leaflover.app.data.PlantEdit
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ProductStore
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.SettingsStore
import com.leaflover.app.data.TroubleCategory
import com.leaflover.app.data.TroubleEntry
import com.leaflover.app.data.TroublesStore
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.data.docMessages
import com.leaflover.app.data.plantChatMessages
import com.leaflover.app.data.plantPhotoDir
import com.leaflover.app.data.recommendedProductsForCategory
import com.leaflover.app.data.slugifyKey
import com.leaflover.app.data.toEntity
import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.CareSuggestion
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.GARDEN_SHOPS
import com.leaflover.app.domain.GardenShop
import com.leaflover.app.domain.HiddenPriority
import com.leaflover.app.domain.LineageCodec
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageScopes
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.PlantCareContext
import com.leaflover.app.domain.PlantDocReply
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.PlantTemplate
import com.leaflover.app.domain.PlantTemplateCatalog
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.PromptGatekeeper
import com.leaflover.app.domain.ScriptDistiller
import com.leaflover.app.domain.ShopCategory
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.ToxicityKnowledge
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.domain.localFleetDocFallback
import com.leaflover.app.domain.resolveGenusReferenceReply
import com.leaflover.app.domain.userAskedForProduct
import com.leaflover.app.domain.geminiPlantDocReplyFor
import com.leaflover.app.domain.hiddenPriorityFor
import com.leaflover.app.domain.isHealthRelevant
import com.leaflover.app.domain.parseSeasonalReminder
import com.leaflover.app.domain.plantChatReplyFor
import com.leaflover.app.domain.plantDocReplyFor
import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.domain.plannerEvents
import com.leaflover.app.notifications.ReminderNotifications
import com.leaflover.app.ui.components.LocalBitmapCache
import com.leaflover.app.ui.components.ProductImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

data class ApiConnectionState(
    val checking: Boolean = false,
    val connected: Boolean = false,
    val model: String? = null,
    val message: String = "Noch nicht geprüft",
)

data class ScraperUiState(
    val running: Boolean = false,
    val status: String = "Bereit",
    val lastLogs: List<String> = emptyList(),
)

data class PendingPlantChatRetry(
    val plantId: Long,
    val plantName: String,
    val text: String,
    val photoPath: String?,
    val error: String,
    val missingKey: Boolean = false,
)

data class LeafLoverUiState(
    val plants: List<PlantEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val vacations: List<VacationEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
)

class LeafLoverViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LeafLoverRepository(application)
    private val settingsStore = SettingsStore(application)
    private val geminiClient = GeminiApiClient()
    private val productStore = ProductStore(application)
    private val hausmeisterStore = HausmeisterStore(application)
    private val troublesStore = TroublesStore(application)
    private val backroomStore = BackroomStore(application)
    private val liveShopScraper = LiveShopScraper()

    private val _products = MutableStateFlow<List<ShopProduct>>(emptyList())
    val products: StateFlow<List<ShopProduct>> = _products.asStateFlow()

    private val _suppliers = MutableStateFlow<List<GardenShop>>(GARDEN_SHOPS)
    val suppliers: StateFlow<List<GardenShop>> = _suppliers.asStateFlow()

    private val _categories = MutableStateFlow<List<ShopCategory>>(ProductStore.defaultShopCategories())
    val categories: StateFlow<List<ShopCategory>> = _categories.asStateFlow()

    val hausmeisterEntries: StateFlow<List<HausmeisterEntry>> = hausmeisterStore.entries
    val troublesEntries: StateFlow<List<TroubleEntry>> = troublesStore.entries
    val backroomConfig: StateFlow<BackroomConfig> = backroomStore.config
    val backroomTrainerChat: StateFlow<List<BackroomChatEntry>> = backroomStore.trainerChat
    val plantTemplates: StateFlow<List<PlantTemplate>> = PlantTemplateCatalog.templates

    private val _scraperState = MutableStateFlow(ScraperUiState())
    val scraperState: StateFlow<ScraperUiState> = _scraperState.asStateFlow()

    private val _trainerBusy = MutableStateFlow(false)
    val trainerBusy: StateFlow<Boolean> = _trainerBusy.asStateFlow()

    private val _personaTrainingBusy = MutableStateFlow(false)
    val personaTrainingBusy: StateFlow<Boolean> = _personaTrainingBusy.asStateFlow()

    private val _docThinking = MutableStateFlow(false)
    val docThinking: StateFlow<Boolean> = _docThinking.asStateFlow()

    private val _plantChatThinkingId = MutableStateFlow<Long?>(null)
    val plantChatThinkingId: StateFlow<Long?> = _plantChatThinkingId.asStateFlow()

    private val _pendingPlantRetry = MutableStateFlow<PendingPlantChatRetry?>(null)
    val pendingPlantRetry: StateFlow<PendingPlantChatRetry?> = _pendingPlantRetry.asStateFlow()

    private val _pendingPhotoPath = MutableStateFlow<String?>(null)
    val pendingPhotoPath: StateFlow<String?> = _pendingPhotoPath.asStateFlow()

    private val _apiConnection = MutableStateFlow(initialConnectionState(settingsStore.settings.value))
    val apiConnection: StateFlow<ApiConnectionState> = _apiConnection.asStateFlow()
    private var apiCheckJob: Job? = null
    private var prewarmJob: Job? = null

    private val eventChannel = Channel<String>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    /**
     * Kept separate from [uiState] so incoming/outgoing chat messages NEVER trigger
     * recomposition of Family, Planer, Market, or planner event recalculation.
     */
    val messages: StateFlow<List<MessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<LeafLoverUiState> = combine(
        repository.plants,
        repository.reminders,
        repository.vacations,
        settingsStore.settings,
    ) { plants, reminders, vacations, settings ->
        LeafLoverUiState(
            plants = plants,
            reminders = reminders,
            vacations = vacations,
            settings = settings,
            todayEpochDay = LocalDate.now().toEpochDay(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LeafLoverUiState())

    init {
        // 1. Preload all file-backed stores & 200-plant template catalog in parallel off the UI thread.
        viewModelScope.launch(Dispatchers.IO) {
            val backroomJob = async { runCatching { backroomStore.preload() } }
            val hausmeisterJob = async { runCatching { hausmeisterStore.preload() } }
            val troublesJob = async { runCatching { troublesStore.preload() } }
            val templatesJob = async { runCatching { PlantTemplateCatalog.preload(getApplication()) } }
            val woodJob = async {
                runCatching {
                    val preset = com.leaflover.app.ui.components.WoodBackboardId.fromKey(
                        settingsStore.settings.value.woodBackboardKey,
                    )
                    com.leaflover.app.ui.components.WoodTextureCache.preloadHero(preset)
                }
            }
            backroomJob.await()
            hausmeisterJob.await()
            troublesJob.await()
            templatesJob.await()
            woodJob.await()
        }

        // 2. Seed DB, schedule reminders once, and only ping Gemini if the 6h verification TTL expired.
        viewModelScope.launch {
            runCatching { repository.ensureSeedData() }
                .onFailure { postEvent("Daten konnten nicht geladen werden.") }
            runCatching { repository.deleteUnusedPhotos() }
            runCatching { ReminderNotifications.scheduleNext(getApplication()) }
            val currentSettings = settingsStore.settings.value
            if (currentSettings.aiEnabled && currentSettings.hasGeminiKey) {
                if (settingsStore.needsGeminiStartupCheck()) {
                    checkGeminiConnection(silent = true)
                } else {
                    _apiConnection.value = ApiConnectionState(
                        checking = false,
                        connected = true,
                        model = currentSettings.geminiModel,
                        message = "Verbunden · ${currentSettings.geminiModel}",
                    )
                }
            }
        }

        // 3. Load Market catalog off UI thread and gently pre-warm initial category thumbnails.
        viewModelScope.launch(Dispatchers.IO) {
            val loadedProducts = runCatching { productStore.load() }.getOrDefault(emptyList())
            val loadedSuppliers = runCatching { productStore.loadSuppliers() }.getOrDefault(GARDEN_SHOPS)
            val loadedCategories = runCatching { productStore.loadCategories() }
                .getOrDefault(ProductStore.defaultShopCategories())
            _products.value = loadedProducts
            _suppliers.value = loadedSuppliers
            _categories.value = loadedCategories

            val initialCategory = loadedCategories.firstOrNull()?.key
            val initialThumbUrls = loadedProducts
                .asSequence()
                .filter { initialCategory == null || it.category == initialCategory }
                .mapNotNull { it.imageUrl }
                .take(10)
                .toList()
            if (initialThumbUrls.isNotEmpty()) {
                ProductImageCache.preload(getApplication(), initialThumbUrls, limit = 10)
            }
        }

        // 4. Preload local user plant photos into LocalBitmapCache whenever the plant list changes
        // so Family, Planer & PlantDetail render user photos on frame 0 with 0ms UI-thread decoding.
        viewModelScope.launch(Dispatchers.IO) {
            repository.plants
                .map { list ->
                    list.flatMap { p ->
                        listOfNotNull(
                            p.imageRes.takeIf { it.startsWith("/") }?.let { it to 240 },
                            p.heroImageRes.takeIf { it.startsWith("/") }?.let { it to 960 },
                        )
                    }
                }
                .distinctUntilChanged()
                .collect { targets ->
                    LocalBitmapCache.preload(targets)
                }
        }
    }

    private fun initialConnectionState(settings: AppSettings): ApiConnectionState = when {
        !settings.aiEnabled -> ApiConnectionState(connected = false, message = "KI deaktiviert – lokale Antworten aktiv")
        !settings.hasGeminiKey -> ApiConnectionState(connected = false, message = "Kein API-Key – lokale Antworten aktiv")
        else -> ApiConnectionState(connected = false, model = settings.geminiModel, message = "Noch nicht geprüft")
    }

    fun postEvent(message: String) {
        eventChannel.trySend(message)
    }

    /**
     * Pre-warms Gemini DNS/TLS + live available models list AND ensures Backroom personas/rules
     * are loaded as soon as the user opens a Plant Chat or switches to the Doc tab.
     */
    fun preloadChatAi() {
        val current = prewarmJob
        if (current?.isActive == true) return
        prewarmJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching { backroomStore.preload() }
            val settings = settingsStore.settings.value
            if (!settings.aiEnabled || !settings.hasGeminiKey) return@launch
            val health = runCatching {
                geminiClient.prewarm(settings.geminiApiKey, settings.geminiModel)
            }.getOrNull()
            if (health?.ok == true && !health.model.isNullOrBlank()) {
                settingsStore.markGeminiVerified(health.model)
                _apiConnection.value = ApiConnectionState(
                    checking = false,
                    connected = true,
                    model = health.model,
                    message = "Verbunden · ${health.model}",
                )
            }
        }
    }

    fun retryFailedPlantMessage() {
        val pending = _pendingPlantRetry.value ?: return
        _pendingPlantRetry.value = null
        sendMessage(
            rawText = pending.text,
            plantId = pending.plantId,
            skipInsertingUserMessage = true,
            overridePhotoPath = pending.photoPath,
        )
    }

    fun dismissPendingPlantRetry() {
        _pendingPlantRetry.value = null
    }

    /** Sends to PlantDoc, or to the plant itself if [plantId] is given. */
    fun sendMessage(
        rawText: String,
        plantId: Long? = null,
        skipInsertingUserMessage: Boolean = false,
        overridePhotoPath: String? = null,
    ) {
        val text = rawText.trim()
        val photoPath = overridePhotoPath ?: _pendingPhotoPath.value
        if (text.isEmpty() && photoPath == null) return

        val snapshot = uiState.value
        val plant = plantId?.let { id -> snapshot.plants.firstOrNull { it.id == id } }
        val isPlantChat = plant != null
        val allMessages = messages.value
        val priorHistory = if (plant != null) {
            plantChatMessages(allMessages, plant)
        } else {
            docMessages(allMessages)
        }

        if (isPlantChat && _pendingPlantRetry.value?.plantId == plant?.id) {
            _pendingPlantRetry.value = null
        }

        viewModelScope.launch {
            if (isPlantChat) _plantChatThinkingId.value = plant?.id else _docThinking.value = true
            try {
                val hasPhoto = photoPath != null
                val effectiveText = text.ifBlank { "Was hat meine Pflanze? 🔍" }
                val healthRelevant = hasPhoto || isHealthRelevant(effectiveText)
                val scope = plant?.let { MessageScopes.plant(it.id) } ?: MessageScopes.user()
                val chatMode = if (isPlantChat) ChatMode.CHAT else ChatMode.PLANTDOC
                val sourceLabel = if (isPlantChat) "Pflanzen-Chat: ${plant?.nickname}" else "Doc"

                if (!skipInsertingUserMessage) {
                    val userMessage = MessageEntity(
                        scopeType = scope.type.wire,
                        scopeKey = scope.key,
                        sender = MessageSender.USER,
                        text = effectiveText,
                        createdAtEpochMs = System.currentTimeMillis(),
                        healthRelevant = healthRelevant,
                        chatMode = chatMode.wire,
                        priority = hiddenPriorityFor(effectiveText, healthRelevant),
                        kind = if (hasPhoto) MessageKind.PHOTO_QUESTION else MessageKind.TEXT,
                        photoKey = photoPath,
                    )
                    repository.insertMessage(userMessage)
                    _pendingPhotoPath.value = null
                }

                // Ensure Backroom personas/rules AND any in-flight chat-open Gemini prewarm finished first!
                runCatching { backroomStore.preload() }
                prewarmJob?.let { job ->
                    if (job.isActive) {
                        withTimeoutOrNull(2_500L) { job.join() }
                    }
                }
                val settings = settingsStore.settings.value
                val brConfig = backroomStore.config.value

                // 1. Prompt Injection Gatekeeper (runs locally before Gemini)
                val gateDecision = PromptGatekeeper.inspectUserInput(effectiveText, isPlantChat, plant?.nickname)
                if (gateDecision.blocked) {
                    val replyText = gateDecision.safeReply.orEmpty()
                    troublesStore.log(
                        source = sourceLabel,
                        category = gateDecision.category ?: TroubleCategory.PROMPT_INJECTION,
                        userMessage = effectiveText,
                        assistantReply = replyText,
                        reason = gateDecision.reason ?: "Prompt-Injection blockiert",
                    )
                    val blockedReply = PlantDocReply(
                        sender = if (isPlantChat) MessageSender.PLANT else MessageSender.PLANTDOC,
                        kind = MessageKind.TEXT,
                        text = replyText,
                        healthRelevant = false,
                        priority = HiddenPriority.NORMAL,
                    )
                    repository.insertMessage(blockedReply.toEntity(scope, System.currentTimeMillis(), chatMode.wire))
                    return@launch
                }

                // 2. Deterministic LeafLover Stammbaum import (works online & offline)
                val parsedLineage = LineageCodec.parseShareText(effectiveText)
                if (parsedLineage != null) {
                    val updatedName = repository.applyLineageShare(plant?.id, parsedLineage)
                    val replyText = if (updatedName != null) {
                        if (isPlantChat) {
                            "Oh wie schön! 🌱 Ich habe den Stammbaum von ${parsedLineage.nickname} gelesen und meinen Stammbaum direkt ergänzt!"
                        } else {
                            "Stammbaum eingelesen und direkt bei $updatedName erweitert! 🌿"
                        }
                    } else {
                        "Ich habe den Stammbaum von ${parsedLineage.nickname} erkannt, konnte ihn aber noch keiner Pflanze zuordnen. Öffne am besten den Chat der passenden Pflanze und füge ihn dort ein."
                    }
                    if (updatedName != null) eventChannel.trySend("Stammbaum bei $updatedName aktualisiert. 🌿")
                    val lineageReply = PlantDocReply(
                        sender = if (isPlantChat) MessageSender.PLANT else MessageSender.PLANTDOC,
                        kind = MessageKind.TEXT,
                        text = replyText,
                        healthRelevant = false,
                        priority = HiddenPriority.NORMAL,
                    )
                    repository.insertMessage(lineageReply.toEntity(scope, System.currentTimeMillis(), chatMode.wire))
                    return@launch
                }

                // 3. Local natural-language watering days preference detection (also backed by Gemini below)
                val localWateringDays = WateringSchedule.parseWateringDaysIntent(effectiveText)

                val allPlants = repository.allPlants()
                val currentEvents = plannerEvents(allPlants, snapshot.reminders, snapshot.vacations)
                val todayEpochDay = repository.todayEpochDay()
                val currentWateringDays = settings.preferredWateringDays

                val genusReply = if (!isPlantChat && photoPath == null) {
                    resolveGenusReferenceReply(
                        input = effectiveText,
                        plants = allPlants,
                        recentContext = priorHistory.map { it.text },
                    )
                } else {
                    null
                }

                val geminiResult = if (genusReply != null) {
                    null
                } else if (settings.aiEnabled && settings.hasGeminiKey) {
                    if (plant != null) {
                        geminiClient.askPlantChat(
                            apiKey = settings.geminiApiKey,
                            model = settings.geminiModel,
                            plant = plant,
                            allPlants = allPlants,
                            userText = effectiveText,
                            photoPath = photoPath,
                            events = currentEvents,
                            history = priorHistory,
                            todayEpochDay = todayEpochDay,
                            backroomConfig = brConfig,
                            preferredWateringDays = currentWateringDays,
                        )
                    } else {
                        geminiClient.askPlantDoc(
                            apiKey = settings.geminiApiKey,
                            model = settings.geminiModel,
                            userText = effectiveText,
                            photoPath = photoPath,
                            plants = allPlants,
                            events = currentEvents,
                            history = priorHistory,
                            todayEpochDay = todayEpochDay,
                            backroomConfig = brConfig,
                            preferredWateringDays = currentWateringDays,
                        )
                    }
                } else {
                    null
                }

                if (geminiResult?.usedModel != null) {
                    settingsStore.markGeminiVerified(geminiResult.usedModel)
                    _apiConnection.value = ApiConnectionState(
                        checking = false,
                        connected = true,
                        model = geminiResult.usedModel,
                        message = "Verbunden · ${geminiResult.usedModel}",
                    )
                } else if (geminiResult?.error != null) {
                    _apiConnection.value = ApiConnectionState(
                        checking = false,
                        connected = false,
                        model = settings.geminiModel,
                        message = geminiResult.error,
                    )
                    troublesStore.log(
                        source = sourceLabel,
                        category = TroubleCategory.AI_ERROR,
                        userMessage = effectiveText,
                        assistantReply = if (isPlantChat) "(Keine generische Antwort – Retry angeboten)" else "(Fallback auf lokale Antwort)",
                        reason = geminiResult.error,
                    )
                    if (!isPlantChat) {
                        eventChannel.trySend("${geminiResult.error} (lokale Antwort aktiv)")
                    }
                }

                // 4. Apply preferred watering days if detected via Gemini or local intent
                val newWateringDays = geminiResult?.preferredWateringDays ?: localWateringDays
                if (newWateringDays != null) {
                    settingsStore.setPreferredWateringDays(newWateringDays)
                    repository.reblockSchedule(newWateringDays)
                    rescheduleReminders()
                    val summary = WateringSchedule.formatDaysSummary(newWateringDays)
                    eventChannel.trySend("Gießtage aktualisiert: $summary 📅")
                }
                val activeWateringDays = newWateringDays ?: currentWateringDays

                // 5. Execute plant & Ableger creations (fixes Bob's Ableger & Family/Lineage sync!)
                val canCreatePlants = brConfig.isCapabilityEnabled(AiRuleKeys.CREATE_PLANTS, isPlantChat)
                val requestedPlants = geminiResult?.createdPlants.orEmpty()
                val createdNames = mutableListOf<String>()
                if (requestedPlants.isNotEmpty() && canCreatePlants) {
                    val refreshedPlants = repository.allPlants()
                    requestedPlants.forEach { req ->
                        val parentEntity = req.parentName?.let { pName ->
                            refreshedPlants.firstOrNull { it.nickname.equals(pName, ignoreCase = true) }
                        } ?: if (isPlantChat) plant else null

                        val species = req.scientificName.ifBlank { parentEntity?.scientificName.orEmpty() }
                            .ifBlank { "Zimmerpflanze" }
                        val room = req.room?.ifBlank { null } ?: parentEntity?.room ?: "Wohnzimmer"
                        val imageKey = if (parentEntity != null && !parentEntity.imageRes.startsWith("/")) {
                            parentEntity.imageRes
                        } else {
                            plantImageFor(species)
                        }
                        val toxicGuess = req.toxicToPets
                            ?: parentEntity?.toxicToPets
                            ?: (ToxicityKnowledge.estimateToxicity(species)?.value == "true")

                        runCatching {
                            repository.addPlant(
                                draft = NewPlantDraft(
                                    nickname = req.nickname,
                                    scientificName = species,
                                    germanName = req.germanName ?: parentEntity?.germanName,
                                    room = room,
                                    waterAmountMl = req.waterAmountMl ?: maxOf(50, (parentEntity?.waterAmountMl ?: 100) / 2),
                                    waterIntervalDays = req.waterIntervalDays ?: parentEntity?.waterIntervalDays ?: 7,
                                    potType = req.potType ?: "Anzuchttopf",
                                    toxicToPets = toxicGuess,
                                    imageRes = imageKey,
                                    heroImageRes = imageKey,
                                    light = req.light ?: parentEntity?.light ?: "Indirektes Licht",
                                    substrate = req.substrate ?: parentEntity?.substrate ?: "Aroid-Mix",
                                    fertilizeDays = req.fertilizeDays ?: parentEntity?.fertilizeDays ?: 14,
                                    parentName = parentEntity?.nickname ?: req.parentName,
                                    parentYear = req.parentYear ?: parentEntity?.ownYear,
                                    ownYear = req.ownYear,
                                ),
                                preferredWateringDays = activeWateringDays,
                                autoDisambiguateName = true,
                            )
                            createdNames += req.nickname
                        }
                    }
                    if (createdNames.isNotEmpty()) {
                        rescheduleReminders()
                        eventChannel.trySend(
                            if (createdNames.size == 1) {
                                "${createdNames.first()} wurde in deiner Family angelegt! 🌱"
                            } else {
                                "${createdNames.size} Pflanzen angelegt: ${createdNames.joinToString(", ")} 🌱"
                            },
                        )
                    }
                } else if (requestedPlants.isNotEmpty() && !canCreatePlants) {
                    troublesStore.log(
                        source = sourceLabel,
                        category = TroubleCategory.RULE_EXCEEDED,
                        userMessage = effectiveText,
                        assistantReply = geminiResult?.text.orEmpty(),
                        reason = "Regel 'Pflanzen & Ableger anlegen' ist deaktiviert.",
                    )
                }

                // 6. Execute lineage updates
                val lineageUpdates = geminiResult?.lineageUpdates.orEmpty()
                if (lineageUpdates.isNotEmpty() && canCreatePlants) {
                    val latestPlants = repository.allPlants()
                    lineageUpdates.forEach { upd ->
                        val target = latestPlants.firstOrNull { it.nickname.equals(upd.plantName, ignoreCase = true) }
                            ?: plant
                        if (target != null) {
                            repository.updatePlantLineage(
                                plantId = target.id,
                                parentName = upd.parentName,
                                parentYear = upd.parentYear,
                                childName = upd.childName,
                                childYear = upd.childYear,
                            )
                        }
                    }
                }

                // 7. Execute reminders (cuttings block with watering days; treatments stay exact!)
                val canCreateReminders = brConfig.isCapabilityEnabled(AiRuleKeys.CREATE_REMINDERS, isPlantChat)
                val geminiReminders = if (canCreateReminders) geminiResult?.reminders.orEmpty() else emptyList()
                val localSeasonal = if (isPlantChat && canCreateReminders && geminiReminders.isEmpty()) {
                    parseSeasonalReminder(effectiveText)
                } else {
                    null
                }

                var remindersChanged = false
                if (geminiReminders.isNotEmpty()) {
                    val latestPlants = repository.allPlants()
                    geminiReminders.forEach { rem ->
                        val targetPlant = latestPlants.firstOrNull {
                            rem.plantName.isNotBlank() && it.nickname.equals(rem.plantName, ignoreCase = true)
                        } ?: plant ?: latestPlants.firstOrNull()
                        if (targetPlant != null) {
                            repository.addCustomReminder(
                                plantId = targetPlant.id,
                                kind = rem.kind.ifBlank { ReminderKind.SEASONAL },
                                dueAtEpochMs = rem.dueAtEpochMs,
                                note = rem.note,
                                preferredWateringDays = activeWateringDays,
                            )
                            remindersChanged = true
                            eventChannel.trySend("„${rem.note}“ für ${targetPlant.nickname} im Planer gespeichert. 📅")
                        }
                    }
                } else if (plant != null && localSeasonal != null) {
                    repository.addCustomReminder(
                        plantId = plant.id,
                        kind = ReminderKind.SEASONAL,
                        dueAtEpochMs = localSeasonal.dueAtEpochMs,
                        note = localSeasonal.note,
                        preferredWateringDays = activeWateringDays,
                    )
                    remindersChanged = true
                    eventChannel.trySend("„${localSeasonal.note}“ im Planer gespeichert. 📅")
                }
                if (remindersChanged) rescheduleReminders()

                // 8. Build final reply & log Troubles on out-of-scope / confusion
                val remoteText = geminiResult?.text?.takeIf { it.isNotBlank() }
                val outOfScope = geminiResult?.outOfScope == true
                val canPhotoDiag = brConfig.isCapabilityEnabled(AiRuleKeys.PHOTO_DIAGNOSIS, isPlantChat)
                val canRecommend = brConfig.isCapabilityEnabled(AiRuleKeys.PRODUCT_RECOMMENDATIONS, isPlantChat)
                val productWanted = userAskedForProduct(effectiveText)
                val allowedHealthCard = if (!outOfScope && canPhotoDiag) geminiResult?.healthCard else null
                val allowedProductCat = if (!outOfScope && canRecommend && productWanted) geminiResult?.productCategory else null
                val replySender = if (isPlantChat) MessageSender.PLANT else MessageSender.PLANTDOC

                val reply = when {
                    genusReply != null -> genusReply
                    remoteText != null && outOfScope -> PlantDocReply(
                        sender = replySender,
                        kind = MessageKind.TEXT,
                        text = remoteText,
                        healthRelevant = false,
                        priority = HiddenPriority.NORMAL,
                    )
                    remoteText != null -> geminiPlantDocReplyFor(
                        input = effectiveText,
                        replyText = remoteText,
                        diagnosisTitle = allowedHealthCard?.title,
                        diagnosisBody = allowedHealthCard?.body,
                        treatmentTip = allowedHealthCard?.tip,
                        productCategory = allowedProductCat,
                        hasPhoto = hasPhoto,
                        sender = replySender,
                        allowHealthCard = canPhotoDiag,
                    )
                    newWateringDays != null -> {
                        val label = WateringSchedule.formatDaysSummary(newWateringDays)
                        PlantDocReply(
                            sender = if (isPlantChat) MessageSender.PLANT else MessageSender.PLANTDOC,
                            kind = MessageKind.TEXT,
                            text = if (isPlantChat) {
                                "Notiert! 💧 Deine Gießtage sind jetzt: $label. Meine Gießtermine richten sich ab sofort danach!"
                            } else {
                                "Alles klar! Deine Gießtage wurden auf $label gestellt und alle Gieß- & Ableger-Intervalle entsprechend geblockt. 🌿"
                            },
                            healthRelevant = false,
                            priority = HiddenPriority.NORMAL,
                        )
                    }
                    PromptGatekeeper.isClearlyOutOfScopeOffline(effectiveText) -> {
                        val refusal = if (isPlantChat) {
                            "Dafür bin ich als kleine Zimmerpflanze leider gar nicht zuständig! 🌿 Für solche Fragen bist du bei einer allgemeinen Suchmaschine oder Fachstelle besser aufgehoben."
                        } else {
                            "Dafür bin ich leider nicht zuständig – ich kümmere mich ausschließlich um Zimmerpflanzen, Pflege, Schädlinge und Termine. Für andere Themen schau am besten bei einer allgemeinen Suche oder passenden Fachstelle vorbei. 🌿"
                        }
                        troublesStore.log(
                            source = sourceLabel,
                            category = TroubleCategory.OUT_OF_SCOPE,
                            userMessage = effectiveText,
                            assistantReply = refusal,
                            reason = "Offline Out-of-Scope erkannt – kein Best-Guess.",
                        )
                        PlantDocReply(
                            sender = if (isPlantChat) MessageSender.PLANT else MessageSender.PLANTDOC,
                            kind = MessageKind.TEXT,
                            text = refusal,
                            healthRelevant = false,
                            priority = HiddenPriority.NORMAL,
                        )
                    }
                    plant != null -> {
                        // NEVER fall back to canned/generic scripted answers in Plant Chat!
                        // Offer a clean 1-tap retry instead so custom plant personas stay 100% authentic.
                        val missingKey = !settings.aiEnabled || !settings.hasGeminiKey
                        val errMsg = when {
                            !settings.aiEnabled -> "KI ist in den Einstellungen deaktiviert."
                            !settings.hasGeminiKey -> "Kein Gemini API-Key hinterlegt – bitte in den Einstellungen eintragen."
                            else -> geminiResult?.error ?: "Google Gemini war gerade nicht erreichbar."
                        }
                        _pendingPlantRetry.value = PendingPlantChatRetry(
                            plantId = plant.id,
                            plantName = plant.nickname,
                            text = effectiveText,
                            photoPath = photoPath,
                            error = errMsg,
                            missingKey = missingKey,
                        )
                        eventChannel.trySend(
                            if (missingKey) errMsg else "${plant.nickname} wartet auf Gemini – bitte kurz erneut senden.",
                        )
                        return@launch
                    }
                    else -> {
                        delay(180)
                        val localReply = localFleetDocFallback(effectiveText, allPlants)
                            ?: plantDocReplyFor(
                                input = effectiveText,
                                context = null,
                                hasPhoto = hasPhoto,
                            )
                        if (!productWanted) localReply.copy(productKey = null) else localReply
                    }
                }

                if (geminiResult != null && (geminiResult.outOfScope || geminiResult.confused)) {
                    troublesStore.log(
                        source = sourceLabel,
                        category = if (geminiResult.outOfScope) TroubleCategory.OUT_OF_SCOPE else TroubleCategory.AI_CONFUSION,
                        userMessage = effectiveText,
                        assistantReply = reply.text,
                        reason = geminiResult.troubleReason
                            ?: if (geminiResult.outOfScope) "Anfrage außerhalb Zuständigkeit/Regeln" else "KI unsicher/verwirrt",
                    )
                }

                val attachedProducts = if (!outOfScope && canRecommend && productWanted) {
                    val category = allowedProductCat ?: reply.productKey
                    recommendedProductsForCategory(
                        products = _products.value,
                        categoryKey = category,
                        preferredShopKey = settings.preferredShopKey,
                        limit = 2,
                        categories = _categories.value,
                        shops = _suppliers.value,
                    )
                } else {
                    emptyList()
                }

                repository.insertMessage(
                    reply.toEntity(
                        scope = scope,
                        createdAt = System.currentTimeMillis(),
                        chatMode = chatMode.wire,
                        products = attachedProducts,
                    ),
                )
            } catch (_: Throwable) {
                eventChannel.trySend("Nachricht konnte nicht gesendet werden.")
            } finally {
                if (isPlantChat) _plantChatThinkingId.value = null else _docThinking.value = false
            }
        }
    }

    fun checkGeminiConnection(silent: Boolean = false) {
        val settings = settingsStore.settings.value
        if (!settings.aiEnabled) {
            _apiConnection.value = ApiConnectionState(
                connected = false,
                message = "KI deaktiviert – lokale Antworten aktiv",
            )
            return
        }
        if (!settings.hasGeminiKey) {
            _apiConnection.value = ApiConnectionState(
                connected = false,
                message = "Kein API-Key – lokale Antworten aktiv",
            )
            return
        }
        if (silent && apiCheckJob?.isActive == true) return
        apiCheckJob?.cancel()
        apiCheckJob = viewModelScope.launch {
            if (!silent) {
                _apiConnection.value = _apiConnection.value.copy(
                    checking = true,
                    message = "Prüfe API-Key bei Google Gemini…",
                )
            }
            val health = geminiClient.verifyApiKey(settings.geminiApiKey, settings.geminiModel)
            _apiConnection.value = health.toState()
            if (health.ok && !health.model.isNullOrBlank()) {
                settingsStore.markGeminiVerified(health.model)
                if (!silent) eventChannel.trySend("Gemini verbunden (${health.model}). ✨")
            } else if (!silent && !health.error.isNullOrBlank()) {
                eventChannel.trySend(health.error)
            }
        }
    }

    private fun GeminiHealth.toState(): ApiConnectionState = if (ok) {
        ApiConnectionState(
            checking = false,
            connected = true,
            model = model,
            message = buildString {
                append("Verbunden")
                if (!model.isNullOrBlank()) append(" · $model")
            },
        )
    } else {
        ApiConnectionState(
            checking = false,
            connected = false,
            message = error ?: "Nicht verbunden – lokale Antworten aktiv",
        )
    }

    fun attachPhoto(uri: Uri) {
        viewModelScope.launch {
            val path = runCatching {
                withContext(Dispatchers.IO) {
                    savePickedPhoto(uri, File(getApplication<Application>().filesDir, "chat_photos"), "chat", 1400)
                }
            }.getOrNull()
            if (path != null) {
                _pendingPhotoPath.value = path
            } else {
                eventChannel.trySend("Foto konnte nicht geladen werden.")
            }
        }
    }

    fun clearPendingPhoto() {
        _pendingPhotoPath.value = null
    }

    suspend fun importHausmeisterScreenshot(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            savePickedPhoto(uri, hausmeisterStore.screenshotsDir, "hm", 1600)
        }.getOrNull()
    }

    private fun savePickedPhoto(uri: Uri, dir: File, prefix: String, maxSize: Int): String? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null

        var sample = 1
        while (longest / (sample * 2) >= maxSize) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
            }
        }.getOrNull()
        val scale = minOf(1f, maxSize.toFloat() / maxOf(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                },
            )
        }
        val bitmap = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val file = File(dir.apply { mkdirs() }, "${prefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out) }
        if (bitmap !== decoded) decoded.recycle()
        bitmap.recycle()
        return file.absolutePath
    }

    fun markWatered(plantId: Long) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            val plant = runCatching { repository.markWatered(plantId, days) }.getOrNull()
            if (plant != null) {
                eventChannel.trySend("${plant.nickname} wurde gegossen. 💧")
                rescheduleReminders()
            }
        }
    }

    fun snoozeToEvening(plantId: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeToEvening(plantId) }.getOrNull()
            if (plant != null && target != null) {
                eventChannel.trySend("Erinnerung für ${plant.nickname} auf 18:00 verschoben.")
                rescheduleReminders()
            }
        }
    }

    fun snoozeLater(plantId: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeLater(plantId) }.getOrNull()
            if (plant != null && target != null) {
                eventChannel.trySend("Erinnerung für ${plant.nickname} auf morgen 09:00 verschoben.")
                rescheduleReminders()
            }
        }
    }

    fun snoozeUntil(plantId: Long, targetEpochMs: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeUntil(plantId, targetEpochMs) }.getOrNull()
            if (plant != null && target != null) {
                val label = com.leaflover.app.domain.wateringScheduleTimeLabel(target, repository.todayEpochDay())
                eventChannel.trySend("Erinnerung für ${plant.nickname}: $label 🔔")
                rescheduleReminders()
            }
        }
    }

    fun rescheduleWatering(plantId: Long, targetEpochMs: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val targetDay = runCatching { repository.rescheduleWatering(plantId, targetEpochMs) }.getOrNull()
            if (plant != null && targetDay != null) {
                val label = com.leaflover.app.domain.wateringScheduleTimeLabel(targetEpochMs, repository.todayEpochDay())
                eventChannel.trySend("${plant.nickname} verschoben: $label 💧")
                rescheduleReminders()
            }
        }
    }

    fun reschedulePlantsWatering(plantIds: List<Long>, targetEpochMs: Long) {
        if (plantIds.isEmpty()) return
        viewModelScope.launch {
            val moved = runCatching { repository.reschedulePlantsWatering(plantIds, targetEpochMs) }.getOrDefault(0)
            if (moved > 0) {
                val label = com.leaflover.app.domain.shortWateringDateLabel(
                    java.time.Instant.ofEpochMilli(targetEpochMs)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate()
                        .toEpochDay(),
                )
                eventChannel.trySend("$moved weitere Pflanze(n) auf $label mitverschoben. 💧")
                rescheduleReminders()
            }
        }
    }

    suspend fun searchMarketWithAi(query: String): MarketAiSearchResult {
        val settings = settingsStore.settings.value
        val catalog = _products.value
        if (!settings.aiEnabled || !settings.hasGeminiKey || catalog.isEmpty()) {
            return MarketAiSearchResult()
        }
        val result = geminiClient.searchBestFitProducts(
            apiKey = settings.geminiApiKey,
            model = settings.geminiModel,
            query = query,
            products = catalog,
        )
        if (result.usedModel != null && result.usedModel != settings.geminiModel) {
            settingsStore.setGeminiModel(result.usedModel)
        }
        return result
    }

    // --- Backroom: Auth, Config, Catalog, Scraper & Unified AI Rules ---

    fun verifyBackroomLogin(username: String, password: String): Boolean =
        BackroomAuth.verify(username, password, backroomStore.config.value.adminCredentialHash)

    fun updateBackroomPassword(newPassword: String) {
        val clean = newPassword.trim()
        if (clean.length < 4) {
            postEvent("Passwort muss mindestens 4 Zeichen haben.")
            return
        }
        viewModelScope.launch {
            val hash = BackroomAuth.hashCredentials("admin", clean)
            backroomStore.updateConfig { it.copy(adminCredentialHash = hash) }
            postEvent("Backroom-Passwort aktualisiert.")
        }
    }

    fun updateBackroomConfig(transform: (BackroomConfig) -> BackroomConfig) {
        viewModelScope.launch {
            runCatching { backroomStore.updateConfig(transform) }
        }
    }

    fun addProduct(product: ShopProduct) {
        if (product.title.isBlank() || !product.url.startsWith("http")) {
            postEvent("Titel und gültiger Link (https://…) erforderlich.")
            return
        }
        viewModelScope.launch {
            val updated = listOf(product) + _products.value.filterNot { it.url == product.url }
            _products.value = productStore.saveProducts(updated)
            postEvent("Produkt „${product.title}“ angelegt.")
        }
    }

    fun updateProduct(originalUrl: String, updatedProduct: ShopProduct) {
        if (updatedProduct.title.isBlank() || !updatedProduct.url.startsWith("http")) {
            postEvent("Titel und gültiger Link erforderlich.")
            return
        }
        viewModelScope.launch {
            val next = _products.value.map { if (it.url == originalUrl) updatedProduct else it }
            _products.value = productStore.saveProducts(next)
            postEvent("Produkt „${updatedProduct.title}“ aktualisiert.")
        }
    }

    fun deleteProduct(url: String) {
        viewModelScope.launch {
            val next = _products.value.filterNot { it.url == url }
            _products.value = productStore.saveProducts(next)
            postEvent("Produkt entfernt.")
        }
    }

    suspend fun importProductImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(getApplication<Application>().filesDir, "product_images")
            savePickedPhoto(uri, dir, "prod", 640)
        }.getOrNull()
    }

    fun resetCatalogToBundled() {
        viewModelScope.launch {
            _products.value = productStore.resetProductsToBundled()
            _suppliers.value = productStore.saveSuppliers(GARDEN_SHOPS)
            _categories.value = productStore.saveCategories(ProductStore.defaultShopCategories())
            postEvent("Standard-Katalog (${_products.value.size} Produkte) wiederhergestellt.")
        }
    }

    fun triggerLiveScraper(targetShop: GardenShop? = null, targetCategory: ShopCategory? = null) {
        if (_scraperState.value.running) return
        viewModelScope.launch {
            _scraperState.value = ScraperUiState(running = true, status = "Starte Live-Scraper…")
            val result = runCatching {
                liveShopScraper.scrapeIntoCatalog(
                    existing = _products.value,
                    shops = _suppliers.value,
                    categories = _categories.value,
                    targetShop = targetShop,
                    targetCategory = targetCategory,
                    onStatus = { status ->
                        _scraperState.value = _scraperState.value.copy(status = status)
                    },
                )
            }
            result.onSuccess { res ->
                if (res.addedCount > 0 || res.updatedCount > 0) {
                    _products.value = productStore.saveProducts(res.mergedProducts)
                }
                val summary = "Fertig: +${res.addedCount} neu · ${res.updatedCount} aktualisiert (${res.fetchedCount} geprüft)"
                _scraperState.value = ScraperUiState(
                    running = false,
                    status = summary,
                    lastLogs = res.logs,
                )
                postEvent(summary)
            }.onFailure { err ->
                val msg = "Scraper-Fehler: ${err.localizedMessage ?: "keine Verbindung"}"
                _scraperState.value = ScraperUiState(running = false, status = msg)
                postEvent(msg)
            }
        }
    }

    fun addSupplier(name: String, domain: String, tagline: String, searchUrlTemplate: String) {
        val cleanName = name.trim()
        val cleanDomain = domain.trim().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore("/")
        val cleanTpl = searchUrlTemplate.trim().ifBlank { "https://www.$cleanDomain/search?q={q}" }
        if (cleanName.isBlank() || cleanDomain.isBlank() || !cleanTpl.startsWith("http")) {
            postEvent("Name, Domain und gültige Such-URL erforderlich.")
            return
        }
        val key = slugifyKey(cleanName).ifBlank { "shop_${System.currentTimeMillis() % 10000}" }
        viewModelScope.launch {
            val shop = GardenShop(
                key = key,
                domain = cleanDomain,
                name = cleanName,
                tagline = tagline.trim().ifBlank { "Benutzerdefinierter Lieferant" },
                searchUrlTemplate = if (cleanTpl.contains("{q}")) cleanTpl else "$cleanTpl{q}",
            )
            val next = _suppliers.value.filterNot { it.key == key } + shop
            _suppliers.value = productStore.saveSuppliers(next)
            postEvent("Lieferant „$cleanName“ hinzugefügt.")
        }
    }

    fun updateSupplier(originalKey: String, name: String, domain: String, tagline: String, searchUrlTemplate: String) {
        val cleanName = name.trim()
        val cleanDomain = domain.trim().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore("/")
        val cleanTpl = searchUrlTemplate.trim().ifBlank { "https://www.$cleanDomain/search?q={q}" }
        if (cleanName.isBlank() || cleanDomain.isBlank() || !cleanTpl.startsWith("http")) {
            postEvent("Name, Domain und gültige Such-URL erforderlich.")
            return
        }
        viewModelScope.launch {
            val updated = GardenShop(
                key = originalKey,
                domain = cleanDomain,
                name = cleanName,
                tagline = tagline.trim().ifBlank { "Benutzerdefinierter Lieferant" },
                searchUrlTemplate = if (cleanTpl.contains("{q}")) cleanTpl else "$cleanTpl{q}",
            )
            val next = _suppliers.value.map { if (it.key == originalKey) updated else it }
            _suppliers.value = productStore.saveSuppliers(next)
            postEvent("Lieferant „$cleanName“ aktualisiert.")
        }
    }

    fun deleteSupplier(key: String) {
        viewModelScope.launch {
            val next = _suppliers.value.filterNot { it.key == key }
            if (next.isEmpty()) {
                postEvent("Mindestens ein Lieferant muss bleiben.")
                return@launch
            }
            _suppliers.value = productStore.saveSuppliers(next)
            postEvent("Lieferant entfernt.")
        }
    }

    fun addCategory(name: String, emoji: String, searchQuery: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            postEvent("Kategoriename erforderlich.")
            return
        }
        val key = slugifyKey(cleanName).ifBlank { "cat_${System.currentTimeMillis() % 10000}" }
        viewModelScope.launch {
            val cat = ShopCategory(
                key = key,
                name = cleanName,
                emoji = emoji.trim().ifBlank { "🌿" },
                searchQuery = searchQuery.trim().ifBlank { cleanName },
            )
            val next = _categories.value.filterNot { it.key == key } + cat
            _categories.value = productStore.saveCategories(next)
            postEvent("Kategorie „$cleanName“ angelegt.")
        }
    }

    fun deleteCategory(key: String) {
        viewModelScope.launch {
            val next = _categories.value.filterNot { it.key == key }
            if (next.isEmpty()) {
                postEvent("Mindestens eine Kategorie muss bleiben.")
                return@launch
            }
            _categories.value = productStore.saveCategories(next)
            postEvent("Kategorie entfernt.")
        }
    }

    fun addLearnedSkill(title: String, target: AiSkillTarget, instruction: String) {
        viewModelScope.launch {
            val created = backroomStore.addSkill(title, target, instruction)
            if (created != null) postEvent("Regel „${created.title}“ aktiviert.")
        }
    }

    fun updateLearnedSkill(id: Long, title: String, target: AiSkillTarget, instruction: String) {
        viewModelScope.launch {
            val edited = backroomStore.updateSkill(id, title, target, instruction)
            if (edited != null) postEvent("Regel „${edited.title}“ aktualisiert.")
        }
    }

    fun toggleLearnedSkill(id: Long, enabled: Boolean) {
        viewModelScope.launch { backroomStore.toggleSkill(id, enabled) }
    }

    fun deleteLearnedSkill(id: Long) {
        viewModelScope.launch { backroomStore.deleteSkill(id) }
    }

    // --- Backroom Persona Studio (Text-Template & Film-Script Distillation) ---

    suspend fun readTextDocument(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            var displayName = "skript.txt"
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.trim()?.takeIf { it.isNotEmpty() }?.let { displayName = it }
                    }
                }
            }
            val content = resolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                val limited = if (bytes.size > 400_000) bytes.copyOf(400_000) else bytes
                String(limited, Charsets.UTF_8)
            } ?: return@runCatching null
            displayName to content
        }.getOrNull()
    }

    suspend fun trainPersonaFromText(
        requestedName: String,
        characterName: String,
        rawText: String,
        extraNotes: String,
        sourceFileName: String? = null,
    ): PlantPersona? {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty() || _personaTrainingBusy.value) return null
        _personaTrainingBusy.value = true
        return try {
            val extraction = ScriptDistiller.extractSample(
                rawText = cleanText,
                characterName = characterName.trim().ifBlank { null },
            )
            val sourceHint = buildString {
                if (!sourceFileName.isNullOrBlank()) append(sourceFileName)
                if (characterName.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(characterName.trim())
                }
                if (isEmpty()) append("Textvorlage")
            }
            val settings = settingsStore.settings.value
            if (settings.aiEnabled && settings.hasGeminiKey) {
                val res = geminiClient.distillPersonaFromText(
                    apiKey = settings.geminiApiKey,
                    model = settings.geminiModel,
                    requestedName = requestedName,
                    characterName = characterName,
                    sampleText = extraction.sampleText,
                    extraNotes = extraNotes,
                    sourceHint = sourceHint,
                )
                if (res.usedModel != null && res.usedModel != settings.geminiModel) {
                    settingsStore.setGeminiModel(res.usedModel)
                }
                if (res.persona != null) {
                    val info = if (extraction.filteredByCharacter) {
                        "Stil aus ${extraction.matchedLines} Zeilen für „${characterName.trim()}“ extrahiert ✨"
                    } else {
                        "Stil-Profil aus Textvorlage erstellt ✨"
                    }
                    postEvent(info)
                    return res.persona
                } else if (res.error != null) {
                    postEvent("${res.error} (Offline-Entwurf erstellt)")
                }
            } else {
                postEvent("Offline-Entwurf erstellt (mit Gemini API-Key erfolgt tiefe Stil-Analyse).")
            }
            val key = slugifyKey(requestedName.ifBlank { characterName }.ifBlank { "skript_persona" })
                .ifBlank { "persona_${System.currentTimeMillis() % 100000}" }
            ScriptDistiller.buildOfflineFallbackPersona(
                key = key,
                requestedName = requestedName,
                characterName = characterName.trim().ifBlank { null },
                sample = extraction,
                extraNotes = extraNotes.trim().ifBlank { null },
            ).copy(sourceHint = sourceHint)
        } finally {
            _personaTrainingBusy.value = false
        }
    }

    fun savePersona(persona: PlantPersona) {
        viewModelScope.launch {
            val saved = backroomStore.upsertPersona(persona)
            if (saved != null) postEvent("Persönlichkeit „${saved.label}“ gespeichert. 🎭")
        }
    }

    fun deletePersona(key: String) {
        viewModelScope.launch {
            val ok = backroomStore.deletePersona(key)
            if (ok) {
                postEvent("Persönlichkeit entfernt.")
            } else {
                postEvent("Mindestens eine Persönlichkeit muss bleiben.")
            }
        }
    }

    fun resetDefaultPersonas() {
        viewModelScope.launch {
            backroomStore.resetDefaultPersonas()
            postEvent("12 Standard-Persönlichkeiten wiederhergestellt.")
        }
    }

    fun assignPlantPersona(plantId: Long, personaKey: String?) {
        viewModelScope.launch {
            val updated = runCatching { repository.setPlantPersona(plantId, personaKey) }.getOrNull()
            if (updated != null) {
                val personaLabel = personaKey?.let { key ->
                    backroomStore.config.value.personas.firstOrNull { it.key.equals(key, ignoreCase = true) }?.label
                } ?: "Automatisch"
                postEvent("${updated.nickname}: Persönlichkeit „$personaLabel“ gesetzt. 🎭")
            }
        }
    }

    fun sendBackroomTrainerMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _trainerBusy.value) return
        viewModelScope.launch {
            _trainerBusy.value = true
            try {
                val history = backroomStore.trainerChat.value
                backroomStore.appendChat(fromAdmin = true, text = text)
                val settings = settingsStore.settings.value
                val currentCfg = backroomStore.config.value

                if (settings.aiEnabled && settings.hasGeminiKey) {
                    val res = geminiClient.askBackroomTrainer(
                        apiKey = settings.geminiApiKey,
                        model = settings.geminiModel,
                        adminMessage = text,
                        config = currentCfg,
                        history = history,
                    )
                    if (res.error != null) {
                        val learned = applyOfflineTrainerFallback(text)
                        backroomStore.appendChat(
                            fromAdmin = false,
                            text = "${res.error}\nOffline gespeichert: $learned",
                            badge = "OFFLINE-REGEL",
                        )
                    } else {
                        val badges = mutableListOf<String>()
                        res.addedSkills.forEach { proposal ->
                            backroomStore.addSkill(proposal.title, proposal.target, proposal.instruction)
                            badges += "+Regel: ${proposal.title}"
                        }
                        res.toggleRuleIds.forEach { (id, enabled) ->
                            backroomStore.toggleSkill(id, enabled)
                            badges += "Regel #$id ${if (enabled) "AN" else "AUS"}"
                        }
                        res.deleteRuleIds.forEach { id ->
                            backroomStore.deleteSkill(id)
                            badges += "Regel #$id entfernt"
                        }
                        backroomStore.appendChat(
                            fromAdmin = false,
                            text = res.reply ?: "Änderungen übernommen.",
                            badge = badges.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                        )
                    }
                } else {
                    val learned = applyOfflineTrainerFallback(text)
                    backroomStore.appendChat(
                        fromAdmin = false,
                        text = "Als aktive Regel übernommen: $learned\n(Sobald ein Gemini API-Key hinterlegt ist, wird sie direkt in jeden Doc-/Pflanzen-Prompt injiziert.)",
                        badge = "REGEL GESPEICHERT",
                    )
                }
            } finally {
                _trainerBusy.value = false
            }
        }
    }

    private suspend fun applyOfflineTrainerFallback(rawText: String): String {
        val lower = rawText.lowercase()
        val target = when {
            lower.contains("pflanze") && !lower.contains("doc") -> AiSkillTarget.PLANTS
            lower.contains("doc") && !lower.contains("pflanze") -> AiSkillTarget.DOC
            else -> AiSkillTarget.BOTH
        }
        val created = backroomStore.addSkill(
            title = rawText.take(38),
            target = target,
            instruction = rawText,
        )
        return created?.let { "„${it.title}“ (${it.target.label})" } ?: rawText
    }

    fun clearBackroomTrainerChat() {
        viewModelScope.launch { backroomStore.clearTrainerChat() }
    }

    fun clearTroubles() {
        viewModelScope.launch {
            runCatching { troublesStore.clearAll() }
                .onSuccess { postEvent("Troubles-Log geleert.") }
        }
    }

    fun clearProductImageCache() {
        ProductImageCache.clearCache(getApplication())
        LocalBitmapCache.clear()
        postEvent("Bild-Cache geleert.")
    }

    fun setGeminiModelOverride(model: String) {
        val clean = model.trim()
        if (clean.isBlank()) return
        settingsStore.setGeminiModel(clean)
        postEvent("Gemini-Modell gesetzt: $clean")
    }

    // --- Plant / Planner / Hausmeister / Settings methods ---

    fun savePlant(plantId: Long, edit: PlantEdit) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            runCatching { repository.editPlant(plantId, edit, days) }
                .onSuccess {
                    eventChannel.trySend("${edit.nickname.trim()} gespeichert.")
                    rescheduleReminders()
                }
                .onFailure {
                    eventChannel.trySend(
                        if (it is NameTakenException) it.message.orEmpty() else "Änderungen konnten nicht gespeichert werden.",
                    )
                }
        }
    }

    fun deletePlant(plantId: Long) {
        viewModelScope.launch {
            runCatching { repository.deletePlant(plantId) }
                .onSuccess { plant ->
                    plant?.let { eventChannel.trySend("${it.nickname} wurde gelöscht.") }
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Pflanze konnte nicht gelöscht werden.") }
        }
    }

    suspend fun suggestCare(facts: CareFacts): Map<CareField, CareSuggestion>? {
        val settings = settingsStore.settings.value
        val offlineToxicity = ToxicityKnowledge.estimateToxicity(facts.scientificName)
        if (!settings.aiEnabled || !settings.hasGeminiKey) {
            return offlineToxicity?.let { mapOf(CareField.TOXIC_TO_PETS to it) }
        }
        val remote = geminiClient.suggestCare(settings.geminiApiKey, settings.geminiModel, facts)
        if (remote != null) return remote
        return offlineToxicity?.let { mapOf(CareField.TOXIC_TO_PETS to it) }
    }

    /** Recognizes botanical species & care needs directly from a plant photo via Gemini Vision. */
    suspend fun identifyPlantFromPhoto(photoPath: String, facts: CareFacts): PhotoPlantRecognition {
        val settings = settingsStore.settings.value
        if (!settings.aiEnabled || !settings.hasGeminiKey) {
            return PhotoPlantRecognition(
                error = "Für Foto-Erkennung bitte Gemini API-Key in den Einstellungen hinterlegen.",
            )
        }
        val res = geminiClient.identifyPlantFromPhoto(
            apiKey = settings.geminiApiKey,
            model = settings.geminiModel,
            photoPath = photoPath,
            facts = facts,
        )
        if (res.usedModel != null && res.usedModel != settings.geminiModel) {
            settingsStore.setGeminiModel(res.usedModel)
        }
        return res
    }

    /** Stores a small and a large copy; returns their paths or null. */
    suspend fun importPlantPhoto(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = plantPhotoDir(getApplication())
            val small = savePickedPhoto(uri, dir, "small", 480) ?: return@runCatching null
            val large = savePickedPhoto(uri, dir, "large", 1400) ?: return@runCatching null
            small to large
        }.getOrNull()
    }

    /**
     * Persists a selected template's photo locally so it stays permanently offline-available,
     * falling back cleanly to the remote URL if currently offline.
     */
    suspend fun importTemplateImage(url: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val clean = url.trim()
        if (clean.isEmpty()) return@withContext "plant_generic" to "plant_generic"
        val cachedFile = runCatching { ProductImageCache.fetchCachedFile(getApplication(), clean) }.getOrNull()
        if (cachedFile != null) {
            val savedPath = runCatching {
                val dir = plantPhotoDir(getApplication()).apply { mkdirs() }
                val dest = File(dir, "tpl_${System.currentTimeMillis()}.jpg")
                cachedFile.copyTo(dest, overwrite = true)
                dest.absolutePath
            }.getOrNull()
            if (savedPath != null) return@withContext savedPath to savedPath
        }
        clean to clean
    }

    fun addPlannerEntry(plantId: Long, kind: String, note: String, epochDays: List<Long>) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            runCatching { epochDays.forEach { repository.addPlannerEntry(plantId, kind, note, it, days) } }
                .onSuccess {
                    eventChannel.trySend("Termin gespeichert. 📅")
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Termin konnte nicht gespeichert werden.") }
        }
    }

    fun recordWatering(plantId: Long, epochDay: Long, ml: Int) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            runCatching { repository.recordWatering(plantId, epochDay, ml, days) }
                .onSuccess { plant ->
                    plant?.let { eventChannel.trySend("${it.nickname}: Gießen eingetragen. 💧") }
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Gießen konnte nicht eingetragen werden.") }
        }
    }

    fun addVacation(startEpochDay: Long, endEpochDay: Long) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            runCatching { repository.addVacation(startEpochDay, endEpochDay, days) }
                .onSuccess { neighborPlan ->
                    rescheduleReminders()
                    val msg = if (neighborPlan != null) {
                        "Urlaub eingetragen & „Netter Nachbar“ eingeplant. ☀️"
                    } else {
                        "Urlaub eingetragen & Gießungen geblockt. ☀️"
                    }
                    eventChannel.trySend(msg)
                }
                .onFailure { eventChannel.trySend("Urlaub konnte nicht gespeichert werden.") }
        }
    }

    fun updatePlannerEvent(
        event: PlannerEvent,
        newStartEpochDay: Long,
        newEndEpochDay: Long,
        newNote: String,
    ) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            runCatching {
                repository.updatePlannerEvent(
                    event = event,
                    newStartEpochDay = newStartEpochDay,
                    newEndEpochDay = newEndEpochDay,
                    newNote = newNote,
                    preferredWateringDays = days,
                )
            }.onSuccess {
                rescheduleReminders()
                eventChannel.trySend("Termin aktualisiert. 📅")
            }.onFailure {
                eventChannel.trySend("Termin konnte nicht aktualisiert werden.")
            }
        }
    }

    fun deletePlannerEvent(event: PlannerEvent) {
        viewModelScope.launch {
            runCatching {
                if (event.isVacation) repository.deleteVacation(event.id) else repository.deleteReminder(event.id)
            }.onSuccess {
                if (!event.isVacation) rescheduleReminders()
            }.onFailure { eventChannel.trySend("Termin konnte nicht entfernt werden.") }
        }
    }

    fun addPlant(draft: NewPlantDraft) {
        viewModelScope.launch {
            val days = settingsStore.settings.value.preferredWateringDays
            val result = runCatching { repository.addPlant(draft, days) }
            if (result.isSuccess) {
                eventChannel.trySend("${draft.nickname.trim()} gehört jetzt zur Family. 🌿")
                rescheduleReminders()
            } else {
                val error = result.exceptionOrNull()
                eventChannel.trySend(
                    if (error is NameTakenException) error.message.orEmpty() else "Pflanze konnte nicht angelegt werden.",
                )
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            runCatching { repository.clearAllData() }
                .onSuccess {
                    _pendingPhotoPath.value = null
                    eventChannel.trySend("Alle Daten wurden gelöscht.")
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Daten konnten nicht gelöscht werden.") }
        }
    }

    fun restoreDemoData() {
        viewModelScope.launch {
            runCatching { repository.restoreDemoData() }
                .onSuccess {
                    eventChannel.trySend("Demo-Daten wurden wiederhergestellt.")
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Demo-Daten konnten nicht geladen werden.") }
        }
    }

    fun addHausmeisterNote(screen: String, text: String, attachments: List<String> = emptyList()) {
        viewModelScope.launch {
            runCatching { hausmeisterStore.addEntry(screen, text, attachments) }
                .onFailure { eventChannel.trySend("Notiz konnte nicht gespeichert werden.") }
        }
    }

    fun updateHausmeisterNote(id: Long, text: String) {
        viewModelScope.launch {
            runCatching { hausmeisterStore.updateEntry(id, text) }
                .onSuccess { if (it != null) eventChannel.trySend("Notiz aktualisiert.") }
                .onFailure { eventChannel.trySend("Notiz konnte nicht bearbeitet werden.") }
        }
    }

    fun deleteHausmeisterNote(id: Long) {
        viewModelScope.launch {
            runCatching { hausmeisterStore.deleteEntry(id) }
        }
    }

    fun clearHausmeisterNotes(
        clearNotes: Boolean = true,
        clearScreenshots: Boolean = true,
        clearTroubles: Boolean = true,
    ) {
        if (!clearNotes && !clearScreenshots && !clearTroubles) return
        viewModelScope.launch {
            runCatching {
                hausmeisterStore.clearSelective(
                    clearNotes = clearNotes,
                    clearScreenshots = clearScreenshots,
                )
                if (clearTroubles) {
                    troublesStore.clearAll()
                }
            }.onSuccess {
                val cleared = buildList {
                    if (clearNotes) add("Notizen")
                    if (clearScreenshots) add("Bilder")
                    if (clearTroubles) add("Troubles")
                }.joinToString(", ")
                eventChannel.trySend("Geleert: $cleared.")
            }
        }
    }

    fun hausmeisterExportZip(): File = hausmeisterStore.exportZipBundle(troublesStore.exportText())

    fun hausmeisterExportText(): String = hausmeisterStore.exportText()

    fun setAiEnabled(value: Boolean) {
        settingsStore.setAiEnabled(value)
        if (value && settingsStore.settings.value.hasGeminiKey) {
            checkGeminiConnection(silent = true)
        } else {
            _apiConnection.value = initialConnectionState(settingsStore.settings.value)
        }
    }

    fun saveGeminiApiKey(value: String) {
        val cleaned = value.trim()
        settingsStore.setGeminiApiKey(cleaned)
        if (cleaned.isNotEmpty()) {
            settingsStore.setAiEnabled(true)
            checkGeminiConnection(silent = false)
        } else {
            _apiConnection.value = initialConnectionState(settingsStore.settings.value)
            eventChannel.trySend("API-Key entfernt – lokale Antworten aktiv.")
        }
    }

    fun setRemindersEnabled(value: Boolean) {
        settingsStore.setRemindersEnabled(value)
        rescheduleReminders()
    }

    fun setQuietHoursEnabled(value: Boolean) {
        settingsStore.setQuietHoursEnabled(value)
        rescheduleReminders()
    }

    fun setPreferredWateringDays(days: Set<Int>) {
        settingsStore.setPreferredWateringDays(days)
        viewModelScope.launch {
            runCatching { repository.reblockSchedule(days) }
            rescheduleReminders()
            val summary = WateringSchedule.formatDaysSummary(days)
            postEvent("Gießtage: $summary · Termine angepasst.")
        }
    }

    fun setPreferredShopKey(value: String) = settingsStore.setPreferredShopKey(value)

    fun setThemeKey(value: String) = settingsStore.setThemeKey(value)

    fun setWoodBackboardKey(value: String) {
        settingsStore.setWoodBackboardKey(value)
        val preset = com.leaflover.app.ui.components.WoodBackboardId.fromKey(value)
        viewModelScope.launch {
            runCatching { com.leaflover.app.ui.components.WoodTextureCache.preloadHero(preset) }
        }
    }

    fun setSwipePhysics(physics: com.leaflover.app.ui.components.SwipePhysicsConfig) =
        settingsStore.setSwipePhysics(physics)

    fun setSwipePhysicsLocked(locked: Boolean) {
        settingsStore.setSwipePhysicsLocked(locked)
        if (locked) {
            eventChannel.trySend("Wisch-Physik eingefroren – Regler ausgeblendet.")
        } else {
            eventChannel.trySend("Wisch-Physik-Regler in Einstellungen wieder sichtbar.")
        }
    }

    fun setPolaroidVisual(config: com.leaflover.app.ui.components.PolaroidVisualConfig) =
        settingsStore.setPolaroidVisual(config)

    fun setPolaroidVisualLocked(locked: Boolean) {
        settingsStore.setPolaroidVisualLocked(locked)
        if (locked) {
            eventChannel.trySend("Polaroid- & Sticker-Optik eingefroren – Regler ausgeblendet.")
        } else {
            eventChannel.trySend("Polaroid- & Sticker-Regler wieder sichtbar.")
        }
    }

    fun setHausmeisterRepliesEnabled(value: Boolean) = settingsStore.setHausmeisterRepliesEnabled(value)

    fun rescheduleReminders() {
        ReminderNotifications.scheduleNextAsync(getApplication())
    }

    fun sendTestNotification() {
        val sent = ReminderNotifications.sendTestNotification(getApplication())
        if (sent) {
            eventChannel.trySend("Test-Benachrichtigung gesendet. 🔔")
        } else {
            eventChannel.trySend("Bitte Benachrichtigungen in Android erlauben.")
        }
    }

    private fun PlantEntity.toCareContext(): PlantCareContext = PlantCareContext(
        nickname = nickname,
        scientificName = scientificName,
        waterAmountMl = waterAmountMl,
        waterIntervalDays = waterIntervalDays,
        light = light,
        substrate = substrate,
        fertilizeDays = fertilizeDays,
    )
}
