package com.leaflover.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.leaflover.app.ApiConnectionState
import com.leaflover.app.BuildConfig
import com.leaflover.app.ScraperUiState
import com.leaflover.app.data.AiLearnedSkill
import com.leaflover.app.data.AiSkillTarget
import com.leaflover.app.data.AppSettings
import com.leaflover.app.data.BackroomChatEntry
import com.leaflover.app.data.BackroomConfig
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.GardenShop
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.ShopCategory
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.ui.components.LocalShowHausmeister
import com.leaflover.app.ui.components.ProductThumbnail
import com.leaflover.app.ui.components.rememberPhotoSourceController
import com.leaflover.app.ui.openExternalUrl
import com.leaflover.app.ui.theme.IndustrialColors
import kotlinx.coroutines.launch

private const val GOOGLE_AI_STUDIO_BACKROOM_URL = "https://aistudio.google.com/apikey"

private enum class BackroomTab(val label: String, val icon: ImageVector) {
    PRODUCTS("PRODUKTE", Icons.Outlined.Inventory2),
    CATALOG("KATALOG", Icons.Outlined.Storefront),
    PERSONAS("PERSONAS", Icons.Outlined.Face),
    TRAINER("TRAINER", Icons.Outlined.AutoAwesome),
    SYSTEM("SYSTEM", Icons.Outlined.Tune),
}

/**
 * Industrial authentication dialog triggered by long-pressing the LeafLover mascot icon.
 */
@Composable
fun BackroomLoginDialog(
    onVerify: (username: String, password: String) -> Boolean,
    onAuthenticated: () -> Unit,
    onDismiss: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val attemptLogin: () -> Unit = {
        if (onVerify(username, password)) {
            errorMsg = null
            onAuthenticated()
        } else {
            errorMsg = "ZUGRIFF VERWEIGERT · Zugangsdaten ungültig"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(IndustrialColors.Panel)
                    .border(1.5.dp, IndustrialColors.Border, RoundedCornerShape(14.dp)),
            ) {
                HazardStripeBar(height = 7.dp)
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(IndustrialColors.AmberBg)
                                .border(1.dp, IndustrialColors.Amber.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = IndustrialColors.Amber,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "SERVICE BACKROOM",
                                color = IndustrialColors.AmberBright,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = "ADMIN-ZUGANG // WARTUNGSKONSOLE",
                                color = IndustrialColors.TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    IndustrialTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            errorMsg = null
                        },
                        label = "BENUTZERNAME",
                        placeholder = "admin",
                        imeAction = ImeAction.Next,
                    )
                    Spacer(Modifier.height(10.dp))
                    IndustrialTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMsg = null
                        },
                        label = "PASSWORT",
                        placeholder = "••••••••",
                        isPassword = !showPassword,
                        imeAction = ImeAction.Done,
                        onDone = attemptLogin,
                        trailing = {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Passwort anzeigen",
                                tint = IndustrialColors.TextMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { showPassword = !showPassword },
                            )
                        },
                    )

                    if (errorMsg != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(IndustrialColors.AlertRedBg)
                                .border(1.dp, IndustrialColors.AlertRed.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(IndustrialColors.AlertRed),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = errorMsg.orEmpty(),
                                color = IndustrialColors.AlertRed,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IndustrialButton(
                            text = "ABBRECHEN",
                            onClick = onDismiss,
                            primary = false,
                            modifier = Modifier.weight(1f),
                        )
                        IndustrialButton(
                            text = "ANMELDEN",
                            onClick = attemptLogin,
                            primary = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen industrial admin & maintenance Backroom console.
 */
@Composable
fun BackroomScreen(
    products: List<ShopProduct>,
    suppliers: List<GardenShop>,
    categories: List<ShopCategory>,
    plants: List<PlantEntity>,
    config: BackroomConfig,
    trainerChat: List<BackroomChatEntry>,
    scraperState: ScraperUiState,
    trainerBusy: Boolean,
    personaTrainingBusy: Boolean,
    settings: AppSettings,
    apiConnection: ApiConnectionState,
    plantCount: Int,
    messageCount: Int,
    troublesCount: Int,
    onAddProduct: (ShopProduct) -> Unit,
    onUpdateProduct: (String, ShopProduct) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onImportProductImage: suspend (Uri) -> String?,
    onResetCatalog: () -> Unit,
    onTriggerScraper: (GardenShop?, ShopCategory?) -> Unit,
    onAddSupplier: (String, String, String, String) -> Unit,
    onUpdateSupplier: (String, String, String, String, String) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onAddCategory: (String, String, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onUpdateConfig: ((BackroomConfig) -> BackroomConfig) -> Unit,
    onAddSkill: (String, AiSkillTarget, String) -> Unit,
    onUpdateSkill: (Long, String, AiSkillTarget, String) -> Unit,
    onToggleSkill: (Long, Boolean) -> Unit,
    onDeleteSkill: (Long) -> Unit,
    onSendTrainerMessage: (String) -> Unit,
    onClearTrainerChat: () -> Unit,
    onReadTextDocument: suspend (Uri) -> Pair<String, String>?,
    onTrainPersonaFromText: suspend (String, String, String, String, String?) -> PlantPersona?,
    onSavePersona: (PlantPersona) -> Unit,
    onDeletePersona: (String) -> Unit,
    onResetDefaultPersonas: () -> Unit,
    onAssignPlantPersona: (Long, String?) -> Unit,
    onClearTroubles: () -> Unit,
    onOpenHausmeister: (String) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onCheckGemini: () -> Unit,
    onSetGeminiModel: (String) -> Unit,
    onClearImageCache: () -> Unit,
    onUpdatePassword: (String) -> Unit,
    onRestoreDemoData: () -> Unit,
    onClearAllData: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by rememberSaveable { mutableStateOf(BackroomTab.PRODUCTS) }
    val scope = rememberCoroutineScope()

    // Quick image replacement directly from any product row (Camera + Gallery).
    var quickImageTarget by remember { mutableStateOf<ShopProduct?>(null) }
    val quickImagePicker = rememberPhotoSourceController(
        title = "Produktfoto ersetzen",
        onPicked = { uri ->
            val target = quickImageTarget
            quickImageTarget = null
            if (target != null) {
                scope.launch {
                    val path = onImportProductImage(uri)
                    if (path != null) {
                        onUpdateProduct(target.url, target.copy(imageUrl = path))
                    }
                }
            }
        },
        onNotice = onNotice,
    )

    var editingProduct by remember { mutableStateOf<ShopProduct?>(null) }
    var creatingProduct by remember { mutableStateOf(false) }
    var showAddSupplier by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<GardenShop?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showAddSkill by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<AiLearnedSkill?>(null) }
    var confirmResetCatalog by remember { mutableStateOf(false) }
    var confirmRestoreDemo by remember { mutableStateOf(false) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var confirmClearAllSecond by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        HazardStripeBar(height = 6.dp)

        // Industrial Console Header with EXIT.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IndustrialColors.Header)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (apiConnection.connected) IndustrialColors.LedGreen else IndustrialColors.Amber),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "BACKROOM // SERVICE",
                    color = IndustrialColors.AmberBright,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · ${products.size} ART · ${suppliers.size} SHOPS · ${config.skills.count { it.enabled }} REGELN",
                    color = IndustrialColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(IndustrialColors.PanelHigh)
                    .border(1.dp, IndustrialColors.Border, RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Backroom schließen",
                        tint = IndustrialColors.Text,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "EXIT",
                        color = IndustrialColors.Text,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        // Segmented Industrial Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IndustrialColors.BgDeep)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BackroomTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) IndustrialColors.AmberBg else IndustrialColors.Panel)
                        .border(
                            width = 1.dp,
                            color = if (selected) IndustrialColors.Amber else IndustrialColors.Border,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable { activeTab = tab }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) IndustrialColors.AmberBright else IndustrialColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) IndustrialColors.AmberBright else IndustrialColors.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        HorizontalDivider(color = IndustrialColors.Divider, thickness = 1.dp)

        // Tab Body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (activeTab) {
                BackroomTab.PRODUCTS -> BackroomProductsTab(
                    products = products,
                    categories = categories,
                    scraperState = scraperState,
                    onAddClick = { creatingProduct = true },
                    onRunScraper = { onTriggerScraper(null, null) },
                    onResetClick = { confirmResetCatalog = true },
                    onEditProduct = { editingProduct = it },
                    onPickImageForProduct = { product ->
                        quickImageTarget = product
                        quickImagePicker.open()
                    },
                    onDeleteProduct = onDeleteProduct,
                    onOpenUrl = onOpenUrl,
                )

                BackroomTab.CATALOG -> BackroomCatalogTab(
                    suppliers = suppliers,
                    categories = categories,
                    scraperRunning = scraperState.running,
                    onAddSupplierClick = { showAddSupplier = true },
                    onEditSupplierClick = { editingSupplier = it },
                    onDeleteSupplier = onDeleteSupplier,
                    onScrapeSupplier = { onTriggerScraper(it, null) },
                    onAddCategoryClick = { showAddCategory = true },
                    onDeleteCategory = onDeleteCategory,
                    onScrapeCategory = { onTriggerScraper(null, it) },
                )

                BackroomTab.PERSONAS -> BackroomPersonasTab(
                    personas = config.personas,
                    plants = plants,
                    trainingBusy = personaTrainingBusy,
                    apiConnected = apiConnection.connected,
                    onReadTextDocument = onReadTextDocument,
                    onTrainPersonaFromText = onTrainPersonaFromText,
                    onSavePersona = onSavePersona,
                    onDeletePersona = onDeletePersona,
                    onResetDefaults = onResetDefaultPersonas,
                    onAssignPlantPersona = onAssignPlantPersona,
                    onNotice = onNotice,
                )

                BackroomTab.TRAINER -> BackroomTrainerTab(
                    config = config,
                    trainerChat = trainerChat,
                    trainerBusy = trainerBusy,
                    apiConnected = apiConnection.connected,
                    onAddSkillClick = { showAddSkill = true },
                    onEditSkillClick = { editingSkill = it },
                    onToggleSkill = onToggleSkill,
                    onDeleteSkill = onDeleteSkill,
                    onSendMessage = onSendTrainerMessage,
                    onClearChat = onClearTrainerChat,
                )

                BackroomTab.SYSTEM -> BackroomSystemTab(
                    settings = settings,
                    apiConnection = apiConnection,
                    config = config,
                    plantCount = plantCount,
                    messageCount = messageCount,
                    troublesCount = troublesCount,
                    onSaveGeminiApiKey = onSaveGeminiApiKey,
                    onCheckGemini = onCheckGemini,
                    onSetGeminiModel = onSetGeminiModel,
                    onUpdateConfig = onUpdateConfig,
                    onClearTroubles = onClearTroubles,
                    onClearImageCache = onClearImageCache,
                    onResetCatalogClick = { confirmResetCatalog = true },
                    onUpdatePassword = onUpdatePassword,
                    onRestoreDemoClick = { confirmRestoreDemo = true },
                    onClearAllClick = { confirmClearAll = true },
                )
            }
        }
      }
      if (LocalShowHausmeister.current) {
          Box(
              modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(end = 16.dp, bottom = 16.dp)
                  .size(46.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(IndustrialColors.PanelHigh, RoundedCornerShape(10.dp))
                  .border(1.dp, IndustrialColors.Amber, RoundedCornerShape(10.dp))
                  .clickable { onOpenHausmeister("Backroom: ${activeTab.label}") },
              contentAlignment = Alignment.Center,
          ) {
              Icon(
                  imageVector = Icons.Outlined.Handyman,
                  contentDescription = "Hausmeister",
                  tint = IndustrialColors.AmberBright,
                  modifier = Modifier.size(21.dp),
              )
          }
      }
    }

    if (creatingProduct || editingProduct != null) {
        ProductEditorDialog(
            initial = editingProduct,
            suppliers = suppliers,
            categories = categories,
            onImportImage = onImportProductImage,
            onNotice = onNotice,
            onDismiss = {
                creatingProduct = false
                editingProduct = null
            },
            onSave = { saved ->
                val orig = editingProduct
                if (orig == null) {
                    onAddProduct(saved)
                } else {
                    onUpdateProduct(orig.url, saved)
                }
                creatingProduct = false
                editingProduct = null
            },
        )
    }

    if (showAddSupplier || editingSupplier != null) {
        val initialShop = editingSupplier
        SupplierEditorDialog(
            initial = initialShop,
            onDismiss = {
                showAddSupplier = false
                editingSupplier = null
            },
            onSave = { name, domain, tagline, tpl ->
                if (initialShop == null) {
                    onAddSupplier(name, domain, tagline, tpl)
                } else {
                    onUpdateSupplier(initialShop.key, name, domain, tagline, tpl)
                }
                showAddSupplier = false
                editingSupplier = null
            },
        )
    }

    if (showAddCategory) {
        AddCategoryDialog(
            onDismiss = { showAddCategory = false },
            onAdd = { name, emoji, query ->
                onAddCategory(name, emoji, query)
                showAddCategory = false
            },
        )
    }

    if (showAddSkill || editingSkill != null) {
        val initialSkill = editingSkill
        RuleEditorDialog(
            initial = initialSkill,
            onDismiss = {
                showAddSkill = false
                editingSkill = null
            },
            onSave = { title, target, instruction ->
                if (initialSkill == null) {
                    onAddSkill(title, target, instruction)
                } else {
                    onUpdateSkill(initialSkill.id, title, target, instruction)
                }
                showAddSkill = false
                editingSkill = null
            },
        )
    }

    if (confirmResetCatalog) {
        IndustrialConfirmDialog(
            title = "KATALOG ZURÜCKSETZEN?",
            body = "Alle manuellen Produkt-, Lieferanten- und Kategorie-Änderungen werden auf den eingebauten Standard-Katalog zurückgesetzt.",
            confirmLabel = "ZURÜCKSETZEN",
            danger = true,
            onDismiss = { confirmResetCatalog = false },
            onConfirm = {
                confirmResetCatalog = false
                onResetCatalog()
            },
        )
    }

    if (confirmRestoreDemo) {
        IndustrialConfirmDialog(
            title = "DEMO-DATEN LADEN?",
            body = "Stellt die Standard-Demo-Pflanzen, Erinnerungen und Begrüßungschats wieder her. Bestehende Einträge werden ersetzt.",
            confirmLabel = "WIEDERHERSTELLEN",
            danger = false,
            onDismiss = { confirmRestoreDemo = false },
            onConfirm = {
                confirmRestoreDemo = false
                onRestoreDemoData()
            },
        )
    }

    if (confirmClearAll) {
        IndustrialConfirmDialog(
            title = "ALLE APP-DATEN LÖSCHEN?",
            body = "Löscht sämtliche Pflanzen ($plantCount), Chats ($messageCount), Termine und Urlaubsdaten unwiderruflich aus der Room-Datenbank.",
            confirmLabel = "WEITER",
            danger = true,
            onDismiss = { confirmClearAll = false },
            onConfirm = {
                confirmClearAll = false
                confirmClearAllSecond = true
            },
        )
    }

    if (confirmClearAllSecond) {
        IndustrialConfirmDialog(
            title = "ENDGÜLTIGE BESTÄTIGUNG",
            body = "Wirklich alle Pflanzen- und Chat-Daten dauerhaft löschen? Diese Aktion kann nicht rückgängig gemacht werden.",
            confirmLabel = "ENDGÜLTIG LÖSCHEN",
            danger = true,
            onDismiss = { confirmClearAllSecond = false },
            onConfirm = {
                confirmClearAllSecond = false
                onClearAllData()
            },
        )
    }
}

@Composable
private fun BackroomProductsTab(
    products: List<ShopProduct>,
    categories: List<ShopCategory>,
    scraperState: ScraperUiState,
    onAddClick: () -> Unit,
    onRunScraper: () -> Unit,
    onResetClick: () -> Unit,
    onEditProduct: (ShopProduct) -> Unit,
    onPickImageForProduct: (ShopProduct) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val filtered = remember(products, search, selectedCategory) {
        val q = search.trim().lowercase()
        products.filter { item ->
            val catOk = selectedCategory == null || item.category == selectedCategory
            val qOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.shopName.lowercase().contains(q) ||
                item.category.lowercase().contains(q)
            catOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "actions") {
            IndustrialPanel(title = "KATALOG-STEUERUNG & LIVE-SCRAPER") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IndustrialButton(
                        text = "+ PRODUKT",
                        onClick = onAddClick,
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                    IndustrialButton(
                        text = if (scraperState.running) "SCRAPING…" else "SCRAPER",
                        onClick = onRunScraper,
                        primary = false,
                        enabled = !scraperState.running,
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(IndustrialColors.PanelHigh)
                            .border(1.dp, IndustrialColors.Border, RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetClick)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Restore,
                            contentDescription = "Standard wiederherstellen",
                            tint = IndustrialColors.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(IndustrialColors.BgDeep)
                        .border(1.dp, IndustrialColors.Divider, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (scraperState.running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = IndustrialColors.Amber,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.LedGreen),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = scraperState.status,
                        color = IndustrialColors.Text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (scraperState.lastLogs.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    scraperState.lastLogs.forEach { log ->
                        Text(
                            text = "› $log",
                            color = IndustrialColors.TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                        )
                    }
                }
            }
        }

        item(key = "filter") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IndustrialTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Produkte filtern (Titel, Händler, Kategorie)…",
                    leading = {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = null,
                            tint = IndustrialColors.TextMuted,
                            modifier = Modifier.size(17.dp),
                        )
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IndustrialChip(
                        text = "ALLE (${products.size})",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                    categories.forEach { cat ->
                        val count = products.count { it.category == cat.key }
                        IndustrialChip(
                            text = "${cat.emoji} ${cat.name} ($count)",
                            selected = selectedCategory == cat.key,
                            onClick = { selectedCategory = if (selectedCategory == cat.key) null else cat.key },
                        )
                    }
                }
                Text(
                    text = "ANZEIGE: ${filtered.size} / ${products.size} ARTIKEL",
                    color = IndustrialColors.TextDim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                )
            }
        }

        items(filtered, key = { it.url }) { product ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.Panel)
                    .border(1.dp, IndustrialColors.Border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProductThumbnail(product = product, size = 54.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = product.title,
                        color = IndustrialColors.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${product.priceLabel} · ${product.shopName} · [${product.category}]",
                        color = IndustrialColors.Amber,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = product.url,
                        color = IndustrialColors.TextDim,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenUrl(product.url) },
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        IndustrialIconBtn(
                            icon = Icons.Outlined.Edit,
                            desc = "Bearbeiten",
                            tint = IndustrialColors.AmberBright,
                            onClick = { onEditProduct(product) },
                        )
                        IndustrialIconBtn(
                            icon = Icons.Outlined.Image,
                            desc = "Foto aus Galerie",
                            tint = IndustrialColors.SteelBlue,
                            onClick = { onPickImageForProduct(product) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        IndustrialIconBtn(
                            icon = Icons.Outlined.OpenInNew,
                            desc = "Link öffnen",
                            tint = IndustrialColors.TextMuted,
                            onClick = { onOpenUrl(product.url) },
                        )
                        IndustrialIconBtn(
                            icon = Icons.Outlined.DeleteOutline,
                            desc = "Löschen",
                            tint = IndustrialColors.AlertRed,
                            onClick = { onDeleteProduct(product.url) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackroomCatalogTab(
    suppliers: List<GardenShop>,
    categories: List<ShopCategory>,
    scraperRunning: Boolean,
    onAddSupplierClick: () -> Unit,
    onEditSupplierClick: (GardenShop) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onScrapeSupplier: (GardenShop) -> Unit,
    onAddCategoryClick: () -> Unit,
    onDeleteCategory: (String) -> Unit,
    onScrapeCategory: (ShopCategory) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IndustrialPanel(
            title = "LIEFERANTEN / SHOPS (${suppliers.size})",
            actionLabel = "+ LIEFERANT",
            onAction = onAddSupplierClick,
        ) {
            suppliers.forEachIndexed { idx, shop ->
                if (idx > 0) HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = shop.name,
                            color = IndustrialColors.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${shop.domain} · ${shop.tagline}",
                            color = IndustrialColors.TextMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = shop.searchUrlTemplate,
                            color = IndustrialColors.TextDim,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    IndustrialIconBtn(
                        icon = Icons.Outlined.Edit,
                        desc = "${shop.name} bearbeiten",
                        tint = IndustrialColors.AmberBright,
                        onClick = { onEditSupplierClick(shop) },
                    )
                    Spacer(Modifier.width(5.dp))
                    IndustrialIconBtn(
                        icon = Icons.Outlined.Refresh,
                        desc = "${shop.name} scrapen",
                        tint = if (scraperRunning) IndustrialColors.TextDim else IndustrialColors.Amber,
                        onClick = { if (!scraperRunning) onScrapeSupplier(shop) },
                    )
                    Spacer(Modifier.width(5.dp))
                    IndustrialIconBtn(
                        icon = Icons.Outlined.DeleteOutline,
                        desc = "Lieferant entfernen",
                        tint = IndustrialColors.AlertRed,
                        onClick = { onDeleteSupplier(shop.key) },
                    )
                }
            }
        }

        IndustrialPanel(
            title = "PRODUKTKATEGORIEN (${categories.size})",
            actionLabel = "+ KATEGORIE",
            onAction = onAddCategoryClick,
        ) {
            categories.forEachIndexed { idx, cat ->
                if (idx > 0) HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = cat.emoji, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = cat.name,
                            color = IndustrialColors.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "key: ${cat.key} · query: ${cat.searchQuery}",
                            color = IndustrialColors.TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IndustrialIconBtn(
                        icon = Icons.Outlined.Refresh,
                        desc = "${cat.name} scrapen",
                        tint = if (scraperRunning) IndustrialColors.TextDim else IndustrialColors.Amber,
                        onClick = { if (!scraperRunning) onScrapeCategory(cat) },
                    )
                    Spacer(Modifier.width(6.dp))
                    IndustrialIconBtn(
                        icon = Icons.Outlined.DeleteOutline,
                        desc = "Kategorie entfernen",
                        tint = IndustrialColors.AlertRed,
                        onClick = { onDeleteCategory(cat.key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BackroomTrainerTab(
    config: BackroomConfig,
    trainerChat: List<BackroomChatEntry>,
    trainerBusy: Boolean,
    apiConnected: Boolean,
    onAddSkillClick: () -> Unit,
    onEditSkillClick: (AiLearnedSkill) -> Unit,
    onToggleSkill: (Long, Boolean) -> Unit,
    onDeleteSkill: (Long) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IndustrialPanel(
            title = "REGELN & FÄHIGKEITEN (${config.skills.size})",
            actionLabel = "+ REGEL",
            onAction = onAddSkillClick,
        ) {
            if (config.skills.isEmpty()) {
                Text(
                    text = "Noch keine Regeln oder Fähigkeiten aktiv. Lege oben mit '+ REGEL' oder unten im Trainer-Chat welche an.",
                    color = IndustrialColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            } else {
                config.skills.forEachIndexed { idx, skill ->
                    if (idx > 0) HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
                    SkillRow(
                        skill = skill,
                        onEdit = { onEditSkillClick(skill) },
                        onToggle = { onToggleSkill(skill.id, it) },
                        onDelete = { onDeleteSkill(skill.id) },
                    )
                }
            }
        }

        IndustrialPanel(
            title = "TRAINER-KONSOLE // DOC & PFLANZEN ANLERNEN",
            actionLabel = if (trainerChat.isNotEmpty()) "LEEREN" else null,
            onAction = if (trainerChat.isNotEmpty()) onClearChat else null,
        ) {
            Text(
                text = if (apiConnected) {
                    "Direkt mit Gemini verbunden: Beschreibe neue Regeln oder Fähigkeiten in normalem Deutsch – sie werden sofort als aktive Skills/Flags gespeichert."
                } else {
                    "Offline-Modus: Deine Eingaben werden direkt als aktive Service-Regel gespeichert und ab API-Verbindung automatisch in jeden Prompt injiziert."
                },
                color = IndustrialColors.TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(8.dp))

            val quickPrompts = listOf(
                "Doc soll bei Haustieren immer Giftigkeit prüfen",
                "Pflanzen dürfen kurze Dünger-Tipps geben",
                "Erweiterte Botanik aktivieren",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickPrompts.forEach { sample ->
                    IndustrialChip(
                        text = sample,
                        selected = false,
                        onClick = { draft = sample },
                    )
                }
            }

            if (trainerChat.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(IndustrialColors.BgDeep)
                        .border(1.dp, IndustrialColors.Divider, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    trainerChat.takeLast(14).forEach { msg ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (msg.fromAdmin) Alignment.End else Alignment.Start,
                        ) {
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (msg.fromAdmin) IndustrialColors.AmberBg else IndustrialColors.PanelHigh)
                                    .border(
                                        1.dp,
                                        if (msg.fromAdmin) IndustrialColors.Amber.copy(alpha = 0.6f) else IndustrialColors.Border,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = if (msg.fromAdmin) "ADMIN" else "TRAINER-CORE",
                                    color = if (msg.fromAdmin) IndustrialColors.AmberBright else IndustrialColors.LedGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = msg.text,
                                    color = IndustrialColors.Text,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                )
                                if (!msg.badge.isNullOrBlank()) {
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = msg.badge,
                                        color = IndustrialColors.LedGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(IndustrialColors.LedGreenBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IndustrialTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = "Neue Fähigkeit oder Regel für Doc/Pflanzen…",
                    imeAction = ImeAction.Send,
                    onDone = {
                        if (draft.isNotBlank() && !trainerBusy) {
                            onSendMessage(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (draft.isNotBlank() && !trainerBusy) IndustrialColors.Amber else IndustrialColors.PanelHigh)
                        .border(1.dp, IndustrialColors.Border, RoundedCornerShape(8.dp))
                        .clickable(enabled = draft.isNotBlank() && !trainerBusy) {
                            onSendMessage(draft)
                            draft = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (trainerBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = IndustrialColors.Amber,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Anlernen",
                            tint = if (draft.isNotBlank()) IndustrialColors.OnAmber else IndustrialColors.TextDim,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillRow(
    skill: AiLearnedSkill,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = skill.target.label.uppercase(),
                    color = IndustrialColors.AmberBright,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(IndustrialColors.AmberBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = skill.title,
                    color = if (skill.enabled) IndustrialColors.Text else IndustrialColors.TextDim,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = skill.instruction,
                color = IndustrialColors.TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        IndustrialSwitch(checked = skill.enabled, onCheckedChange = onToggle)
        Spacer(Modifier.width(4.dp))
        IndustrialIconBtn(
            icon = Icons.Outlined.Edit,
            desc = "Regel bearbeiten",
            tint = IndustrialColors.AmberBright,
            onClick = onEdit,
        )
        Spacer(Modifier.width(4.dp))
        IndustrialIconBtn(
            icon = Icons.Outlined.DeleteOutline,
            desc = "Regel löschen",
            tint = IndustrialColors.AlertRed,
            onClick = onDelete,
        )
    }
}

@Composable
private fun BackroomSystemTab(
    settings: AppSettings,
    apiConnection: ApiConnectionState,
    config: BackroomConfig,
    plantCount: Int,
    messageCount: Int,
    troublesCount: Int,
    onSaveGeminiApiKey: (String) -> Unit,
    onCheckGemini: () -> Unit,
    onSetGeminiModel: (String) -> Unit,
    onUpdateConfig: ((BackroomConfig) -> BackroomConfig) -> Unit,
    onClearTroubles: () -> Unit,
    onClearImageCache: () -> Unit,
    onResetCatalogClick: () -> Unit,
    onUpdatePassword: (String) -> Unit,
    onRestoreDemoClick: () -> Unit,
    onClearAllClick: () -> Unit,
) {
    val context = LocalContext.current
    var apiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var modelDraft by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var newPassword by remember { mutableStateOf("") }
    var showNewPass by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IndustrialPanel(title = "GEMINI API-KEY & MODELL (GESCHÜTZT)") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (apiConnection.connected) IndustrialColors.LedGreen else IndustrialColors.Amber),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = apiConnection.message,
                    color = if (apiConnection.connected) IndustrialColors.LedGreen else IndustrialColors.Text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            IndustrialTextField(
                value = apiKeyDraft,
                onValueChange = { apiKeyDraft = it },
                label = "GOOGLE GEMINI API-KEY",
                placeholder = "AIza…",
                isPassword = !showApiKey,
                trailing = {
                    Icon(
                        imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "Key anzeigen",
                        tint = IndustrialColors.TextMuted,
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { showApiKey = !showApiKey },
                    )
                },
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IndustrialButton(
                    text = "SPEICHERN",
                    onClick = { onSaveGeminiApiKey(apiKeyDraft) },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
                IndustrialButton(
                    text = "TEST",
                    onClick = onCheckGemini,
                    primary = false,
                    enabled = settings.hasGeminiKey && !apiConnection.checking,
                )
                if (settings.hasGeminiKey) {
                    IndustrialButton(
                        text = "LEEREN",
                        onClick = {
                            apiKeyDraft = ""
                            onSaveGeminiApiKey("")
                        },
                        primary = false,
                        danger = true,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "↗ API-Key im Google AI Studio erstellen",
                color = IndustrialColors.Amber,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                modifier = Modifier.clickable {
                    openExternalUrl(context, GOOGLE_AI_STUDIO_BACKROOM_URL) {}
                },
            )

            HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 12.dp))

            IndustrialTextField(
                value = modelDraft,
                onValueChange = { modelDraft = it },
                label = "GEMINI-MODELL OVERRIDE",
                placeholder = "gemini-3.5-flash-lite",
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-2.5-flash-lite").forEach { m ->
                    IndustrialChip(
                        text = m,
                        selected = modelDraft == m,
                        onClick = {
                            modelDraft = m
                            onSetGeminiModel(m)
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            IndustrialButton(
                text = "MODELL ÜBERNEHMEN",
                onClick = { onSetGeminiModel(modelDraft) },
                primary = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        IndustrialPanel(title = "APP-SICHTBARKEIT & SCHUTZ") {
            IndustrialToggleRow(
                title = "API-Key in Nutzer-Einstellungen verbergen",
                subtitle = "Schützt Schlüssel, Modellwahl und gefährliche Reset-Aktionen hinter dem Backroom-Login.",
                checked = config.hideApiKeyInUserSettings,
                onCheckedChange = { v -> onUpdateConfig { it.copy(hideApiKeyInUserSettings = v) } },
            )
            HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
            IndustrialToggleRow(
                title = "Hausmeister-Symbol in App anzeigen",
                subtitle = "Blendet das Werkzeug-Symbol links neben Einstellungen ein oder aus.",
                checked = config.showHausmeisterButton,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showHausmeisterButton = v) } },
            )
            HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
            IndustrialToggleRow(
                title = "Plant Doc Tab anzeigen",
                subtitle = "Blendet den PlantDoc-Tab in der Navigation aus; Pflanzen-Chats übernehmen dann Foto-Diagnose & Produktempfehlungen.",
                checked = config.showDocTab,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showDocTab = v) } },
            )
        }

        IndustrialPanel(title = "BACKROOM-PASSWORT (USER: admin)") {
            IndustrialTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = "NEUES ADMIN-PASSWORT",
                placeholder = "Mindestens 4 Zeichen",
                isPassword = !showNewPass,
                trailing = {
                    Icon(
                        imageVector = if (showNewPass) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "Passwort anzeigen",
                        tint = IndustrialColors.TextMuted,
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { showNewPass = !showNewPass },
                    )
                },
            )
            Spacer(Modifier.height(8.dp))
            IndustrialButton(
                text = "PASSWORT AKTUALISIEREN",
                onClick = {
                    onUpdatePassword(newPassword)
                    newPassword = ""
                },
                primary = false,
                enabled = newPassword.trim().length >= 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        IndustrialPanel(title = "WARTUNG, TROUBLES & GEFAHRENZONE") {
            Text(
                text = "SPEICHER: $plantCount Pflanzen · $messageCount Nachrichten · $troublesCount Troubles · ${BuildConfig.APPLICATION_ID}",
                color = IndustrialColors.TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IndustrialButton(
                    text = "BILD-CACHE LEEREN",
                    onClick = onClearImageCache,
                    primary = false,
                    modifier = Modifier.weight(1f),
                )
                IndustrialButton(
                    text = "TROUBLES LEEREN",
                    onClick = onClearTroubles,
                    primary = false,
                    enabled = troublesCount > 0,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            IndustrialButton(
                text = "KATALOG-RESET",
                onClick = onResetCatalogClick,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            IndustrialButton(
                text = "DEMO-DATEN WIEDERHERSTELLEN",
                onClick = onRestoreDemoClick,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            IndustrialButton(
                text = "ALLE APP-DATEN LÖSCHEN",
                onClick = onClearAllClick,
                primary = false,
                danger = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProductEditorDialog(
    initial: ShopProduct?,
    suppliers: List<GardenShop>,
    categories: List<ShopCategory>,
    onImportImage: suspend (Uri) -> String?,
    onNotice: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ShopProduct) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var url by remember { mutableStateOf(initial?.url.orEmpty()) }
    var priceText by remember { mutableStateOf(initial?.priceEur?.let { "%.2f".format(it).replace(".", ",") }.orEmpty()) }
    var unitInfo by remember { mutableStateOf(initial?.unitInfo.orEmpty()) }
    var shopName by remember { mutableStateOf(initial?.shopName ?: suppliers.firstOrNull()?.domain.orEmpty()) }
    var categoryKey by remember { mutableStateOf(initial?.category ?: categories.firstOrNull()?.key ?: "substrat") }
    var imageUrl by remember { mutableStateOf(initial?.imageUrl.orEmpty()) }

    val imagePicker = rememberPhotoSourceController(
        title = "Produktbild wählen",
        onPicked = { uri ->
            scope.launch {
                val path = onImportImage(uri)
                if (path != null) imageUrl = path
            }
        },
        onNotice = onNotice,
    )

    val previewProduct = ShopProduct(
        category = categoryKey,
        title = title.ifBlank { "Vorschau" },
        shopName = shopName,
        priceEur = priceText.replace(",", ".").toDoubleOrNull(),
        unitInfo = unitInfo.trim().ifBlank { null },
        url = url.trim().ifBlank { "https://example.com" },
        imageUrl = imageUrl.trim().ifBlank { null },
    )

    IndustrialDialog(
        title = if (initial == null) "NEUES PRODUKT ANLEGEN" else "PRODUKT BEARBEITEN",
        onDismiss = onDismiss,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProductThumbnail(product = previewProduct, size = 62.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                IndustrialButton(
                    text = "KAMERA / GALERIE",
                    onClick = { imagePicker.open() },
                    primary = false,
                    icon = Icons.Outlined.Image,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (imageUrl.isNotBlank()) {
                    Text(
                        text = "Bild entfernen",
                        color = IndustrialColors.AlertRed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        modifier = Modifier.clickable { imageUrl = "" },
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        IndustrialTextField(
            value = title,
            onValueChange = { title = it },
            label = "PRODUKTTITEL",
            placeholder = "z. B. Bio Zimmerpflanzenerde 10 L",
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = url,
            onValueChange = { url = it },
            label = "SHOP-LINK (HTTPS://…)",
            placeholder = "https://www.bellaflora.at/…",
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = "PREIS (€)",
                placeholder = "12,99",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            IndustrialTextField(
                value = unitInfo,
                onValueChange = { unitInfo = it },
                label = "EINHEIT (OPT.)",
                placeholder = "10 L / 500 ml",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = imageUrl,
            onValueChange = { imageUrl = it },
            label = "BILD-URL ODER LOKALER PFAD",
            placeholder = "https://… oder über Galerie wählen",
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "KATEGORIE",
            color = IndustrialColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEach { cat ->
                IndustrialChip(
                    text = "${cat.emoji} ${cat.name}",
                    selected = categoryKey == cat.key,
                    onClick = { categoryKey = cat.key },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "LIEFERANT",
            color = IndustrialColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            suppliers.forEach { shop ->
                IndustrialChip(
                    text = shop.name,
                    selected = shopName.equals(shop.domain, ignoreCase = true),
                    onClick = { shopName = shop.domain },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialButton(
                text = "ABBRECHEN",
                onClick = onDismiss,
                primary = false,
                modifier = Modifier.weight(1f),
            )
            IndustrialButton(
                text = "SPEICHERN",
                onClick = {
                    val cleanUrl = url.trim()
                    val cleanTitle = title.trim()
                    if (cleanTitle.isNotEmpty() && cleanUrl.startsWith("http")) {
                        onSave(
                            ShopProduct(
                                category = categoryKey,
                                title = cleanTitle,
                                shopName = shopName.trim().ifBlank { "custom" },
                                priceEur = priceText.trim().replace(",", ".").toDoubleOrNull(),
                                unitInfo = unitInfo.trim().ifBlank { null },
                                url = cleanUrl,
                                isAffiliate = initial?.isAffiliate ?: false,
                                imageUrl = imageUrl.trim().ifBlank { null },
                            ),
                        )
                    }
                },
                primary = true,
                enabled = title.isNotBlank() && url.trim().startsWith("http"),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SupplierEditorDialog(
    initial: GardenShop?,
    onDismiss: () -> Unit,
    onSave: (name: String, domain: String, tagline: String, searchUrlTemplate: String) -> Unit,
) {
    var name by remember(initial?.key) { mutableStateOf(initial?.name.orEmpty()) }
    var domain by remember(initial?.key) { mutableStateOf(initial?.domain.orEmpty()) }
    var tagline by remember(initial?.key) { mutableStateOf(initial?.tagline.orEmpty()) }
    var searchTemplate by remember(initial?.key) { mutableStateOf(initial?.searchUrlTemplate.orEmpty()) }

    IndustrialDialog(
        title = if (initial == null) "LIEFERANT HINZUFÜGEN" else "LIEFERANT BEARBEITEN",
        onDismiss = onDismiss,
    ) {
        IndustrialTextField(
            value = name,
            onValueChange = { name = it },
            label = "NAME",
            placeholder = "z. B. Dehner Österreich",
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = domain,
            onValueChange = { domain = it },
            label = "DOMAIN",
            placeholder = "z. B. dehner.at",
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = tagline,
            onValueChange = { tagline = it },
            label = "KURZBESCHREIBUNG",
            placeholder = "Gartencenter & Zimmerpflanzen",
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = searchTemplate,
            onValueChange = { searchTemplate = it },
            label = "SUCH-URL VORLAGE (MIT {q})",
            placeholder = "https://www.dehner.at/search/?q={q}",
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialButton("ABBRECHEN", onDismiss, primary = false, modifier = Modifier.weight(1f))
            IndustrialButton(
                text = if (initial == null) "ANLEGEN" else "SPEICHERN",
                onClick = { onSave(name, domain, tagline, searchTemplate) },
                primary = true,
                enabled = name.isNotBlank() && domain.isNotBlank(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, emoji: String, searchQuery: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🪴") }
    var query by remember { mutableStateOf("") }

    IndustrialDialog(title = "KATEGORIE HINZUFÜGEN", onDismiss = onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialTextField(
                value = emoji,
                onValueChange = { emoji = it.take(4) },
                label = "EMOJI",
                placeholder = "🪴",
                modifier = Modifier.width(82.dp),
            )
            IndustrialTextField(
                value = name,
                onValueChange = { name = it },
                label = "NAME",
                placeholder = "z. B. Übertöpfe",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = query,
            onValueChange = { query = it },
            label = "SCRAPER-SUCHBEGRIFF",
            placeholder = "z. B. Keramik Übertopf Zimmerpflanze",
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialButton("ABBRECHEN", onDismiss, primary = false, modifier = Modifier.weight(1f))
            IndustrialButton(
                text = "ANLEGEN",
                onClick = { onAdd(name, emoji, query) },
                primary = true,
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RuleEditorDialog(
    initial: AiLearnedSkill?,
    onDismiss: () -> Unit,
    onSave: (title: String, target: AiSkillTarget, instruction: String) -> Unit,
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var target by remember(initial?.id) { mutableStateOf(initial?.target ?: AiSkillTarget.BOTH) }
    var instruction by remember(initial?.id) { mutableStateOf(initial?.instruction.orEmpty()) }

    IndustrialDialog(
        title = if (initial == null) "NEUE REGEL / FÄHIGKEIT" else "REGEL BEARBEITEN",
        onDismiss = onDismiss,
    ) {
        IndustrialTextField(
            value = title,
            onValueChange = { title = it },
            label = "KURZTITEL",
            placeholder = "z. B. Haustier-Warnung aktiv",
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "GILT FÜR",
            color = IndustrialColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AiSkillTarget.entries.forEach { t ->
                IndustrialChip(
                    text = t.label,
                    selected = target == t,
                    onClick = { target = t },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = instruction,
            onValueChange = { instruction = it },
            label = "VERHALTENSANWEISUNG",
            placeholder = "Weise bei giftigen Pflanzen immer kurz auf Katzen & Hunde hin.",
            singleLine = false,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialButton("ABBRECHEN", onDismiss, primary = false, modifier = Modifier.weight(1f))
            IndustrialButton(
                text = if (initial == null) "AKTIVIEREN" else "SPEICHERN",
                onClick = { onSave(title, target, instruction) },
                primary = true,
                enabled = instruction.isNotBlank(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun IndustrialConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    danger: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    IndustrialDialog(title = title, onDismiss = onDismiss) {
        Text(
            text = body,
            color = IndustrialColors.TextMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialButton("ABBRECHEN", onDismiss, primary = false, modifier = Modifier.weight(1f))
            IndustrialButton(
                text = confirmLabel,
                onClick = onConfirm,
                primary = !danger,
                danger = danger,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun IndustrialDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(IndustrialColors.Panel)
                    .border(1.5.dp, IndustrialColors.Border, RoundedCornerShape(12.dp)),
            ) {
                HazardStripeBar(height = 5.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    Text(
                        text = title,
                        color = IndustrialColors.AmberBright,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun HazardStripeBar(height: androidx.compose.ui.unit.Dp) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        drawRect(color = IndustrialColors.BgDeep)
        val stripeWidth = 14.dp.toPx()
        val skew = size.height * 1.4f
        var x = -skew
        while (x < size.width + stripeWidth) {
            val path = Path().apply {
                moveTo(x, size.height)
                lineTo(x + stripeWidth * 0.52f, size.height)
                lineTo(x + stripeWidth * 0.52f + skew, 0f)
                lineTo(x + skew, 0f)
                close()
            }
            drawPath(path, color = IndustrialColors.Amber)
            x += stripeWidth
        }
    }
}

@Composable
internal fun IndustrialPanel(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(IndustrialColors.Panel)
            .border(1.dp, IndustrialColors.Border, RoundedCornerShape(10.dp))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = IndustrialColors.Amber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                Text(
                    text = actionLabel,
                    color = IndustrialColors.OnAmber,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(IndustrialColors.Amber)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun IndustrialToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = IndustrialColors.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = IndustrialColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        IndustrialSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun IndustrialSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = IndustrialColors.OnAmber,
            checkedTrackColor = IndustrialColors.Amber,
            checkedBorderColor = IndustrialColors.AmberBright,
            uncheckedThumbColor = IndustrialColors.TextMuted,
            uncheckedTrackColor = IndustrialColors.BgDeep,
            uncheckedBorderColor = IndustrialColors.Border,
        ),
    )
}

@Composable
internal fun IndustrialButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val bg = when {
        danger -> IndustrialColors.AlertRedBg
        primary -> IndustrialColors.Amber
        else -> IndustrialColors.PanelHigh
    }
    val fg = when {
        danger -> IndustrialColors.AlertRed
        primary -> IndustrialColors.OnAmber
        else -> IndustrialColors.Text
    }
    val border = when {
        danger -> IndustrialColors.AlertRed.copy(alpha = 0.65f)
        primary -> IndustrialColors.AmberBright
        else -> IndustrialColors.Border
    }
    val alpha = if (enabled) 1f else 0.45f

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg.copy(alpha = bg.alpha * alpha))
            .border(1.dp, border.copy(alpha = border.alpha * alpha), RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg.copy(alpha = alpha), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = fg.copy(alpha = alpha),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun IndustrialIconBtn(
    icon: ImageVector,
    desc: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(IndustrialColors.PanelHigh)
            .border(1.dp, IndustrialColors.Border, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
internal fun IndustrialChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        color = if (selected) IndustrialColors.OnAmber else IndustrialColors.TextMuted,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        fontSize = 10.5.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) IndustrialColors.Amber else IndustrialColors.PanelHigh)
            .border(1.dp, if (selected) IndustrialColors.AmberBright else IndustrialColors.Border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    )
}

@Composable
internal fun IndustrialTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    isPassword: Boolean = false,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    onDone: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                color = IndustrialColors.TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (singleLine) 42.dp else 72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(IndustrialColors.BgDeep)
                .border(1.dp, IndustrialColors.Border, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(7.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 5,
                textStyle = TextStyle(
                    color = IndustrialColors.Text,
                    fontSize = 13.sp,
                    fontFamily = if (isPassword) FontFamily.Monospace else FontFamily.SansSerif,
                ),
                cursorBrush = SolidColor(IndustrialColors.Amber),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (isPassword || keyboardType != KeyboardType.Text) {
                        KeyboardCapitalization.None
                    } else {
                        KeyboardCapitalization.Sentences
                    },
                    keyboardType = keyboardType,
                    imeAction = imeAction,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onDone?.invoke() },
                    onSend = { onDone?.invoke() },
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = IndustrialColors.TextDim,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            if (trailing != null) {
                Spacer(Modifier.width(7.dp))
                trailing()
            }
        }
    }
}
