package com.leavelover.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.leavelover.app.domain.shopProductUrl
import com.leavelover.app.domain.willhabenSearchUrl
import com.leavelover.app.ui.components.AppBottomBar
import com.leavelover.app.ui.components.MainTab
import com.leavelover.app.ui.components.RemindersDialog
import com.leavelover.app.ui.components.VacationCheckDialog
import com.leavelover.app.ui.openExternalUrl
import com.leavelover.app.ui.screens.ChatMode
import com.leavelover.app.ui.screens.ChatScreen
import com.leavelover.app.ui.screens.FleetScreen
import com.leavelover.app.ui.screens.PlantDetailScreen
import com.leavelover.app.ui.screens.SettingsScreen
import com.leavelover.app.ui.screens.ShopScreen
import com.leavelover.app.ui.screens.WateringPlanScreen
import com.leavelover.app.ui.theme.Cream
import com.leavelover.app.ui.theme.ForestBg
import com.leavelover.app.ui.theme.ForestHeader
import com.leavelover.app.ui.theme.ForestSurfaceHigh
import com.leavelover.app.ui.theme.LeaveLoverTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            LeaveLoverTheme {
                val viewModel: LeaveLoverViewModel = viewModel()
                LeaveLoverRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeaveLoverRoot(viewModel: LeaveLoverViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingPhotoPath by viewModel.pendingPhotoPath.collectAsStateWithLifecycle()
    val apiConnection by viewModel.apiConnection.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerScope = rememberCoroutineScope()
    val tabs = MainTab.entries

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.FLEET) }
    var detailPlantId by rememberSaveable { mutableStateOf<Long?>(null) }
    var chatModeName by rememberSaveable { mutableStateOf(ChatMode.CHAT.name) }
    var showRemindersDialog by remember { mutableStateOf(false) }
    var showVacationDialog by remember { mutableStateOf(false) }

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

    val chatMode = remember(chatModeName) {
        runCatching { ChatMode.valueOf(chatModeName) }.getOrDefault(ChatMode.CHAT)
    }
    val detailPlant = detailPlantId?.let { id -> uiState.plants.firstOrNull { it.id == id } }
    val imeVisible = WindowInsets.isImeVisible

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

    val openProduct: (String) -> Unit = { key ->
        val url = shopProductUrl(key, uiState.settings.preferredShopKey)
        openExternalUrl(context, url) {
            viewModel.postEvent("Kein Browser gefunden, um den Shop zu öffnen.")
        }
    }

    val openWillhaben: (String) -> Unit = { query ->
        openExternalUrl(context, willhabenSearchUrl(query)) {
            viewModel.postEvent("Kein Browser gefunden, um Willhaben zu öffnen.")
        }
    }

    val showBottomBar = detailPlant == null && !(selectedTab == MainTab.CHAT && imeVisible)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ForestBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (detailPlant != null) 84.dp else 0.dp),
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
            if (detailPlant != null) {
                PlantDetailScreen(
                    plant = detailPlant,
                    todayEpochDay = uiState.todayEpochDay,
                    onBack = { detailPlantId = null },
                    onOpenChat = {
                        viewModel.openChatForPlant(detailPlant.id)
                        chatModeName = ChatMode.CHAT.name
                        detailPlantId = null
                        selectedTab = MainTab.CHAT
                    },
                    onWatered = { viewModel.markWatered(detailPlant.id) },
                    onNotice = { viewModel.postEvent(it) },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    key = { tabs[it].name },
                ) { page ->
                    when (tabs[page]) {
                        MainTab.FLEET -> FleetScreen(
                            plants = uiState.plants,
                            todayEpochDay = uiState.todayEpochDay,
                            onPlantClick = { detailPlantId = it },
                            onWatered = viewModel::markWatered,
                            onSnoozeEvening = viewModel::snoozeToEvening,
                            onOpenReminders = { showRemindersDialog = true },
                            onOpenVacationCheck = { showVacationDialog = true },
                            onRestoreDemo = viewModel::restoreDemoData,
                            onAddPlant = viewModel::addPlant,
                            modifier = Modifier.fillMaxSize(),
                        )

                        MainTab.WATERING -> WateringPlanScreen(
                            plants = uiState.plants,
                            todayEpochDay = uiState.todayEpochDay,
                            onPlantClick = { detailPlantId = it },
                            onWatered = viewModel::markWatered,
                            onSnoozeEvening = viewModel::snoozeToEvening,
                            onSnoozeLater = viewModel::snoozeLater,
                            onOpenReminders = { showRemindersDialog = true },
                            onOpenVacationCheck = { showVacationDialog = true },
                            modifier = Modifier.fillMaxSize(),
                        )

                        MainTab.CHAT -> ChatScreen(
                            plants = uiState.plants,
                            messages = uiState.messages,
                            channel = uiState.chatChannel,
                            selectedPlant = uiState.selectedChatPlant,
                            pendingPhotoPath = pendingPhotoPath,
                            mode = chatMode,
                            onModeChange = { chatModeName = it.name },
                            onSelectPlant = viewModel::selectChatPlant,
                            onSendMessage = { text, plantDocMode ->
                                viewModel.sendMessage(text, plantDocMode)
                            },
                            onAttachPhoto = viewModel::attachPhoto,
                            onClearPendingPhoto = viewModel::clearPendingPhoto,
                            onOpenProduct = openProduct,
                            modifier = Modifier.fillMaxSize(),
                        )

                        MainTab.SHOP -> ShopScreen(
                            selectedShopKey = uiState.settings.preferredShopKey,
                            onSelectShop = viewModel::setPreferredShopKey,
                            onOpenProduct = openProduct,
                            onOpenWillhaben = openWillhaben,
                            modifier = Modifier.fillMaxSize(),
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            settings = uiState.settings,
                            apiConnection = apiConnection,
                            plantCount = uiState.plants.size,
                            messageCount = uiState.messages.size,
                            onTelegramChange = viewModel::setTelegramConnected,
                            onRemindersChange = viewModel::setRemindersEnabled,
                            onQuietHoursChange = viewModel::setQuietHoursEnabled,
                            onApiBaseUrlChange = viewModel::setApiBaseUrl,
                            onTelegramBotUsernameChange = viewModel::setTelegramBotUsername,
                            onCheckApi = viewModel::checkApiConnection,
                            onClearAllData = viewModel::clearAllData,
                            onRestoreDemoData = viewModel::restoreDemoData,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    if (showRemindersDialog) {
        RemindersDialog(
            reminders = uiState.reminders,
            plants = uiState.plants,
            onDismiss = { showRemindersDialog = false },
        )
    }
    if (showVacationDialog) {
        VacationCheckDialog(
            plants = uiState.plants,
            todayEpochDay = uiState.todayEpochDay,
            onDismiss = { showVacationDialog = false },
        )
    }
}
