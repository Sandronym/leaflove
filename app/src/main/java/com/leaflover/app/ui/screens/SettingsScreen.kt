package com.leaflover.app.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Texture
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.ApiConnectionState
import com.leaflover.app.BuildConfig
import com.leaflover.app.data.AppSettings
import com.leaflover.app.domain.WateringSchedule
import com.leaflover.app.notifications.ReminderNotifications
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.FloatingHausmeisterButton
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.GoldSwitch
import com.leaflover.app.ui.components.LogoMark
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PolaroidVisualConfig
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.SettingsRow
import com.leaflover.app.ui.components.SwipePhysicsConfig
import com.leaflover.app.ui.components.WoodBackboardId
import com.leaflover.app.ui.components.WoodPresetSwatch
import com.leaflover.app.ui.components.rememberLeafPagerFlingBehavior
import com.leaflover.app.ui.openExternalUrl
import com.leaflover.app.ui.theme.AppThemeId
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.Danger
import com.leaflover.app.ui.theme.DangerBg
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestBgDeep
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestDivider
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass
import kotlin.math.roundToInt

private const val GOOGLE_AI_STUDIO_URL = "https://aistudio.google.com/apikey"

@Composable
fun SettingsScreen(
    settings: AppSettings,
    apiConnection: ApiConnectionState,
    plantCount: Int,
    messageCount: Int,
    hideSensitiveSettings: Boolean,
    onSelectTheme: (String) -> Unit,
    onSelectWoodBackboard: (String) -> Unit = {},
    onUpdateSwipePhysics: (SwipePhysicsConfig) -> Unit = {},
    onLockSwipePhysics: () -> Unit = {},
    onUpdatePolaroidVisual: (PolaroidVisualConfig) -> Unit = {},
    onLockPolaroidVisual: () -> Unit = {},
    onHausmeisterRepliesChange: (Boolean) -> Unit = {},
    onSelectWateringDays: (Set<Int>) -> Unit,
    onAiEnabledChange: (Boolean) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onCheckGemini: () -> Unit,
    onRemindersChange: (Boolean) -> Unit,
    onQuietHoursChange: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onRescheduleReminders: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activeTheme = remember(settings.themeKey) { AppThemeId.fromKey(settings.themeKey) }
    val activeWood = remember(settings.woodBackboardKey) { WoodBackboardId.fromKey(settings.woodBackboardKey) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showWoodDialog by remember { mutableStateOf(false) }
    var showSwipePhysicsDialog by remember { mutableStateOf(false) }
    var showPolaroidDialog by remember { mutableStateOf(false) }
    var showWateringDaysDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var apiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var hasNotifPermission by remember {
        mutableStateOf(ReminderNotifications.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted && ReminderNotifications.hasNotificationPermission(context)
        if (hasNotifPermission) onRescheduleReminders()
    }

    Box(modifier = modifier.fillMaxSize().background(ForestBg)) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Einstellungen",
            onBack = onBack,
            showSettings = false,
            modifier = Modifier.statusBarsPadding(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 16.dp, bottom = 96.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ForestCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp),
                glass = true,
            ) {
                SettingsRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "PlantDoc KI (Gemini)",
                    subtitle = when {
                        !settings.aiEnabled -> "Deaktiviert · lokale Antworten"
                        !settings.hasGeminiKey -> if (hideSensitiveSettings) "Lokale Antworten aktiv" else "Kein API-Key · lokale Antworten aktiv"
                        apiConnection.checking -> "Prüfe Verbindung…"
                        apiConnection.connected -> if (hideSensitiveSettings) "Aktiv · verbunden" else "Aktiv · ${apiConnection.model ?: settings.geminiModel}"
                        else -> if (hideSensitiveSettings) "Aktiv · offline/lokal" else apiConnection.message
                    },
                    onClick = {
                        if (!hideSensitiveSettings) {
                            apiKeyDraft = settings.geminiApiKey
                            showAiDialog = true
                            if (settings.hasGeminiKey && !apiConnection.connected) onCheckGemini()
                        } else {
                            onAiEnabledChange(!settings.aiEnabled)
                        }
                    },
                ) {
                    GoldSwitch(
                        checked = settings.aiEnabled,
                        onCheckedChange = onAiEnabledChange,
                    )
                }
                HorizontalDivider(
                    color = ForestDivider,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsRow(
                    icon = Icons.Outlined.Palette,
                    title = "Theme: ${activeTheme.title}",
                    subtitle = activeTheme.subtitle,
                    onClick = { showThemeDialog = true },
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                }
                HorizontalDivider(
                    color = ForestDivider,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsRow(
                    icon = Icons.Outlined.Texture,
                    title = "Holz-Hintergrund: ${activeWood.title}",
                    subtitle = "${activeWood.subtitle} · unabhängig vom Theme",
                    onClick = { showWoodDialog = true },
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                }
                if (!settings.swipePhysicsLocked) {
                    HorizontalDivider(
                        color = ForestDivider,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Tune,
                        title = "Wisch-Physik (Tabs & Pflanzen)",
                        subtitle = "Härte ${(settings.swipePhysics.hardness * 100).roundToInt()}% · Tempo ${(settings.swipePhysics.acceleration * 100).roundToInt()}% · Bremse ${(settings.swipePhysics.deceleration * 100).roundToInt()}%",
                        onClick = { showSwipePhysicsDialog = true },
                    ) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                    }
                }
                if (!settings.polaroidVisualLocked) {
                    HorizontalDivider(
                        color = ForestDivider,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    val visual = settings.polaroidVisual
                    SettingsRow(
                        icon = Icons.Outlined.Tune,
                        title = "Polaroid- & Sticker-Optik",
                        subtitle = "Sticker ${(visual.tapeLengthScale * 100).roundToInt()}% × ${(visual.tapeWidthScale * 100).roundToInt()}% · Winkel ±${visual.polaroidAngleVariationDeg.roundToInt()}° · Info ${(visual.plantInfoOpacity * 100).roundToInt()}%",
                        onClick = { showPolaroidDialog = true },
                    ) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                    }
                }
                HorizontalDivider(
                    color = ForestDivider,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsRow(
                    icon = Icons.Outlined.Handyman,
                    title = "Hausmeister-Antworten",
                    subtitle = if (settings.hausmeisterRepliesEnabled) {
                        "Aktiv · kurze Bestätigungen unter neuen Notizen"
                    } else {
                        "Deaktiviert"
                    },
                    onClick = { onHausmeisterRepliesChange(!settings.hausmeisterRepliesEnabled) },
                ) {
                    GoldSwitch(
                        checked = settings.hausmeisterRepliesEnabled,
                        onCheckedChange = onHausmeisterRepliesChange,
                    )
                }
                HorizontalDivider(
                    color = ForestDivider,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsRow(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Gießtage",
                    subtitle = if (settings.preferredWateringDays.isEmpty()) {
                        "Flexibel (alle Tage) · exakte Intervalle"
                    } else {
                        "${WateringSchedule.formatDaysSummary(settings.preferredWateringDays)} · Gießen & Ableger geblockt"
                    },
                    onClick = { showWateringDaysDialog = true },
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                }
                HorizontalDivider(
                    color = ForestDivider,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsRow(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Erinnerungen & Ruhezeit",
                    subtitle = if (settings.remindersEnabled) {
                        "Aktiv · Ruhezeit ${if (settings.quietHoursEnabled) "22:00–07:00" else "aus"}"
                    } else {
                        "Deaktiviert"
                    },
                    onClick = {
                        hasNotifPermission = ReminderNotifications.hasNotificationPermission(context)
                        showReminderDialog = true
                    },
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                }
                HorizontalDivider(
                    color = ForestDivider,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsRow(
                    icon = Icons.Outlined.Shield,
                    title = "Datenschutz & Speicher",
                    subtitle = "$plantCount Pflanzen · $messageCount Nachrichten · lokal",
                    onClick = { showPrivacyDialog = true },
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SageDim)
                }
            }

            ForestCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = ForestSurface,
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "Gut zu wissen",
                    color = GoldBright,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                KnowledgeRow(
                    icon = Icons.Outlined.CheckCircle,
                    text = "PlantDoc und Pflanzen-Chats sprechen direkt mit Google Gemini, sobald dein eigener API-Key hinterlegt ist.",
                )
                Spacer(Modifier.height(8.dp))
                KnowledgeRow(
                    icon = Icons.Outlined.NotificationsActive,
                    text = "Gieß- und Planer-Erinnerungen laufen lokal über Android-Benachrichtigungen – ganz ohne Server oder Telegram.",
                )
                Spacer(Modifier.height(8.dp))
                KnowledgeRow(
                    icon = Icons.Outlined.Shield,
                    text = "Alle Pflanzendaten und Hausmeister-Notizen bleiben auf diesem Gerät. KI-Einschätzungen sind ohne Gewähr.",
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LogoMark(Modifier.size(44.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "LeafLover ${BuildConfig.VERSION_NAME}",
                    color = Sage,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "${activeTheme.title} · Standalone Android-App",
                    color = SageDim,
                    fontSize = 11.sp,
                )
            }
        }
    }
    FloatingHausmeisterButton(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 20.dp),
    )
    }

    if (showAiDialog) {
        ForestDialog(onDismiss = { showAiDialog = false }, title = "PlantDoc KI (Gemini)") {
            Text(
                text = "Die App spricht direkt mit Google Gemini – für den Plant Doc, Foto-Diagnosen, Pflegevorschläge und den Chat mit deinen Pflanzen. Ohne API-Key antworten Doc und Pflanzen lokal.",
                color = Sage,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ForestSurface)
                    .padding(12.dp),
            ) {
                Text(
                    text = when {
                        apiConnection.checking -> "Prüfe API-Key…"
                        apiConnection.connected -> "Gemini bereit"
                        settings.hasGeminiKey -> "Nicht verbunden"
                        else -> "Noch kein API-Key hinterlegt"
                    },
                    color = if (apiConnection.connected) GoldBright else Sage,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = apiConnection.message,
                    color = Sage,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
            ApiKeyField(
                label = "Gemini API-Key",
                value = apiKeyDraft,
                placeholder = "AIza…",
                visible = showApiKey,
                onToggleVisible = { showApiKey = !showApiKey },
                onValueChange = { apiKeyDraft = it },
            )
            Spacer(Modifier.height(12.dp))
            PillButton(
                text = "Speichern & prüfen",
                onClick = { onSaveGeminiApiKey(apiKeyDraft) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            PillButton(
                text = "Kostenlosen API-Key erstellen",
                onClick = { openExternalUrl(context, GOOGLE_AI_STUDIO_URL) },
                icon = Icons.Outlined.OpenInNew,
                modifier = Modifier.fillMaxWidth(),
                filled = false,
                contentColor = GoldBright,
                borderColor = Gold.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (settings.hasGeminiKey || apiKeyDraft.isNotBlank()) {
                    PillButton(
                        text = "Key löschen",
                        onClick = {
                            apiKeyDraft = ""
                            onSaveGeminiApiKey("")
                        },
                        modifier = Modifier.weight(1f),
                        filled = false,
                        contentColor = Danger,
                        borderColor = Danger.copy(alpha = 0.6f),
                    )
                }
                PillButton(
                    text = "Schließen",
                    onClick = { showAiDialog = false },
                    modifier = Modifier.weight(1f),
                    filled = false,
                    contentColor = Sage,
                    borderColor = ForestCardBorder,
                )
            }
        }
    }

    if (showThemeDialog) {
        ForestDialog(onDismiss = { showThemeDialog = false }, title = "Theme wählen") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeId.entries.forEach { theme ->
                    val selected = theme == activeTheme
                    val p = theme.palette
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) ForestBgDeep else ForestSurface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) Gold else ForestCardBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { onSelectTheme(theme.key) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Live swatch trio showing background, surface and primary accent.
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(p.bg, CircleShape)
                                    .border(1.dp, p.cardBorder, CircleShape),
                            )
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(p.surfaceHigh, CircleShape)
                                    .border(1.dp, p.cardBorder, CircleShape),
                            )
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(p.gold, CircleShape),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = theme.title + if (theme.isLight) " (Hell)" else "",
                                color = Cream,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = theme.subtitle,
                                color = Sage,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        if (selected) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = "Ausgewählt",
                                tint = Gold,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            PillButton(
                text = "Fertig",
                onClick = { showThemeDialog = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showWoodDialog) {
        WoodBackboardDialog(
            selected = activeWood,
            onSelect = {
                onSelectWoodBackboard(it.key)
                showWoodDialog = false
            },
            onDismiss = { showWoodDialog = false },
        )
    }

    if (showSwipePhysicsDialog && !settings.swipePhysicsLocked) {
        SwipePhysicsDialog(
            physics = settings.swipePhysics,
            onChange = onUpdateSwipePhysics,
            onFreezeAndHide = {
                showSwipePhysicsDialog = false
                onLockSwipePhysics()
            },
            onDismiss = { showSwipePhysicsDialog = false },
        )
    }
    if (showPolaroidDialog && !settings.polaroidVisualLocked) {
        PolaroidVisualDialog(
            config = settings.polaroidVisual,
            onChange = onUpdatePolaroidVisual,
            onFreezeAndHide = {
                onLockPolaroidVisual()
                showPolaroidDialog = false
            },
            onDismiss = { showPolaroidDialog = false },
        )
    }

    if (showWateringDaysDialog) {
        var draftDays by remember(settings.preferredWateringDays) { mutableStateOf(settings.preferredWateringDays) }
        ForestDialog(onDismiss = { showWateringDaysDialog = false }, title = "Feste Gießtage") {
            Text(
                text = "Wähle deine liebsten Wochentage (z. B. Mo & Do). Alle Gieß- und Ableger-Intervalle werden automatisch an den nächsten gewählten Tag angepasst („ca. alle X Tage“) und rund um Urlaube geblockt. Behandlungen bleiben immer exakt an ihrem Tag.",
                color = Sage,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                (1..7).forEach { iso ->
                    val active = iso in draftDays
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) Gold else ForestSurface)
                            .border(
                                1.dp,
                                if (active) GoldBright else ForestCardBorder,
                                RoundedCornerShape(11.dp),
                            )
                            .clickable {
                                draftDays = if (active) draftDays - iso else draftDays + iso
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = WateringSchedule.shortLabel(iso),
                            color = if (active) OnGold else Cream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Auswahl: ${WateringSchedule.formatDaysSummary(draftDays)}",
                color = GoldBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = "Flexibel",
                    onClick = { draftDays = emptySet() },
                    modifier = Modifier.weight(1f),
                    filled = false,
                    contentColor = Sage,
                    borderColor = ForestCardBorder,
                )
                PillButton(
                    text = "Übernehmen",
                    onClick = {
                        onSelectWateringDays(draftDays)
                        showWateringDaysDialog = false
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showReminderDialog) {
        ForestDialog(onDismiss = { showReminderDialog = false }, title = "Erinnerungen & Ruhezeit") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Android-Benachrichtigungen", color = Cream, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Gieß- & Planer-Erinnerungen direkt aufs Handy", color = Sage, fontSize = 12.sp)
                }
                GoldSwitch(
                    checked = settings.remindersEnabled,
                    onCheckedChange = onRemindersChange,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Ruhezeit", color = Cream, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Keine Hinweise zwischen 22:00 und 07:00", color = Sage, fontSize = 12.sp)
                }
                GoldSwitch(
                    checked = settings.quietHoursEnabled,
                    onCheckedChange = onQuietHoursChange,
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ForestSurface)
                    .padding(12.dp),
            ) {
                Text(
                    text = if (hasNotifPermission) {
                        "Benachrichtigungen sind erlaubt ✓"
                    } else {
                        "Benachrichtigungen sind noch nicht erlaubt"
                    },
                    color = if (hasNotifPermission) GoldBright else Danger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "LeafLover erinnert dich direkt per Android-Benachrichtigung an fällige Pflanzen und Planer-Termine – mit „Gegossen“-Knopf direkt in der Meldung.",
                    color = Sage,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(Modifier.height(10.dp))
                PillButton(
                    text = "Benachrichtigungen erlauben",
                    onClick = {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            PillButton(
                text = "Test-Benachrichtigung senden",
                onClick = {
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestNotification()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                filled = false,
                contentColor = GoldBright,
                borderColor = Gold.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(10.dp))
            PillButton(
                text = "Fertig",
                onClick = { showReminderDialog = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showPrivacyDialog) {
        ForestDialog(onDismiss = { showPrivacyDialog = false }, title = "Datenschutz & Speicher") {
            Text(
                text = "Alle Pflanzen, Erinnerungen, Chatverläufe, Fotos und Hausmeister-Notizen liegen ausschließlich lokal auf diesem Gerät. Nur wenn PlantDoc KI aktiviert und verbunden ist, werden Chatnachrichten und angehängte Fotos direkt an Google Gemini gesendet.",
                color = Sage,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ForestSurface)
                    .border(1.dp, ForestCardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "Aktuell lokal gespeichert: $plantCount Pflanzen · $messageCount Chatnachrichten.",
                    color = Cream,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sensible Verwaltungs- und Löschaktionen sind zum Schutz vor versehentlichem Datenverlust im Service-Bereich geschützt.",
                    color = Sage,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            PillButton(
                text = "Schließen",
                onClick = { showPrivacyDialog = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ApiKeyField(
    label: String,
    value: String,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    onValueChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, color = Sage, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(ForestBgDeep, shape)
                .border(1.dp, ForestCardBorder, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(color = Cream, fontSize = 14.sp),
                cursorBrush = SolidColor(Gold),
                singleLine = true,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(text = placeholder, color = SageDim, fontSize = 13.sp, maxLines = 1)
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (visible) "Key verbergen" else "Key anzeigen",
                tint = Sage,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onToggleVisible),
            )
        }
    }
}

@Composable
private fun KnowledgeRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Gold,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SwipePhysicsDialog(
    physics: SwipePhysicsConfig,
    onChange: (SwipePhysicsConfig) -> Unit,
    onFreezeAndHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    val previewPager = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val previewFling = rememberLeafPagerFlingBehavior(previewPager, physics)
    val previewLabels = remember { listOf("Links testen ←", "Hier wischen ↔", "→ Rechts testen") }

    ForestDialog(onDismiss = onDismiss, title = "Wisch-Physik") {
        Text(
            text = "Steuert das Wischgefühl beim Wechseln zwischen den Haupt-Tabs und beim Side-Slide zwischen deinen Pflanzen.",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(12.dp))

        // Live swipe sandbox directly inside the dialog to feel changes immediately!
        HorizontalPager(
            state = previewPager,
            flingBehavior = previewFling,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            pageSpacing = 10.dp,
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .leafGlass(
                        shape = RoundedCornerShape(16.dp),
                        intensity = GlassIntensity.CARD,
                        accentOverride = if (page == 1) Gold else null,
                        borderWidth = 1.dp,
                        topRimGlow = true,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = previewLabels[page],
                    color = Cream,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        SwipePhysicsSliderRow(
            title = "Härte (Einrasten)",
            hint = "Niedrig = kippt leicht um · Hoch = fester Widerstand",
            value = physics.hardness,
            onValueChange = { onChange(physics.copy(hardness = it)) },
        )
        Spacer(Modifier.height(10.dp))
        SwipePhysicsSliderRow(
            title = "Beschleunigung",
            hint = "Sanftes Gleiten bis blitzschneller Zug",
            value = physics.acceleration,
            onValueChange = { onChange(physics.copy(acceleration = it)) },
        )
        Spacer(Modifier.height(10.dp))
        SwipePhysicsSliderRow(
            title = "Entschleunigung (Bremse)",
            hint = "Weich federnd bis direktes, hartes Abbremsen",
            value = physics.deceleration,
            onValueChange = { onChange(physics.copy(deceleration = it)) },
        )
        Spacer(Modifier.height(14.dp))
        PillButton(
            text = "Einfrieren & Regler ausblenden",
            onClick = onFreezeAndHide,
            filled = false,
            contentColor = GoldBright,
            borderColor = Gold.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "Standard",
                onClick = { onChange(SwipePhysicsConfig.Default) },
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "Fertig",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PolaroidVisualDialog(
    config: PolaroidVisualConfig,
    onChange: (PolaroidVisualConfig) -> Unit,
    onFreezeAndHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    ForestDialog(onDismiss = onDismiss, title = "Polaroid- & Sticker-Optik") {
        Text(
            text = "Feinjustiert Sticker-Länge, -Breite, -Winkel, Polaroid-Drehung und die Deckkraft der Pflanzeninfo-Karten live. Nach dem Einfrieren werden alle Regler auf Family und in den Einstellungen ausgeblendet.",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(10.dp))
        PolaroidScaleSliderRow(
            title = "Sticker-Länge",
            value = config.tapeLengthScale,
            range = PolaroidVisualConfig.MIN_TAPE_SCALE..PolaroidVisualConfig.MAX_TAPE_SCALE,
            valueLabel = "${(config.tapeLengthScale * 100).roundToInt()}%",
            onChange = { onChange(config.copy(tapeLengthScale = it)) },
        )
        PolaroidScaleSliderRow(
            title = "Sticker-Breite",
            value = config.tapeWidthScale,
            range = PolaroidVisualConfig.MIN_TAPE_SCALE..PolaroidVisualConfig.MAX_TAPE_SCALE,
            valueLabel = "${(config.tapeWidthScale * 100).roundToInt()}%",
            onChange = { onChange(config.copy(tapeWidthScale = it)) },
        )
        PolaroidScaleSliderRow(
            title = "Sticker-Winkelvariation",
            value = config.tapeAngleVariationDeg,
            range = 0f..PolaroidVisualConfig.MAX_ANGLE_VARIATION_DEG,
            valueLabel = "±${config.tapeAngleVariationDeg.roundToInt()}°",
            onChange = { onChange(config.copy(tapeAngleVariationDeg = it)) },
        )
        PolaroidScaleSliderRow(
            title = "Polaroid-Winkelvariation",
            value = config.polaroidAngleVariationDeg,
            range = 0f..PolaroidVisualConfig.MAX_ANGLE_VARIATION_DEG,
            valueLabel = "±${config.polaroidAngleVariationDeg.roundToInt()}°",
            onChange = { onChange(config.copy(polaroidAngleVariationDeg = it)) },
        )
        PolaroidScaleSliderRow(
            title = "Info-Deckkraft",
            value = config.plantInfoOpacity,
            range = PolaroidVisualConfig.MIN_OPACITY..PolaroidVisualConfig.MAX_OPACITY,
            valueLabel = "${(config.plantInfoOpacity * 100).roundToInt()}%",
            onChange = { onChange(config.copy(plantInfoOpacity = it)) },
        )
        Spacer(Modifier.height(6.dp))
        PillButton(
            text = "Einfrieren & Regler ausblenden",
            onClick = onFreezeAndHide,
            filled = false,
            contentColor = GoldBright,
            borderColor = Gold.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "Standard",
                onClick = { onChange(PolaroidVisualConfig.Default) },
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "Fertig",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PolaroidScaleSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = Cream,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                color = GoldBright,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(30.dp),
            colors = SliderDefaults.colors(
                thumbColor = Gold,
                activeTrackColor = Gold,
                inactiveTrackColor = ForestCardBorder,
            ),
        )
    }
}

@Composable
private fun SwipePhysicsSliderRow(
    title: String,
    hint: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = Cream,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${(value * 100).roundToInt()}%",
                color = GoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            text = hint,
            color = SageDim,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = Gold,
                activeTrackColor = Gold,
                inactiveTrackColor = ForestCardBorder,
            ),
        )
    }
}

@Composable
private fun WoodBackboardDialog(
    selected: WoodBackboardId,
    onSelect: (WoodBackboardId) -> Unit,
    onDismiss: () -> Unit,
) {
    ForestDialog(onDismiss = onDismiss, title = "Holz-Hintergrund") {
        Text(
            text = "6 generierte Querfaser-Holzoptiken mit nahtlosem 2×-Endloseffekt beim Sliden zwischen Pflanzen – komplett unabhängig vom Theme.",
            color = Sage,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WoodBackboardId.entries.forEach { preset ->
                val isSelected = preset == selected
                val cardShape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(ForestSurface, cardShape)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) Gold else ForestCardBorder,
                            shape = cardShape,
                        )
                        .clickable { onSelect(preset) }
                        .padding(8.dp),
                ) {
                    WoodPresetSwatch(
                        woodId = preset,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = preset.title,
                                color = if (isSelected) GoldBright else Cream,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = preset.subtitle,
                                color = Sage,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        if (isSelected) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Ausgewählt",
                                tint = Gold,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PillButton(
            text = "Schließen",
            onClick = onDismiss,
            filled = false,
            contentColor = Sage,
            borderColor = ForestCardBorder,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
