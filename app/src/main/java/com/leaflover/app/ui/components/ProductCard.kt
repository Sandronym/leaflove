package com.leaflover.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leaflover.app.domain.PLANT_CATEGORY
import com.leaflover.app.domain.ShopProduct
import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.domain.shopCategoryByKey
import com.leaflover.app.ui.theme.ChipGreenBg
import com.leaflover.app.ui.theme.Cream
import com.leaflover.app.ui.theme.ForestBg
import com.leaflover.app.ui.theme.ForestCardBorder
import com.leaflover.app.ui.theme.ForestSurfaceHigh
import com.leaflover.app.ui.theme.Gold
import com.leaflover.app.ui.theme.GoldBright
import com.leaflover.app.ui.theme.Sage

@Composable
fun ProductCard(
    product: ShopProduct,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    aiReason: String? = null,
) {
    ForestCard(
        modifier = modifier.fillMaxWidth(),
        onClick = { onOpen(product.url) },
        contentPadding = PaddingValues(10.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        if (!aiReason.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ChipGreenBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = aiReason,
                    color = GoldBright,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProductThumbnail(product = product, size = 94.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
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
                            fontSize = if (product.priceEur != null) 16.sp else 13.sp,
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
                        height = 36.dp,
                        horizontalPadding = 12.dp,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

/**
 * Displays the scraped shop product photo (memory + disk cached) and seamlessly
 * falls back to a clean generic plant/category image when offline or unavailable.
 */
@Composable
fun ProductThumbnail(
    product: ShopProduct,
    size: Dp = 70.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageUrl = product.imageUrl
    var bitmap by remember(imageUrl) {
        mutableStateOf<Bitmap?>(imageUrl?.let { ProductImageCache.peek(it) })
    }

    LaunchedEffect(imageUrl) {
        if (imageUrl != null && bitmap == null) {
            bitmap = ProductImageCache.load(context, imageUrl)
        }
    }

    val shape = RoundedCornerShape(14.dp)
    val loaded = bitmap
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (loaded != null) Color.White else ForestSurfaceHigh, shape)
            .border(1.dp, ForestCardBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = product.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            GenericProductFallback(product = product)
        }
    }
}

@Composable
private fun GenericProductFallback(product: ShopProduct) {
    if (product.category == PLANT_CATEGORY.key) {
        Image(
            painter = rememberPlantPainter(plantImageFor(product.title)),
            contentDescription = product.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }
    val category = shopCategoryByKey(product.category)
    val icon = when (product.category) {
        "nematoden" -> Icons.Outlined.BugReport
        "gelbtafeln" -> Icons.Outlined.FilterVintage
        "raubmilben" -> Icons.Outlined.BugReport
        "substrat" -> Icons.Outlined.Grass
        "duenger" -> Icons.Outlined.Science
        "samen" -> Icons.Outlined.Grain
        else -> Icons.Outlined.LocalFlorist
    }
    val accent = when (product.category) {
        "gelbtafeln" -> GoldBright
        "substrat", "samen" -> Gold
        else -> Gold
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ForestSurfaceHigh, ForestBg),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = category?.name,
                tint = accent,
                modifier = Modifier.size(26.dp),
            )
            if (category != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = category.name,
                    color = Sage,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Eco,
                    contentDescription = null,
                    tint = Sage,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}
