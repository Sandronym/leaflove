package com.leaflover.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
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
import com.leaflover.app.ui.components.CircleIconButton
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.formatChatTime
import com.leaflover.app.ui.theme.ChatUserBubble
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.Danger
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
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

/**
 * Offline feedback and note log ("Hausmeister") styled like the Doc chat.
 * Every note automatically records the tab/screen where Hausmeister was opened
 * and writes directly to a shareable .txt file.
 */
@Composable
fun HausmeisterScreen(
    originScreen: String,
    entries: List<HausmeisterEntry>,
    onAddNote: (screen: String, text: String) -> Unit,
    onUpdateNote: (id: Long, text: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onClearAll: () -> Unit,
    onPrepareExportFile: () -> File,
    onExportText: () -> String,
    onNotice: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<HausmeisterEntry?>(null) }
    var editDraft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) listState.animateScrollToItem(entries.lastIndex)
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val content = onExportText()
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Ziel konnte nicht geöffnet werden.")
        }.onSuccess {
            onNotice("Notizen als Textdatei gespeichert.")
        }.onFailure {
            onNotice("Textdatei konnte nicht gespeichert werden.")
        }
    }

    val shareNotes: () -> Unit = {
        runCatching {
            val file = onPrepareExportFile()
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "LeafLover Hausmeister-Notizen")
                putExtra(Intent.EXTRA_TEXT, onExportText())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Hausmeister-Notizen teilen"))
        }.onFailure {
            onNotice("Teilen ist auf diesem Gerät nicht verfügbar.")
        }
    }

    val canSend = input.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg)
            .navigationBarsPadding(),
    ) {
        ScreenHeader(
            title = "Hausmeister",
            onBack = onBack,
            showHausmeister = false,
            showSettings = false,
            showDivider = true,
            modifier = Modifier.statusBarsPadding(),
        ) {
            CircleIconButton(
                icon = Icons.Outlined.Share,
                onClick = shareNotes,
                contentDescription = "Notizen teilen",
            )
            Spacer(Modifier.width(8.dp))
            CircleIconButton(
                icon = Icons.Outlined.SaveAlt,
                onClick = { saveDocumentLauncher.launch(HausmeisterStore.TXT_FILE_NAME) },
                contentDescription = "Als Textdatei speichern",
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
            if (entries.isNotEmpty()) {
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
                    HausmeisterEmptyState(originScreen = originScreen)
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(entries, key = { it.id }) { entry ->
                            HausmeisterBubble(
                                entry = entry,
                                onEdit = {
                                    editingEntry = entry
                                    editDraft = entry.text
                                },
                                onDelete = { onDeleteNote(entry.id) },
                            )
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
                Text(
                    text = "${HausmeisterStore.TXT_FILE_NAME} · ${entries.size} ${if (entries.size == 1) "Eintrag" else "Einträge"} · lokal gespeichert",
                    color = Sage,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val inputShape = RoundedCornerShape(22.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp, max = 120.dp)
                            .clip(inputShape)
                            .background(ForestBg, inputShape)
                            .border(1.dp, ForestCardBorder, inputShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = Cream, fontSize = 15.sp, lineHeight = 20.sp),
                            cursorBrush = SolidColor(Gold),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send,
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (canSend) {
                                        onAddNote(originScreen, input)
                                        input = ""
                                    }
                                },
                            ),
                            decorationBox = { inner ->
                                if (input.isEmpty()) {
                                    Text(
                                        text = "Was ist dir aufgefallen? …",
                                        color = SageDim,
                                        fontSize = 15.sp,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (canSend) LeafGreen else ForestSurfaceHigh, CircleShape)
                            .clickable(enabled = canSend) {
                                onAddNote(originScreen, input)
                                input = ""
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Notiz speichern",
                            tint = if (canSend) OnGold else SageDim,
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

    if (confirmClear) {
        ForestDialog(onDismiss = { confirmClear = false }, title = "Alle Notizen löschen?") {
            Text(
                text = "Damit werden alle gespeicherten Hausmeister-Notizen aus der Datei entfernt.",
                color = Sage,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))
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
                        onClearAll()
                    },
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
private fun HausmeisterEmptyState(originScreen: String) {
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
            text = "Notizen für den Hausmeister",
            color = Cream,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Schreib hier einfach rein, wenn dir beim Testen ein Fehler, eine Idee oder ein Wunsch auffällt. Der aktuelle Bereich ($originScreen) und die Uhrzeit werden automatisch in einer Textdatei mitgeloggt.",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Oben rechts kannst du die Datei jederzeit teilen oder speichern.",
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            SelectionContainer {
                Text(
                    text = entry.text,
                    color = Cream,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.align(Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = formatChatTime(entry.createdAtEpochMs),
                    color = Sage,
                    fontSize = 11.sp,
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
