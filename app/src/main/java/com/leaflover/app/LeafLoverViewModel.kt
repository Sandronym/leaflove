package com.leaflover.app

import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.speciesLabel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leaflover.app.data.ProductStore
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.data.ApiHealth
import com.leaflover.app.data.AppSettings
import com.leaflover.app.data.ChatChannel
import com.leaflover.app.data.ChatScopeMarkers
import com.leaflover.app.data.LeafLoverRepository
import com.leaflover.app.data.MessageEntity
import com.leaflover.app.data.NewPlantDraft
import com.leaflover.app.data.PlantBuddyApiClient
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.SettingsStore
import com.leaflover.app.data.toChatChannel
import com.leaflover.app.data.toEntity
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageScopes
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.PlantCareContext
import com.leaflover.app.domain.apiPlantChatReplyFor
import com.leaflover.app.domain.apiPlantDocReplyFor
import com.leaflover.app.domain.parseSeasonalReminder
import com.leaflover.app.domain.plantChatReplyFor
import com.leaflover.app.domain.hiddenPriorityFor
import com.leaflover.app.domain.isHealthRelevant
import com.leaflover.app.domain.plantDocReplyFor
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ApiConnectionState(
    val checking: Boolean = false,
    val connected: Boolean = false,
    val model: String? = null,
    val botUsername: String? = null,
    val message: String = "Noch nicht geprüft",
)

data class LeafLoverUiState(
    val plants: List<PlantEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val chatSelection: String = "default",
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val selectedChatPlant: PlantEntity? = null,
    val chatChannel: ChatChannel = ChatChannel.General,
)

class LeafLoverViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LeafLoverRepository(application)
    private val settingsStore = SettingsStore(application)
    private val apiClient = PlantBuddyApiClient()
    private val productStore = ProductStore(application)
    private val fleetMutex = Mutex()

    private val _products = MutableStateFlow<List<ShopProduct>>(emptyList())
    val products: StateFlow<List<ShopProduct>> = _products.asStateFlow()

    private val chatSelection = MutableStateFlow(CHAT_DEFAULT)
    private val _pendingPhotoPath = MutableStateFlow<String?>(null)
    val pendingPhotoPath: StateFlow<String?> = _pendingPhotoPath.asStateFlow()

    private val _apiConnection = MutableStateFlow(ApiConnectionState())
    val apiConnection: StateFlow<ApiConnectionState> = _apiConnection.asStateFlow()
    private var apiCheckJob: Job? = null
    private var appVisible = false

    private val eventChannel = Channel<String>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<LeafLoverUiState> = combine(
        repository.plants,
        repository.reminders,
        repository.messages,
        settingsStore.settings,
        chatSelection,
    ) { plants, reminders, messages, settings, selection ->
        val selectedPlant = resolveSelectedPlant(plants, selection)
        LeafLoverUiState(
            plants = plants,
            reminders = reminders,
            messages = messages,
            settings = settings,
            chatSelection = selection,
            todayEpochDay = LocalDate.now().toEpochDay(),
            selectedChatPlant = selectedPlant,
            chatChannel = selectedPlant?.toChatChannel() ?: ChatChannel.General,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LeafLoverUiState())

    init {
        viewModelScope.launch {
            runCatching { repository.ensureSeedData() }
                .onFailure { postEvent("Daten konnten nicht geladen werden.") }
            // Only after seeding, or a fresh install would sync a half-filled fleet.
            checkApiConnection()
            while (true) {
                delay(API_RETRY_INTERVAL_MS)
                if (!appVisible) continue
                if (!_apiConnection.value.connected || !syncFleet()) {
                    checkApiConnection(silent = true)
                }
            }
        }
        viewModelScope.launch {
            val cached = runCatching { productStore.load() }.getOrDefault(emptyList())
            if (_products.value.isEmpty()) _products.value = cached
        }
    }

    private fun resolveSelectedPlant(plants: List<PlantEntity>, selection: String): PlantEntity? {
        if (selection == CHAT_GENERAL) return null
        if (selection.startsWith(CHAT_PLANT_PREFIX)) {
            val id = selection.removePrefix(CHAT_PLANT_PREFIX).toLongOrNull()
            return plants.firstOrNull { it.id == id } ?: plants.firstOrNull()
        }
        return plants.firstOrNull()
    }

    private fun currentChannelAndPlant(): Pair<ChatChannel, PlantEntity?> {
        val plants = uiState.value.plants
        val selection = chatSelection.value
        val plant = resolveSelectedPlant(plants, selection)
        return (plant?.toChatChannel() ?: ChatChannel.General) to plant
    }

    fun selectChatPlant(plantId: Long?) {
        chatSelection.value = if (plantId == null) CHAT_GENERAL else "$CHAT_PLANT_PREFIX$plantId"
    }

    fun openChatForPlant(plantId: Long) {
        chatSelection.value = "$CHAT_PLANT_PREFIX$plantId"
    }

    fun postEvent(message: String) {
        eventChannel.trySend(message)
    }

    fun sendMessage(rawText: String, plantDocMode: Boolean = false) {
        val text = rawText.trim()
        val photoPath = _pendingPhotoPath.value
        if (text.isEmpty() && photoPath == null) return

        val (channel, plant) = currentChannelAndPlant()
        val settings = settingsStore.settings.value
        viewModelScope.launch {
            runCatching {
                val hasPhoto = photoPath != null
                val effectiveText = text.ifBlank { "Was hat meine Pflanze? 🔍" }
                val healthRelevant = hasPhoto || isHealthRelevant(effectiveText)
                val scope = if (channel is ChatChannel.Plant && plant != null) {
                    MessageScopes.plant(plant.id)
                } else {
                    MessageScopes.user()
                }

                val chatMode = if (plantDocMode) ChatMode.PLANTDOC else ChatMode.CHAT
                val userMessage = MessageEntity(
                    scopeType = scope.type.wire,
                    scopeKey = scope.key,
                    sender = MessageSender.USER,
                    text = effectiveText,
                    createdAtEpochMs = System.currentTimeMillis(),
                    healthRelevant = healthRelevant,
                    chatMode = chatMode.wire,
                    // Hidden marker: persisted for ordering/context, never shown in the UI.
                    priority = hiddenPriorityFor(effectiveText, healthRelevant),
                    kind = if (hasPhoto) MessageKind.PHOTO_QUESTION else MessageKind.TEXT,
                    photoKey = photoPath,
                )
                repository.insertMessage(userMessage)
                _pendingPhotoPath.value = null

                val allPlants = uiState.value.plants
                val isPlantChat = channel is ChatChannel.Plant && plant != null && !plantDocMode
                syncFleet()
                val remoteResponse = if (settings.telegramConnected && settings.apiBaseUrl.isNotBlank()) {
                    val chatScope = ChatScopeMarkers.scopeFor(channel, plantDocMode)
                    val wireMessage = ChatScopeMarkers.encodeMessage(effectiveText, chatScope)
                    apiClient.sendMessage(
                        baseUrl = settings.apiBaseUrl,
                        messageWithMarker = wireMessage,
                        expectedScope = chatScope,
                        mode = if (isPlantChat) PlantBuddyApiClient.MODE_CHAT else PlantBuddyApiClient.MODE_PLANTDOC,
                        plantName = plant?.nickname,
                        plantSpecies = plant?.scientificName,
                        plants = allPlants,
                    )
                } else {
                    null
                }
                // PlantDoc may just have created or watered a plant.
                if (remoteResponse?.text != null) syncFleet()
                val knownPlants = repository.allPlants()
                val remoteReply = remoteResponse?.text
                val remoteReminders = remoteResponse?.reminders.orEmpty()
                val localSeasonal = if (isPlantChat && remoteReminders.isEmpty()) {
                    parseSeasonalReminder(effectiveText)
                } else {
                    null
                }

                if (remoteReminders.isNotEmpty()) {
                    remoteReminders.forEach { apiReminder ->
                        val targetPlant = knownPlants.firstOrNull {
                            apiReminder.plantName.isNotBlank() &&
                                it.nickname.equals(apiReminder.plantName, ignoreCase = true)
                        } ?: plant
                        if (targetPlant != null) {
                            repository.addCustomReminder(
                                plantId = targetPlant.id,
                                kind = apiReminder.kind.ifBlank { ReminderKind.SEASONAL },
                                dueAtEpochMs = apiReminder.dueAtEpochMs,
                                note = apiReminder.note,
                            )
                            eventChannel.trySend("Erinnerung „${apiReminder.note}“ für ${targetPlant.nickname} gespeichert. 📅")
                        }
                    }
                } else if (isPlantChat && localSeasonal != null && plant != null) {
                    repository.addCustomReminder(
                        plantId = plant.id,
                        kind = ReminderKind.SEASONAL,
                        dueAtEpochMs = localSeasonal.dueAtEpochMs,
                        note = localSeasonal.note,
                    )
                    eventChannel.trySend("Erinnerung „${localSeasonal.note}“ gespeichert. 📅")
                }

                val reply = when {
                    !remoteReply.isNullOrBlank() && isPlantChat -> apiPlantChatReplyFor(
                        input = effectiveText,
                        replyText = remoteReply,
                        hasPhoto = hasPhoto,
                    )
                    !remoteReply.isNullOrBlank() -> apiPlantDocReplyFor(
                        input = effectiveText,
                        replyText = remoteReply,
                        hasPhoto = hasPhoto,
                    )
                    isPlantChat -> {
                        if (remoteReply == null) delay(200)
                        plantChatReplyFor(
                            input = effectiveText,
                            context = plant.toCareContext(),
                            seasonalReminder = localSeasonal,
                        )
                    }
                    else -> {
                        if (remoteReply == null) delay(200)
                        plantDocReplyFor(
                            input = effectiveText,
                            context = plant?.toCareContext(),
                            hasPhoto = hasPhoto,
                        )
                    }
                }
                repository.insertMessage(
                    reply.toEntity(
                        scope = scope,
                        createdAt = System.currentTimeMillis(),
                        chatMode = chatMode.wire,
                        products = remoteResponse?.products.orEmpty(),
                    ),
                )
            }.onFailure {
                eventChannel.trySend("Nachricht konnte nicht gesendet werden.")
            }
        }
    }

    /** Loads the server's scraped products; keeps the cached list on failure. */
    fun refreshProducts() {
        val baseUrl = settingsStore.settings.value.apiBaseUrl
        if (baseUrl.isBlank()) return
        viewModelScope.launch {
            val fresh = apiClient.products(baseUrl)
            if (fresh.isNullOrEmpty()) return@launch
            _products.value = fresh
            runCatching { productStore.save(fresh) }
        }
    }

    fun checkApiConnection() = checkApiConnection(silent = false)

    private fun checkApiConnection(silent: Boolean) {
        val baseUrl = settingsStore.settings.value.apiBaseUrl
        if (baseUrl.isBlank()) {
            _apiConnection.value = ApiConnectionState(
                connected = false,
                message = "Keine API-Adresse eingetragen",
            )
            return
        }
        if (silent && apiCheckJob?.isActive == true) return
        apiCheckJob?.cancel()
        apiCheckJob = viewModelScope.launch {
            if (!silent) {
                _apiConnection.value = _apiConnection.value.copy(
                    checking = true,
                    message = "Prüfe Verbindung…",
                )
            }
            val health = apiClient.health(baseUrl)
            _apiConnection.value = health.toState()
            if (health.ok) {
                refreshProducts()
                syncFleet()
                val learnedBot = health.botUsername
                    ?.trim()
                    ?.removePrefix("@")
                    .orEmpty()
                if (
                    learnedBot.isNotBlank() &&
                    learnedBot != settingsStore.settings.value.telegramBotUsername
                ) {
                    settingsStore.setTelegramBotUsername(learnedBot)
                }
            }
        }
    }

    private fun ApiHealth.toState(): ApiConnectionState = if (ok) {
        ApiConnectionState(
            checking = false,
            connected = true,
            model = model,
            botUsername = botUsername,
            message = buildString {
                append("Verbunden")
                if (!model.isNullOrBlank()) append(" · $model")
            },
        )
    } else {
        ApiConnectionState(
            checking = false,
            connected = false,
            message = "Nicht erreichbar – lokale Antworten aktiv",
        )
    }

    fun attachPhoto(uri: Uri) {
        viewModelScope.launch {
            val path = runCatching { withContext(Dispatchers.IO) { savePickedPhoto(uri) } }.getOrNull()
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

    private fun savePickedPhoto(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > 1400 || bounds.outHeight / sample > 1400) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val dir = File(getApplication<Application>().filesDir, "chat_photos").apply { mkdirs() }
        val file = File(dir, "chat_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        bitmap.recycle()
        return file.absolutePath
    }

    fun markWatered(plantId: Long) {
        viewModelScope.launch {
            val plant = runCatching { repository.markWatered(plantId) }.getOrNull()
            if (plant != null) {
                eventChannel.trySend("${plant.nickname} wurde gegossen. 💧")
                syncFleet()
            }
        }
    }

    fun snoozeToEvening(plantId: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeToEvening(plantId) }.getOrNull()
            if (plant != null && target != null) {
                eventChannel.trySend("Erinnerung für ${plant.nickname} auf 18:00 verschoben.")
                syncFleet()
            }
        }
    }

    fun snoozeLater(plantId: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeLater(plantId) }.getOrNull()
            if (plant != null && target != null) {
                eventChannel.trySend("Erinnerung für ${plant.nickname} auf morgen 09:00 verschoben.")
                syncFleet()
            }
        }
    }

    /**
     * Exchanges the fleet with the server so app and Telegram bot know the same
     * plants and waterings. Returns false if the server did not answer.
     */
    private suspend fun syncFleet(): Boolean = fleetMutex.withLock {
        val settings = settingsStore.settings.value
        if (!settings.telegramConnected || settings.apiBaseUrl.isBlank()) return@withLock true
        val deleted = repository.deletedPlantNames()
        val result = apiClient.syncFleet(settings.apiBaseUrl, repository.allPlants(), deleted)
            ?: return@withLock false
        if (deleted.isNotEmpty()) repository.forgetDeletedPlantNames(deleted)
        for (item in result.newPlants) {
            val name = item.draft.nickname
            if (repository.allPlants().any { it.nickname.equals(name, ignoreCase = true) }) continue
            if (runCatching { repository.addPlant(item.draft) }.isFailure) continue
            item.lastWateredEpochDay?.let { runCatching { repository.applyWatering(name, it) } }
            eventChannel.trySend("$name ist jetzt in deiner Flotte. 🌿")
        }
        for (watering in result.waterings) {
            runCatching { repository.applyWatering(watering.nickname, watering.epochDay) }
        }
        true
    }

    private fun syncSoon() {
        viewModelScope.launch { syncFleet() }
    }

    fun setAppVisible(visible: Boolean) {
        appVisible = visible
        if (visible && _apiConnection.value.connected) syncSoon()
    }

    fun setSpecies(plantId: Long, species: PlantSpecies) {
        viewModelScope.launch {
            runCatching { repository.setSpecies(plantId, species) }
                .onSuccess { eventChannel.trySend("Art gespeichert: ${speciesLabel(species.scientificName, species.germanName)}") }
                .onFailure { eventChannel.trySend("Art konnte nicht gespeichert werden.") }
            syncFleet()
        }
    }

    fun addPlant(draft: NewPlantDraft) {
        viewModelScope.launch {
            val result = runCatching { repository.addPlant(draft) }
            if (result.isSuccess) {
                eventChannel.trySend("${draft.nickname.trim()} wurde zur Flotte hinzugefügt. 🌿")
                syncFleet()
            } else {
                eventChannel.trySend("Pflanze konnte nicht angelegt werden.")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            runCatching { fleetMutex.withLock { repository.clearAllData() } }
                .onSuccess {
                    _pendingPhotoPath.value = null
                    chatSelection.value = CHAT_DEFAULT
                    eventChannel.trySend("Alle Daten wurden gelöscht.")
                }
                .onFailure { eventChannel.trySend("Daten konnten nicht gelöscht werden.") }
            syncFleet()
        }
    }

    fun restoreDemoData() {
        viewModelScope.launch {
            runCatching { fleetMutex.withLock { repository.restoreDemoData() } }
                .onSuccess {
                    chatSelection.value = CHAT_DEFAULT
                    eventChannel.trySend("Demo-Daten wurden wiederhergestellt.")
                }
                .onFailure { eventChannel.trySend("Demo-Daten konnten nicht geladen werden.") }
            syncFleet()
        }
    }

    fun setTelegramConnected(value: Boolean) = settingsStore.setTelegramConnected(value)

    fun setRemindersEnabled(value: Boolean) = settingsStore.setRemindersEnabled(value)

    fun setQuietHoursEnabled(value: Boolean) = settingsStore.setQuietHoursEnabled(value)

    fun setPreferredShopKey(value: String) = settingsStore.setPreferredShopKey(value)

    fun setApiBaseUrl(value: String) {
        settingsStore.setApiBaseUrl(value)
        checkApiConnection()
    }

    fun setTelegramBotUsername(value: String) = settingsStore.setTelegramBotUsername(value)

    private fun PlantEntity.toCareContext(): PlantCareContext = PlantCareContext(
        nickname = nickname,
        scientificName = scientificName,
        waterAmountMl = waterAmountMl,
        waterIntervalDays = waterIntervalDays,
        light = light,
        substrate = substrate,
        fertilizeDays = fertilizeDays,
    )

    companion object {
        const val CHAT_GENERAL = "general"
        const val CHAT_PLANT_PREFIX = "plant:"
        const val CHAT_DEFAULT = "default"
        private const val API_RETRY_INTERVAL_MS = 10_000L
    }
}
