package com.leaflover.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PhotoPlantRecognition
import com.leaflover.app.data.PlantEdit
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.CareSuggestion
import com.leaflover.app.domain.PLANT_PERSONAS
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.PlantTemplate
import com.leaflover.app.domain.personaForNickname
import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.domain.speciesLabel
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.GoldSwitch
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantPolaroid
import com.leaflover.app.ui.components.PlantTemplateGalleryDialog
import com.leaflover.app.ui.components.FloatingHausmeisterButton
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.components.SpeciesPicker
import com.leaflover.app.ui.components.StethoscopeIcon
import com.leaflover.app.ui.components.rememberPhotoSourceController
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.Danger
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestHeader
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SUGGESTION_DELAY_MS = 650L

private enum class DocState { IDLE, LOADING, READY, OFFLINE }

/**
 * Unified Create & Edit Plant screen:
 * - When [plant] is null: creates a new plant with automatic Doc care & toxicity suggestions
 *   as soon as the botanical species is selected.
 * - When [plant] is non-null: edits the existing plant with the exact same layout and Doc checks.
 */
@Composable
fun PlantEditScreen(
    plant: PlantEntity?,
    otherNames: Set<String>,
    personas: List<PlantPersona> = PLANT_PERSONAS,
    plantTemplates: List<PlantTemplate> = emptyList(),
    onBack: () -> Unit,
    onSave: (PlantEdit) -> Unit,
    onDelete: (() -> Unit)? = null,
    onImportPhoto: suspend (Uri) -> Pair<String, String>?,
    onImportTemplateImage: suspend (String) -> Pair<String, String> = { url -> url to url },
    onIdentifyPhoto: suspend (String, CareFacts) -> PhotoPlantRecognition = { _, _ ->
        PhotoPlantRecognition(error = "Foto-Erkennung nicht aktiv.")
    },
    onSuggestCare: suspend (CareFacts) -> Map<CareField, CareSuggestion>?,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCreateMode = plant == null
    val stateKey = plant?.id ?: -1L
    val activePersonas = personas.ifEmpty { PLANT_PERSONAS }

    var nickname by rememberSaveable(stateKey) { mutableStateOf(plant?.nickname.orEmpty()) }
    var scientificName by rememberSaveable(stateKey) { mutableStateOf(plant?.scientificName.orEmpty()) }
    var germanName by rememberSaveable(stateKey) { mutableStateOf(plant?.germanName) }
    var room by rememberSaveable(stateKey) { mutableStateOf(plant?.room ?: "Wohnzimmer") }
    var pot by rememberSaveable(stateKey) { mutableStateOf(plant?.potType ?: "Terrakotta") }
    var potSize by rememberSaveable(stateKey) { mutableStateOf(plant?.potSizeCm.orEmptyText()) }
    var substrate by rememberSaveable(stateKey) { mutableStateOf(plant?.substrate ?: "Aroid-Mix") }
    var light by rememberSaveable(stateKey) { mutableStateOf(plant?.light ?: "Indirektes Licht") }
    var leafCount by rememberSaveable(stateKey) { mutableStateOf(plant?.leafCount.orEmptyText()) }
    var leafSize by rememberSaveable(stateKey) { mutableStateOf(plant?.leafSizeCm.orEmptyText()) }
    var amount by rememberSaveable(stateKey) { mutableStateOf((plant?.waterAmountMl ?: 100).toString()) }
    var interval by rememberSaveable(stateKey) { mutableStateOf((plant?.waterIntervalDays ?: 7).toString()) }
    var fertilize by rememberSaveable(stateKey) { mutableStateOf((plant?.fertilizeDays ?: 14).toString()) }
    var toxic by rememberSaveable(stateKey) { mutableStateOf(plant?.toxicToPets ?: false) }
    var imageRes by rememberSaveable(stateKey) { mutableStateOf(plant?.imageRes ?: "plant_generic") }
    var heroImageRes by rememberSaveable(stateKey) { mutableStateOf(plant?.heroImageRes ?: "plant_generic") }
    var personaKey by rememberSaveable(stateKey) { mutableStateOf(plant?.personaKey) }
    var showPersonaPicker by remember { mutableStateOf(false) }
    var showTemplateGallery by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val facts = CareFacts(
        scientificName = scientificName.trim(),
        room = room.trim(),
        light = light.trim(),
        substrate = substrate.trim(),
        pot = pot.trim(),
        potSizeCm = potSize.positiveOrNull(),
        leafCount = leafCount.positiveOrNull(),
        leafSizeCm = leafSize.positiveOrNull(),
    )

    // Counts typed/species changes only: accepting a suggestion must not trigger new fetches.
    var typedChanges by remember(stateKey) { mutableIntStateOf(0) }
    var docState by remember(stateKey) { mutableStateOf(DocState.IDLE) }
    var suggestions by remember(stateKey) { mutableStateOf<Map<CareField, CareSuggestion>>(emptyMap()) }
    var photoRecognizing by remember(stateKey) { mutableStateOf(false) }
    var photoRecognition by remember(stateKey) { mutableStateOf<PhotoPlantRecognition?>(null) }

    LaunchedEffect(stateKey, typedChanges) {
        if (facts.scientificName.isBlank()) {
            docState = DocState.IDLE
            suggestions = emptyMap()
            return@LaunchedEffect
        }
        docState = DocState.LOADING
        if (typedChanges > 0) delay(SUGGESTION_DELAY_MS)
        val result = onSuggestCare(facts)
        suggestions = result.orEmpty()
        docState = if (result == null) DocState.OFFLINE else DocState.READY
    }

    val applySuggestionMap: (Map<CareField, CareSuggestion>) -> Unit = { map ->
        map[CareField.POT]?.value?.takeIf { it.isNotBlank() }?.let { pot = it }
        map[CareField.SUBSTRATE]?.value?.takeIf { it.isNotBlank() }?.let { substrate = it }
        map[CareField.LIGHT]?.value?.takeIf { it.isNotBlank() }?.let { light = it }
        map[CareField.WATER_AMOUNT]?.value?.takeIf { it.isNotBlank() }?.let { amount = it }
        map[CareField.WATER_INTERVAL]?.value?.takeIf { it.isNotBlank() }?.let { interval = it }
        map[CareField.FERTILIZE]?.value?.takeIf { it.isNotBlank() }?.let { fertilize = it }
        map[CareField.TOXIC_TO_PETS]?.value?.let { v -> toxic = v.equals("true", ignoreCase = true) }
    }

    val scope = rememberCoroutineScope()
    val applyPhotoRecognition: (PhotoPlantRecognition) -> Unit = { rec ->
        if (rec.scientificName.isNotBlank()) {
            scientificName = rec.scientificName
            germanName = rec.germanName
            if (rec.suggestions.isNotEmpty()) {
                suggestions = rec.suggestions
                applySuggestionMap(rec.suggestions)
                docState = DocState.READY
            } else {
                // If photo recognition only found the species without care fields, ask Doc for care immediately!
                typedChanges++
            }
            onNotice("Gattung & Bedürfnisse übernommen: ${speciesLabel(rec.scientificName, rec.germanName)} ✨")
        }
    }

    val runPhotoIdentification: (String) -> Unit = { photoPath ->
        scope.launch {
            photoRecognizing = true
            photoRecognition = null
            val res = onIdentifyPhoto(photoPath, facts)
            photoRecognizing = false
            photoRecognition = res
            if (res.scientificName.isNotBlank()) {
                if (res.suggestions.isNotEmpty()) {
                    suggestions = res.suggestions
                    docState = DocState.READY
                }
            } else if (!res.error.isNullOrBlank()) {
                onNotice(res.error)
            }
        }
    }

    val photoPicker = rememberPhotoSourceController(
        title = "Pflanzenfoto hinzufügen",
        onPicked = { uri ->
            scope.launch {
                val photo = onImportPhoto(uri)
                if (photo == null) {
                    onNotice("Foto konnte nicht geladen werden.")
                } else {
                    imageRes = photo.first
                    heroImageRes = photo.second
                    // Automatically recognize species & care needs from the newly captured/picked photo!
                    runPhotoIdentification(photo.second)
                }
            }
        },
        onNotice = onNotice,
    )

    val nameTaken = nickname.trim().lowercase() in otherNames
    val amountValue = amount.positiveOrNull()
    val intervalValue = interval.positiveOrNull()
    val fertilizeValue = fertilize.positiveOrNull()
    val canSave = nickname.isNotBlank() && !nameTaken &&
        (scientificName.isNotBlank() || (plant != null && plant.scientificName.isBlank())) &&
        amountValue != null && intervalValue != null && fertilizeValue != null

    val applyAllSuggestions: () -> Unit = {
        applySuggestionMap(suggestions)
        onNotice("Alle Doc-Vorschläge übernommen.")
    }

    @Composable
    fun Suggestion(field: CareField, current: String, unit: String = "", onAccept: (String) -> Unit) {
        DocSuggestion(
            missing = facts.missingFor(field),
            state = docState,
            suggestion = suggestions[field],
            current = current,
            unit = unit,
            onAccept = onAccept,
            modifier = Modifier.width(148.dp),
        )
    }

    Box(modifier = modifier.fillMaxSize().background(ForestBg).imePadding()) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = if (isCreateMode) "Neue Pflanze" else "Bearbeiten",
            onBack = onBack,
            modifier = Modifier.statusBarsPadding(),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlantPolaroid(
                    imageRes = imageRes,
                    caption = nickname.ifBlank { "Neu" },
                    seed = plant?.id ?: 7L,
                    paperWidth = 96.dp,
                    showCaption = true,
                    showTape = true,
                    onClick = { photoPicker.open() },
                )
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { photoPicker.open() }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Outlined.AddAPhoto,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ForestSurface)
                            .border(1.dp, ForestCardBorder, CircleShape)
                            .padding(13.dp)
                            .size(24.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Kamera / Foto", color = GoldBright, fontSize = 11.sp)
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showTemplateGallery = true }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Outlined.Collections,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ForestSurface)
                            .border(1.dp, ForestCardBorder, CircleShape)
                            .padding(13.dp)
                            .size(24.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Vorlagen", color = GoldBright, fontSize = 11.sp)
                }
            }

            // Live PlantDoc photo-recognition banner (species + care needs directly from photo).
            val hasCustomPhoto = heroImageRes.startsWith("/")
            if (photoRecognizing || photoRecognition != null || hasCustomPhoto) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ForestSurface)
                        .border(1.dp, Gold.copy(alpha = if (photoRecognizing || photoRecognition?.scientificName?.isNotBlank() == true) 0.55f else 0.25f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (photoRecognizing) {
                            CircularProgressIndicator(
                                color = Gold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(StethoscopeIcon, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        val rec = photoRecognition
                        Text(
                            text = when {
                                photoRecognizing -> "Plant Doc erkennt Gattung & Bedürfnisse vom Foto …"
                                rec != null && rec.scientificName.isNotBlank() ->
                                    "Doc erkennt: ${speciesLabel(rec.scientificName, rec.germanName)}"
                                rec != null && !rec.error.isNullOrBlank() -> rec.error
                                else -> "Foto per Plant Doc analysieren (Gattung & Bedürfnisse)"
                            },
                            color = if (photoRecognition?.scientificName?.isNotBlank() == true) GoldBright else Cream,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val rec = photoRecognition
                    if (!photoRecognizing && rec != null && rec.scientificName.isNotBlank()) {
                        rec.confidenceNote?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                text = "$note (KI-Einschätzung ohne Gewähr.)",
                                color = Sage,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillButton(
                                text = "Gattung & Bedürfnisse übernehmen",
                                icon = Icons.Outlined.AutoAwesome,
                                onClick = { applyPhotoRecognition(rec) },
                                filled = true,
                                height = 36.dp,
                                horizontalPadding = 10.dp,
                                fontSize = 11.sp,
                                maxLines = 2,
                                modifier = Modifier.weight(1.45f),
                            )
                            if (hasCustomPhoto) {
                                PillButton(
                                    text = "Erneut prüfen",
                                    icon = Icons.Outlined.Refresh,
                                    onClick = { runPhotoIdentification(heroImageRes) },
                                    filled = false,
                                    contentColor = GoldBright,
                                    borderColor = Gold.copy(alpha = 0.55f),
                                    height = 36.dp,
                                    horizontalPadding = 10.dp,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else if (!photoRecognizing && hasCustomPhoto) {
                        PillButton(
                            text = "Gattung & Bedürfnisse per Foto erkennen",
                            icon = Icons.Outlined.AutoAwesome,
                            onClick = { runPhotoIdentification(heroImageRes) },
                            filled = false,
                            contentColor = GoldBright,
                            borderColor = Gold.copy(alpha = 0.55f),
                            height = 34.dp,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }

            ForestTextField(
                value = nickname,
                onValueChange = { nickname = it.take(60) },
                label = if (nameTaken) "Name (schon vergeben)" else "Name",
                placeholder = if (isCreateMode) "z. B. Pia oder Bob" else "",
                modifier = Modifier.fillMaxWidth(),
            )
            SpeciesPicker(
                selected = scientificName.ifBlank { null }?.let { PlantSpecies(it, germanName) },
                onSelect = {
                    scientificName = it?.scientificName.orEmpty()
                    germanName = it?.germanName
                    if (it != null && imageRes == "plant_generic") {
                        imageRes = plantImageFor(it.scientificName)
                        heroImageRes = imageRes
                    }
                    typedChanges++
                },
            )
            ForestTextField(
                value = room,
                onValueChange = {
                    room = it
                    typedChanges++
                },
                label = "Raum",
                modifier = Modifier.fillMaxWidth(),
            )
            val resolvedPersona = remember(personaKey, nickname, activePersonas) {
                personaKey?.let { key -> activePersonas.firstOrNull { it.key.equals(key, ignoreCase = true) } }
                    ?: personaForNickname(nickname.ifBlank { "Pflanze" }, activePersonas)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ForestSurface)
                    .border(1.dp, ForestCardBorder, RoundedCornerShape(16.dp))
                    .clickable { showPersonaPicker = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Face, contentDescription = null, tint = Gold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Persönlichkeit (Pflanzen-Chat)", color = Sage, fontSize = 11.sp)
                    Text(
                        text = if (personaKey.isNullOrBlank()) {
                            "Automatisch (${resolvedPersona.label})"
                        } else {
                            resolvedPersona.label
                        },
                        color = Cream,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = Gold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Topf Ø (cm)", potSize, Modifier.weight(1f)) {
                    potSize = it
                    typedChanges++
                }
                NumberField("Blätter", leafCount, Modifier.weight(1f)) {
                    leafCount = it
                    typedChanges++
                }
                NumberField("Blatt (cm)", leafSize, Modifier.weight(1f)) {
                    leafSize = it
                    typedChanges++
                }
            }

            Column {
                SectionLabel(text = "Pflege & Giftigkeit", icon = StethoscopeIcon)
                Text(
                    text = when (docState) {
                        DocState.OFFLINE -> "Für volle Doc-Vorschläge Gemini API-Key in den Einstellungen hinterlegen (Giftigkeits-Check lokal aktiv)."
                        DocState.IDLE -> "Wähle die botanische Art – der Doc schlägt dann Pflege & Giftigkeit automatisch vor."
                        DocState.LOADING -> "Doc prüft Art, Pflegebedarf & Giftigkeit …"
                        DocState.READY -> "Tippe auf einen Vorschlag vom Doc, um ihn zu übernehmen. KI-Einschätzung ohne Gewähr."
                    },
                    color = Sage,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (suggestions.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    PillButton(
                        text = "Alle Doc-Vorschläge übernehmen",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = applyAllSuggestions,
                        filled = false,
                        contentColor = GoldBright,
                        borderColor = Gold.copy(alpha = 0.65f),
                        height = 36.dp,
                        fontSize = 12.sp,
                    )
                }
            }
            CareRow(
                field = {
                    ForestTextField(
                        value = pot,
                        onValueChange = {
                            pot = it
                            typedChanges++
                        },
                        label = "Topf",
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                suggestion = { Suggestion(CareField.POT, pot) { pot = it } },
            )
            CareRow(
                field = {
                    ForestTextField(
                        value = substrate,
                        onValueChange = {
                            substrate = it
                            typedChanges++
                        },
                        label = "Substrat",
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                suggestion = { Suggestion(CareField.SUBSTRATE, substrate) { substrate = it } },
            )
            CareRow(
                field = {
                    ForestTextField(
                        value = light,
                        onValueChange = {
                            light = it
                            typedChanges++
                        },
                        label = "Licht",
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                suggestion = { Suggestion(CareField.LIGHT, light) { light = it } },
            )
            CareRow(
                field = { NumberField("Wasser (ml)", amount, Modifier.fillMaxWidth()) { amount = it } },
                suggestion = { Suggestion(CareField.WATER_AMOUNT, amount, "ml") { amount = it } },
            )
            CareRow(
                field = { NumberField("Gießen alle (Tage)", interval, Modifier.fillMaxWidth()) { interval = it } },
                suggestion = { Suggestion(CareField.WATER_INTERVAL, interval, "Tage") { interval = it } },
            )
            CareRow(
                field = { NumberField("Düngen alle (Tage)", fertilize, Modifier.fillMaxWidth()) { fertilize = it } },
                suggestion = { Suggestion(CareField.FERTILIZE, fertilize, "Tage") { fertilize = it } },
            )

            // Toxicity row paired with Doc's active toxicity verification!
            val toxicSuggestion = suggestions[CareField.TOXIC_TO_PETS]
            CareRow(
                field = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Giftig für Haustiere", color = Cream, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        GoldSwitch(checked = toxic, onCheckedChange = { toxic = it })
                    }
                },
                suggestion = {
                    val displaySuggestion = toxicSuggestion?.let { s ->
                        val isTox = s.value.equals("true", ignoreCase = true)
                        CareSuggestion(
                            value = if (isTox) "Giftig" else "Ungiftig",
                            reason = s.reason,
                        )
                    }
                    DocSuggestion(
                        missing = facts.missingFor(CareField.TOXIC_TO_PETS),
                        state = docState,
                        suggestion = displaySuggestion,
                        current = if (toxic) "Giftig" else "Ungiftig",
                        unit = "",
                        onAccept = { accepted ->
                            toxic = accepted.equals("Giftig", ignoreCase = true)
                        },
                        modifier = Modifier.width(148.dp),
                    )
                },
            )

            if (!isCreateMode && onDelete != null) {
                PillButton(
                    text = "Pflanze löschen",
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Delete,
                    filled = false,
                    contentColor = Danger,
                    borderColor = Danger.copy(alpha = 0.6f),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestHeader)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "Abbrechen",
                onClick = onBack,
                modifier = Modifier.weight(1f),
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
            )
            PillButton(
                text = if (isCreateMode) "Hinzufügen" else "Speichern",
                onClick = {
                    onSave(
                        PlantEdit(
                            nickname = nickname.trim(),
                            scientificName = scientificName.trim(),
                            germanName = germanName,
                            room = room.trim().ifEmpty { "Wohnzimmer" },
                            potType = pot.trim().ifEmpty { "Terrakotta" },
                            potSizeCm = potSize.positiveOrNull(),
                            substrate = substrate.trim().ifEmpty { "Aroid-Mix" },
                            light = light.trim().ifEmpty { "Indirektes Licht" },
                            leafCount = leafCount.positiveOrNull(),
                            leafSizeCm = leafSize.positiveOrNull(),
                            waterAmountMl = amountValue ?: (plant?.waterAmountMl ?: 100),
                            waterIntervalDays = intervalValue ?: (plant?.waterIntervalDays ?: 7),
                            fertilizeDays = fertilizeValue ?: (plant?.fertilizeDays ?: 14),
                            toxicToPets = toxic,
                            imageRes = imageRes,
                            heroImageRes = heroImageRes,
                            personaKey = personaKey,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
                enabled = canSave,
            )
        }
    }
    FloatingHausmeisterButton(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 84.dp),
    )
    }

    if (showTemplateGallery) {
        PlantTemplateGalleryDialog(
            templates = plantTemplates,
            onSelect = { tpl ->
                showTemplateGallery = false
                if (isCreateMode || scientificName.isBlank()) {
                    scientificName = tpl.scientificName
                    germanName = tpl.germanName
                    typedChanges++
                }
                if (tpl.imageUrl.isNotBlank()) {
                    // Instant preview while saving local copy in background
                    imageRes = tpl.imageUrl
                    heroImageRes = tpl.imageUrl
                    scope.launch {
                        val saved = onImportTemplateImage(tpl.imageUrl)
                        imageRes = saved.first
                        heroImageRes = saved.second
                    }
                }
                onNotice("Vorlage gewählt: ${tpl.germanName} (${tpl.scientificName}) 🌿")
            },
            onDismiss = { showTemplateGallery = false },
        )
    }

    if (showPersonaPicker) {
        val autoPersona = personaForNickname(nickname.ifBlank { "Pflanze" }, activePersonas)
        ForestDialog(onDismiss = { showPersonaPicker = false }, title = "Persönlichkeit wählen") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val isAutoSelected = personaKey.isNullOrBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ForestSurface)
                        .border(
                            if (isAutoSelected) 1.5.dp else 1.dp,
                            if (isAutoSelected) Gold else ForestCardBorder,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable {
                            personaKey = null
                            showPersonaPicker = false
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Automatisch (${autoPersona.label})", color = Cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Passend zum Namen der Pflanze", color = Sage, fontSize = 11.5.sp)
                    }
                    if (isAutoSelected) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Gold, modifier = Modifier.size(19.dp))
                    }
                }
                activePersonas.forEach { persona ->
                    val selected = personaKey.equals(persona.key, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ForestSurface)
                            .border(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) Gold else ForestCardBorder,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                personaKey = persona.key
                                showPersonaPicker = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = persona.label + if (persona.isCustom) " ✨" else "",
                                color = Cream,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = persona.promptStyle,
                                color = Sage,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Gold, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PillButton(
                text = "Schließen",
                onClick = { showPersonaPicker = false },
                modifier = Modifier.fillMaxWidth(),
                filled = false,
                contentColor = Sage,
                borderColor = ForestCardBorder,
            )
        }
    }

    if (confirmDelete && plant != null && onDelete != null) {
        ForestDialog(onDismiss = { confirmDelete = false }, title = "${plant.nickname} löschen?") {
            Text(
                "Die Pflanze, ihre Termine und ihr Chat werden lokal aus der App entfernt.",
                color = Sage,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = "Behalten",
                    onClick = { confirmDelete = false },
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = "Löschen",
                    onClick = {
                        confirmDelete = false
                        onDelete()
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

private fun Int?.orEmptyText(): String = this?.toString().orEmpty()

private fun String.positiveOrNull(): Int? = trim().toIntOrNull()?.takeIf { it > 0 }

@Composable
private fun NumberField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    ForestTextField(
        value = value,
        onValueChange = { text -> onChange(text.filter { it.isDigit() }.take(4)) },
        label = label,
        modifier = modifier,
        keyboardType = KeyboardType.Number,
    )
}

@Composable
private fun CareRow(field: @Composable () -> Unit, suggestion: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) { field() }
        suggestion()
    }
}

/** PlantDoc's value next to a care field; one tap takes it over. */
@Composable
private fun DocSuggestion(
    missing: String?,
    state: DocState,
    suggestion: CareSuggestion?,
    current: String,
    unit: String,
    onAccept: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val note = when {
        missing != null -> missing
        state == DocState.LOADING -> "Doc prüft …"
        suggestion == null -> "–"
        suggestion.value.equals(current.trim(), ignoreCase = true) -> {
            if (suggestion.reason.isNotBlank()) "Passt ✓ · ${suggestion.reason}" else "Passt so ✓"
        }
        else -> null
    }
    if (note != null || suggestion == null) {
        Text(
            text = note.orEmpty(),
            color = SageDim,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.padding(start = 6.dp),
        )
        return
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(ForestSurface, shape)
            .border(1.dp, Gold.copy(alpha = 0.6f), shape)
            .clickable(onClickLabel = "Vorschlag übernehmen") { onAccept(suggestion.value) }
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(StethoscopeIcon, contentDescription = "Vorschlag vom Doc", tint = Gold, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = "${suggestion.value} $unit".trim(),
                color = GoldBright,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (suggestion.reason.isNotBlank()) {
            Text(
                text = suggestion.reason,
                color = Sage,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
