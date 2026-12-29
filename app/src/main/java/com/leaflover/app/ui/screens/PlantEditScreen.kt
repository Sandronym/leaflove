package com.leaflover.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Delete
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
import com.leaflover.app.data.PlantEdit
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.domain.CareFacts
import com.leaflover.app.domain.CareField
import com.leaflover.app.domain.CareSuggestion
import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.ui.components.ForestDialog
import com.leaflover.app.ui.components.ForestTextField
import com.leaflover.app.ui.components.GoldSwitch
import com.leaflover.app.ui.components.PLANT_IMAGES
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.PlantAvatar
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.components.SpeciesPicker
import com.leaflover.app.ui.components.StethoscopeIcon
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

private const val SUGGESTION_DELAY_MS = 900L

private enum class DocState { IDLE, LOADING, READY, OFFLINE }

@Composable
fun PlantEditScreen(
    plant: PlantEntity,
    otherNames: Set<String>,
    onBack: () -> Unit,
    onSave: (PlantEdit) -> Unit,
    onDelete: () -> Unit,
    onImportPhoto: suspend (Uri) -> Pair<String, String>?,
    onSuggestCare: suspend (CareFacts) -> Map<CareField, CareSuggestion>?,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nickname by rememberSaveable(plant.id) { mutableStateOf(plant.nickname) }
    var scientificName by rememberSaveable(plant.id) { mutableStateOf(plant.scientificName) }
    var germanName by rememberSaveable(plant.id) { mutableStateOf(plant.germanName) }
    var room by rememberSaveable(plant.id) { mutableStateOf(plant.room) }
    var pot by rememberSaveable(plant.id) { mutableStateOf(plant.potType) }
    var potSize by rememberSaveable(plant.id) { mutableStateOf(plant.potSizeCm.orEmptyText()) }
    var substrate by rememberSaveable(plant.id) { mutableStateOf(plant.substrate) }
    var light by rememberSaveable(plant.id) { mutableStateOf(plant.light) }
    var leafCount by rememberSaveable(plant.id) { mutableStateOf(plant.leafCount.orEmptyText()) }
    var leafSize by rememberSaveable(plant.id) { mutableStateOf(plant.leafSizeCm.orEmptyText()) }
    var amount by rememberSaveable(plant.id) { mutableStateOf(plant.waterAmountMl.toString()) }
    var interval by rememberSaveable(plant.id) { mutableStateOf(plant.waterIntervalDays.toString()) }
    var fertilize by rememberSaveable(plant.id) { mutableStateOf(plant.fertilizeDays.toString()) }
    var toxic by rememberSaveable(plant.id) { mutableStateOf(plant.toxicToPets) }
    var imageRes by rememberSaveable(plant.id) { mutableStateOf(plant.imageRes) }
    var heroImageRes by rememberSaveable(plant.id) { mutableStateOf(plant.heroImageRes) }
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

    // Counts typed changes only: accepting a suggestion must not trigger new ones.
    var typedChanges by remember(plant.id) { mutableIntStateOf(0) }
    var docState by remember(plant.id) { mutableStateOf(DocState.IDLE) }
    var suggestions by remember(plant.id) { mutableStateOf<Map<CareField, CareSuggestion>>(emptyMap()) }
    LaunchedEffect(plant.id, typedChanges) {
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

    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val photo = onImportPhoto(uri)
                if (photo == null) {
                    onNotice("Foto konnte nicht geladen werden.")
                } else {
                    imageRes = photo.first
                    heroImageRes = photo.second
                }
            }
        }
    }

    val nameTaken = nickname.trim().lowercase() in otherNames
    val amountValue = amount.positiveOrNull()
    val intervalValue = interval.positiveOrNull()
    val fertilizeValue = fertilize.positiveOrNull()
    val canSave = nickname.isNotBlank() && !nameTaken &&
        (scientificName.isNotBlank() || plant.scientificName.isBlank()) &&
        amountValue != null && intervalValue != null && fertilizeValue != null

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

    Column(modifier.fillMaxSize().background(ForestBg).imePadding()) {
        ScreenHeader(
            title = "Bearbeiten",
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
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlantAvatar(imageRes = imageRes, size = 92.dp, borderColor = Gold)
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }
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
                            .padding(13.dp)
                            .size(24.dp),
                    )
                    Text("Eigenes Foto", color = GoldBright, fontSize = 11.sp)
                }
                PLANT_IMAGES.forEach { (key, label) ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                imageRes = key
                                heroImageRes = if (key == "plant_brian") "hero_brian" else key
                            }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PlantAvatar(
                            imageRes = key,
                            size = 50.dp,
                            borderColor = if (key == imageRes) Gold else ForestCardBorder,
                        )
                        Text(label, color = Sage, fontSize = 11.sp)
                    }
                }
            }

            ForestTextField(
                value = nickname,
                onValueChange = { nickname = it.take(60) },
                label = if (nameTaken) "Name (schon vergeben)" else "Name",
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
                SectionLabel(text = "Pflege", icon = StethoscopeIcon)
                Text(
                    text = when (docState) {
                        DocState.OFFLINE -> "Der Doc ist gerade nicht erreichbar."
                        DocState.IDLE -> "Wähle die Art, dann macht der Doc Vorschläge."
                        else -> "Tippe auf einen Vorschlag vom Doc, um ihn zu übernehmen. KI-Einschätzung ohne Gewähr."
                    },
                    color = Sage,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Giftig für Haustiere", color = Cream, fontSize = 15.sp, modifier = Modifier.weight(1f))
                GoldSwitch(checked = toxic, onCheckedChange = { toxic = it })
            }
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
                text = "Speichern",
                onClick = {
                    onSave(
                        PlantEdit(
                            nickname = nickname.trim(),
                            scientificName = scientificName.trim(),
                            germanName = germanName,
                            room = room.trim().ifEmpty { "Ohne Raum" },
                            potType = pot.trim().ifEmpty { "Topf unbekannt" },
                            potSizeCm = potSize.positiveOrNull(),
                            substrate = substrate.trim().ifEmpty { "Substrat unbekannt" },
                            light = light.trim().ifEmpty { "Licht unbekannt" },
                            leafCount = leafCount.positiveOrNull(),
                            leafSizeCm = leafSize.positiveOrNull(),
                            waterAmountMl = amountValue ?: plant.waterAmountMl,
                            waterIntervalDays = intervalValue ?: plant.waterIntervalDays,
                            fertilizeDays = fertilizeValue ?: plant.fertilizeDays,
                            toxicToPets = toxic,
                            imageRes = imageRes,
                            heroImageRes = heroImageRes,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
                enabled = canSave,
            )
        }
    }

    if (confirmDelete) {
        ForestDialog(onDismiss = { confirmDelete = false }, title = "${plant.nickname} löschen?") {
            Text(
                "Die Pflanze, ihre Termine und ihr Chat verschwinden aus der App. Auch der Telegram-Bot kennt sie dann nicht mehr.",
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
        state == DocState.LOADING -> "Doc überlegt …"
        suggestion == null -> "–"
        suggestion.value.equals(current.trim(), ignoreCase = true) -> "Passt so ✓"
        else -> null
    }
    if (note != null || suggestion == null) {
        Text(note.orEmpty(), color = SageDim, fontSize = 12.sp, modifier = modifier.padding(start = 8.dp))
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
