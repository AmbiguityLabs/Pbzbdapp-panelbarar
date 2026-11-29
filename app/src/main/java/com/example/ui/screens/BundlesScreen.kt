package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BundleModel
import com.example.data.model.StockItemModel
import com.example.data.model.UserProfile
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import kotlinx.coroutines.launch

@Composable
fun BundlesScreen(
    bundles: List<BundleModel>,
    user: UserProfile?,
    strings: AppStrings,
    onBack: () -> Unit,
    onNavigateLogin: () -> Unit,
    onNavigateAddFund: () -> Unit,
    onNavigateMyKeys: () -> Unit,
    onPurchaseBundle: suspend (BundleModel) -> Result<List<Pair<String, StockItemModel>>>,
    onShowInfo: (String) -> Unit
) {
    BackHandler { onBack() }

    val c = LocalLumenColors.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var purchasingId by remember { mutableStateOf<String?>(null) }
    var deliveredItems by remember { mutableStateOf<List<Pair<String, StockItemModel>>>(emptyList()) }
    var copiedId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accentGlow, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(strings.bundlesTitle, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = c.text)
                Text(strings.bundlesSubtitle, fontSize = 12.sp, color = c.textMute)
            }
        }

        // Delivered Bundle Keys Banner
        if (deliveredItems.isNotEmpty()) {
            LumenGlassCard(borderColor = c.accentGlow) {
                Column(
                    modifier = Modifier
                        .background(c.accentSoft)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(c.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("Bundle Acquired!", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = c.accent)
                            Text("Your genuine license keys are ready below.", fontSize = 12.sp, color = c.textMute)
                        }
                    }

                    deliveredItems.forEach { (prodName, stk) ->
                        val valStr = stk.formatSingleLine()
                        val isCopied = copiedId == stk.id
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.codeBg)
                                .border(1.dp, c.line2, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$prodName · ${stk.itemType.uppercase()}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textMute
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = valStr,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.accent,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(valStr))
                                        copiedId = stk.id
                                        onShowInfo("Code copied to clipboard!")
                                    }
                                ) {
                                    Icon(
                                        if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = "Copy",
                                        tint = c.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isCopied) "Done" else "Copy", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onNavigateMyKeys,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(strings.myKeys, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = onBack,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(strings.goHome, color = c.textDim, fontSize = 12.sp) }
                    }
                }
            }
        }

        if (bundles.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(72.dp).clip(CircleShape).background(c.glass).border(1.dp, c.line2, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(32.dp))
                }
                Text(strings.noBundlesTitle, fontWeight = FontWeight.Bold, color = c.textDim)
                OutlinedButton(onClick = onBack, shape = RoundedCornerShape(10.dp)) {
                    Text(strings.exploreStore, color = c.accent)
                }
            }
        } else {
            bundles.forEach { bundle ->
                val isPurchasing = purchasingId == bundle.id
                LumenGlassCard {
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(c.accent))
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bundle.name, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = c.text)
                                if (bundle.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(bundle.description, fontSize = 12.sp, color = c.textMute)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = formatTaka(bundle.price),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = c.accent
                            )
                        }

                        if (bundle.components.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                bundle.components.forEach { comp ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(c.accentSoft)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(comp.productName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textDim)
                                        Text(
                                            text = "${comp.packageDays}d",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.accent
                                        )
                                    }
                                }
                            }
                        }

                        if (user != null) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        purchasingId = bundle.id
                                        onPurchaseBundle(bundle).onSuccess { deliveredItems = it }
                                        purchasingId = null
                                    }
                                },
                                enabled = !isPurchasing,
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("buy_bundle_${bundle.id}")
                            ) {
                                if (isPurchasing) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Purchasing...")
                                } else {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${strings.buyBundle} · ${formatTaka(bundle.price)}", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (user.balance < bundle.price) {
                                Row(
                                    modifier = Modifier.clickable { onNavigateAddFund() },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.warning, modifier = Modifier.size(13.dp))
                                    Text("${strings.insufficientBalance} ${strings.addFunds} →", fontSize = 11.sp, color = c.warning, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Button(
                                onClick = onNavigateLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(strings.loginToPurchase, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
