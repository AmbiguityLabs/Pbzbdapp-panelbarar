package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderModel
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.LumenStatusBadge
import com.example.ui.components.ProductCoverImage
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors

@Composable
fun OrdersScreen(
    orders: List<OrderModel>,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onNavigateAddFund: () -> Unit,
    onRefresh: () -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.accentSoft)
                        .border(1.dp, c.accentGlow, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text(
                        text = strings.myOrdersTitle,
                        fontFamily = FrauncesFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        color = c.text
                    )
                    Text(strings.myOrdersSubtitle, fontSize = 12.sp, color = c.textMute)
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(c.glass)
                    .border(1.dp, c.line2, RoundedCornerShape(11.dp))
                    .testTag("orders_refresh_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh orders", tint = c.textDim, modifier = Modifier.size(18.dp))
            }
        }

        if (orders.isEmpty()) {
            LumenGlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(c.glass)
                            .border(1.dp, c.line2, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(30.dp))
                    }
                    Text(strings.noOrdersTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                    Text(strings.noOrdersSubtitle, fontSize = 12.sp, color = c.textMute, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onBackHome,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(46.dp).testTag("orders_explore_store_button")
                    ) {
                        Text(strings.exploreStore, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            orders.forEach { order ->
                val statusColor = when (order.status.lowercase()) {
                    "completed", "delivered" -> c.accent
                    "pending" -> c.warning
                    "cancelled" -> c.danger
                    else -> c.textMute
                }
                LumenGlassCard(modifier = Modifier.testTag("order_card_${order.id}")) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#ORDER-${order.id.takeLast(5).uppercase()}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textMute
                            )
                            Text(
                                text = formatShortDate(order.createdAt),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = c.textFaint
                            )
                        }
                        HorizontalDivider(color = c.line)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (order.coverUrl.isNotBlank()) {
                                ProductCoverImage(
                                    imageUrl = order.coverUrl,
                                    fallbackKey = "img_panel_pro",
                                    contentDescription = order.productName,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.accentSoft)
                                        .border(1.dp, c.accentGlow, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = order.productName,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (order.daysLabel.isNotBlank()) {
                                    Text(
                                        text = order.daysLabel,
                                        fontSize = 11.sp,
                                        color = c.textMute
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = formatTaka(order.amountPaid),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = c.accent
                                )
                                LumenStatusBadge(label = order.status, color = statusColor)
                            }
                        }

                        if (order.status.equals("pending", ignoreCase = true)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.warning.copy(alpha = 0.1f))
                                    .clickable { onNavigateAddFund() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Payment pending — top up wallet", fontSize = 11.sp, color = c.warning, fontWeight = FontWeight.SemiBold)
                                Text("Pay Now →", fontSize = 11.sp, color = c.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
