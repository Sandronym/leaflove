package com.leaflover.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leaflover.app.data.AppSettings
import com.leaflover.app.data.GeminiApiClient
import com.leaflover.app.data.GeminiHealth
import com.leaflover.app.data.HausmeisterEntry
import com.leaflover.app.data.HausmeisterStore
import com.leaflover.app.data.LeafLoverRepository
import com.leaflover.app.data.MarketAiSearchResult
import com.leaflover.app.data.MessageEntity
import com.leaflover.app.data.NameTakenException
import com.leaflover.app.data.NewPlantDraft
import com.leaflover.app.data.PlantEdit
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ProductStore
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.SettingsStore
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.data.docMessages
import com.leaflover.app.data.plantChatMessages
import com.leaflover.app.data.plantPhotoDir
import com.leaflover.app.data.recommendedProductsForCategory
import com.leaflover.app.data.toEntity
import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.CareSuggestion
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageScopes
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.PlantCareContext
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.apiPlantChatReplyFor
import com.leaflover.app.domain.geminiPlantDocReplyFor
import com.leaflover.app.domain.hiddenPriorityFor
import com.leaflover.app.domain.isHealthRelevant
import com.leaflover.app.domain.parseSeasonalReminder
import com.leaflover.app.domain.plantChatReplyFor
import com.leaflover.app.domain.plantDocReplyFor
import com.leaflover.app.domain.plannerEvents
import com.leaflover.app.notifications.ReminderNotifications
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
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

data class ApiConnectionState(
    val checking: Boolean = false,
    val connected: Boolean = false,
    val model: String? = null,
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
    private val geminiClient = GeminiApiClient()
    private val productStore = ProductStore(application)
    private val hausmeisterStore = HausmeisterStore(application)

    private val _products = MutableStateFlow<List<ShopProduct>>(emptyList())
    val products: StateFlow<List<ShopProduct>> = _products.asStateFlow()

    val hausmeisterEntries: StateFlow<List<HausmeisterEntry>> = hausmeisterStore.entries

    private val _pendingPhotoPath = MutableStateFlow<String?>(null)
    val pendingPhotoPath: StateFlow<String?> = _pendingPhotoPath.asStateFlow()

    private val _apiConnection = MutableStateFlow(initialConnectionState(settingsStore.settings.value))
    val apiConnection: StateFlow<ApiConnectionState> = _apiConnection.asStateFlow()
    private var apiCheckJob: Job? = null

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
            runCatching { ReminderNotifications.scheduleNext(getApplication()) }
            val currentSettings = settingsStore.settings.value
            if (currentSettings.aiEnabled && currentSettings.hasGeminiKey) {
                checkGeminiConnection(silent = true)
            }
        }
        viewModelScope.launch {
            val bundled = runCatching { productStore.load() }.getOrDefault(emptyList())
            _products.value = bundled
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

    /** Sends to PlantDoc, or to the plant itself if [plantId] is given. */
    fun sendMessage(rawText: String, plantId: Long? = null) {
        val text = rawText.trim()
        val photoPath = _pendingPhotoPath.value
        if (text.isEmpty() && photoPath == null) return

        val snapshot = uiState.value
        val plant = plantId?.let { id -> snapshot.plants.firstOrNull { it.id == id } }
        val isPlantChat = plant != null
        val settings = settingsStore.settings.value
        val priorHistory = if (plant != null) {
            plantChatMessages(snapshot.messages, plant)
        } else {
            docMessages(snapshot.messages)
        }

        viewModelScope.launch {
            runCatching {
                val hasPhoto = photoPath != null
                val effectiveText = text.ifBlank { "Was hat meine Pflanze? 🔍" }
                val healthRelevant = hasPhoto || isHealthRelevant(effectiveText)
                val scope = plant?.let { MessageScopes.plant(it.id) } ?: MessageScopes.user()
                val chatMode = if (isPlantChat) ChatMode.CHAT else ChatMode.PLANTDOC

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

                val allPlants = repository.allPlants()
                val currentEvents = plannerEvents(allPlants, snapshot.reminders, snapshot.vacations)
                val todayEpochDay = repository.todayEpochDay()

                val geminiResult = if (settings.aiEnabled && settings.hasGeminiKey) {
                    if (plant != null) {
                        geminiClient.askPlantChat(
                            apiKey = settings.geminiApiKey,
                            model = settings.geminiModel,
                            plant = plant,
                            userText = effectiveText,
                            photoPath = photoPath,
                            events = currentEvents,
                            history = priorHistory,
                            todayEpochDay = todayEpochDay,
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
                        )
                    }
                } else {
                    null
                }

                if (geminiResult?.usedModel != null) {
                    if (geminiResult.usedModel != settings.geminiModel) {
                        settingsStore.setGeminiModel(geminiResult.usedModel)
                    }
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
                    eventChannel.trySend("${geminiResult.error} (lokale Antwort aktiv)")
                }

                val geminiReminders = geminiResult?.reminders.orEmpty()
                val localSeasonal = if (isPlantChat && geminiReminders.isEmpty()) {
                    parseSeasonalReminder(effectiveText)
                } else {
                    null
                }

                var remindersChanged = false
                if (geminiReminders.isNotEmpty()) {
                    geminiReminders.forEach { rem ->
                        val targetPlant = allPlants.firstOrNull {
                            rem.plantName.isNotBlank() && it.nickname.equals(rem.plantName, ignoreCase = true)
                        } ?: plant ?: allPlants.firstOrNull()
                        if (targetPlant != null) {
                            repository.addCustomReminder(
                                plantId = targetPlant.id,
                                kind = rem.kind.ifBlank { ReminderKind.SEASONAL },
                                dueAtEpochMs = rem.dueAtEpochMs,
                                note = rem.note,
                            )
                            remindersChanged = true
                            eventChannel.trySend("Erinnerung „${rem.note}“ für ${targetPlant.nickname} gespeichert. 📅")
                        }
                    }
                } else if (plant != null && localSeasonal != null) {
                    repository.addCustomReminder(
                        plantId = plant.id,
                        kind = ReminderKind.SEASONAL,
                        dueAtEpochMs = localSeasonal.dueAtEpochMs,
                        note = localSeasonal.note,
                    )
                    remindersChanged = true
                    eventChannel.trySend("Erinnerung „${localSeasonal.note}“ gespeichert. 📅")
                }
                if (remindersChanged) rescheduleReminders()

                val remoteText = geminiResult?.text?.takeIf { it.isNotBlank() }
                val reply = when {
                    remoteText != null && isPlantChat -> apiPlantChatReplyFor(
                        input = effectiveText,
                        replyText = remoteText,
                        hasPhoto = hasPhoto,
                    )
                    remoteText != null -> geminiPlantDocReplyFor(
                        input = effectiveText,
                        replyText = remoteText,
                        diagnosisTitle = geminiResult.healthCard?.title,
                        diagnosisBody = geminiResult.healthCard?.body,
                        treatmentTip = geminiResult.healthCard?.tip,
                        productCategory = geminiResult.productCategory,
                        hasPhoto = hasPhoto,
                    )
                    plant != null -> {
                        delay(180)
                        plantChatReplyFor(
                            input = effectiveText,
                            context = plant.toCareContext(),
                            seasonalReminder = localSeasonal,
                        )
                    }
                    else -> {
                        delay(180)
                        plantDocReplyFor(
                            input = effectiveText,
                            context = null,
                            hasPhoto = hasPhoto,
                        )
                    }
                }

                val attachedProducts = if (!isPlantChat) {
                    val category = geminiResult?.productCategory ?: reply.productKey
                    recommendedProductsForCategory(
                        products = _products.value,
                        categoryKey = category,
                        preferredShopKey = settings.preferredShopKey,
                        limit = 2,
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
            }.onFailure {
                eventChannel.trySend("Nachricht konnte nicht gesendet werden.")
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
                settingsStore.setGeminiModel(health.model)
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

    fun savePlant(plantId: Long, edit: PlantEdit) {
        viewModelScope.launch {
            runCatching { repository.editPlant(plantId, edit) }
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
        if (!settings.aiEnabled || !settings.hasGeminiKey) return null
        return geminiClient.suggestCare(settings.geminiApiKey, settings.geminiModel, facts)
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
                .onSuccess {
                    eventChannel.trySend("Termin gespeichert. 📅")
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Termin konnte nicht gespeichert werden.") }
        }
    }

    fun recordWatering(plantId: Long, epochDay: Long, ml: Int) {
        viewModelScope.launch {
            runCatching { repository.recordWatering(plantId, epochDay, ml) }
                .onSuccess { plant ->
                    plant?.let { eventChannel.trySend("${it.nickname}: Gießen eingetragen. 💧") }
                    rescheduleReminders()
                }
                .onFailure { eventChannel.trySend("Gießen konnte nicht eingetragen werden.") }
        }
    }

    fun addVacation(startEpochDay: Long, endEpochDay: Long) {
        viewModelScope.launch {
            runCatching { repository.addVacation(startEpochDay, endEpochDay) }
                .onSuccess { eventChannel.trySend("Urlaub eingetragen. ☀️") }
                .onFailure { eventChannel.trySend("Urlaub konnte nicht gespeichert werden.") }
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
            val result = runCatching { repository.addPlant(draft) }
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

    fun addHausmeisterNote(screen: String, text: String) {
        viewModelScope.launch {
            runCatching { hausmeisterStore.addEntry(screen, text) }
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

    fun clearHausmeisterNotes() {
        viewModelScope.launch {
            runCatching { hausmeisterStore.clearAll() }
                .onSuccess { eventChannel.trySend("Hausmeister-Notizen geleert.") }
        }
    }

    fun hausmeisterExportFile(): File = hausmeisterStore.exportFile()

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

    fun setPreferredShopKey(value: String) = settingsStore.setPreferredShopKey(value)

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
