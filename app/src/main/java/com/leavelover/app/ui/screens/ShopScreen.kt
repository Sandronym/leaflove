package com.leavelover.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leavelover.app.domain.SHOP_ITEMS
import com.leavelover.app.domain.ShopItem
import com.leavelover.app.ui.components.ForestCard
import com.leavelover.app.ui.components.PillButton
import com.leavelover.app.ui.components.ScreenHeader
import com.leavelover.app.ui.theme.ChipGreenBg
import com.leavelover.app.ui.theme.Cream
import com.leavelover.app.ui.theme.ForestBg
import com.leavelover.app.ui.theme.ForestCardBorder
import com.leavelover.app.ui.theme.ForestSurface
import com.leavelover.app.ui.theme.Gold
import com.leavelover.app.ui.theme.GoldBright
import com.leavelover.app.ui.theme.Sage

@Composable
fun ShopScreen(
    onOpenProduct: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestBg),
    ) {
        ScreenHeader(
            title = "Shop",
            subtitle = "Empfohlen für deine Flotte",
            modifier = Modifier.statusBarsPadding(),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(SHOP_ITEMS.chunked(2)) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { item ->
                        ShopCard(
                            item = item,
                            onClick = { onOpenProduct(item.key) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            item(key = "shop-info") {
                ForestCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    backgroundColor = ForestSurface,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ChipGreenBg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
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
                                text = "Über Willhaben suchen",
                                color = GoldBright,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Jeder „Ansehen“-Button öffnet Willhaben mit vorausgewählten Suchfiltern in deinem Browser. So findest du passende Angebote direkt bei den Anbietern – ohne Umweg über einen eigenen Marktplatz.",
                                color = Sage,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopCard(
    item: ShopItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ForestCard(
        modifier = modifier.height(184.dp),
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
