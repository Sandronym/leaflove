package com.leaflover.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.slugifyKey
import com.leaflover.app.domain.PERSONA_LABEL_MAX_CHARS
import com.leaflover.app.domain.PERSONA_LABEL_MAX_WORDS
import com.leaflover.app.domain.PlantPersona
import com.leaflover.app.domain.ScriptDistiller
import com.leaflover.app.domain.isValidPersonaLabel
import com.leaflover.app.domain.limitPersonaLabelInput
import com.leaflover.app.domain.personaForPlant
import com.leaflover.app.domain.sanitizePersonaLabel
import com.leaflover.app.ui.theme.IndustrialColors
import kotlinx.coroutines.launch

/**
 * Industrial Backroom Persona-Studio:
 * - Import film scripts / .txt / .srt / dialogue excerpts (or paste directly)
 * - Optionally filter by character/role name
 * - One-shot Gemini style distillation into compact promptStyle + speechTraits + few-shot lines
 * - Edit, delete, reset built-ins, and assign personas directly to plants
 */
@Composable
internal fun BackroomPersonasTab(
    personas: List<PlantPersona>,
    plants: List<PlantEntity>,
    trainingBusy: Boolean,
    apiConnected: Boolean,
    onReadTextDocument: suspend (Uri) -> Pair<String, String>?,
    onTrainPersonaFromText: suspend (String, String, String, String, String?) -> PlantPersona?,
    onSavePersona: (PlantPersona) -> Unit,
    onDeletePersona: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onAssignPlantPersona: (Long, String?) -> Unit,
    onNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var scriptText by rememberSaveable { mutableStateOf("") }
    var loadedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var characterFilter by rememberSaveable { mutableStateOf("") }
    var desiredName by rememberSaveable { mutableStateOf("") }
    var extraNotes by rememberSaveable { mutableStateOf("") }

    var editingPersona by remember { mutableStateOf<PlantPersona?>(null) }
    var creatingManual by remember { mutableStateOf(false) }
    var assigningPersona by remember { mutableStateOf<PlantPersona?>(null) }

    val textFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = onReadTextDocument(uri)
                if (loaded != null) {
                    loadedFileName = loaded.first
                    scriptText = loaded.second
                    onNotice("Textvorlage „${loaded.first}“ (${loaded.second.length} Zeichen) geladen.")
                } else {
                    onNotice("Datei konnte nicht als Text gelesen werden.")
                }
            }
        }
    }

    val extractionPreview = remember(scriptText, characterFilter) {
        if (scriptText.isBlank()) {
            null
        } else {
            ScriptDistiller.extractSample(
                rawText = scriptText,
                characterName = characterFilter.trim().ifBlank { null },
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IndustrialPanel(title = "STIL-TRAINER // TEXTVORLAGE & FILMSKRIPT") {
            Text(
                text = if (apiConnected) {
                    "Lade ein Filmskript (.txt/.srt) oder füge Dialogzeilen eines Charakters ein. Gemini destilliert einmalig Tonfall, Sprachmuster & Beispielsätze in ein kompaktes Persona-Profil."
                } else {
                    "Offline-Modus: Lädt & filtert Dialogzeilen direkt als bearbeitbaren Entwurf. Mit Gemini API-Key erfolgt zusätzlich eine tiefe Stil-Analyse."
                },
                color = IndustrialColors.TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IndustrialButton(
                    text = "DATEI (.TXT / .SRT)",
                    onClick = { textFileLauncher.launch(arrayOf("text/*", "application/x-subrip", "*/*")) },
                    primary = false,
                    icon = Icons.Outlined.FileOpen,
                    modifier = Modifier.weight(1f),
                )
                if (scriptText.isNotBlank()) {
                    IndustrialButton(
                        text = "LEEREN",
                        onClick = {
                            scriptText = ""
                            loadedFileName = null
                        },
                        primary = false,
                        danger = true,
                    )
                }
            }

            if (loadedFileName != null || extractionPreview != null) {
                Spacer(Modifier.height(8.dp))
                val infoLine = buildString {
                    loadedFileName?.let { append("$it · ") }
                    extractionPreview?.let { ex ->
                        if (characterFilter.isNotBlank()) {
                            if (ex.filteredByCharacter) {
                                append("${ex.matchedLines} Dialogzeilen für „${characterFilter.trim()}“ erkannt")
                            } else {
                                append("Kein direkter Sprecher-Tag für „${characterFilter.trim()}“ – nutze Textauszug (${ex.sampleText.length} Z.)")
                            }
                        } else {
                            append("${ex.totalLines} Zeilen (${scriptText.length} Z.) · Sample: ${ex.sampleText.length} Z.")
                        }
                    }
                }
                Text(
                    text = infoLine,
                    color = if (extractionPreview?.filteredByCharacter == true) IndustrialColors.LedGreen else IndustrialColors.AmberBright,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(IndustrialColors.BgDeep)
                        .border(1.dp, IndustrialColors.Divider, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IndustrialTextField(
                    value = characterFilter,
                    onValueChange = { characterFilter = it },
                    label = "ROLLE / CHARAKTER (OPT.)",
                    placeholder = "z. B. Yoda, Stromberg",
                    modifier = Modifier.weight(1f),
                )
                IndustrialTextField(
                    value = desiredName,
                    onValueChange = { desiredName = limitPersonaLabelInput(it) },
                    label = "PERSONA-NAME (OPT. · MAX. $PERSONA_LABEL_MAX_WORDS WÖRTER)",
                    placeholder = "z. B. Sumpf-Meister",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            IndustrialTextField(
                value = scriptText,
                onValueChange = { scriptText = it },
                label = "FILMSKRIPT / DIALOG-VORLAGE",
                placeholder = "Skript hier einfügen (z. B. YODA: Viel zu lernen du noch hast…) oder oben als .txt laden",
                singleLine = false,
            )
            Spacer(Modifier.height(8.dp))
            IndustrialTextField(
                value = extraNotes,
                onValueChange = { extraNotes = it },
                label = "FEINSCHLIFF-HINWEIS (OPT.)",
                placeholder = "z. B. etwas liebevoller, Wiener Akzent, sehr kurze Antworten",
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IndustrialButton(
                    text = if (trainingBusy) "ANALYSIERE STIL…" else "PERSÖNLICHKEIT TRAINIEREN",
                    onClick = {
                        scope.launch {
                            val distilled = onTrainPersonaFromText(
                                desiredName,
                                characterFilter,
                                scriptText,
                                extraNotes,
                                loadedFileName,
                            )
                            if (distilled != null) {
                                editingPersona = distilled
                            }
                        }
                    },
                    primary = true,
                    enabled = scriptText.isNotBlank() && !trainingBusy,
                    icon = if (trainingBusy) null else Icons.Outlined.AutoAwesome,
                    modifier = Modifier.weight(1f),
                )
                if (trainingBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = IndustrialColors.Amber,
                    )
                }
            }
        }

        IndustrialPanel(
            title = "PERSONA-KATALOG (${personas.size})",
            actionLabel = "+ MANUELL",
            onAction = { creatingManual = true },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Alle Profile stehen im Pflanzen-Chat & unter Bearbeiten bereit.",
                    color = IndustrialColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                IndustrialIconBtn(
                    icon = Icons.Outlined.Restore,
                    desc = "12 Standard-Personas wiederherstellen",
                    tint = IndustrialColors.TextMuted,
                    onClick = onResetDefaults,
                )
            }
            Spacer(Modifier.height(8.dp))
            personas.forEachIndexed { idx, persona ->
                if (idx > 0) HorizontalDivider(color = IndustrialColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
                val assignedPlants = remember(plants, persona.key) {
                    plants.filter { it.personaKey.equals(persona.key, ignoreCase = true) }
                }
                PersonaCatalogRow(
                    persona = persona,
                    assignedPlantNames = assignedPlants.map { it.nickname },
                    onAssign = { assigningPersona = persona },
                    onEdit = { editingPersona = persona },
                    onDelete = { onDeletePersona(persona.key) },
                )
            }
        }
    }

    if (creatingManual || editingPersona != null) {
        PersonaEditorDialog(
            initial = editingPersona,
            onDismiss = {
                creatingManual = false
                editingPersona = null
            },
            onSave = { saved ->
                onSavePersona(saved)
                creatingManual = false
                editingPersona = null
            },
        )
    }

    val targetAssign = assigningPersona
    if (targetAssign != null) {
        AssignPersonaToPlantsDialog(
            persona = targetAssign,
            allPersonas = personas,
            plants = plants,
            onTogglePlant = { plant, assign ->
                onAssignPlantPersona(plant.id, if (assign) targetAssign.key else null)
            },
            onDismiss = { assigningPersona = null },
        )
    }
}

@Composable
private fun PersonaCatalogRow(
    persona: PlantPersona,
    assignedPlantNames: List<String>,
    onAssign: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (persona.isCustom) "CUSTOM" else "STD",
                    color = if (persona.isCustom) IndustrialColors.AmberBright else IndustrialColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (persona.isCustom) IndustrialColors.AmberBg else IndustrialColors.PanelHigh)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = persona.label,
                    color = IndustrialColors.Text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = persona.promptStyle,
                color = IndustrialColors.TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val metaBits = buildList {
                persona.sourceHint?.let { add("Quelle: $it") }
                if (persona.exampleLines.isNotEmpty()) add("${persona.exampleLines.size} Beispielsätze")
                if (assignedPlantNames.isNotEmpty()) add("Aktiv bei: ${assignedPlantNames.joinToString(", ")}")
            }
            if (metaBits.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = metaBits.joinToString(" · "),
                    color = if (assignedPlantNames.isNotEmpty()) IndustrialColors.LedGreen else IndustrialColors.Amber,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                IndustrialIconBtn(
                    icon = Icons.Outlined.LocalFlorist,
                    desc = "Pflanzen zuweisen",
                    tint = IndustrialColors.LedGreen,
                    onClick = onAssign,
                )
                IndustrialIconBtn(
                    icon = Icons.Outlined.Edit,
                    desc = "Persona bearbeiten",
                    tint = IndustrialColors.AmberBright,
                    onClick = onEdit,
                )
            }
            Row(horizontalArrangement = Arrangement.End) {
                IndustrialIconBtn(
                    icon = Icons.Outlined.DeleteOutline,
                    desc = "Persona löschen",
                    tint = IndustrialColors.AlertRed,
                    onClick = onDelete,
                )
            }
        }
    }
}

@Composable
private fun PersonaEditorDialog(
    initial: PlantPersona?,
    onDismiss: () -> Unit,
    onSave: (PlantPersona) -> Unit,
) {
    var label by remember(initial?.key) { mutableStateOf(initial?.label.orEmpty()) }
    var promptStyle by remember(initial?.key) { mutableStateOf(initial?.promptStyle.orEmpty()) }
    var speechTraits by remember(initial?.key) { mutableStateOf(initial?.speechTraits.orEmpty()) }
    var examplesText by remember(initial?.key) {
        mutableStateOf(initial?.exampleLines?.joinToString("\n").orEmpty())
    }
    var sourceHint by remember(initial?.key) { mutableStateOf(initial?.sourceHint.orEmpty()) }

    IndustrialDialog(
        title = if (initial == null) "NEUE PERSÖNLICHKEIT" else "PERSÖNLICHKEIT BEARBEITEN",
        onDismiss = onDismiss,
    ) {
        IndustrialTextField(
            value = label,
            onValueChange = { label = limitPersonaLabelInput(it) },
            label = "NAME DER PERSÖNLICHKEIT",
            placeholder = "z. B. Weiser Sumpf-Meister",
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (label.isBlank() || isValidPersonaLabel(label)) {
                "Max. $PERSONA_LABEL_MAX_WORDS Wörter · max. $PERSONA_LABEL_MAX_CHARS Zeichen"
            } else {
                "Name darf maximal $PERSONA_LABEL_MAX_WORDS Wörter und $PERSONA_LABEL_MAX_CHARS Zeichen haben."
            },
            color = if (label.isBlank() || isValidPersonaLabel(label)) IndustrialColors.TextMuted else IndustrialColors.AlertRed,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 14.sp,
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = promptStyle,
            onValueChange = { promptStyle = it },
            label = "STIL-ANWEISUNG (SYSTEM-PROMPT)",
            placeholder = "Beschreibe Tonfall, Charakter, Humor und Haltung in der Du-Form…",
            singleLine = false,
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = speechTraits,
            onValueChange = { speechTraits = it },
            label = "SPRACHMUSTER & EIGENHEITEN (OPT.)",
            placeholder = "z. B. Kurze Sätze, invertierter Satzbau, trockene Pointen, keine Emojis",
            singleLine = false,
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = examplesText,
            onValueChange = { examplesText = it },
            label = "BEISPIELSÄTZE (1 PRO ZEILE – FEW-SHOT)",
            placeholder = "Durst: Trocken meine Erde ist, junger Gärtner.\nGegossen: Stark die Feuchtigkeit in mir nun ist.",
            singleLine = false,
        )
        Spacer(Modifier.height(8.dp))
        IndustrialTextField(
            value = sourceHint,
            onValueChange = { sourceHint = it },
            label = "QUELLE / NOTIZ (OPT.)",
            placeholder = "z. B. Filmskript · Yoda",
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IndustrialButton("ABBRECHEN", onDismiss, primary = false, modifier = Modifier.weight(1f))
            IndustrialButton(
                text = "SPEICHERN",
                onClick = {
                    val cleanLabel = sanitizePersonaLabel(label, fallback = "")
                    val cleanStyle = promptStyle.trim()
                    if (cleanLabel.isNotEmpty() && cleanStyle.isNotEmpty() && isValidPersonaLabel(cleanLabel)) {
                        val key = initial?.key?.takeIf { it.isNotBlank() }
                            ?: slugifyKey(cleanLabel).ifBlank { "persona_${System.currentTimeMillis() % 100000}" }
                        val lines = examplesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        onSave(
                            PlantPersona(
                                key = key,
                                label = cleanLabel,
                                promptStyle = cleanStyle,
                                speechTraits = speechTraits.trim(),
                                exampleLines = lines,
                                sourceHint = sourceHint.trim().ifBlank { null },
                                isCustom = initial?.isCustom ?: true,
                            ),
                        )
                    }
                },
                primary = true,
                enabled = isValidPersonaLabel(label) && promptStyle.isNotBlank(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AssignPersonaToPlantsDialog(
    persona: PlantPersona,
    allPersonas: List<PlantPersona>,
    plants: List<PlantEntity>,
    onTogglePlant: (PlantEntity, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    IndustrialDialog(
        title = "ZUWEISEN: ${persona.label.uppercase()}",
        onDismiss = onDismiss,
    ) {
        if (plants.isEmpty()) {
            Text(
                text = "Noch keine Pflanzen in der Family vorhanden.",
                color = IndustrialColors.TextMuted,
                fontSize = 12.5.sp,
            )
        } else {
            Text(
                text = "Tippe eine Pflanze an, um ihr diese Persönlichkeit direkt zuzuweisen (oder wieder auf Automatisch zurückzusetzen).",
                color = IndustrialColors.TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plants.forEach { plant ->
                    val assignedHere = plant.personaKey.equals(persona.key, ignoreCase = true)
                    val currentLabel = personaForPlant(plant, allPersonas).label
                    val isAuto = plant.personaKey.isNullOrBlank()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (assignedHere) IndustrialColors.AmberBg else IndustrialColors.BgDeep)
                            .border(
                                1.dp,
                                if (assignedHere) IndustrialColors.Amber else IndustrialColors.Border,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onTogglePlant(plant, !assignedHere) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = plant.nickname,
                                color = IndustrialColors.Text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (isAuto) "Aktuell: Auto ($currentLabel)" else "Aktuell: $currentLabel",
                                color = if (assignedHere) IndustrialColors.AmberBright else IndustrialColors.TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                            )
                        }
                        if (assignedHere) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Zugewiesen",
                                tint = IndustrialColors.AmberBright,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        IndustrialButton("FERTIG", onDismiss, primary = true, modifier = Modifier.fillMaxWidth())
    }
}
