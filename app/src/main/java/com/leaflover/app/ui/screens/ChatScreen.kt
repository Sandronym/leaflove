package com.leaflover.app.ui.screens

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.leaflover.app.PendingPlantChatRetry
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import com.leaflover.app.data.MessageEntity
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.decodeProducts
import com.leaflover.app.data.docMessages
import com.leaflover.app.data.plantChatMessages
import com.leaflover.app.domain.AI_DISCLAIMER
import com.leaflover.app.domain.MessageKind
import com.leaflover.app.domain.MessageScopeType
import com.leaflover.app.domain.MessageSender
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.FloatingHausmeisterButton
import com.leaflover.app.ui.components.LocalBitmapCache
import com.leaflover.app.ui.components.LogoMark
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantAvatar
import com.leaflover.app.ui.components.ProductCard
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.rememberPhotoSourceController
import com.leaflover.app.ui.components.rememberPlantPainter
import com.leaflover.app.ui.formatChatTime
import com.leaflover.app.ui.theme.ChatPlantBubble
import com.leaflover.app.ui.theme.ChatUserBubble
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.CreamMuted
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass
import java.io.File

/** The Doc tab: one conversation about all plants. Header and floating input live in MainActivity. */
@Composable
fun DocScreen(
    plants: List<PlantEntity>,
    messages: List<MessageEntity>,
    isThinking: Boolean,
    onPickPrompt: (String) -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = remember(messages) { docMessages(messages) }
    val plantsById = remember(plants) { plants.associateBy { it.id.toString() } }
    val listState = rememberLazyListState()
    val totalItems = visible.size + if (isThinking) 1 else 0
    LaunchedEffect(totalItems) {
        if (totalItems > 0) listState.animateScrollToItem(totalItems - 1)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg)
            .imePadding(),
    ) {
        if (visible.isEmpty() && !isThinking) {
            ChatEmptyState(
                title = "Was fehlt deinen Pflanzen?",
                text = "Beschreibe ein Symptom, lege Ableger an, stell deine Gießtage ein oder hänge ein Foto an.",
                prompts = DOC_PROMPTS,
                onPrompt = onPickPrompt,
                bottomPadding = 96.dp,
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visible, key = { it.id }) { message ->
                    val plant = plantsById[message.scopeKey].takeIf { message.scopeType == MessageScopeType.PLANT.wire }
                    MessageRow(
                        message = message,
                        badge = plant?.nickname,
                        plant = plant,
                        onOpenProduct = onOpenProduct,
                        onOpenUrl = onOpenUrl,
                    )
                }
                if (isThinking) {
                    item(key = "doc-typing") {
                        TypingIndicatorRow(plantImageRes = null)
                    }
                }
            }
        }
    }
}

/** Chat with one plant, opened from its detail screen. */
@Composable
fun PlantChatScreen(
    plant: PlantEntity,
    messages: List<MessageEntity>,
    isThinking: Boolean,
    pendingPhotoPath: String?,
    pendingRetry: PendingPlantChatRetry? = null,
    onPreloadAi: () -> Unit = {},
    onRetryPending: () -> Unit = {},
    onDismissRetry: () -> Unit = {},
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onAttachPhoto: (Uri) -> Unit,
    onClearPendingPhoto: () -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Pre-warm Gemini DNS/TLS + available model list & custom personas immediately on chat open!
    LaunchedEffect(plant.id) {
        onPreloadAi()
    }
    val visible = remember(messages, plant) { plantChatMessages(messages, plant) }
    val species = remember(plant.scientificName, plant.germanName) {
        speciesLabel(plant.scientificName, plant.germanName)
    }
    val activeRetry = pendingRetry?.takeIf { it.plantId == plant.id }
    Box(modifier = modifier.fillMaxSize().background(ForestBg)) {
    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = plant.nickname,
            onBack = onBack,
            showDivider = true,
            leadingAfterLogo = {
                Spacer(Modifier.width(8.dp))
                PlantAvatar(imageRes = plant.imageRes, size = 38.dp)
            },
            modifier = Modifier.statusBarsPadding(),
        )
        Conversation(
            messages = visible,
            isThinking = isThinking,
            plant = plant,
            emptyTitle = "Plaudere mit ${plant.nickname}",
            emptyText = "${plant.nickname} ($species) spricht in der Ich-Perspektive, legt Ableger für dich an und liest geteilte Stammbäume ein.",
            placeholder = "Schreib ${plant.nickname} …",
            prompts = listOf(
                "Na ${plant.nickname}, wie ist die Stimmung an deinem Platz?",
                "Lege zwei Ableger von dir an!",
                "Verrate mir ein spannendes Geheimnis über deine Art",
                "Wollen wir im Frühling wieder Ableger abschneiden?",
                "Spürst du schon Durst oder passt deine Erde noch?",
            ),
            pendingPhotoPath = pendingPhotoPath,
            pendingRetry = activeRetry,
            onRetryPending = onRetryPending,
            onDismissRetry = onDismissRetry,
            onSendMessage = onSendMessage,
            onAttachPhoto = onAttachPhoto,
            onClearPendingPhoto = onClearPendingPhoto,
            onOpenProduct = onOpenProduct,
            onOpenUrl = onOpenUrl,
            onNotice = onNotice,
        )
    }
    FloatingHausmeisterButton(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 84.dp),
    )
    }
}

private val DOC_PROMPTS = listOf(
    "Welche Pflanzen brauchen heute etwas?",
    "Ich gieße am liebsten am Montag und Donnerstag",
    "Meine Blätter werden gelb – woran liegt's?",
    "Lege einen Ableger von Brian an",
)

@Composable
private fun ColumnScope.Conversation(
    messages: List<MessageEntity>,
    isThinking: Boolean,
    plant: PlantEntity,
    emptyTitle: String,
    emptyText: String,
    placeholder: String,
    prompts: List<String>,
    pendingPhotoPath: String?,
    pendingRetry: PendingPlantChatRetry?,
    onRetryPending: () -> Unit,
    onDismissRetry: () -> Unit,
    onSendMessage: (String) -> Unit,
    onAttachPhoto: (Uri) -> Unit,
    onClearPendingPhoto: () -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onNotice: (String) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val photoPicker = rememberPhotoSourceController(
        title = "Foto für ${plant.nickname}",
        onPicked = onAttachPhoto,
        onNotice = onNotice,
    )
    val listState = rememberLazyListState()
    val totalItems = messages.size + if (isThinking) 1 else 0
    LaunchedEffect(totalItems) {
        if (totalItems > 0) listState.animateScrollToItem(totalItems - 1)
    }
    val canSend = input.isNotBlank() || pendingPhotoPath != null

    Column(Modifier.fillMaxWidth().weight(1f).imePadding()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (messages.isEmpty() && !isThinking) {
                ChatEmptyState(
                    title = emptyTitle,
                    text = emptyText,
                    prompts = prompts,
                    onPrompt = { input = it },
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { message ->
                        MessageRow(
                            message = message,
                            badge = null,
                            plant = plant,
                            onOpenProduct = onOpenProduct,
                            onOpenUrl = onOpenUrl,
                        )
                    }
                    if (isThinking) {
                        item(key = "plant-typing") {
                            TypingIndicatorRow(plantImageRes = plant.imageRes)
                        }
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(20.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, ForestHeader))),
            )
        }
        if (pendingRetry != null && !isThinking) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ForestHeader)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ForestSurface)
                    .border(1.dp, Gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (pendingRetry.missingKey) "Gemini KI nicht aktiv" else "${plant.nickname} konnte KI nicht erreichen",
                        color = GoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = pendingRetry.error,
                        color = Sage,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!pendingRetry.missingKey) {
                    Spacer(Modifier.width(8.dp))
                    PillButton(
                        text = "Erneut",
                        icon = Icons.Outlined.Refresh,
                        onClick = onRetryPending,
                        height = 34.dp,
                        horizontalPadding = 10.dp,
                        fontSize = 11.5.sp,
                    )
                }
                Spacer(Modifier.width(4.dp))
                CircleIconButton(
                    icon = Icons.Outlined.Close,
                    onClick = onDismissRetry,
                    contentDescription = "Hinweis schließen",
                    tint = Sage,
                    size = 28.dp,
                    iconSize = 14.dp,
                )
            }
        }
        PlantChatInputArea(
            input = input,
            onInputChange = { input = it },
            placeholder = placeholder,
            pendingPhotoPath = pendingPhotoPath,
            canSend = canSend,
            onPickPhoto = { photoPicker.open() },
            onClearPendingPhoto = onClearPendingPhoto,
            onSend = {
                if (canSend) {
                    onSendMessage(input)
                    input = ""
                }
            },
        )
    }
}

/** WhatsApp-style three dancing dots inside an incoming chat bubble while AI is thinking. */
@Composable
private fun TypingIndicatorRow(
    plantImageRes: String?,
) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val dotOffsets = listOf(0, 160, 320).map { delayMs ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 960
                    0f at delayMs using FastOutSlowInEasing
                    -5.5f at (delayMs + 180) using FastOutSlowInEasing
                    0f at (delayMs + 380) using FastOutSlowInEasing
                    0f at 960
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "dotOffset_$delayMs",
        )
    }
    val dotAlphas = listOf(0, 160, 320).map { delayMs ->
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.45f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 960
                    0.45f at delayMs
                    1f at (delayMs + 180)
                    0.45f at (delayMs + 380)
                    0.45f at 960
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "dotAlpha_$delayMs",
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        IncomingAvatar(
            sender = if (plantImageRes == null) MessageSender.PLANTDOC else MessageSender.PLANT,
            plantImageRes = plantImageRes,
        )
        Spacer(Modifier.width(8.dp))
        val bubbleShape = RoundedCornerShape(
            topStart = 4.dp,
            topEnd = 18.dp,
            bottomStart = 18.dp,
            bottomEnd = 18.dp,
        )
        Row(
            modifier = Modifier
                .clip(bubbleShape)
                .background(ChatPlantBubble, bubbleShape)
                .border(1.dp, ForestCardBorder.copy(alpha = 0.45f), bubbleShape)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0..2) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            translationY = dotOffsets[i].value.dp.toPx()
                            alpha = dotAlphas[i].value
                        }
                        .clip(CircleShape)
                        .background(GoldBright),
                )
            }
        }
    }
}

@Composable
private fun ChatEmptyState(
    title: String,
    text: String,
    prompts: List<String>,
    onPrompt: (String) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp = 12.dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = bottomPadding),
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
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                prompts.forEach { prompt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .leafGlass(
                                shape = RoundedCornerShape(14.dp),
                                intensity = GlassIntensity.PILL,
                                borderWidth = 0.8.dp,
                                topRimGlow = false,
                            )
                            .clickable { onPrompt(prompt) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(prompt, color = GoldBright, fontSize = 13.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: MessageEntity,
    badge: String?,
    plant: PlantEntity?,
    onOpenProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val fromUser = message.sender == MessageSender.USER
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
                    modifier = Modifier.padding(end = 6.dp, bottom = 2.dp),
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
                    .padding(
                        start = if (hasPhoto) 6.dp else 12.dp,
                        end = if (hasPhoto) 6.dp else 11.dp,
                        top = if (hasPhoto) 6.dp else 9.dp,
                        bottom = 5.dp,
                    ),
            ) {
                if (hasPhoto) {
                    ChatPhoto(
                        photoKey = message.photoKey.orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(186.dp)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 10.dp)),
                    )
                    Spacer(Modifier.height(6.dp))
                    SelectionContainer {
                        Text(
                            text = message.text,
                            color = Cream,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                    UserMeta(
                        message = message,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                } else {
                    SelectionContainer {
                        Text(
                            text = message.text,
                            color = Cream,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        )
                    }
                    UserMeta(
                        message = message,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 1.dp),
                    )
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
                        modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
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
                            .leafGlass(
                                shape = bubbleShape,
                                intensity = GlassIntensity.SUBTLE,
                                borderWidth = 0.8.dp,
                                topRimGlow = false,
                            )
                            .padding(start = 13.dp, end = 11.dp, top = 9.dp, bottom = 5.dp),
                    ) {
                        SelectionContainer {
                            Text(
                                text = message.text,
                                color = Cream,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                            )
                        }
                        Text(
                            text = formatChatTime(message.createdAtEpochMs),
                            color = SageDim,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 1.dp),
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
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
        )
        Spacer(Modifier.width(3.dp))
        Icon(
            imageVector = Icons.Outlined.DoneAll,
            contentDescription = null,
            tint = Sage,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
private fun HealthCard(
    message: MessageEntity,
    onOpenProduct: (String) -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val category = message.productKey?.let { shopCategoryByKey(it) ?: SHOP_CATEGORIES.first() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .leafGlass(
                shape = shape,
                intensity = GlassIntensity.SUBTLE,
                accentOverride = Gold,
                borderWidth = 1.dp,
                topRimGlow = true,
            )
            .padding(13.dp),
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
                text = if (message.sender == MessageSender.PLANT) "Pflanzen-Einschätzung" else "PlantDoc AI",
                color = GoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        SelectionContainer {
            Column {
                Text(
                    text = message.diagnosisTitle ?: "Einschätzung",
                    color = Cream,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp,
                )
                if (message.diagnosisBody != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = message.diagnosisBody,
                        color = CreamMuted,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    )
                }
                if (message.treatmentTip != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Cream)) {
                                append("Tipp: ")
                            }
                            append(message.treatmentTip)
                        },
                        color = CreamMuted,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        }
        if (category != null) {
            Spacer(Modifier.height(10.dp))
            val ctaShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ctaShape)
                    .background(Gold, ctaShape)
                    .clickable { onOpenProduct(category.key) }
                    .padding(horizontal = 10.dp, vertical = 11.dp),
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
                    text = "${category.name} im Market ansehen",
                    color = OnGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(if (category != null) 5.dp else 10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$AI_DISCLAIMER · keine Diagnose",
                color = SageDim,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = formatChatTime(message.createdAtEpochMs),
                color = SageDim,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
            )
        }
    }
}

/**
 * Clean Plant Chat input bar: no `+` prompt button, camera/gallery inside the pill,
 * and Send button styled identically to the floating Lupe button.
 */
@Composable
private fun PlantChatInputArea(
    input: String,
    onInputChange: (String) -> Unit,
    placeholder: String,
    pendingPhotoPath: String?,
    canSend: Boolean,
    onPickPhoto: () -> Unit,
    onClearPendingPhoto: () -> Unit,
    onSend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForestHeader),
    ) {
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            val inputShape = RoundedCornerShape(24.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 46.dp, max = 104.dp)
                    .leafGlass(
                        shape = inputShape,
                        intensity = GlassIntensity.PILL,
                        borderWidth = 1.dp,
                        topRimGlow = false,
                    )
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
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
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPickPhoto),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Foto oder Kamera",
                        tint = if (pendingPhotoPath != null) Gold else Sage.copy(alpha = 0.55f),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            // Send button matching the unified frosted glass style of the "+" & Handwerker buttons.
            Box(
                modifier = Modifier
                    .shadow(6.dp, CircleShape)
                    .size(48.dp)
                    .leafGlass(
                        shape = CircleShape,
                        intensity = GlassIntensity.PILL,
                        accentOverride = Gold,
                        borderWidth = 1.dp,
                        topRimGlow = false,
                    )
                    .clickable(enabled = canSend, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Nachricht senden",
                    tint = if (canSend) Gold else Gold.copy(alpha = 0.55f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun ChatPhoto(
    photoKey: String,
    modifier: Modifier = Modifier,
    maxEdgePx: Int = 640,
) {
    val cleanPath = remember(photoKey) { photoKey.removePrefix("file://").trim() }
    val isLocalFile = cleanPath.startsWith("/")
    var bitmap by remember(cleanPath, maxEdgePx) {
        mutableStateOf(if (isLocalFile) LocalBitmapCache.peek(cleanPath, maxEdgePx) else null)
    }
    LaunchedEffect(cleanPath, maxEdgePx) {
        if (isLocalFile && bitmap == null) {
            bitmap = LocalBitmapCache.load(cleanPath, maxEdgePx)
        }
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = "Angehängtes Pflanzenfoto",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else if (isLocalFile) {
        Box(
            modifier = modifier.background(ForestSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = SageDim,
                modifier = Modifier.size(22.dp),
            )
        }
    } else {
        Image(
            painter = rememberPlantPainter(photoKey, maxEdgePx = maxEdgePx),
            contentDescription = "Pflanzenfoto",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}
