package com.leaflover.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.data.MarketAiSearchResult
import com.leaflover.app.data.MarketSearchMatch
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.searchProductsLocally
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val MARKET_EXAMPLE_QUERIES = listOf(
    "Kleine Fliegen in der Erde",
    "Luftige Erde für Monstera",
    "Hilfe gegen Thripse",
    "Günstiger Bio-Dünger",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketSearchDialog(
    products: List<ShopProduct>,
    aiAvailable: Boolean,
    onAiSearch: suspend (String) -> MarketAiSearchResult,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var aiLoading by remember { mutableStateOf(false) }
    var aiResult by remember { mutableStateOf<MarketAiSearchResult?>(null) }
    var lastAiQuery by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val localHits = remember(products, query) {
        searchProductsLocally(products, query, limit = 12)
    }

    fun runAiNow(targetQuery: String) {
        val cleaned = targetQuery.trim()
        if (!aiAvailable || cleaned.length < 3 || cleaned == lastAiQuery) return
        scope.launch {
            aiLoading = true
            lastAiQuery = cleaned
            val res = runCatching { onAiSearch(cleaned) }.getOrElse {
                MarketAiSearchResult(error = "KI-Suche gerade nicht erreichbar.")
            }
            if (query.trim() == cleaned) {
                aiResult = res
            }
            aiLoading = false
        }
    }

    LaunchedEffect(query, aiAvailable) {
        val cleaned = query.trim()
        if (cleaned.length < 3) {
            aiResult = null
            lastAiQuery = ""
            aiLoading = false
            return@LaunchedEffect
        }
        if (aiAvailable) {
            delay(650)
            if (query.trim() == cleaned && cleaned != lastAiQuery) {
                aiLoading = true
                lastAiQuery = cleaned
                val res = runCatching { onAiSearch(cleaned) }.getOrElse {
                    MarketAiSearchResult(error = "KI-Suche gerade nicht erreichbar.")
                }
                if (query.trim() == cleaned) {
                    aiResult = res
                }
                aiLoading = false
            }
        }
    }

    val displayedMatches: List<MarketSearchMatch> = remember(aiResult, localHits, query) {
        val aiMatches = aiResult?.matches.orEmpty()
        if (aiMatches.isNotEmpty()) {
            aiMatches
        } else {
            localHits.map { MarketSearchMatch(product = it, reason = null) }
        }
    }

    ForestDialog(onDismiss = onDismiss, title = "Market-Suche") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                label = {
                    Text(
                        if (aiAvailable) "Problem, Pflanze oder Produkt…" else "Produkt oder Thema suchen…",
                        color = Sage,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runAiNow(query) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Cream,
                    unfocusedTextColor = Cream,
                    focusedContainerColor = ForestBg,
                    unfocusedContainerColor = ForestBg,
                    focusedBorderColor = Gold,
                    unfocusedBorderColor = ForestCardBorder,
                    cursorColor = Gold,
                    focusedLabelColor = Gold,
                    unfocusedLabelColor = Sage,
                ),
            )
            if (aiAvailable) {
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = { runAiNow(query) },
                    contentDescription = "KI Best-Fit Suche starten",
                    size = 44.dp,
                    iconSize = 20.dp,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (aiAvailable) Icons.Outlined.AutoAwesome else Icons.Outlined.Search,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = when {
                    aiLoading -> "KI sucht die besten Treffer aus ${products.size} Produkten…"
                    aiAvailable -> "KI Best-Fit durchsucht ${products.size} kuratierte Produkte"
                    else -> "Lokale Suche über ${products.size} Produkte (mit Gemini-Key inkl. KI-Verständnis)"
                },
                color = Sage,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.weight(1f),
            )
            if (aiLoading) {
                Spacer(Modifier.width(6.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = Gold,
                )
            }
        }

        if (query.trim().isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Beispiele:", color = SageDim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MARKET_EXAMPLE_QUERIES.forEach { suggestion ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ForestSurfaceHigh)
                            .border(1.dp, ForestCardBorder, RoundedCornerShape(50))
                            .clickable { query = suggestion }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(suggestion, color = GoldBright, fontSize = 12.sp)
                    }
                }
            }
        } else {
            val summary = aiResult?.summary
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ChipGreenBg)
                        .border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = GoldBright,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = summary,
                        color = Cream,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            if (displayedMatches.isEmpty() && !aiLoading) {
                Text(
                    text = "Keine passenden Produkte für „${query.trim()}“ im aktuellen Katalog gefunden.",
                    color = Sage,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    displayedMatches.forEach { match ->
                        ProductCard(
                            product = match.product,
                            aiReason = match.reason,
                            onOpen = { url ->
                                onDismiss()
                                onOpenUrl(url)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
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
