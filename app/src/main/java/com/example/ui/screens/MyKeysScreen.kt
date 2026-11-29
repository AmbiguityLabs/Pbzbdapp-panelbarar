package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DeliveredOrderKeysModel
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.LumenStatusBadge
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors

@Composable
fun MyKeysScreen(
    deliveredKeys: List<DeliveredOrderKeysModel>,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onRefresh: () -> Unit,
    onShowInfo: (String) -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current
    val clipboard = LocalClipboardManager.current
    var copiedItemId by remember { mutableStateOf<String?>(null) }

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
                    Icon(Icons.Outlined.VpnKey, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text(
                        text = strings.myKeysTitle,
                        fontFamily = FrauncesFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        color = c.text
                    )
                    Text(strings.myKeysSubtitle, fontSize = 12.sp, color = c.textMute)
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(c.glass)
                    .border(1.dp, c.line2, RoundedCornerShape(11.dp))
                    .testTag("keys_refresh_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh keys", tint = c.textDim, modifier = Modifier.size(18.dp))
            }
        }

        if (deliveredKeys.isEmpty()) {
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
                        Icon(Icons.Outlined.VpnKey, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(30.dp))
                    }
                    Text(strings.noKeysTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                    Text(strings.noKeysSubtitle, fontSize = 12.sp, color = c.textMute, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onBackHome,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(46.dp).testTag("keys_explore_store_button")
                    ) {
                        Text(strings.exploreStore, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            deliveredKeys.forEach { pack ->
                LumenGlassCard(modifier = Modifier.testTag("key_pack_${pack.orderId}")) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pack.packLabel, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = c.text)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "#${pack.orderId.takeLast(5).uppercase()} · ${formatShortDate(pack.createdAt)} · ${formatTaka(pack.amountPaid)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = c.textMute
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LumenStatusBadge(label = "Delivered", color = c.accent)
                        }

                        if (pack.items.isEmpty()) {
                            Text(
                                text = "License item metadata unavailable.",
                                fontSize = 12.sp,
                                color = c.textFaint
                            )
                        } else {
                            pack.items.forEach { item ->
                                val isCopied = copiedItemId == item.id
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(c.codeBg)
                                        .border(1.dp, c.line2, RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = (item.productName ?: pack.productName).uppercase() + " · ${item.itemType.uppercase()}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.textMute
                                        )
                                        TextButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(item.formatSingleLine()))
                                                copiedItemId = item.id
                                                onShowInfo("Code copied to clipboard!")
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier
                                                .height(32.dp)
                                                .testTag("copy_key_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                                contentDescription = strings.copyCode,
                                                tint = c.accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isCopied) strings.copied else strings.copyCode,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = c.accent
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.formatDeliverable(),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
