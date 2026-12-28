package com.leaflover.app.ui.components

import com.leaflover.app.domain.speciesLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.SpeciesSearch
import com.leaflover.app.domain.MIN_SPECIES_QUERY_LENGTH
import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.commonHouseplantMatches
import com.leaflover.app.domain.mergeSpecies
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.Sage
import kotlinx.coroutines.delay

/** Search field for a species; [selected] is null until a result was picked. */
@Composable
fun SpeciesPicker(
    selected: PlantSpecies?,
    onSelect: (PlantSpecies?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val search = remember { SpeciesSearch() }
    var query by remember { mutableStateOf(selected?.scientificName.orEmpty()) }
    var results by remember { mutableStateOf<List<PlantSpecies>>(emptyList()) }
    var hint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, selected) {
        val text = query.trim()
        hint = null
        results = emptyList()
        if (text == selected?.scientificName || text.length < MIN_SPECIES_QUERY_LENGTH) return@LaunchedEffect
        val common = commonHouseplantMatches(text)
        results = common
        hint = "Suche …"
        delay(400)
        val found = search.search(text)
        results = mergeSpecies(common, found.orEmpty())
        hint = when {
            found == null -> "Botanik-Datenbank nicht erreichbar."
            results.isEmpty() -> "Nichts gefunden."
            else -> null
        }
    }

    Column(modifier) {
        ForestTextField(
            value = query,
            onValueChange = {
                query = it
                if (selected != null && it.trim() != selected.scientificName) onSelect(null)
            },
            label = "Art suchen (deutsch oder botanisch)",
            placeholder = "z. B. Kaktus oder Monstera",
            modifier = Modifier.fillMaxWidth(),
        )
        if (selected != null) {
            Text(
                "✓ ${speciesLabel(selected.scientificName, selected.germanName)}",
                color = Gold,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )
            return@Column
        }
        results.forEach { species ->
            SpeciesRow(
                title = species.germanName ?: species.scientificName,
                subtitle = listOfNotNull(species.scientificName.takeIf { species.germanName != null }, species.family).joinToString(" · "),
                onClick = {
                    query = species.scientificName
                    onSelect(species)
                },
            )
        }
        hint?.let {
            Text(it, color = Sage, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        }
        val typed = query.trim()
        if (typed.length >= MIN_SPECIES_QUERY_LENGTH && hint != "Suche …") {
            SpeciesRow(
                title = "„$typed“ so übernehmen",
                subtitle = "Falls die Art nicht dabei ist",
                onClick = { onSelect(PlantSpecies(typed)) },
            )
        }
        Text(
            "Quelle: GBIF",
            color = Sage,
            fontSize = 10.sp,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
}

@Composable
private fun SpeciesRow(title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Spacer(Modifier.height(6.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ForestBg, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(title, color = Cream, fontSize = 14.sp)
        if (subtitle.isNotEmpty()) Text(subtitle, color = Sage, fontSize = 12.sp)
    }
}

@Composable
fun SpeciesDialog(
    current: String,
    currentGermanName: String?,
    onDismiss: () -> Unit,
    onSave: (PlantSpecies) -> Unit,
) {
    var species by remember {
        mutableStateOf(current.ifBlank { null }?.let { PlantSpecies(it, currentGermanName) })
    }
    ForestDialog(onDismiss = onDismiss, title = "Art festlegen") {
        SpeciesPicker(selected = species, onSelect = { species = it })
        Spacer(Modifier.height(14.dp))
        PillButton(
            text = "Speichern",
            onClick = {
                species?.let(onSave)
                onDismiss()
            },
            enabled = species != null && species?.scientificName != current,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
