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
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leaflover.app.data.NewPlantDraft
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.AI_DISCLAIMER
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.initialPlannerSelectedDay
import com.leaflover.app.domain.nearbyPlantsForReschedule
import com.leaflover.app.domain.plannerEvents
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.domain.willhabenSearchUrl
import com.leaflover.app.notifications.ReminderNotifications
import com.leaflover.app.ui.components.AnchoredOverlay
import com.leaflover.app.ui.components.AnchoredOverlayHost
import com.leaflover.app.ui.components.AppBottomBar
import com.leaflover.app.ui.components.EditPlannerEventDialog
import com.leaflover.app.ui.components.FloatingHausmeisterButton
import com.leaflover.app.ui.components.FloatingRoundButton
import com.leaflover.app.ui.components.FloatingRoundButtonSurface
import com.leaflover.app.ui.components.LocalOpenBackroom
import com.leaflover.app.ui.components.LocalOpenHausmeister
import com.leaflover.app.ui.components.LocalOpenSettings
import com.leaflover.app.ui.components.LocalPolaroidVisualConfig
import com.leaflover.app.ui.components.LocalShowHausmeister
import com.leaflover.app.ui.components.MainTab
import com.leaflover.app.ui.components.MarketSearchDialog
import com.leaflover.app.ui.components.NearbyWateringBundleDialog
import com.leaflover.app.ui.components.NewEntryDialog
import com.leaflover.app.ui.components.PolaroidVisualConfig
import com.leaflover.app.ui.components.RemindersDialog
import com.leaflover.app.ui.components.SharedMainHeader
import com.leaflover.app.ui.components.WoodBackboardId
import com.leaflover.app.ui.components.rememberLeafPagerFlingBehavior
import com.leaflover.app.ui.components.rememberPhotoSourceController
import com.leaflover.app.ui.findActivity
import com.leaflover.app.ui.openExternalUrl
import com.leaflover.app.ui.screens.BackroomLoginDialog
import com.leaflover.app.ui.screens.BackroomScreen
import com.leaflover.app.ui.screens.ChatPhoto
import com.leaflover.app.ui.screens.DocScreen
import com.leaflover.app.ui.screens.FleetScreen
import com.leaflover.app.ui.screens.HausmeisterScreen
import com.leaflover.app.ui.screens.PlantChatScreen
import com.leaflover.app.ui.screens.PlantDetailScreen
import com.leaflover.app.ui.screens.PlantEditScreen
import com.leaflover.app.ui.screens.PlantSearchDialog
import com.leaflover.app.ui.screens.SettingsScreen
import com.leaflover.app.ui.screens.ShopScreen
import com.leaflover.app.ui.screens.WateringPlanScreen
import com.leaflover.app.ui.theme.AppThemeId
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.GlassIntensity
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.LeafLoverTheme
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import com.leaflover.app.ui.theme.leafGlass
import kotlinx.coroutines.launch

private const val BACK_EXIT_WINDOW_MS = 2_000L
private const val PREFS_PERMISSIONS = "leaflover_permissions"
private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications_once"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderNotifications.ensureChannel(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            val viewModel: LeafLoverViewModel = viewModel()
            LeafLoverRoot(viewModel = viewModel)
        }
    }
}

/** Visible main tabs depending on whether the Doc tab is enabled in Backroom. */
fun visibleMainTabs(showDocTab: Boolean): List<MainTab> =
    MainTab.entries.filterNot { it == MainTab.DOC && !showDocTab }

/** Resolves a pager page index to its visible [MainTab], or null if out of bounds. */
fun resolveMainTabForPage(tabs: List<MainTab>, page: Int): MainTab? =
    tabs.getOrNull(page)

/** Resolves a [MainTab] to its index in [tabs], falling back to 0 (Family) when hidden. */
fun resolvePageForMainTab(tabs: List<MainTab>, tab: MainTab): Int =
    tabs.indexOf(tab).coerceAtLeast(0)

/** Isolated state holder so typing in the Doc bar never recomposes LeafLoverRoot or other tabs. */
private class DocInputHolder {
    var text by mutableStateOf("")
}

private data class NearbyBundleRequest(
    val movedPlantName: String,
    val targetEpochMs: Long,
    val targetEpochDay: Long,
    val nearbyPlants: List<PlantEntity>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeafLoverRoot(viewModel: LeafLoverViewModel) {
    // Only collect root-wide flows here; chat messages, Hausmeister, Backroom, API status,
    // and thinking states are collected inside their narrow destination screens to prevent
    // root-level recomposition storms.
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val backroomConfig by viewModel.backroomConfig.collectAsStateWithLifecycle()

    val activeTheme = remember(uiState.settings.themeKey) {
        AppThemeId.fromKey(uiState.settings.themeKey)
    }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerScope = rememberCoroutineScope()
    val tabs = remember(backroomConfig.showDocTab) {
        visibleMainTabs(backroomConfig.showDocTab)
    }
    val indexOfTab: (MainTab) -> Int = { tab -> resolvePageForMainTab(tabs, tab) }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.FAMILY) }
    var detailPlantId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var plantChatOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var hausmeisterOpen by rememberSaveable { mutableStateOf(false) }
    var backroomOpen by rememberSaveable { mutableStateOf(false) }
    var hausmeisterOrigin by rememberSaveable { mutableStateOf(MainTab.FAMILY.label) }
    var shopCategoryKey by rememberSaveable { mutableStateOf(SHOP_CATEGORIES.first().key) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    var showPlantSearch by remember { mutableStateOf(false) }
    var showAddPlant by remember { mutableStateOf(false) }
    var showNewEntry by remember { mutableStateOf(false) }
    var showRemindersDialog by remember { mutableStateOf(false) }
    var showMarketSearch by remember { mutableStateOf(false) }
    var showBackroomLogin by remember { mutableStateOf(false) }
    var plannerSelectedDay by rememberSaveable { mutableLongStateOf(uiState.todayEpochDay) }
    var plannerJumpOverride by remember { mutableStateOf(false) }
    var pendingNearbyBundle by remember { mutableStateOf<NearbyBundleRequest?>(null) }
    var editingPlannerEvent by remember { mutableStateOf<PlannerEvent?>(null) }
    val docInputHolder = remember { DocInputHolder() }

    var overlayRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var anchoredOverlay by remember { mutableStateOf<AnchoredOverlay?>(null) }

    LaunchedEffect(activeTheme.isLight, backroomOpen) {
        val activity = context.findActivity() as? ComponentActivity ?: return@LaunchedEffect
        val useLightBars = activeTheme.isLight && !backroomOpen
        val barStyle = if (useLightBars) {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    LeafLoverTheme(themeId = activeTheme) {
        val notificationLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) viewModel.rescheduleReminders()
        }

        val docPhotoPicker = rememberPhotoSourceController(
            title = "Foto für Plant Doc",
            onPicked = viewModel::attachPhoto,
            onNotice = viewModel::postEvent,
        )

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
            initialPage = indexOfTab(selectedTab),
            pageCount = { tabs.size },
        )
        val mainPagerFling = rememberLeafPagerFlingBehavior(pagerState, uiState.settings.swipePhysics)
        val isPagerDragged by pagerState.interactionSource.collectIsDraggedAsState()
        val currentTabs by rememberUpdatedState(tabs)
        val currentSelectedTab by rememberUpdatedState(selectedTab)
        var wasDragged by remember { mutableStateOf(false) }
        var programmaticTarget by remember { mutableStateOf<Int?>(null) }

        // Debounced swipe switching: keep the header title fixed while dragging and transition
        // on finger lift without ever calling scrollToPage mid-fling (preserving the exact same
        // hardness, acceleration, and deceleration damping physics as plant detail slides!).
        LaunchedEffect(isPagerDragged) {
            if (wasDragged && !isPagerDragged) {
                val target = resolveMainTabForPage(currentTabs, pagerState.targetPage)
                if (target != null && target != currentSelectedTab) {
                    selectedTab = target
                }
            }
            wasDragged = isPagerDragged
        }

        // Always read currentTabs via rememberUpdatedState so hiding/showing the Doc tab
        // never leaves a stale 4-tab mapping that teleports Market (index 2) back to Family!
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }.collect { page ->
                if (programmaticTarget == page) {
                    programmaticTarget = null
                } else if (programmaticTarget == null && !pagerState.isScrollInProgress) {
                    val tab = resolveMainTabForPage(currentTabs, page)
                    if (tab != null && tab != currentSelectedTab) {
                        selectedTab = tab
                    }
                }
            }
        }

        val selectTabProgrammatically: (MainTab) -> Unit = { requestedTab ->
            val tab = if (requestedTab == MainTab.DOC && !backroomConfig.showDocTab) {
                MainTab.FAMILY
            } else {
                requestedTab
            }
            val target = resolvePageForMainTab(currentTabs, tab)
            selectedTab = tab
            programmaticTarget = target
            pagerScope.launch {
                if (pagerState.currentPage != target) {
                    pagerState.animateScrollToPage(
                        page = target,
                        animationSpec = uiState.settings.swipePhysics.snapSpringSpec(),
                    )
                }
                if (programmaticTarget == target) {
                    programmaticTarget = null
                }
            }
        }

        val detailPlant = detailPlantId?.let { id -> uiState.plants.firstOrNull { it.id == id } }
        val showingMainTabs = !backroomOpen && !hausmeisterOpen && !settingsOpen && !showAddPlant && detailPlant == null

        // Re-align pager ONLY when the tab list itself changes (Doc toggled) or when returning
        // from a full-screen destination — NEVER while a swipe fling or spring is in progress!
        LaunchedEffect(tabs) {
            val safeTab = if (selectedTab in tabs) selectedTab else MainTab.FAMILY
            if (safeTab != selectedTab) {
                selectedTab = safeTab
            }
            val target = resolvePageForMainTab(tabs, safeTab)
            if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
                programmaticTarget = target
                pagerState.scrollToPage(target)
                programmaticTarget = null
            }
        }

        LaunchedEffect(showingMainTabs) {
            if (showingMainTabs) {
                val target = resolvePageForMainTab(currentTabs, currentSelectedTab)
                if (pagerState.currentPage != target && !pagerState.isScrollInProgress && programmaticTarget == null) {
                    programmaticTarget = target
                    pagerState.scrollToPage(target)
                    programmaticTarget = null
                }
            }
        }

        LaunchedEffect(showingMainTabs, selectedTab) {
            if (showingMainTabs && selectedTab == MainTab.DOC) {
                viewModel.preloadChatAi()
            }
        }

        val plannerEvents = remember(uiState.plants, uiState.reminders, uiState.vacations) {
            plannerEvents(uiState.plants, uiState.reminders, uiState.vacations)
        }
        // Opening the Planer starts on the next due watering/event day ("Anstehende"), unless
        // the user jumped there explicitly from the "Kommende Termine" dialog.
        var previousMainTab by remember { mutableStateOf<MainTab?>(null) }
        LaunchedEffect(selectedTab, plannerJumpOverride) {
            if (selectedTab == MainTab.PLANNER) {
                if (previousMainTab != MainTab.PLANNER) {
                    if (!plannerJumpOverride) {
                        plannerSelectedDay = initialPlannerSelectedDay(
                            plants = uiState.plants,
                            events = plannerEvents,
                            todayEpochDay = uiState.todayEpochDay,
                        )
                    }
                    plannerJumpOverride = false
                } else if (plannerJumpOverride) {
                    // Already on the Planer: the jump selection is applied; consume the flag so
                    // the next regular tab entry resumes auto-selecting the upcoming day.
                    plannerJumpOverride = false
                }
            }
            previousMainTab = selectedTab
        }
        val imeVisible = WindowInsets.isImeVisible

        val currentScreenLabel = when {
            showAddPlant -> "Neue Pflanze"
            backroomOpen -> "Backroom"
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
            if (anchoredOverlay != null) {
                anchoredOverlay = null
                return@BackHandler
            }
            val now = SystemClock.elapsedRealtime()
            val pressedTwice = now - lastBackPressMs < BACK_EXIT_WINDOW_MS
            lastBackPressMs = now
            when {
                hausmeisterOpen -> hausmeisterOpen = false
                backroomOpen -> backroomOpen = false
                showAddPlant -> showAddPlant = false
                settingsOpen -> settingsOpen = false
                editing -> editing = false
                plantChatOpen -> plantChatOpen = false
                detailPlantId != null -> detailPlantId = null
                selectedTab != MainTab.FAMILY -> selectTabProgrammatically(MainTab.FAMILY)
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
            shopCategoryKey = (shopCategoryByKey(key, categories) ?: categories.firstOrNull() ?: SHOP_CATEGORIES.first()).key
            detailPlantId = null
            hausmeisterOpen = false
            settingsOpen = false
            backroomOpen = false
            selectTabProgrammatically(MainTab.MARKET)
        }

        val openWillhaben: (String) -> Unit = { query ->
            openExternalUrl(context, willhabenSearchUrl(query)) {
                viewModel.postEvent("Kein Browser gefunden, um Willhaben zu öffnen.")
            }
        }

        val showBottomBar = showingMainTabs && !(selectedTab == MainTab.DOC && imeVisible)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    val pos = it.positionInRoot()
                    if (pos != overlayRootOrigin) overlayRootOrigin = pos
                },
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = ForestBg,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(
                            bottom = if (!showingMainTabs && !backroomOpen) 84.dp else 12.dp,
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
                                onSelect = selectTabProgrammatically,
                                tabs = tabs,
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
                        LocalShowHausmeister provides backroomConfig.showHausmeisterButton,
                        LocalOpenBackroom provides { showBackroomLogin = true },
                        LocalPolaroidVisualConfig provides uiState.settings.polaroidVisual,
                    ) {
                        if (hausmeisterOpen) {
                            val hausmeisterEntries by viewModel.hausmeisterEntries.collectAsStateWithLifecycle()
                            val troublesEntries by viewModel.troublesEntries.collectAsStateWithLifecycle()
                            HausmeisterScreen(
                                originScreen = hausmeisterOrigin,
                                entries = hausmeisterEntries,
                                troubles = troublesEntries,
                                showReplies = uiState.settings.hausmeisterRepliesEnabled,
                                onAddNote = viewModel::addHausmeisterNote,
                                onImportScreenshot = viewModel::importHausmeisterScreenshot,
                                onUpdateNote = viewModel::updateHausmeisterNote,
                                onDeleteNote = viewModel::deleteHausmeisterNote,
                                onClearAll = viewModel::clearHausmeisterNotes,
                                onPrepareZipFile = viewModel::hausmeisterExportZip,
                                onNotice = viewModel::postEvent,
                                onBack = { hausmeisterOpen = false },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (backroomOpen) {
                            val backroomTrainerChat by viewModel.backroomTrainerChat.collectAsStateWithLifecycle()
                            val scraperState by viewModel.scraperState.collectAsStateWithLifecycle()
                            val trainerBusy by viewModel.trainerBusy.collectAsStateWithLifecycle()
                            val personaTrainingBusy by viewModel.personaTrainingBusy.collectAsStateWithLifecycle()
                            val apiConnection by viewModel.apiConnection.collectAsStateWithLifecycle()
                            val messages by viewModel.messages.collectAsStateWithLifecycle()
                            val troublesEntries by viewModel.troublesEntries.collectAsStateWithLifecycle()
                            BackroomScreen(
                                products = products,
                                suppliers = suppliers,
                                categories = categories,
                                plants = uiState.plants,
                                config = backroomConfig,
                                trainerChat = backroomTrainerChat,
                                scraperState = scraperState,
                                trainerBusy = trainerBusy,
                                personaTrainingBusy = personaTrainingBusy,
                                settings = uiState.settings,
                                apiConnection = apiConnection,
                                plantCount = uiState.plants.size,
                                messageCount = messages.size,
                                troublesCount = troublesEntries.size,
                                onAddProduct = viewModel::addProduct,
                                onUpdateProduct = viewModel::updateProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                onImportProductImage = viewModel::importProductImage,
                                onResetCatalog = viewModel::resetCatalogToBundled,
                                onTriggerScraper = viewModel::triggerLiveScraper,
                                onAddSupplier = viewModel::addSupplier,
                                onUpdateSupplier = viewModel::updateSupplier,
                                onDeleteSupplier = viewModel::deleteSupplier,
                                onAddCategory = viewModel::addCategory,
                                onDeleteCategory = viewModel::deleteCategory,
                                onUpdateConfig = viewModel::updateBackroomConfig,
                                onAddSkill = viewModel::addLearnedSkill,
                                onUpdateSkill = viewModel::updateLearnedSkill,
                                onToggleSkill = viewModel::toggleLearnedSkill,
                                onDeleteSkill = viewModel::deleteLearnedSkill,
                                onSendTrainerMessage = viewModel::sendBackroomTrainerMessage,
                                onClearTrainerChat = viewModel::clearBackroomTrainerChat,
                                onReadTextDocument = viewModel::readTextDocument,
                                onTrainPersonaFromText = viewModel::trainPersonaFromText,
                                onSavePersona = viewModel::savePersona,
                                onDeletePersona = viewModel::deletePersona,
                                onResetDefaultPersonas = viewModel::resetDefaultPersonas,
                                onAssignPlantPersona = viewModel::assignPlantPersona,
                                onClearTroubles = viewModel::clearTroubles,
                                onOpenHausmeister = { origin ->
                                    hausmeisterOrigin = origin
                                    hausmeisterOpen = true
                                },
                                onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                                onCheckGemini = { viewModel.checkGeminiConnection(silent = false) },
                                onSetGeminiModel = viewModel::setGeminiModelOverride,
                                onClearImageCache = viewModel::clearProductImageCache,
                                onUpdatePassword = viewModel::updateBackroomPassword,
                                onRestoreDemoData = viewModel::restoreDemoData,
                                onClearAllData = viewModel::clearAllData,
                                onOpenUrl = openShopUrl,
                                onNotice = viewModel::postEvent,
                                onClose = { backroomOpen = false },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (settingsOpen) {
                            val apiConnection by viewModel.apiConnection.collectAsStateWithLifecycle()
                            val messages by viewModel.messages.collectAsStateWithLifecycle()
                            SettingsScreen(
                                settings = uiState.settings,
                                apiConnection = apiConnection,
                                plantCount = uiState.plants.size,
                                messageCount = messages.size,
                                hideSensitiveSettings = backroomConfig.hideApiKeyInUserSettings,
                                onSelectTheme = viewModel::setThemeKey,
                                onSelectWoodBackboard = viewModel::setWoodBackboardKey,
                                onUpdateSwipePhysics = viewModel::setSwipePhysics,
                                onLockSwipePhysics = { viewModel.setSwipePhysicsLocked(true) },
                                onUpdatePolaroidVisual = viewModel::setPolaroidVisual,
                                onLockPolaroidVisual = { viewModel.setPolaroidVisualLocked(true) },
                                onHausmeisterRepliesChange = viewModel::setHausmeisterRepliesEnabled,
                                onSelectWateringDays = viewModel::setPreferredWateringDays,
                                onAiEnabledChange = viewModel::setAiEnabled,
                                onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                                onCheckGemini = { viewModel.checkGeminiConnection(silent = false) },
                                onRemindersChange = viewModel::setRemindersEnabled,
                                onQuietHoursChange = viewModel::setQuietHoursEnabled,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onRescheduleReminders = viewModel::rescheduleReminders,
                                onBack = { settingsOpen = false },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (showAddPlant) {
                            val plantTemplates by viewModel.plantTemplates.collectAsStateWithLifecycle()
                            // Unified Create & Edit screen with automatic Doc care + toxicity suggestions!
                            PlantEditScreen(
                                plant = null,
                                otherNames = uiState.plants.map { it.nickname.lowercase() }.toSet(),
                                personas = backroomConfig.personas,
                                plantTemplates = plantTemplates,
                                onBack = { showAddPlant = false },
                                onSave = { edit ->
                                    viewModel.addPlant(
                                        NewPlantDraft(
                                            nickname = edit.nickname,
                                            scientificName = edit.scientificName,
                                            germanName = edit.germanName,
                                            room = edit.room,
                                            waterAmountMl = edit.waterAmountMl,
                                            waterIntervalDays = edit.waterIntervalDays,
                                            potType = edit.potType,
                                            toxicToPets = edit.toxicToPets,
                                            imageRes = edit.imageRes,
                                            heroImageRes = edit.heroImageRes,
                                            light = edit.light,
                                            substrate = edit.substrate,
                                            fertilizeDays = edit.fertilizeDays,
                                            potSizeCm = edit.potSizeCm,
                                            leafCount = edit.leafCount,
                                            leafSizeCm = edit.leafSizeCm,
                                            personaKey = edit.personaKey,
                                        ),
                                    )
                                    showAddPlant = false
                                },
                                onDelete = null,
                                onImportPhoto = viewModel::importPlantPhoto,
                                onImportTemplateImage = viewModel::importTemplateImage,
                                onIdentifyPhoto = viewModel::identifyPlantFromPhoto,
                                onSuggestCare = viewModel::suggestCare,
                                onNotice = viewModel::postEvent,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (detailPlant != null && editing) {
                            val plantTemplates by viewModel.plantTemplates.collectAsStateWithLifecycle()
                            PlantEditScreen(
                                plant = detailPlant,
                                otherNames = uiState.plants.filter { it.id != detailPlant.id }
                                    .map { it.nickname.lowercase() }.toSet(),
                                personas = backroomConfig.personas,
                                plantTemplates = plantTemplates,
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
                                onImportTemplateImage = viewModel::importTemplateImage,
                                onIdentifyPhoto = viewModel::identifyPlantFromPhoto,
                                onSuggestCare = viewModel::suggestCare,
                                onNotice = viewModel::postEvent,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (detailPlant != null && plantChatOpen) {
                            val messages by viewModel.messages.collectAsStateWithLifecycle()
                            val plantChatThinkingId by viewModel.plantChatThinkingId.collectAsStateWithLifecycle()
                            val pendingPhotoPath by viewModel.pendingPhotoPath.collectAsStateWithLifecycle()
                            val pendingPlantRetry by viewModel.pendingPlantRetry.collectAsStateWithLifecycle()
                            PlantChatScreen(
                                plant = detailPlant,
                                messages = messages,
                                isThinking = plantChatThinkingId == detailPlant.id,
                                pendingPhotoPath = pendingPhotoPath,
                                pendingRetry = pendingPlantRetry,
                                onPreloadAi = viewModel::preloadChatAi,
                                onRetryPending = viewModel::retryFailedPlantMessage,
                                onDismissRetry = viewModel::dismissPendingPlantRetry,
                                onBack = { plantChatOpen = false },
                                onSendMessage = { viewModel.sendMessage(it, detailPlant.id) },
                                onAttachPhoto = viewModel::attachPhoto,
                                onClearPendingPhoto = viewModel::clearPendingPhoto,
                                onOpenProduct = openShopCategory,
                                onOpenUrl = openShopUrl,
                                onNotice = viewModel::postEvent,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (detailPlant != null) {
                            PlantDetailScreen(
                                plant = detailPlant,
                                allPlants = uiState.plants,
                                todayEpochDay = uiState.todayEpochDay,
                                preferredWateringDays = uiState.settings.preferredWateringDays,
                                swipePhysics = uiState.settings.swipePhysics,
                                woodBackboard = WoodBackboardId.fromKey(uiState.settings.woodBackboardKey),
                                onBack = { detailPlantId = null },
                                onOpenBackroom = { showBackroomLogin = true },
                                onOpenPlant = { targetId -> detailPlantId = targetId },
                                onOpenChat = { plantChatOpen = true },
                                onOpenWaterPicker = { plant, bounds ->
                                    anchoredOverlay = AnchoredOverlay.WaterAmount(
                                        plant = plant,
                                        anchorBounds = bounds,
                                        isCircularButton = true,
                                    )
                                },
                                onNotice = { viewModel.postEvent(it) },
                                onEdit = { editing = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ForestBg),
                            ) {
                                SharedMainHeader(
                                    selectedTab = selectedTab,
                                    onLogoLongPress = { showBackroomLogin = true },
                                    modifier = Modifier.statusBarsPadding(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        flingBehavior = mainPagerFling,
                                        beyondViewportPageCount = 1,
                                        modifier = Modifier.fillMaxSize(),
                                        key = { tabs[it].name },
                                    ) { page ->
                                        when (tabs[page]) {
                                            MainTab.FAMILY -> FleetScreen(
                                                plants = uiState.plants,
                                                todayEpochDay = uiState.todayEpochDay,
                                                personas = backroomConfig.personas,
                                                woodBackboard = WoodBackboardId.fromKey(uiState.settings.woodBackboardKey),
                                                polaroidVisual = uiState.settings.polaroidVisual,
                                                polaroidVisualLocked = uiState.settings.polaroidVisualLocked,
                                                onUpdatePolaroidVisual = viewModel::setPolaroidVisual,
                                                onLockPolaroidVisual = { viewModel.setPolaroidVisualLocked(true) },
                                                onPlantClick = { detailPlantId = it },
                                                onWatered = viewModel::markWatered,
                                                onSnoozeEvening = viewModel::snoozeToEvening,
                                                onRestoreDemo = viewModel::restoreDemoData,
                                                onOpenAddPlant = { showAddPlant = true },
                                                modifier = Modifier.fillMaxSize(),
                                            )

                                            MainTab.PLANNER -> WateringPlanScreen(
                                                plants = uiState.plants,
                                                reminders = uiState.reminders,
                                                events = plannerEvents,
                                                vacations = uiState.vacations,
                                                preferredWateringDays = uiState.settings.preferredWateringDays,
                                                todayEpochDay = uiState.todayEpochDay,
                                                selectedDayEpochDay = plannerSelectedDay,
                                                onSelectDay = { plannerSelectedDay = it },
                                                onPlantClick = { detailPlantId = it },
                                                onOpenWaterPicker = { plant, bounds ->
                                                    anchoredOverlay = AnchoredOverlay.WaterAmount(
                                                        plant = plant,
                                                        anchorBounds = bounds,
                                                        isCircularButton = true,
                                                    )
                                                },
                                                onOpenReschedulePicker = { plant, currentDueMs, bounds ->
                                                    anchoredOverlay = AnchoredOverlay.RemindDateTime(
                                                        plant = plant,
                                                        currentDueAtEpochMs = currentDueMs,
                                                        anchorBounds = bounds,
                                                    )
                                                },
                                                onEditEvent = { editingPlannerEvent = it },
                                                onNotice = viewModel::postEvent,
                                                modifier = Modifier.fillMaxSize(),
                                            )

                                            MainTab.DOC -> {
                                                val docMessagesState by viewModel.messages.collectAsStateWithLifecycle()
                                                val docThinking by viewModel.docThinking.collectAsStateWithLifecycle()
                                                DocScreen(
                                                    plants = uiState.plants,
                                                    messages = docMessagesState,
                                                    isThinking = docThinking,
                                                    onPickPrompt = { docInputHolder.text = it },
                                                    onOpenProduct = openShopCategory,
                                                    onOpenUrl = openShopUrl,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }

                                            MainTab.MARKET -> ShopScreen(
                                                products = products,
                                                categoryKey = shopCategoryKey,
                                                onSelectCategory = { shopCategoryKey = it },
                                                selectedShopKey = uiState.settings.preferredShopKey,
                                                onSelectShop = viewModel::setPreferredShopKey,
                                                onOpenUrl = openShopUrl,
                                                onOpenWillhaben = openWillhaben,
                                                categories = categories,
                                                shops = suppliers,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }

                                    // Shared stationary floating buttons + Doc floating input bar.
                                    // Reads docInputHolder & pendingPhotoPath inside its own scope so typing or attaching
                                    // a photo NEVER recomposes LeafLoverRoot, Header, BottomBar, or HorizontalPager!
                                    MainTabFloatingOverlay(
                                        selectedTab = selectedTab,
                                        docInputHolder = docInputHolder,
                                        pendingPhotoPathFlow = viewModel.pendingPhotoPath,
                                        onPickDocPhoto = { docPhotoPicker.open() },
                                        onClearPendingPhoto = viewModel::clearPendingPhoto,
                                        onSendDoc = {
                                            val current = docInputHolder.text
                                            if (current.isNotBlank() || viewModel.pendingPhotoPath.value != null) {
                                                viewModel.sendMessage(current)
                                                docInputHolder.text = ""
                                            }
                                        },
                                        onOpenAddPlant = { showAddPlant = true },
                                        onOpenPlantSearch = { showPlantSearch = true },
                                        onOpenNewEntry = { showNewEntry = true },
                                        onOpenReminders = { showRemindersDialog = true },
                                        onOpenMarketSearch = { showMarketSearch = true },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Top-level anchored wheels sharing the exact window coordinate space.
            AnchoredOverlayHost(
                overlay = anchoredOverlay,
                overlayRootOrigin = overlayRootOrigin,
                todayEpochDay = uiState.todayEpochDay,
                onConfirmWater = { plantId, ml ->
                    viewModel.recordWatering(plantId, uiState.todayEpochDay, ml)
                },
                onConfirmRemind = { plantId, targetEpochMs ->
                    val targetEpochDay = java.time.Instant.ofEpochMilli(targetEpochMs)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate()
                        .toEpochDay()
                    val movedPlant = uiState.plants.firstOrNull { it.id == plantId }
                    val nearby = nearbyPlantsForReschedule(uiState.plants, plantId, targetEpochDay)
                    viewModel.rescheduleWatering(plantId, targetEpochMs)
                    if (movedPlant != null && nearby.isNotEmpty()) {
                        pendingNearbyBundle = NearbyBundleRequest(
                            movedPlantName = movedPlant.nickname,
                            targetEpochMs = targetEpochMs,
                            targetEpochDay = targetEpochDay,
                            nearbyPlants = nearby,
                        )
                    }
                },
                onDismiss = { anchoredOverlay = null },
            )
        }

        if (showBackroomLogin) {
            BackroomLoginDialog(
                onVerify = viewModel::verifyBackroomLogin,
                onAuthenticated = {
                    showBackroomLogin = false
                    backroomOpen = true
                },
                onDismiss = { showBackroomLogin = false },
            )
        }

        if (showPlantSearch) {
            PlantSearchDialog(
                plants = uiState.plants,
                onDismiss = { showPlantSearch = false },
                onOpen = {
                    showPlantSearch = false
                    detailPlantId = it
                },
            )
        }

        if (showNewEntry) {
            NewEntryDialog(
                plants = uiState.plants,
                todayEpochDay = uiState.todayEpochDay,
                startEpochDay = plannerSelectedDay,
                onDismiss = { showNewEntry = false },
                onWatered = viewModel::recordWatering,
                onEntry = viewModel::addPlannerEntry,
                onVacation = viewModel::addVacation,
                onNotice = viewModel::postEvent,
            )
        }

        if (showRemindersDialog) {
            RemindersDialog(
                events = plannerEvents,
                plants = uiState.plants,
                vacations = uiState.vacations,
                preferredWateringDays = uiState.settings.preferredWateringDays,
                todayEpochDay = uiState.todayEpochDay,
                onSelectWateringDays = viewModel::setPreferredWateringDays,
                onJumpToDay = { day ->
                    plannerSelectedDay = day
                    plannerJumpOverride = true
                    selectTabProgrammatically(MainTab.PLANNER)
                },
                onDismiss = { showRemindersDialog = false },
            )
        }

        editingPlannerEvent?.let { event ->
            EditPlannerEventDialog(
                event = event,
                todayEpochDay = uiState.todayEpochDay,
                onSave = { startDay, endDay, note ->
                    viewModel.updatePlannerEvent(event, startDay, endDay, note)
                },
                onDelete = { viewModel.deletePlannerEvent(event) },
                onNotice = viewModel::postEvent,
                onDismiss = { editingPlannerEvent = null },
            )
        }

        pendingNearbyBundle?.let { request ->
            NearbyWateringBundleDialog(
                movedPlantName = request.movedPlantName,
                targetEpochDay = request.targetEpochDay,
                nearbyPlants = request.nearbyPlants,
                onConfirmBundle = { plantIds ->
                    viewModel.reschedulePlantsWatering(plantIds, request.targetEpochMs)
                    pendingNearbyBundle = null
                },
                onSkip = { pendingNearbyBundle = null },
            )
        }

        if (showMarketSearch) {
            MarketSearchDialog(
                products = products,
                aiAvailable = uiState.settings.aiEnabled && uiState.settings.hasGeminiKey,
                onAiSearch = viewModel::searchMarketWithAi,
                onOpenUrl = openShopUrl,
                onDismiss = { showMarketSearch = false },
            )
        }
    }
}

/**
 * Shared bottom-right floating action cluster across all 4 main tabs plus the floating Doc
 * input pill. The bottom circular button stays anchored in place across swipes and morphs
 * its icon per tab (keeping the exact same dark/gold outline color scheme as the search button),
 * while the Doc input field slides horizontally out from behind the Send button and sits above
 * a soft bottom-up green-to-transparent gradient carrying the AI disclaimer.
 */
@Composable
private fun MainTabFloatingOverlay(
    selectedTab: MainTab,
    docInputHolder: DocInputHolder,
    pendingPhotoPathFlow: kotlinx.coroutines.flow.StateFlow<String?>,
    onPickDocPhoto: () -> Unit,
    onClearPendingPhoto: () -> Unit,
    onSendDoc: () -> Unit,
    onOpenAddPlant: () -> Unit,
    onOpenPlantSearch: () -> Unit,
    onOpenNewEntry: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenMarketSearch: () -> Unit,
) {
    val pendingPhotoPath by pendingPhotoPathFlow.collectAsStateWithLifecycle()
    val docInput = docInputHolder.text
    val onDocInputChange: (String) -> Unit = { docInputHolder.text = it }
    val docCanSend = docInput.isNotBlank() || pendingPhotoPath != null
    val showPlus = selectedTab == MainTab.FAMILY || selectedTab == MainTab.PLANNER

    val plusOffsetY by animateDpAsState(
        targetValue = if (showPlus) (-60).dp else 0.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "plusOffsetY",
    )
    val hausmeisterOffsetY by animateDpAsState(
        targetValue = if (showPlus) (-120).dp else (-60).dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "hausmeisterOffsetY",
    )
    val plusAlpha by animateFloatAsState(
        targetValue = if (showPlus) 1f else 0f,
        animationSpec = tween(190),
        label = "plusAlpha",
    )
    val plusScale by animateFloatAsState(
        targetValue = if (showPlus) 1f else 0.78f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "plusScale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Bottom-up theme-green gradient rising halfway up the Doc message box, with AI disclaimer underneath.
        AnimatedVisibility(
            visible = selectedTab == MainTab.DOC,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.44f to ForestBg.copy(alpha = 0.88f),
                            1.0f to ForestBg,
                        ),
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    text = AI_DISCLAIMER,
                    color = SageDim,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        // Doc input pill clipped at the horizontal centerline of the stationary Send button
        // so it slides smoothly OUT from behind the Send button and back INTO it.
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 40.dp, bottom = 22.dp)
                .clipToBounds(),
        ) {
            AnimatedVisibility(
                visible = selectedTab == MainTab.DOC,
                enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(170)),
                exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 34.dp),
                ) {
                    val currentPhoto = pendingPhotoPath
                    if (currentPhoto != null) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .size(64.dp),
                        ) {
                            ChatPhoto(
                                photoKey = currentPhoto,
                                maxEdgePx = 192,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, Gold, RoundedCornerShape(14.dp)),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 5.dp, y = (-5).dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(ForestSurface, CircleShape)
                                    .border(1.dp, ForestCardBorder, CircleShape)
                                    .clickable(onClick = onClearPendingPhoto),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Close, "Foto entfernen", tint = Cream, modifier = Modifier.size(13.dp))
                            }
                        }
                    }

                    val inputShape = RoundedCornerShape(24.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp, max = 112.dp)
                            .shadow(6.dp, inputShape)
                            .leafGlass(
                                shape = inputShape,
                                intensity = GlassIntensity.PILL,
                                borderWidth = 1.dp,
                                topRimGlow = false,
                            )
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = docInput,
                            onValueChange = onDocInputChange,
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(color = Cream, fontSize = 14.sp, lineHeight = 19.sp),
                            cursorBrush = SolidColor(Gold),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send,
                            ),
                            keyboardActions = KeyboardActions(onSend = { onSendDoc() }),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (docInput.isEmpty()) {
                                        Text(
                                            text = "Frag den Doc …",
                                            color = SageDim,
                                            fontSize = 14.sp,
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
                                .clickable(onClick = onPickDocPhoto),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Foto anhängen",
                                tint = if (pendingPhotoPath != null) Gold else Sage.copy(alpha = 0.48f),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }

        // Stationary bottom-right button cluster: sits on top in z-order so both "+" and Doc input emerge from behind it.
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            FloatingHausmeisterButton(
                modifier = Modifier.offset(y = hausmeisterOffsetY),
            )

            FloatingRoundButton(
                icon = Icons.Outlined.Add,
                contentDescription = if (selectedTab == MainTab.PLANNER) "Neuer Eintrag" else "Pflanze hinzufügen",
                enabled = showPlus,
                onClick = {
                    when (selectedTab) {
                        MainTab.FAMILY -> onOpenAddPlant()
                        MainTab.PLANNER -> onOpenNewEntry()
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .offset(y = plusOffsetY)
                    .graphicsLayer {
                        alpha = plusAlpha
                        scaleX = plusScale
                        scaleY = plusScale
                    },
            )

            // Stationary morphing bottom button built from the exact same general-theme glass
            // surface & semantic icon tint as every other FloatingRoundButton (including Send!).
            val bottomEnabled = selectedTab != MainTab.DOC || docCanSend

            FloatingRoundButtonSurface(
                enabled = bottomEnabled,
                onClick = {
                    when (selectedTab) {
                        MainTab.FAMILY -> onOpenPlantSearch()
                        MainTab.PLANNER -> onOpenReminders()
                        MainTab.DOC -> onSendDoc()
                        MainTab.MARKET -> onOpenMarketSearch()
                    }
                },
            ) { bottomTint ->
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.78f)) togetherWith
                            (fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.78f))
                    },
                    label = "stationaryBottomFabIcon",
                ) { tab ->
                    val (icon, desc) = when (tab) {
                        MainTab.FAMILY -> Icons.Outlined.Search to "Pflanze suchen"
                        MainTab.PLANNER -> Icons.AutoMirrored.Outlined.FormatListBulleted to "Kommende Termine"
                        MainTab.DOC -> Icons.AutoMirrored.Outlined.Send to "Nachricht senden"
                        MainTab.MARKET -> Icons.Outlined.Search to "Market durchsuchen"
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = desc,
                        tint = bottomTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
