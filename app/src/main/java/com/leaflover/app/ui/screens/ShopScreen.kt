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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.domain.ALL_SHOPS_KEY
import com.leaflover.app.domain.GARDEN_SHOPS
import com.leaflover.app.domain.SHOP_CATEGORIES
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.filterProducts
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.ui.components.ForestCard
import com.leaflover.app.ui.components.PillButton
import com.leaflover.app.ui.components.ProductCard
import com.leaflover.app.ui.components.ScreenHeader
import com.leaflover.app.ui.components.SectionLabel
import com.leaflover.app.ui.theme.ChipGreenBg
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
) {
    val category = shopCategoryByKey(categoryKey) ?: SHOP_CATEGORIES.first()
    val selectedShop = GARDEN_SHOPS.firstOrNull { it.key == selectedShopKey }
    val visibleProducts = remember(products, category, selectedShop) {
        filterProducts(products, category.key, selectedShop)
    }
    var plantQuery by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        ScreenHeader(
            title = "Shop",
            subtitle = "Österreichische Händler · Produkte & Pflanzen",
            modifier = Modifier.statusBarsPadding(),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SHOP_CATEGORIES, key = { it.key }) { item ->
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
                                selected = selectedShop == null,
                                onClick = { onSelectShop(ALL_SHOPS_KEY) },
                            )
                        }
                        items(GARDEN_SHOPS, key = { it.key }) { shop ->
                            FilterPill(
                                text = shop.name,
                                selected = shop.key == selectedShop?.key,
                                onClick = { onSelectShop(shop.key) },
                            )
                        }
                    }
                }
            }

            items(visibleProducts, key = { it.url }) { product ->
                ProductCard(product = product, onOpen = onOpenUrl)
            }

            if (visibleProducts.isEmpty()) {
                item(key = "no-products") {
                    val searchShop = selectedShop ?: GARDEN_SHOPS.first()
                    ForestCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Text(
                            text = when {
                                products.isEmpty() ->
                                    "Noch keine Produkte geladen. Sie erscheinen, sobald der PlantBuddy-Server erreichbar ist."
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

            item(key = "willhaben-plants") {
                ForestCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    backgroundColor = ForestSurface,
                    borderColor = Gold.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ChipGreenBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFlorist,
                                contentDescription = null,
                                tint = Gold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Pflanzen auf Willhaben suchen",
                                color = GoldBright,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Willhaben nutzen wir nur für Pflanzen, Stecklinge & Ableger aus der Region – Zubehör findest du bei den Händlern oben.",
                                color = Sage,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val inputShape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = plantQuery,
                            onValueChange = { plantQuery = it },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(inputShape)
                                .background(ForestBg, inputShape)
                                .border(1.dp, ForestCardBorder, inputShape)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            textStyle = TextStyle(color = Cream, fontSize = 14.sp),
                            cursorBrush = SolidColor(Gold),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onOpenWillhaben(plantQuery) }),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (plantQuery.isEmpty()) {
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
                            onClick = { onOpenWillhaben(plantQuery) },
                            icon = Icons.Outlined.Search,
                            height = 44.dp,
                            horizontalPadding = 12.dp,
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
                ) {
                    Text(
                        text = "Warum diese Händler?",
                        color = GoldBright,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Alle vier sind österreichische Betriebe mit regionalem oder biologischem Schwerpunkt. Die Preise werden einmal täglich abgeglichen – verbindlich ist der Preis im Shop.",
                        color = Sage,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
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
