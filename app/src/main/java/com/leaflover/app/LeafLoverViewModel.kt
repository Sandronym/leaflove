package com.leaflover.app

import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.CareSuggestion
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.data.NameTakenException
import com.leaflover.app.data.PlantEdit
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.data.plantPhotoDir
import android.graphics.Matrix
import android.media.ExifInterface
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
    val vacations: List<VacationEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
)

class LeafLoverViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LeafLoverRepository(application)
    private val settingsStore = SettingsStore(application)
    private val apiClient = PlantBuddyApiClient()
    private val productStore = ProductStore(application)
    private val fleetMutex = Mutex()

    private val _products = MutableStateFlow<List<ShopProduct>>(emptyList())
    val products: StateFlow<List<ShopProduct>> = _products.asStateFlow()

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
        repository.vacations,
        settingsStore.settings,
    ) { plants, reminders, messages, vacations, settings ->
        LeafLoverUiState(
            plants = plants,
            reminders = reminders,
            messages = messages,
            vacations = vacations,
            settings = settings,
            todayEpochDay = LocalDate.now().toEpochDay(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LeafLoverUiState())

    init {
        viewModelScope.launch {
            runCatching { repository.ensureSeedData() }
                .onFailure { postEvent("Daten konnten nicht geladen werden.") }
            runCatching { repository.deleteUnusedPhotos() }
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

    fun postEvent(message: String) {
        eventChannel.trySend(message)
    }

    /** Sends to PlantDoc, or to the plant itself if [plantId] is given. */
    fun sendMessage(rawText: String, plantId: Long? = null) {
        val text = rawText.trim()
        val photoPath = _pendingPhotoPath.value
        if (text.isEmpty() && photoPath == null) return

        val plant = plantId?.let { id -> uiState.value.plants.firstOrNull { it.id == id } }
        val channel = plant?.toChatChannel() ?: ChatChannel.General
        val plantDocMode = plant == null
        val settings = settingsStore.settings.value
        viewModelScope.launch {
            runCatching {
                val hasPhoto = photoPath != null
                val effectiveText = text.ifBlank { "Was hat meine Pflanze? 🔍" }
                val healthRelevant = hasPhoto || isHealthRelevant(effectiveText)
                val scope = plant?.let { MessageScopes.plant(it.id) } ?: MessageScopes.user()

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
                val isPlantChat = plant != null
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
                    plant != null -> {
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
                            context = null,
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
            val path = runCatching { withContext(Dispatchers.IO) {
                    savePickedPhoto(uri, File(getApplication<Application>().filesDir, "chat_photos"), "chat", 1400)
                } }.getOrNull()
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

        // Cameras store the rotation separately; without this, photos lie on their side.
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
        val ops = repository.pendingOps()
        val confirmed = repository.changesToConfirm()
        val result = apiClient.syncFleet(
            baseUrl = settings.apiBaseUrl,
            plants = repository.allPlants(),
            ops = ops,
            confirmedChanges = confirmed,
            planner = repository.currentPlannerEvents(),
        ) ?: return@withLock false
        if (ops.isNotEmpty()) repository.forgetOps(ops.size)
        if (confirmed.isNotEmpty()) repository.forgetConfirmed(confirmed)
        // Waterings still use the names the app sent, so they come before renames.
        for (watering in result.waterings) {
            runCatching { repository.applyWatering(watering.nickname, watering.epochDay) }
        }
        for (change in result.changes) {
            runCatching { repository.applyServerChange(change) }
        }
        for (item in result.newPlants) {
            val name = item.draft.nickname
            if (repository.allPlants().any { it.nickname.equals(name, ignoreCase = true) }) continue
            if (runCatching { repository.addPlant(item.draft) }.isFailure) continue
            item.lastWateredEpochDay?.let { runCatching { repository.applyWatering(name, it) } }
            eventChannel.trySend("$name gehört jetzt zur Family. 🌿")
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

    fun savePlant(plantId: Long, edit: PlantEdit) {
        viewModelScope.launch {
            runCatching { fleetMutex.withLock { repository.editPlant(plantId, edit) } }
                .onSuccess { eventChannel.trySend("${edit.nickname.trim()} gespeichert.") }
                .onFailure {
                    eventChannel.trySend(
                        if (it is NameTakenException) it.message.orEmpty() else "Änderungen konnten nicht gespeichert werden.",
                    )
                }
            syncFleet()
        }
    }

    fun deletePlant(plantId: Long) {
        viewModelScope.launch {
            runCatching { fleetMutex.withLock { repository.deletePlant(plantId) } }
                .onSuccess { plant -> plant?.let { eventChannel.trySend("${it.nickname} wurde gelöscht.") } }
                .onFailure { eventChannel.trySend("Pflanze konnte nicht gelöscht werden.") }
            syncFleet()
        }
    }

    suspend fun suggestCare(facts: CareFacts): Map<CareField, CareSuggestion>? {
        val settings = settingsStore.settings.value
        if (!settings.telegramConnected || settings.apiBaseUrl.isBlank()) return null
        return apiClient.suggestCare(settings.apiBaseUrl, facts)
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

    fun addPlannerEntry(plantId: Long, kind: String, note: String, epochDays: List<Long>) {
        viewModelScope.launch {
            runCatching { epochDays.forEach { repository.addPlannerEntry(plantId, kind, note, it) } }
                .onSuccess { eventChannel.trySend("Termin gespeichert. 📅") }
                .onFailure { eventChannel.trySend("Termin konnte nicht gespeichert werden.") }
            syncFleet()
        }
    }

    fun recordWatering(plantId: Long, epochDay: Long, ml: Int) {
        viewModelScope.launch {
            runCatching { fleetMutex.withLock { repository.recordWatering(plantId, epochDay, ml) } }
                .onSuccess { plant -> plant?.let { eventChannel.trySend("${it.nickname}: Gießen eingetragen. 💧") } }
                .onFailure { eventChannel.trySend("Gießen konnte nicht eingetragen werden.") }
            syncFleet()
        }
    }

    fun addVacation(startEpochDay: Long, endEpochDay: Long) {
        viewModelScope.launch {
            runCatching { repository.addVacation(startEpochDay, endEpochDay) }
                .onSuccess { eventChannel.trySend("Urlaub eingetragen. ☀️") }
                .onFailure { eventChannel.trySend("Urlaub konnte nicht gespeichert werden.") }
            syncFleet()
        }
    }

    fun deletePlannerEvent(event: PlannerEvent) {
        viewModelScope.launch {
            runCatching {
                if (event.isVacation) repository.deleteVacation(event.id) else repository.deleteReminder(event.id)
            }.onFailure { eventChannel.trySend("Termin konnte nicht entfernt werden.") }
            syncFleet()
        }
    }

    fun addPlant(draft: NewPlantDraft) {
        viewModelScope.launch {
            val result = runCatching { repository.addPlant(draft) }
            if (result.isSuccess) {
                eventChannel.trySend("${draft.nickname.trim()} gehört jetzt zur Family. 🌿")
                syncFleet()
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
            runCatching { fleetMutex.withLock { repository.clearAllData() } }
                .onSuccess {
                    _pendingPhotoPath.value = null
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
        private const val API_RETRY_INTERVAL_MS = 10_000L
    }
}
