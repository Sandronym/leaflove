package com.leaflover.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.domain.ALL_SHOPS_KEY
import com.leaflover.app.domain.GARDEN_SHOPS
import com.leaflover.app.domain.GardenShop
import com.leaflover.app.domain.PLANT_CATEGORY
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.ShopCategory
import com.leaflover.app.domain.WILLHABEN_KEY
import com.leaflover.app.domain.showsWillhaben
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.filterProducts
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.ProductCard
import com.leaflover.app.ui.components.ProductImageCache
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurface
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.OnGold
import com.leaflover.app.ui.theme.Sage
import com.leaflover.app.ui.theme.SageDim

@Composable
fun ShopScreen(
    products: List<ShopProduct>,
    categoryKey: String,
    onSelectCategory: (String) -> Unit,
    selectedShopKey: String,
    onSelectShop: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenWillhaben: (String) -> Unit,
    modifier: Modifier = Modifier,
    categories: List<ShopCategory> = listOf(PLANT_CATEGORY) + SHOP_CATEGORIES,
    shops: List<GardenShop> = GARDEN_SHOPS,
) {
    val activeCategories = categories.ifEmpty { listOf(PLANT_CATEGORY) + SHOP_CATEGORIES }
    val activeShops = shops.ifEmpty { GARDEN_SHOPS }
    val category = shopCategoryByKey(categoryKey, activeCategories) ?: activeCategories.first()
    val isPlants = category.key == PLANT_CATEGORY.key
    val showWillhaben = showsWillhaben(category.key, selectedShopKey, activeShops)
    val selectedShop = activeShops.firstOrNull { it.key == selectedShopKey }
    val context = LocalContext.current
    val visibleProducts = remember(products, category, selectedShop, selectedShopKey) {
        // Willhaben on its own shows only the search, the shops show their plants.
        if (selectedShopKey == WILLHABEN_KEY) emptyList() else filterProducts(products, category.key, selectedShop)
    }
    LaunchedEffect(visibleProducts) {
        if (visibleProducts.isNotEmpty()) {
            ProductImageCache.preload(
                context = context,
                urls = visibleProducts.mapNotNull { it.imageUrl },
                limit = 10,
            )
        }
    }
    var plantQuery by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeCategories, key = { it.key }) { item ->
                        FilterPill(
                            text = "${item.emoji} ${item.name}",
                            selected = item.key == category.key,
                            onClick = { onSelectCategory(item.key) },
                        )
                    }
                }
                SectionLabel(
                    text = "Händler",
                    icon = Icons.Outlined.Storefront,
                    modifier = Modifier.padding(start = 2.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = ALL_SHOPS_KEY) {
                        FilterPill(
                            text = "Alle",
                            selected = selectedShop == null &&
                                !(isPlants && selectedShopKey == WILLHABEN_KEY),
                            onClick = { onSelectShop(ALL_SHOPS_KEY) },
                        )
                    }
                    if (isPlants) {
                        item(key = WILLHABEN_KEY) {
                            FilterPill(
                                text = "Willhaben",
                                selected = selectedShopKey == WILLHABEN_KEY,
                                onClick = { onSelectShop(WILLHABEN_KEY) },
                            )
                        }
                    }
                    items(activeShops, key = { it.key }) { shop ->
                        FilterPill(
                            text = shop.name,
                            selected = shop.key == selectedShop?.key,
                            onClick = { onSelectShop(shop.key) },
                        )
                    }
                }
            }
        }

        if (showWillhaben) {
            item(key = "willhaben") {
                WillhabenCard(
                    query = plantQuery,
                    onQueryChange = { plantQuery = it },
                    onSearch = { onOpenWillhaben(plantQuery) },
                )
            }
        }

        items(visibleProducts, key = { it.url }) { product ->
            ProductCard(product = product, onOpen = onOpenUrl)
        }

        if (visibleProducts.isEmpty() && !showWillhaben) {
            item(key = "no-products") {
                val searchShop = selectedShop ?: activeShops.first()
                ForestCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = when {
                            products.isEmpty() && !isPlants ->
                                "Aktuell sind keine Produkte geladen. Du kannst direkt beim Händler suchen."
                            selectedShop != null ->
                                "Bei ${selectedShop.name} ist gerade nichts zu ${category.name} gelistet."
                            else -> "Zu ${category.name} ist gerade nichts gelistet."
                        },
                        color = Sage,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        text = "Bei ${searchShop.name} suchen",
                        onClick = { onOpenUrl(searchShop.searchUrl(category.searchQuery)) },
                        icon = Icons.Outlined.Search,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        item(key = "shop-info") {
            ForestCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = ForestSurface,
                contentPadding = PaddingValues(16.dp),
                glass = true,
            ) {
                Text(
                    text = "Warum diese Händler?",
                    color = GoldBright,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Kuratierte Betriebe mit regionalem oder biologischem Schwerpunkt. Die Auswahl ist direkt in der App hinterlegt – verbindlich ist der aktuelle Preis im Shop.",
                    color = Sage,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

/** Looks like a product, but searches Willhaben for the typed plant. */
@Composable
private fun WillhabenCard(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    ForestCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp),
        shape = RoundedCornerShape(18.dp),
        glass = true,
    ) {
        Text("Willhaben", color = Cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Pflanzen, Stecklinge & Ableger von privat", color = Sage, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        val inputShape = RoundedCornerShape(16.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(inputShape)
                    .background(ForestBg, inputShape)
                    .border(1.dp, ForestCardBorder, inputShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                textStyle = TextStyle(color = Cream, fontSize = 14.sp),
                cursorBrush = SolidColor(Gold),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "z. B. Monstera Steckling",
                                color = SageDim,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            PillButton(
                text = "Suchen",
                onClick = onSearch,
                icon = Icons.Outlined.Search,
                height = 38.dp,
                horizontalPadding = 12.dp,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    PillButton(
        text = text,
        onClick = onClick,
        filled = selected,
        contentColor = if (selected) OnGold else Cream,
        borderColor = if (selected) Gold else ForestCardBorder,
        height = 38.dp,
        horizontalPadding = 14.dp,
        fontSize = 13.sp,
    )
}
