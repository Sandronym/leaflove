package com.leavelover.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.leavelover.app.domain.GARDEN_SHOPS
import com.leavelover.app.domain.GardenShop
import com.leavelover.app.domain.SHOP_ITEMS
import com.leavelover.app.domain.ShopItem
import com.leavelover.app.domain.gardenShopByKey
import com.leavelover.app.ui.components.ForestCard
import com.leavelover.app.ui.components.PillButton
import com.leavelover.app.ui.components.ScreenHeader
import com.leavelover.app.ui.components.SectionLabel
import com.leavelover.app.ui.theme.ChipGreenBg
import com.leavelover.app.ui.theme.Cream
import com.leavelover.app.ui.theme.ForestBg
import com.leavelover.app.ui.theme.ForestCardBorder
import com.leavelover.app.ui.theme.ForestSurface
import com.leavelover.app.ui.theme.Gold
import com.leavelover.app.ui.theme.GoldBright
import com.leavelover.app.ui.theme.Sage
import com.leavelover.app.ui.theme.SageDim

@Composable
fun ShopScreen(
    selectedShopKey: String,
    onSelectShop: (String) -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenWillhaben: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedShop = gardenShopByKey(selectedShopKey) ?: GARDEN_SHOPS.first()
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
            item(key = "shop-selector") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(
                        text = "Händler wählen",
                        icon = Icons.Outlined.Storefront,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(GARDEN_SHOPS, key = { it.key }) { shop ->
                            ShopSelectorCard(
                                shop = shop,
                                selected = shop.key == selectedShop.key,
                                onClick = { onSelectShop(shop.key) },
                            )
                        }
                    }
                    Text(
                        text = "Produkte öffnen die Suche bei ${selectedShop.name}.",
                        color = Sage,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }

            items(SHOP_ITEMS.chunked(2)) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { item ->
                        ShopCard(
                            item = item,
                            shopName = selectedShop.name,
                            onClick = { onOpenProduct(item.key) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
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
                        text = "Alle vier sind österreichische Betriebe mit regionalem oder biologischem Schwerpunkt. Wir verlinken direkt in deren Suche – ohne Umweg über Amazon.",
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
private fun ShopSelectorCard(
    shop: GardenShop,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .width(162.dp)
            .clip(shape)
            .background(if (selected) ForestSurface else ForestBg, shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Gold else ForestCardBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = shop.name,
                color = if (selected) GoldBright else Cream,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Ausgewählt",
                    tint = Gold,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = shop.tagline,
            color = Sage,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (selected) "Ausgewählt" else "Antippen zum Wählen",
            color = if (selected) Gold else SageDim,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ShopCard(
    item: ShopItem,
    shopName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ForestCard(
        modifier = modifier.height(188.dp),
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = item.name,
                color = Cream,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 21.sp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            Text(text = item.emoji, fontSize = 26.sp, lineHeight = 30.sp)
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "bei $shopName",
            color = Sage,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.price,
                color = GoldBright,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            PillButton(
                text = "Ansehen",
                onClick = onClick,
                height = 38.dp,
                horizontalPadding = 10.dp,
                fontSize = 13.sp,
            )
        }
    }
}
