package com.leavelover.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leavelover.app.data.AppSettings
import com.leavelover.app.data.ChatChannel
import com.leavelover.app.data.LeaveLoverRepository
import com.leavelover.app.data.MessageEntity
import com.leavelover.app.data.NewPlantDraft
import com.leavelover.app.data.PlantEntity
import com.leavelover.app.data.ReminderEntity
import com.leavelover.app.data.SettingsStore
import com.leavelover.app.data.toChatChannel
import com.leavelover.app.data.toEntity
import com.leavelover.app.domain.MessageKind
import com.leavelover.app.domain.MessageScopes
import com.leavelover.app.domain.MessageSender
import com.leavelover.app.domain.PlantCareContext
import com.leavelover.app.domain.hiddenPriorityFor
import com.leavelover.app.domain.isHealthRelevant
import com.leavelover.app.domain.plantDocReplyFor
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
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

data class LeaveLoverUiState(
    val plants: List<PlantEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val chatSelection: String = "default",
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val selectedChatPlant: PlantEntity? = null,
    val chatChannel: ChatChannel = ChatChannel.General,
)

class LeaveLoverViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LeaveLoverRepository(application)
    private val settingsStore = SettingsStore(application)

    private val chatSelection = MutableStateFlow(CHAT_DEFAULT)
    private val _pendingPhotoPath = MutableStateFlow<String?>(null)
    val pendingPhotoPath: StateFlow<String?> = _pendingPhotoPath.asStateFlow()

    private val eventChannel = Channel<String>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<LeaveLoverUiState> = combine(
        repository.plants,
        repository.reminders,
        repository.messages,
        settingsStore.settings,
        chatSelection,
    ) { plants, reminders, messages, settings, selection ->
        val selectedPlant = resolveSelectedPlant(plants, selection)
        LeaveLoverUiState(
            plants = plants,
            reminders = reminders,
            messages = messages,
            settings = settings,
            chatSelection = selection,
            todayEpochDay = LocalDate.now().toEpochDay(),
            selectedChatPlant = selectedPlant,
            chatChannel = selectedPlant?.toChatChannel() ?: ChatChannel.General,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LeaveLoverUiState())

    init {
        viewModelScope.launch {
            runCatching { repository.ensureSeedData() }
                .onFailure { postEvent("Daten konnten nicht geladen werden.") }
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

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        val photoPath = _pendingPhotoPath.value
        if (text.isEmpty() && photoPath == null) return

        val (channel, plant) = currentChannelAndPlant()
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

                val userMessage = MessageEntity(
                    scopeType = scope.type.wire,
                    scopeKey = scope.key,
                    sender = MessageSender.USER,
                    text = effectiveText,
                    createdAtEpochMs = System.currentTimeMillis(),
                    healthRelevant = healthRelevant,
                    // Hidden marker: persisted for ordering/context, never shown in the UI.
                    priority = hiddenPriorityFor(effectiveText, healthRelevant),
                    kind = if (hasPhoto) MessageKind.PHOTO_QUESTION else MessageKind.TEXT,
                    photoKey = photoPath,
                )
                repository.insertMessage(userMessage)
                _pendingPhotoPath.value = null

                delay(600)

                val reply = plantDocReplyFor(
                    input = effectiveText,
                    context = plant?.toCareContext(),
                    hasPhoto = hasPhoto,
                )
                repository.insertMessage(
                    reply.toEntity(scope = scope, createdAt = System.currentTimeMillis()),
                )
            }.onFailure {
                eventChannel.trySend("Nachricht konnte nicht gesendet werden.")
            }
        }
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
            }
        }
    }

    fun snoozeToEvening(plantId: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeToEvening(plantId) }.getOrNull()
            if (plant != null && target != null) {
                eventChannel.trySend("Erinnerung für ${plant.nickname} auf 18:00 verschoben.")
            }
        }
    }

    fun snoozeLater(plantId: Long) {
        viewModelScope.launch {
            val plant = uiState.value.plants.firstOrNull { it.id == plantId }
            val target = runCatching { repository.snoozeLater(plantId) }.getOrNull()
            if (plant != null && target != null) {
                eventChannel.trySend("Erinnerung für ${plant.nickname} auf morgen 09:00 verschoben.")
            }
        }
    }

    fun addPlant(draft: NewPlantDraft) {
        viewModelScope.launch {
            val result = runCatching { repository.addPlant(draft) }
            if (result.isSuccess) {
                eventChannel.trySend("${draft.nickname.trim()} wurde zur Flotte hinzugefügt. 🌿")
            } else {
                eventChannel.trySend("Pflanze konnte nicht angelegt werden.")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            runCatching { repository.clearAllData() }
                .onSuccess {
                    _pendingPhotoPath.value = null
                    chatSelection.value = CHAT_DEFAULT
                    eventChannel.trySend("Alle Daten wurden gelöscht.")
                }
                .onFailure { eventChannel.trySend("Daten konnten nicht gelöscht werden.") }
        }
    }

    fun restoreDemoData() {
        viewModelScope.launch {
            runCatching { repository.restoreDemoData() }
                .onSuccess {
                    chatSelection.value = CHAT_DEFAULT
                    eventChannel.trySend("Demo-Daten wurden wiederhergestellt.")
                }
                .onFailure { eventChannel.trySend("Demo-Daten konnten nicht geladen werden.") }
        }
    }

    fun setTelegramConnected(value: Boolean) = settingsStore.setTelegramConnected(value)

    fun setRemindersEnabled(value: Boolean) = settingsStore.setRemindersEnabled(value)

    fun setQuietHoursEnabled(value: Boolean) = settingsStore.setQuietHoursEnabled(value)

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
    }
}
