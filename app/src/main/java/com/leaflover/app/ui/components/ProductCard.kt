package com.leaflover.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage

@Composable
fun ProductCard(
    product: ShopProduct,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ForestCard(
        modifier = modifier.fillMaxWidth(),
        onClick = { onOpen(product.url) },
        contentPadding = PaddingValues(12.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Text(
            text = product.title,
            color = Cream,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = product.priceLabel,
                    color = if (product.priceEur != null) GoldBright else Sage,
                    fontSize = if (product.priceEur != null) 17.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = listOfNotNull(
                        product.unitInfo,
                        product.shopName,
                        "Anzeige".takeIf { product.isAffiliate },
                    ).joinToString(" · "),
                    color = Sage,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            PillButton(
                text = "Zum Shop",
                onClick = { onOpen(product.url) },
                height = 38.dp,
                horizontalPadding = 12.dp,
                fontSize = 13.sp,
            )
        }
    }
}
