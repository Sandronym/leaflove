package com.leaflover.app.ui.screens

import com.leaflover.app.domain.speciesLabel
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.ChatChannel
import com.leaflover.app.data.MessageEntity
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.decodeProducts
import com.leaflover.app.data.filterMessagesForMode
import com.leaflover.app.data.scopeBadgeFor
import com.leaflover.app.domain.AI_DISCLAIMER
import com.leaflover.app.domain.ChatMode
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.LogoMark
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantAvatar
import com.leaflover.app.ui.components.ProductCard
import com.leaflover.app.ui.components.rememberPlantPainter
import com.leaflover.app.ui.formatChatTime
import com.leaflover.app.ui.theme.ChatPlantBubble
import com.leaflover.app.ui.theme.ChatUserBubble
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.CreamMuted
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestBgDeep
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.LeafGreen
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import java.io.File

@Composable
fun ChatScreen(
    plants: List<PlantEntity>,
    messages: List<MessageEntity>,
    channel: ChatChannel,
    selectedPlant: PlantEntity?,
    pendingPhotoPath: String?,
    mode: ChatMode,
    onModeChange: (ChatMode) -> Unit,
    onSelectPlant: (Long?) -> Unit,
    onSendMessage: (String, Boolean) -> Unit,
    onAttachPhoto: (Uri) -> Unit,
    onClearPendingPhoto: () -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var showSuggestions by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) onAttachPhoto(uri)
    }

    val visibleMessages = remember(messages, channel, mode) {
        filterMessagesForMode(messages, channel, mode)
    }
    val prompts = remember(mode, channel, plants) { quickPrompts(mode, channel, selectedPlant?.nickname) }
    val inputPlaceholder = when {
        mode == ChatMode.CHAT && selectedPlant != null -> "Schreib ${selectedPlant.nickname}..."
        mode == ChatMode.PLANTDOC && selectedPlant != null ->
            "Symptom oder Frage an PlantDoc AI..."
        mode == ChatMode.PLANTDOC -> "Allgemeine Frage an PlantDoc AI..."
        else -> "Nachricht schreiben..."
    }
    val listState = rememberLazyListState()

    LaunchedEffect(visibleMessages.size, channel, mode) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    val canSend = input.isNotBlank() || pendingPhotoPath != null
    val sendAction: () -> Unit = {
        if (canSend) {
            onSendMessage(input, mode == ChatMode.PLANTDOC)
            input = ""
            showSuggestions = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg)
            .imePadding(),
    ) {
        ChatHeader(
            selectedPlant = selectedPlant,
            onInfo = { showInfoDialog = true },
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "channel:general") {
                ChannelChip(
                    text = "Allgemein",
                    selected = channel is ChatChannel.General,
                    onClick = { onSelectPlant(null) },
                )
            }
            items(plants, key = { "channel:${it.id}" }) { plant ->
                ChannelChip(
                    text = plant.nickname,
                    selected = channel is ChatChannel.Plant && channel.plantId == plant.id,
                    onClick = { onSelectPlant(plant.id) },
                )
            }
        }

        ModeToggle(
            mode = mode,
            onModeChange = onModeChange,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        if (mode == ChatMode.PLANTDOC) {
            PlantDocBanner(
                channel = channel,
                count = visibleMessages.size,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        } else {
            Spacer(Modifier.height(2.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                visibleMessages.isEmpty() -> {
                    ChatEmptyState(
                        title = if (mode == ChatMode.PLANTDOC) {
                            if (selectedPlant != null) "Noch keine PlantDoc-Nachrichten" else "PlantDoc AI"
                        } else {
                            "Noch keine Nachrichten"
                        },
                        text = if (mode == ChatMode.PLANTDOC) {
                            if (selectedPlant != null) {
                                "Beschreibe ein Symptom, stelle eine Pflegefrage oder hänge ein Foto an – PlantDoc AI antwortet zu ${selectedPlant.nickname}. $AI_DISCLAIMER."
                            } else {
                                "Stelle PlantDoc AI eine allgemeine Pflanzenfrage, beschreibe ein Symptom oder hänge ein Foto an. $AI_DISCLAIMER."
                            }
                        } else if (selectedPlant != null) {
                            "Schreib ${selectedPlant.nickname} direkt – die Pflanze antwortet in ihrer eigenen Stimme. Für Gesundheitsfragen und Fotos wechselst du oben zu PlantDoc AI."
                        } else {
                            "Hier schreibst du allgemeine Nachrichten an PlantBuddy – zum Beispiel zur Pflege deiner Zimmerpflanzen."
                        },
                        prompts = prompts,
                        onPrompt = {
                            input = it
                            showSuggestions = false
                        },
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            items = visibleMessages,
                            key = { _, message -> message.id },
                        ) { _, message ->
                            MessageRow(
                                message = message,
                                channel = channel,
                                plant = selectedPlant,
                                onOpenProduct = onOpenProduct,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        }

        ChatInputArea(
            input = input,
            onInputChange = { input = it },
            placeholder = inputPlaceholder,
            mode = mode,
            pendingPhotoPath = pendingPhotoPath,
            canSend = canSend,
            showSuggestions = showSuggestions,
            prompts = prompts,
            onToggleSuggestions = { showSuggestions = !showSuggestions },
            onPickPrompt = {
                input = it
                showSuggestions = false
            },
            onPickPhoto = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onClearPendingPhoto = onClearPendingPhoto,
            onSend = sendAction,
        )
    }

    if (showInfoDialog) {
        ForestDialog(onDismiss = { showInfoDialog = false }, title = "Chat & PlantDoc") {
            Text(
                "Nachrichten werden je nach Kontext einer Pflanze, ihrer Gattung oder dir als Nutzer zugeordnet. In einem Pflanzentchat siehst du deshalb auch passende Gattungs- und Allgemein-Hinweise.",
                color = Sage,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Im Chat mit einer Pflanze antwortet die Pflanze selbst in der Ich-Perspektive. PlantDoc AI ist der Gesundheitsmodus für Einschätzungen und Fotos und ersetzt keine fachliche Beratung. $AI_DISCLAIMER.",
                color = Sage,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Gieß-Erinnerungen werden separat als Reminder gespeichert und erscheinen nicht als Chatnachricht.",
                color = GoldBright,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(16.dp))
            PillButton(
                text = "Verstanden",
                onClick = { showInfoDialog = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ChatHeader(
    selectedPlant: PlantEntity?,
    onInfo: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForestHeader),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoMark(Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = selectedPlant?.nickname ?: "Allgemein",
                    color = Cream,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 21.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(LeafGreen),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = selectedPlant?.let { "${speciesLabel(it.scientificName, it.germanName)} · ${it.room}" }
                            ?: "Chats & Gesundheitsverlauf",
                        color = Sage,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            CircleIconButton(
                icon = Icons.Outlined.Info,
                onClick = onInfo,
                contentDescription = "Über Chat und PlantDoc",
                size = 32.dp,
                iconSize = 16.dp,
            )
        }
        HorizontalDivider(color = ForestDivider, thickness = 1.dp)
    }
}

@Composable
private fun ChannelChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Gold else ForestSurface, shape)
            .border(1.dp, if (selected) Gold else ForestCardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = OnGold,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = if (selected) OnGold else Sage,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ModeToggle(
    mode: ChatMode,
    onModeChange: (ChatMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(ForestBgDeep, outerShape)
            .border(1.dp, ForestCardBorder, outerShape)
            .padding(3.dp),
    ) {
        ModeSegment(
            text = "Chat",
            selected = mode == ChatMode.CHAT,
            onClick = { onModeChange(ChatMode.CHAT) },
            modifier = Modifier.weight(1f),
        )
        ModeSegment(
            text = "PlantDoc AI",
            selected = mode == ChatMode.PLANTDOC,
            onClick = { onModeChange(ChatMode.PLANTDOC) },
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.AutoAwesome,
        )
    }
}

@Composable
private fun ModeSegment(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) ForestSurfaceHigh else Color.Transparent, shape)
            .then(if (selected) Modifier.border(1.dp, Gold.copy(alpha = 0.8f), shape) else Modifier)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = if (selected) GoldBright else CreamMuted,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (icon != null) {
            Spacer(Modifier.width(5.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Gold else CreamMuted,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun PlantDocBanner(
    channel: ChatChannel,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .border(1.dp, Gold.copy(alpha = 0.35f), shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = Gold,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(7.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (channel is ChatChannel.Plant) {
                    "PlantDoc AI · $count Nachrichten"
                } else {
                    "PlantDoc AI · allgemeiner Chat"
                },
                color = GoldBright,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "$AI_DISCLAIMER · nur zur Orientierung",
                color = Sage,
                fontSize = 10.sp,
                lineHeight = 13.sp,
            )
        }
    }
}

@Composable
private fun ChatEmptyState(
    title: String,
    text: String,
    prompts: List<String>,
    onPrompt: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(ForestSurfaceHigh)
                .border(1.dp, Gold.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LogoMark(Modifier.size(32.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = Cream,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = text,
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
        if (prompts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                prompts.forEach { prompt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestSurface)
                            .border(1.dp, ForestCardBorder, RoundedCornerShape(12.dp))
                            .clickable { onPrompt(prompt) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(prompt, color = GoldBright, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: MessageEntity,
    channel: ChatChannel,
    plant: PlantEntity?,
    onOpenProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val fromUser = message.sender == MessageSender.USER
    val badge = scopeBadgeFor(message, channel)
    val products = remember(message.productsJson) { decodeProducts(message.productsJson) }

    if (fromUser) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
        ) {
            if (badge != null) {
                Text(
                    text = badge,
                    color = SageDim,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(end = 6.dp, bottom = 3.dp),
                )
            }
            val bubbleShape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 4.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp,
            )
            val hasPhoto = message.kind == MessageKind.PHOTO_QUESTION && message.photoKey != null
            Column(
                modifier = Modifier
                    .widthIn(max = 312.dp)
                    .clip(bubbleShape)
                    .background(ChatUserBubble, bubbleShape)
                    .padding(if (hasPhoto) 6.dp else 12.dp),
            ) {
                if (hasPhoto) {
                    ChatPhoto(
                        photoKey = message.photoKey.orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(186.dp)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 10.dp)),
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = message.text,
                        color = Cream,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    UserMeta(
                        message = message,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                } else {
                    Text(
                        text = message.text,
                        color = Cream,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    UserMeta(message = message, modifier = Modifier.align(Alignment.End))
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            IncomingAvatar(
                sender = message.sender,
                plantImageRes = plant?.imageRes,
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                if (badge != null) {
                    Text(
                        text = badge,
                        color = SageDim,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 3.dp),
                    )
                }
                if (message.kind == MessageKind.HEALTH_CARD) {
                    HealthCard(message = message, onOpenProduct = onOpenProduct)
                } else {
                    val bubbleShape = RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp,
                    )
                    Column(
                        modifier = Modifier
                            .clip(bubbleShape)
                            .background(ChatPlantBubble, bubbleShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = message.text,
                            color = Cream,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatChatTime(message.createdAtEpochMs),
                            color = SageDim,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
                products.forEach { product ->
                    Spacer(Modifier.height(8.dp))
                    ProductCard(product = product, onOpen = onOpenUrl)
                }
            }
        }
    }
}

@Composable
private fun IncomingAvatar(
    sender: String,
    plantImageRes: String?,
) {
    if (plantImageRes == null) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(ForestSurfaceHigh)
                .border(1.dp, Gold.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LogoMark(Modifier.size(24.dp))
        }
        return
    }
    Box(contentAlignment = Alignment.BottomEnd) {
        PlantAvatar(imageRes = plantImageRes, size = 36.dp)
        if (sender == MessageSender.PLANTDOC) {
            Box(
                modifier = Modifier
                    .offset(x = 7.dp, y = 5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Gold)
                    .border(2.dp, ForestBg, RoundedCornerShape(50))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "AI",
                    color = OnGold,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun UserMeta(
    message: MessageEntity,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = formatChatTime(message.createdAtEpochMs),
            color = Sage,
            fontSize = 11.sp,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Outlined.DoneAll,
            contentDescription = null,
            tint = Sage,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun HealthCard(
    message: MessageEntity,
    onOpenProduct: (String) -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val category = shopCategoryByKey(message.productKey) ?: SHOP_CATEGORIES.first()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestSurface, shape)
            .border(1.dp, Gold.copy(alpha = 0.65f), shape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "PlantDoc AI",
                color = GoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = message.diagnosisTitle ?: "Einschätzung",
            color = Cream,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 23.sp,
        )
        if (message.diagnosisBody != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = message.diagnosisBody,
                color = CreamMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
        if (message.treatmentTip != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Cream)) {
                        append("Tipp: ")
                    }
                    append(message.treatmentTip)
                },
                color = CreamMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        val ctaShape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ctaShape)
                .background(Gold, ctaShape)
                .clickable { onOpenProduct(category.key) }
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Outlined.LocalFlorist,
                contentDescription = null,
                tint = OnGold,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${category.name} im Shop ansehen",
                color = OnGold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$AI_DISCLAIMER · keine Diagnose",
                color = SageDim,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = formatChatTime(message.createdAtEpochMs),
                color = SageDim,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun ChatInputArea(
    input: String,
    onInputChange: (String) -> Unit,
    placeholder: String,
    mode: ChatMode,
    pendingPhotoPath: String?,
    canSend: Boolean,
    showSuggestions: Boolean,
    prompts: List<String>,
    onToggleSuggestions: () -> Unit,
    onPickPrompt: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onClearPendingPhoto: () -> Unit,
    onSend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForestHeader),
    ) {
        HorizontalDivider(color = ForestDivider, thickness = 1.dp)
        if (pendingPhotoPath != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChatPhoto(
                    photoKey = pendingPhotoPath,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Foto angehängt",
                        color = GoldBright,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Wird mit deiner nächsten Nachricht gesendet.",
                        color = Sage,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                    )
                }
                CircleIconButton(
                    icon = Icons.Outlined.Close,
                    onClick = onClearPendingPhoto,
                    contentDescription = "Foto entfernen",
                    tint = Sage,
                    size = 28.dp,
                    iconSize = 14.dp,
                )
            }
        }
        if (showSuggestions && prompts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(prompts) { prompt ->
                    val chipShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(ForestSurface, chipShape)
                            .border(1.dp, ForestCardBorder, chipShape)
                            .clickable { onPickPrompt(prompt) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(prompt, color = GoldBright, fontSize = 11.sp)
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            CircleIconButton(
                icon = Icons.Outlined.PhotoCamera,
                onClick = onPickPhoto,
                contentDescription = "Foto anhängen",
                tint = Gold,
                backgroundColor = Color.Transparent,
                borderColor = Color.Transparent,
                size = 34.dp,
                iconSize = 19.dp,
            )
            CircleIconButton(
                icon = Icons.Outlined.AddCircleOutline,
                onClick = onToggleSuggestions,
                contentDescription = "Schnellantworten",
                tint = Gold,
                backgroundColor = Color.Transparent,
                borderColor = Color.Transparent,
                size = 34.dp,
                iconSize = 19.dp,
            )
            Spacer(Modifier.width(2.dp))
            val inputShape = RoundedCornerShape(20.dp)
            BasicTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp, max = 88.dp)
                    .clip(inputShape)
                    .background(ForestSurface, inputShape)
                    .border(1.dp, ForestCardBorder, inputShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                textStyle = TextStyle(color = Cream, fontSize = 14.sp, lineHeight = 19.sp),
                cursorBrush = SolidColor(Gold),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = SageDim,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Spacer(Modifier.width(4.dp))
            CircleIconButton(
                icon = Icons.AutoMirrored.Outlined.Send,
                onClick = onSend,
                contentDescription = "Nachricht senden",
                tint = if (canSend) OnGold else SageDim,
                backgroundColor = if (canSend) Gold else ForestSurfaceHigh,
                borderColor = Color.Transparent,
                size = 38.dp,
                iconSize = 18.dp,
            )
        }
    }
}

@Composable
fun ChatPhoto(
    photoKey: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(photoKey) {
        runCatching {
            val file = File(photoKey.removePrefix("file://"))
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Angehängtes Pflanzenfoto",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Image(
            painter = rememberPlantPainter(photoKey),
            contentDescription = "Pflanzenfoto",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

private fun quickPrompts(mode: ChatMode, channel: ChatChannel, plantName: String? = null): List<String> {
    if (mode == ChatMode.PLANTDOC) {
        if (channel is ChatChannel.General) {
            return listOf(
                "Wie gieße ich Zimmerpflanzen richtig?",
                "Meine Blätter werden gelb",
                "Ich habe kleine Tierchen entdeckt",
            )
        }
        return listOf(
            "Warum wird mein Blatt braun?",
            "Meine Pflanze hat gelbe Blätter",
            "Ich habe kleine Tierchen entdeckt",
            "Meine Blätter rollen sich ein",
        )
    }
    if (channel is ChatChannel.General) {
        return listOf(
            "Wie gieße ich Zimmerpflanzen richtig?",
            "Welcher Standort ist ideal?",
            "Wie oft sollte ich düngen?",
        )
    }
    val name = plantName ?: "Pflanze"
    return listOf(
        "Hey $name, wie geht's?",
        "Hast du Durst?",
        "Wie oft sollte ich gießen?",
        "Wer bist du?",
    )
}
