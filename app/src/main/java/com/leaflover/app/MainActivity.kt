package com.leaflover.app

import android.Manifest
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.plannerEvents
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.domain.willhabenSearchUrl
import com.leaflover.app.notifications.ReminderNotifications
import com.leaflover.app.ui.components.AppBottomBar
import com.leaflover.app.ui.components.LocalOpenHausmeister
import com.leaflover.app.ui.components.LocalOpenSettings
import com.leaflover.app.ui.components.MainTab
import com.leaflover.app.ui.components.RemindersDialog
import com.leaflover.app.ui.findActivity
import com.leaflover.app.ui.openExternalUrl
import com.leaflover.app.ui.screens.DocScreen
import com.leaflover.app.ui.screens.FleetScreen
import com.leaflover.app.ui.screens.HausmeisterScreen
import com.leaflover.app.ui.screens.PlantChatScreen
import com.leaflover.app.ui.screens.PlantDetailScreen
import com.leaflover.app.ui.screens.PlantEditScreen
import com.leaflover.app.ui.screens.SettingsScreen
import com.leaflover.app.ui.screens.ShopScreen
import com.leaflover.app.ui.screens.WateringPlanScreen
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.LeafLoverTheme
import kotlinx.coroutines.launch

private const val BACK_EXIT_WINDOW_MS = 2_000L
private const val PREFS_PERMISSIONS = "leaflover_permissions"
private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications_once"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderNotifications.ensureChannel(this)
        ReminderNotifications.scheduleNextAsync(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            LeafLoverTheme {
                val viewModel: LeafLoverViewModel = viewModel()
                LeafLoverRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeafLoverRoot(viewModel: LeafLoverViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingPhotoPath by viewModel.pendingPhotoPath.collectAsStateWithLifecycle()
    val apiConnection by viewModel.apiConnection.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val hausmeisterEntries by viewModel.hausmeisterEntries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerScope = rememberCoroutineScope()
    val tabs = MainTab.entries

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.FAMILY) }
    var detailPlantId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var plantChatOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var hausmeisterOpen by rememberSaveable { mutableStateOf(false) }
    var hausmeisterOrigin by rememberSaveable { mutableStateOf(MainTab.FAMILY.label) }
    var shopCategoryKey by rememberSaveable { mutableStateOf(SHOP_CATEGORIES.first().key) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var showRemindersDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.rescheduleReminders()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            uiState.settings.remindersEnabled &&
            !ReminderNotifications.hasNotificationPermission(context)
        ) {
            val prefs = context.getSharedPreferences(PREFS_PERMISSIONS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)) {
                prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply()
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val pagerState = rememberPagerState(
        initialPage = selectedTab.ordinal,
        pageCount = { tabs.size },
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val tab = tabs.getOrNull(page)
            if (tab != null && tab != selectedTab) {
                selectedTab = tab
            }
        }
    }

    LaunchedEffect(selectedTab, detailPlantId) {
        if (detailPlantId == null && pagerState.currentPage != selectedTab.ordinal) {
            pagerState.animateScrollToPage(selectedTab.ordinal)
        }
    }

    val detailPlant = detailPlantId?.let { id -> uiState.plants.firstOrNull { it.id == id } }
    val plannerEvents = remember(uiState.plants, uiState.reminders, uiState.vacations) {
        plannerEvents(uiState.plants, uiState.reminders, uiState.vacations)
    }
    val imeVisible = WindowInsets.isImeVisible

    val currentScreenLabel = when {
        settingsOpen -> "Einstellungen"
        detailPlant != null && editing -> "Bearbeiten: ${detailPlant.nickname}"
        detailPlant != null && plantChatOpen -> "Pflanzen-Chat: ${detailPlant.nickname}"
        detailPlant != null -> "Pflanze: ${detailPlant.nickname}"
        else -> selectedTab.label
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(uiState.plants) {
        val id = detailPlantId
        if (id != null && uiState.plants.none { it.id == id }) {
            detailPlantId = null
        }
    }

    // Editing and chat belong to the opened plant.
    LaunchedEffect(detailPlantId) {
        if (detailPlantId == null) {
            editing = false
            plantChatOpen = false
        }
    }

    // Back leads to the fleet first; only a quick second press closes the app.
    BackHandler {
        val now = SystemClock.elapsedRealtime()
        val pressedTwice = now - lastBackPressMs < BACK_EXIT_WINDOW_MS
        lastBackPressMs = now
        when {
            hausmeisterOpen -> hausmeisterOpen = false
            settingsOpen -> settingsOpen = false
            editing -> editing = false
            plantChatOpen -> plantChatOpen = false
            detailPlantId != null -> detailPlantId = null
            selectedTab != MainTab.FAMILY -> selectedTab = MainTab.FAMILY
            pressedTwice -> context.findActivity()?.finish()
            else -> viewModel.postEvent("Zum Schließen nochmal Zurück drücken.")
        }
    }

    val openShopUrl: (String) -> Unit = { url ->
        openExternalUrl(context, url) {
            viewModel.postEvent("Kein Browser gefunden, um den Shop zu öffnen.")
        }
    }

    val openShopCategory: (String) -> Unit = { key ->
        shopCategoryKey = (shopCategoryByKey(key) ?: SHOP_CATEGORIES.first()).key
        detailPlantId = null
        hausmeisterOpen = false
        settingsOpen = false
        selectedTab = MainTab.MARKET
    }

    val openWillhaben: (String) -> Unit = { query ->
        openExternalUrl(context, willhabenSearchUrl(query)) {
            viewModel.postEvent("Kein Browser gefunden, um Willhaben zu öffnen.")
        }
    }

    val showBottomBar = !hausmeisterOpen && !settingsOpen && detailPlant == null &&
        !(selectedTab == MainTab.DOC && imeVisible)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ForestBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(
                    bottom = if (hausmeisterOpen || settingsOpen || detailPlant != null) 84.dp else 0.dp,
                ),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = ForestSurfaceHigh,
                    contentColor = Cream,
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.background(ForestHeader)) {
                    AppBottomBar(
                        selected = selectedTab,
                        onSelect = { tab ->
                            selectedTab = tab
                            pagerScope.launch {
                                if (pagerState.currentPage != tab.ordinal) {
                                    pagerState.animateScrollToPage(tab.ordinal)
                                }
                            }
                        },
                    )
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            CompositionLocalProvider(
                LocalOpenSettings provides {
                    hausmeisterOpen = false
                    settingsOpen = true
                },
                LocalOpenHausmeister provides {
                    hausmeisterOrigin = currentScreenLabel
                    hausmeisterOpen = true
                },
            ) {
                if (hausmeisterOpen) {
                    HausmeisterScreen(
                        originScreen = hausmeisterOrigin,
                        entries = hausmeisterEntries,
                        onAddNote = viewModel::addHausmeisterNote,
                        onDeleteNote = viewModel::deleteHausmeisterNote,
                        onClearAll = viewModel::clearHausmeisterNotes,
                        onPrepareExportFile = viewModel::hausmeisterExportFile,
                        onExportText = viewModel::hausmeisterExportText,
                        onNotice = viewModel::postEvent,
                        onBack = { hausmeisterOpen = false },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (settingsOpen) {
                    SettingsScreen(
                        settings = uiState.settings,
                        apiConnection = apiConnection,
                        plantCount = uiState.plants.size,
                        messageCount = uiState.messages.size,
                        onAiEnabledChange = viewModel::setAiEnabled,
                        onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                        onCheckGemini = { viewModel.checkGeminiConnection(silent = false) },
                        onRemindersChange = viewModel::setRemindersEnabled,
                        onQuietHoursChange = viewModel::setQuietHoursEnabled,
                        onSendTestNotification = viewModel::sendTestNotification,
                        onRescheduleReminders = viewModel::rescheduleReminders,
                        onClearAllData = viewModel::clearAllData,
                        onRestoreDemoData = viewModel::restoreDemoData,
                        onBack = { settingsOpen = false },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (detailPlant != null && editing) {
                    PlantEditScreen(
                        plant = detailPlant,
                        otherNames = uiState.plants.filter { it.id != detailPlant.id }
                            .map { it.nickname.lowercase() }.toSet(),
                        onBack = { editing = false },
                        onSave = {
                            viewModel.savePlant(detailPlant.id, it)
                            editing = false
                        },
                        onDelete = {
                            viewModel.deletePlant(detailPlant.id)
                            detailPlantId = null
                        },
                        onImportPhoto = viewModel::importPlantPhoto,
                        onSuggestCare = viewModel::suggestCare,
                        onNotice = viewModel::postEvent,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (detailPlant != null && plantChatOpen) {
                    PlantChatScreen(
                        plant = detailPlant,
                        messages = uiState.messages,
                        pendingPhotoPath = pendingPhotoPath,
                        onBack = { plantChatOpen = false },
                        onSendMessage = { viewModel.sendMessage(it, detailPlant.id) },
                        onAttachPhoto = viewModel::attachPhoto,
                        onClearPendingPhoto = viewModel::clearPendingPhoto,
                        onOpenProduct = openShopCategory,
                        onOpenUrl = openShopUrl,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (detailPlant != null) {
                    PlantDetailScreen(
                        plant = detailPlant,
                        todayEpochDay = uiState.todayEpochDay,
                        onBack = { detailPlantId = null },
                        onOpenChat = { plantChatOpen = true },
                        onWatered = { viewModel.markWatered(detailPlant.id) },
                        onNotice = { viewModel.postEvent(it) },
                        onEdit = { editing = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { tabs[it].name },
                    ) { page ->
                        when (tabs[page]) {
                            MainTab.FAMILY -> FleetScreen(
                                plants = uiState.plants,
                                todayEpochDay = uiState.todayEpochDay,
                                onPlantClick = { detailPlantId = it },
                                onWatered = viewModel::markWatered,
                                onSnoozeEvening = viewModel::snoozeToEvening,
                                onRestoreDemo = viewModel::restoreDemoData,
                                onAddPlant = viewModel::addPlant,
                                modifier = Modifier.fillMaxSize(),
                            )

                            MainTab.PLANNER -> WateringPlanScreen(
                                plants = uiState.plants,
                                events = plannerEvents,
                                todayEpochDay = uiState.todayEpochDay,
                                onPlantClick = { detailPlantId = it },
                                onWatered = viewModel::markWatered,
                                onSnoozeEvening = viewModel::snoozeToEvening,
                                onSnoozeLater = viewModel::snoozeLater,
                                onOpenReminders = { showRemindersDialog = true },
                                onAddVacation = viewModel::addVacation,
                                onRecordWatering = viewModel::recordWatering,
                                onAddEntry = viewModel::addPlannerEntry,
                                onDeleteEvent = viewModel::deletePlannerEvent,
                                modifier = Modifier.fillMaxSize(),
                            )

                            MainTab.DOC -> DocScreen(
                                plants = uiState.plants,
                                messages = uiState.messages,
                                pendingPhotoPath = pendingPhotoPath,
                                onSendMessage = { viewModel.sendMessage(it) },
                                onAttachPhoto = viewModel::attachPhoto,
                                onClearPendingPhoto = viewModel::clearPendingPhoto,
                                onOpenProduct = openShopCategory,
                                onOpenUrl = openShopUrl,
                                modifier = Modifier.fillMaxSize(),
                            )

                            MainTab.MARKET -> ShopScreen(
                                products = products,
                                categoryKey = shopCategoryKey,
                                onSelectCategory = { shopCategoryKey = it },
                                selectedShopKey = uiState.settings.preferredShopKey,
                                onSelectShop = viewModel::setPreferredShopKey,
                                onOpenUrl = openShopUrl,
                                onOpenWillhaben = openWillhaben,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRemindersDialog) {
        RemindersDialog(
            reminders = uiState.reminders,
            events = plannerEvents,
            plants = uiState.plants,
            todayEpochDay = uiState.todayEpochDay,
            onDeleteEvent = viewModel::deletePlannerEvent,
            onDismiss = { showRemindersDialog = false },
        )
    }
}
