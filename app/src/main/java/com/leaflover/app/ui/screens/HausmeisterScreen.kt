package com.leaflover.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.leaflover.app.BuildConfig
import com.leaflover.app.data.HausmeisterEntry
import com.leaflover.app.data.HausmeisterStore
import com.leaflover.app.data.TroubleEntry
import com.leaflover.app.data.hausmeisterReplyFor
import com.leaflover.app.data.hausmeisterZipAttachmentRef
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.rememberPhotoSourceController
import com.leaflover.app.ui.formatChatTime
import com.leaflover.app.ui.theme.ChatUserBubble
import com.leaflover.app.ui.theme.ChipAmberBg
import com.leaflover.app.ui.theme.ChipAmberText
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.Danger
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream

/**
 * Offline feedback and note log ("Hausmeister") with screenshot attachments,
 * automatic Troubles log bundling, and one-tap `.zip` export & sharing.
 */
@Composable
fun HausmeisterScreen(
    originScreen: String,
    entries: List<HausmeisterEntry>,
    troubles: List<TroubleEntry> = emptyList(),
    showReplies: Boolean = true,
    onRepliesChange: (Boolean) -> Unit = {},
    onAddNote: (screen: String, text: String, attachments: List<String>) -> Unit,
    onImportScreenshot: suspend (Uri) -> String?,
    onUpdateNote: (id: Long, text: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onClearAll: (clearNotes: Boolean, clearScreenshots: Boolean, clearTroubles: Boolean) -> Unit,
    onPrepareZipFile: () -> File,
    onNotice: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val troublesCount = troubles.size
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    val pendingAttachments = remember { mutableStateListOf<String>() }
    var confirmClear by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showReportPreview by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<HausmeisterEntry?>(null) }
    var editDraft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) listState.animateScrollToItem(entries.lastIndex)
    }

    val photoPicker = rememberPhotoSourceController(
        title = "Screenshot / Foto anhängen",
        onPicked = { uri ->
            scope.launch {
                val savedPath = onImportScreenshot(uri)
                if (savedPath != null) {
                    pendingAttachments.add(savedPath)
                } else {
                    onNotice("Bild konnte nicht angehängt werden.")
                }
            }
        },
        onNotice = onNotice,
    )

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val zipFile = onPrepareZipFile()
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                FileInputStream(zipFile).use { inputStream -> inputStream.copyTo(out) }
                out.flush()
            } ?: error("Ziel konnte nicht geöffnet werden.")
        }.onSuccess {
            onNotice("Hausmeister-Paket (.zip) gespeichert.")
        }.onFailure {
            onNotice("ZIP-Paket konnte nicht gespeichert werden.")
        }
    }

    val shareZip: () -> Unit = {
        runCatching {
            val zipFile = onPrepareZipFile()
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                zipFile,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "LeafLover Hausmeister-Paket (.zip)")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "LeafLover Hausmeister-Notizen (${entries.size}), Troubles-Log ($troublesCount) & Screenshots im ZIP.",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Hausmeister-ZIP teilen"))
        }.onFailure {
            onNotice("Teilen ist auf diesem Gerät nicht verfügbar.")
        }
    }

    val canSend = input.isNotBlank() || pendingAttachments.isNotEmpty()
    val submitNote: () -> Unit = {
        if (canSend) {
            onAddNote(originScreen, input, pendingAttachments.toList())
            input = ""
            pendingAttachments.clear()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg)
            .navigationBarsPadding(),
    ) {
        ScreenHeader(
            title = "Hausmeister",
            onBack = onBack,
            useBackArrow = true,
            showHausmeister = false,
            showSettings = false,
            showDivider = true,
            modifier = Modifier.statusBarsPadding(),
        ) {
            CircleIconButton(
                icon = Icons.Outlined.Share,
                onClick = shareZip,
                contentDescription = "ZIP-Paket teilen",
            )
            Spacer(Modifier.width(8.dp))
            CircleIconButton(
                icon = Icons.Outlined.SaveAlt,
                onClick = { saveZipLauncher.launch(HausmeisterStore.ZIP_FILE_NAME) },
                contentDescription = "Als ZIP speichern",
            )
        }

        // Context bar showing the automatically logged screen/tab.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ForestSurface)
                .border(1.dp, ForestCardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Place,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Loggt mit: $originScreen",
                color = GoldBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (entries.isNotEmpty() || troublesCount > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Leeren",
                    color = Sage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { confirmClear = true }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (entries.isEmpty()) {
                    HausmeisterEmptyState(originScreen = originScreen, troublesCount = troublesCount)
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(entries, key = { it.id }) { entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HausmeisterBubble(
                                    entry = entry,
                                    onEdit = {
                                        editingEntry = entry
                                        editDraft = entry.text
                                    },
                                    onDelete = { onDeleteNote(entry.id) },
                                )
                                if (showReplies) {
                                    HausmeisterReplyBubble(
                                        text = hausmeisterReplyFor(entry.id),
                                    )
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, ForestHeader))),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ForestHeader),
            ) {
                val screenshotTotal = entries.sumOf { it.attachments.size }
                Text(
                    text = "ZIP: ${entries.size} Notizen · $screenshotTotal Screenshots · $troublesCount Troubles",
                    color = Sage,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                )
                if (pendingAttachments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pendingAttachments.forEachIndexed { idx, path ->
                            Box(modifier = Modifier.size(56.dp)) {
                                ChatPhoto(
                                    photoKey = path,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, Gold, RoundedCornerShape(10.dp)),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 4.dp, y = (-4).dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(ForestSurface, CircleShape)
                                        .border(1.dp, ForestCardBorder, CircleShape)
                                        .clickable { pendingAttachments.removeAt(idx) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Close, "Anhang entfernen", tint = Cream, modifier = Modifier.size(11.dp))
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // 3-dot menu left of the input pill -> opens the complete Hausmeister report preview!
                    Box {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ForestSurface, CircleShape)
                                .border(1.dp, ForestCardBorder, CircleShape)
                                .clickable { showMenu = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Hausmeister-Menü",
                                tint = Gold,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = ForestSurfaceHigh,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Bericht-Voransicht",
                                        color = Cream,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = Gold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showReportPreview = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (showReplies) "Hausmeister-Antworten: An" else "Hausmeister-Antworten: Aus",
                                        color = Cream,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Handyman,
                                        contentDescription = null,
                                        tint = if (showReplies) Gold else Sage,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onRepliesChange(!showReplies)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("ZIP-Paket teilen", color = Cream, fontSize = 14.sp) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Share, null, tint = Sage, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMenu = false
                                    shareZip()
                                },
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    val inputShape = RoundedCornerShape(22.dp)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp, max = 120.dp)
                            .clip(inputShape)
                            .background(ForestBg, inputShape)
                            .border(1.dp, ForestCardBorder, inputShape)
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(color = Cream, fontSize = 15.sp, lineHeight = 20.sp),
                            cursorBrush = SolidColor(Gold),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send,
                            ),
                            keyboardActions = KeyboardActions(onSend = { submitNote() }),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (input.isEmpty()) {
                                        Text(
                                            text = "Was ist dir aufgefallen? …",
                                            color = SageDim,
                                            fontSize = 14.5.sp,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { photoPicker.open() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Screenshot oder Foto anhängen",
                                tint = if (pendingAttachments.isNotEmpty()) Gold else Sage.copy(alpha = 0.6f),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ForestSurfaceHigh, CircleShape)
                            .border(1.dp, Gold.copy(alpha = if (canSend) 0.72f else 0.5f), CircleShape)
                            .clickable(enabled = canSend, onClick = submitNote),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Notiz speichern",
                            tint = if (canSend) Gold else Gold.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    val targetEdit = editingEntry
    if (targetEdit != null) {
        ForestDialog(onDismiss = { editingEntry = null }, title = "Notiz bearbeiten") {
            Text(
                text = "Bereich: ${targetEdit.screen}",
                color = Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(10.dp))
            ForestTextField(
                value = editDraft,
                onValueChange = { editDraft = it },
                label = "Notiz",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = "Abbrechen",
                    onClick = { editingEntry = null },
                    modifier = Modifier.weight(1f),
                    filled = false,
                    contentColor = Sage,
                    borderColor = ForestCardBorder,
                )
                PillButton(
                    text = "Speichern",
                    onClick = {
                        onUpdateNote(targetEdit.id, editDraft)
                        editingEntry = null
                    },
                    enabled = editDraft.isNotBlank(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showReportPreview) {
        HausmeisterReportPreviewDialog(
            entries = entries,
            troubles = troubles,
            onShareZip = {
                showReportPreview = false
                shareZip()
            },
            onDismiss = { showReportPreview = false },
        )
    }

    if (confirmClear) {
        val screenshotCount = remember(entries) { entries.sumOf { it.attachments.size } }
        var clearNotes by remember { mutableStateOf(true) }
        var clearScreenshots by remember { mutableStateOf(true) }
        var clearTroubles by remember { mutableStateOf(true) }
        val canClear = clearNotes || clearScreenshots || clearTroubles

        ForestDialog(onDismiss = { confirmClear = false }, title = "Hausmeister leeren?") {
            Text(
                text = "Wähle aus, was gelöscht werden soll:",
                color = Sage,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(10.dp))
            HausmeisterClearOptionRow(
                label = "Notizen",
                countLabel = "${entries.size}",
                checked = clearNotes,
                onCheckedChange = { clearNotes = it },
            )
            HausmeisterClearOptionRow(
                label = "Bilder & Screenshots",
                countLabel = "$screenshotCount",
                checked = clearScreenshots,
                onCheckedChange = { clearScreenshots = it },
            )
            HausmeisterClearOptionRow(
                label = "Troubles-Log",
                countLabel = "$troublesCount",
                checked = clearTroubles,
                onCheckedChange = { clearTroubles = it },
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = "Behalten",
                    onClick = { confirmClear = false },
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = "Leeren",
                    onClick = {
                        confirmClear = false
                        onClearAll(clearNotes, clearScreenshots, clearTroubles)
                    },
                    enabled = canClear,
                    modifier = Modifier.weight(1f),
                    filled = false,
                    contentColor = Danger,
                    borderColor = Danger.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun HausmeisterEmptyState(originScreen: String, troublesCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(ForestSurfaceHigh)
                .border(1.dp, Gold.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Handyman,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Notizen & Screenshots",
            color = Cream,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Notiere Fehler, Ideen oder hänge direkt Screenshots an. Bereich ($originScreen), Bilder und das Troubles-Log ($troublesCount) werden zusammen als .zip exportiert.",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Oben rechts kannst du jederzeit das komplette .zip-Paket teilen oder speichern.",
            color = GoldBright,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HausmeisterBubble(
    entry: HausmeisterEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 4.dp,
        bottomStart = 18.dp,
        bottomEnd = 18.dp,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = entry.screen,
            color = Gold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(end = 6.dp, bottom = 3.dp),
        )
        Column(
            modifier = Modifier
                .widthIn(max = 316.dp)
                .clip(bubbleShape)
                .background(ChatUserBubble, bubbleShape)
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            if (entry.attachments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entry.attachments.forEachIndexed { idx, path ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ChatPhoto(
                                photoKey = path,
                                modifier = Modifier
                                    .size(width = 110.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            )
                            Text(
                                text = hausmeisterZipAttachmentRef(entry.id, idx, path).substringAfter("/"),
                                color = Sage,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            SelectionContainer {
                Text(
                    text = entry.text,
                    color = Cream,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(
                modifier = Modifier.align(Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = formatChatTime(entry.createdAtEpochMs),
                    color = Sage,
                    fontSize = 10.sp,
                )
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Notiz bearbeiten",
                    tint = Gold,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onEdit),
                )
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Notiz löschen",
                    tint = SageDim,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onDelete),
                )
            }
        }
    }
}

/** UI-only caretaker acknowledgement bubble for conversational feel (never exported to .txt / .zip). */
@Composable
private fun HausmeisterReplyBubble(text: String) {
    val replyShape = RoundedCornerShape(
        topStart = 4.dp,
        topEnd = 18.dp,
        bottomStart = 18.dp,
        bottomEnd = 18.dp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(ForestSurfaceHigh)
                .border(1.dp, Gold.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Handyman,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Column(
            modifier = Modifier
                .widthIn(max = 296.dp)
                .clip(replyShape)
                .background(ForestSurface, replyShape)
                .border(1.dp, ForestCardBorder, replyShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Hausmeister",
                color = GoldBright,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            SelectionContainer {
                Text(
                    text = text,
                    color = Cream.copy(alpha = 0.92f),
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

/**
 * Full visual preview of the Hausmeister `.zip` report bundle showing all notes,
 * attached screenshot thumbnails, and captured Troubles log entries.
 */
@Composable
private fun HausmeisterReportPreviewDialog(
    entries: List<HausmeisterEntry>,
    troubles: List<TroubleEntry>,
    onShareZip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val screenshotCount = remember(entries) { entries.sumOf { it.attachments.size } }
    ForestDialog(onDismiss = onDismiss, title = "Hausmeister-Bericht") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ForestSurface)
                    .border(1.dp, Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "LeafLover ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        color = GoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${entries.size} Notizen · $screenshotCount Bilder · ${troubles.size} Troubles",
                        color = Sage,
                        fontSize = 11.5.sp,
                    )
                }
            }

            // Section 1: Notes & Screenshots
            Text(
                text = "NOTIZEN & BILDER (${entries.size})",
                color = Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            if (entries.isEmpty()) {
                Text("Noch keine Hausmeister-Notizen vorhanden.", color = Sage, fontSize = 12.5.sp)
            } else {
                entries.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestBg)
                            .border(1.dp, ForestCardBorder, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.screen,
                                color = GoldBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = formatChatTime(entry.createdAtEpochMs),
                                color = SageDim,
                                fontSize = 10.sp,
                            )
                        }
                        SelectionContainer {
                            Text(
                                text = entry.text,
                                color = Cream,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                            )
                        }
                        if (entry.attachments.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                entry.attachments.forEachIndexed { idx, path ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ChatPhoto(
                                            photoKey = path,
                                            maxEdgePx = 280,
                                            modifier = Modifier
                                                .size(width = 96.dp, height = 74.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                                        )
                                        Text(
                                            text = hausmeisterZipAttachmentRef(entry.id, idx, path).substringAfter("/"),
                                            color = SageDim,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ForestDivider)

            // Section 2: Troubles-Log
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = ChipAmberText,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "TROUBLES-LOG (${troubles.size})",
                    color = ChipAmberText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            }
            if (troubles.isEmpty()) {
                Text("Keine KI-Troubles protokolliert – alles lief sauber.", color = Sage, fontSize = 12.5.sp)
            } else {
                troubles.forEach { t ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestBg)
                            .border(1.dp, ForestCardBorder, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = t.category,
                                color = ChipAmberText,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ChipAmberBg)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = t.source,
                                color = GoldBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatChatTime(t.createdAtEpochMs),
                                color = SageDim,
                                fontSize = 10.sp,
                            )
                        }
                        Text(
                            text = "Grund: ${t.reason}",
                            color = Cream,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        if (t.userMessage.isNotBlank()) {
                            Text(
                                text = "User: ${t.userMessage}",
                                color = Sage,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        if (t.assistantReply.isNotBlank()) {
                            Text(
                                text = "Antwort: ${t.assistantReply}",
                                color = SageDim,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = "Schließen",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    filled = false,
                    contentColor = Sage,
                    borderColor = ForestCardBorder,
                )
                PillButton(
                    text = "ZIP teilen",
                    icon = Icons.Outlined.Share,
                    onClick = onShareZip,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HausmeisterClearOptionRow(
    label: String,
    countLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = Gold,
                uncheckedColor = Sage,
                checkmarkColor = ForestBg,
            ),
        )
        Text(
            text = label,
            color = Cream,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = countLabel,
            color = SageDim,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
}
