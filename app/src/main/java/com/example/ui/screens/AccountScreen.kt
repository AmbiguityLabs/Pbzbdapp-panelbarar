package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderModel
import com.example.data.model.TransactionModel
import com.example.data.model.UserProfile
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.LumenStatusBadge
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    user: UserProfile?,
    orders: List<OrderModel>,
    transactions: List<TransactionModel>,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onNavigateAddFund: () -> Unit,
    onNavigateAdmin: () -> Unit,
    onRefreshBalance: () -> Unit,
    onUpdateDisplayName: suspend (String) -> Result<Unit>,
    onUpdatePassword: suspend (String) -> Result<Unit>,
    onLogout: () -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    if (user == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.accent)
        }
        return
    }

    var settingsOpen by remember { mutableStateOf(false) }
    var newName by remember(user.displayName) { mutableStateOf(user.displayName.orEmpty()) }
    var newPassword by remember { mutableStateOf("") }
    var savingName by remember { mutableStateOf(false) }
    var savingPass by remember { mutableStateOf(false) }
    var copiedRef by remember { mutableStateOf(false) }

    val completedOrders = remember(orders) {
        orders.filter { it.status == "completed" || it.status == "delivered" }
    }
    val totalOrders = completedOrders.size
    val totalSpent = remember(completedOrders) { completedOrders.sumOf { it.amountPaid } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── Profile Header ──
        LumenGlassCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val initial = (user.displayName?.firstOrNull() ?: user.email.firstOrNull() ?: 'U').uppercaseChar()
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(c.accentSoft)
                            .border(2.dp, c.accentGlow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = c.accent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName?.takeIf { it.isNotBlank() } ?: user.email.substringBefore("@"),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = user.email,
                            fontSize = 12.sp,
                            color = c.textMute,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.accentSoft)
                                    .border(1.dp, c.accentGlow, CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (user.role == "admin") "ADMIN" else "MEMBER",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.accent
                                )
                            }
                            if (user.createdAt.isNotBlank()) {
                                Text(
                                    text = formatShortDate(user.createdAt).take(10),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = c.textFaint,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onLogout,
                    border = BorderStroke(1.dp, c.danger.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = c.danger.copy(alpha = 0.08f),
                        contentColor = c.danger
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("account_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.logout, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // ── Wallet Balance Card ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.accentSoft)
                .border(1.dp, c.accentGlow, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = strings.walletBalance.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = c.textMute
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatTaka(user.balance),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent
                    )
                }
                IconButton(
                    onClick = onRefreshBalance,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.glass)
                        .border(1.dp, c.line2, RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = c.textDim, modifier = Modifier.size(16.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onNavigateAddFund,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp).testTag("account_add_funds_button")
                ) {
                    Text(strings.addFunds, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onBackHome,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text(strings.exploreStore, color = c.textDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // ── Stats & Referral ──
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LumenGlassCard(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("$totalOrders", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.text)
                    Text(strings.totalOrders, fontSize = 11.sp, color = c.textMute)
                }
            }
            LumenGlassCard(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = c.info, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(formatTaka(totalSpent), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.text)
                    Text(strings.totalSpent, fontSize = 11.sp, color = c.textMute)
                }
            }
        }

        LumenGlassCard {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.CardGiftcard, contentDescription = null, tint = c.warning, modifier = Modifier.size(20.dp))
                    Column {
                        Text(strings.referralLink, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.text)
                        Text("ID: ${user.id.take(12)}", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.textMute)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val refLink = "https://panelbazaarbd.com/register?ref=${user.id}"
                        clipboard.setText(AnnotatedString(refLink))
                        copiedRef = true
                        onShowToast("Referral link copied!", false)
                    },
                    border = BorderStroke(1.dp, if (copiedRef) c.accent else c.line2),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        if (copiedRef) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = if (copiedRef) c.accent else c.textDim,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (copiedRef) strings.copied else strings.copyLink, fontSize = 12.sp, color = if (copiedRef) c.accent else c.textDim)
                }
            }
        }

        // ── Admin Shortcut ──
        if (user.role == "admin") {
            LumenGlassCard(borderColor = c.accentGlow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateAdmin() }
                        .padding(16.dp)
                        .testTag("account_admin_shortcut"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                        Column {
                            Text(strings.adminPanel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.accent)
                            Text("Manage products, stock, orders & branding", fontSize = 11.sp, color = c.textMute)
                        }
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.accent)
                }
            }
        }

        // ── Collapsible Account Settings ──
        LumenGlassCard {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsOpen = !settingsOpen }
                        .padding(16.dp)
                        .testTag("account_settings_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, tint = c.textMute, modifier = Modifier.size(19.dp))
                        Text(strings.accountSettings, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                    }
                    Icon(
                        imageVector = if (settingsOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = c.textMute
                    )
                }

                AnimatedVisibility(visible = settingsOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(color = c.line)
                        Text(
                            text = strings.displayName.uppercase(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textMute
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                placeholder = { Text(strings.placeholderDisplayName) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newName.isBlank()) return@Button
                                    scope.launch {
                                        savingName = true
                                        onUpdateDisplayName(newName.trim())
                                        savingName = false
                                    }
                                },
                                enabled = !savingName && newName.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text(strings.save, fontWeight = FontWeight.Bold)
                            }
                        }

                        Text(
                            text = strings.newPassword.uppercase(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textMute
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                placeholder = { Text(strings.placeholderMinPassword) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    if (newPassword.length < 6) {
                                        onShowToast("Password must be at least 6 characters!", true)
                                        return@OutlinedButton
                                    }
                                    scope.launch {
                                        savingPass = true
                                        onUpdatePassword(newPassword).onSuccess { newPassword = "" }
                                        savingPass = false
                                    }
                                },
                                enabled = !savingPass,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text(strings.update, fontWeight = FontWeight.Bold, color = c.textDim)
                            }
                        }
                    }
                }
            }
        }

        // ── Transaction History ──
        LumenGlassCard {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = c.textMute, modifier = Modifier.size(18.dp))
                    Text(strings.transactionHistory, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                }
                HorizontalDivider(color = c.line)

                if (transactions.isEmpty()) {
                    Text(
                        text = strings.noTransactions,
                        fontSize = 13.sp,
                        color = c.textMute,
                        modifier = Modifier.padding(24.dp).align(Alignment.CenterHorizontally)
                    )
                } else {
                    transactions.take(25).forEachIndexed { idx, txn ->
                        val isDebit = txn.type == "purchase"
                        val badgeColor = when (txn.type) {
                            "topup" -> c.info
                            "purchase" -> c.warning
                            "bonus" -> c.accent
                            else -> c.textMute
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LumenStatusBadge(label = txn.type, color = badgeColor)
                                    Text(
                                        text = "#${txn.id.take(5).uppercase()}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = c.textFaint
                                    )
                                }
                                Text(
                                    text = txn.note ?: "Transaction",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.textDim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatShortDate(txn.createdAt),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = c.textFaint
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (isDebit) "" else "+") + formatTaka(txn.amount),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (isDebit) c.danger else c.accent
                                )
                                Text(
                                    text = "Bal: ${formatTaka(txn.balanceAfter)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = c.textFaint
                                )
                            }
                        }
                        if (idx < transactions.take(25).lastIndex) {
                            HorizontalDivider(color = c.line)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
