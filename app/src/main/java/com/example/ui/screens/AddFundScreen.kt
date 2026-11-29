package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.data.model.TopupSessionResult
import com.example.data.model.TopupStatusModel
import com.example.data.model.UserProfile
import com.example.security.SafeUrlHelper
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import kotlinx.coroutines.launch

@Composable
fun AddFundScreen(
    isLiveBackend: Boolean,
    user: UserProfile?,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onInitiateTopup: suspend (Double, String) -> Result<TopupSessionResult>,
    onPollSession: suspend (String) -> TopupStatusModel,
    onShowError: (String) -> Unit
) {
    BackHandler { onBackHome() }

    val c = LocalLumenColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val presets = listOf(50, 100, 200, 300, 500, 1000)
    val mfsOptions = listOf("bKash", "Nagad", "Rocket")

    var amountText by remember { mutableStateOf("") }
    var selectedMfs by remember { mutableStateOf("bKash") }
    var loading by remember { mutableStateOf(false) }
    var pendingSessionId by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    var completedAmount by remember { mutableStateOf<Double?>(null) }
    var completedTxnId by remember { mutableStateOf<String?>(null) }

    // Auto-poll when returning from external payment browser
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val sid = pendingSessionId
        if (sid != null && !verifying && completedAmount == null) {
            scope.launch {
                verifying = true
                val res = onPollSession(sid)
                verifying = false
                if (res.status == "completed") {
                    completedAmount = res.amount ?: amountText.toDoubleOrNull()
                    completedTxnId = res.txnId
                    pendingSessionId = null
                }
            }
        }
    }

    if (completedAmount != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            LumenGlassCard(modifier = Modifier.widthIn(max = 460.dp), borderColor = c.accentGlow) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(c.accentSoft)
                            .border(2.dp, c.accentGlow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = c.accent, modifier = Modifier.size(38.dp))
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Payment Confirmed!",
                        fontFamily = FrauncesFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Your wallet has been topped up successfully.", fontSize = 12.sp, color = c.textMute, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(18.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.accentSoft)
                            .border(1.dp, c.accentGlow, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("NEW BALANCE", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textMute)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(formatTaka(user?.balance ?: 0.0), fontFamily = JetBrainsMonoFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        Text("+${formatTaka(completedAmount!!)} added", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = c.accent)
                    }
                    if (!completedTxnId.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("TXN ID: $completedTxnId", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.textFaint)
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onBackHome, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(46.dp)) {
                            Text(strings.home, color = c.textDim)
                        }
                        Button(
                            onClick = { completedAmount = null; completedTxnId = null; amountText = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("Add More", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.accentSoft)
                        .border(1.dp, c.accentGlow, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.MonetizationOn, contentDescription = null, tint = c.accent, modifier = Modifier.size(26.dp))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.addFunds,
                    fontFamily = FrauncesFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = c.text
                )
                Text("bKash · Nagad · Rocket", fontSize = 12.sp, color = c.textMute)
            }

            // Current Balance Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accentGlow, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "CURRENT BALANCE",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = c.textMute
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatTaka(user?.balance ?: 0.0),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent
                )
            }

            // Pending Verification Banner (if user opened checkout)
            if (pendingSessionId != null) {
                LumenGlassCard(borderColor = c.warning.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            if (verifying) {
                                CircularProgressIndicator(color = c.accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = c.warning, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = if (verifying) "Verifying payment status..." else "Complete payment in browser, then tap Verify.",
                                fontSize = 12.sp,
                                color = c.textDim
                            )
                        }
                        TextButton(
                            onClick = {
                                val sid = pendingSessionId ?: return@TextButton
                                scope.launch {
                                    verifying = true
                                    val res = onPollSession(sid)
                                    verifying = false
                                    if (res.status == "completed") {
                                        completedAmount = res.amount ?: amountText.toDoubleOrNull()
                                        completedTxnId = res.txnId
                                        pendingSessionId = null
                                    } else if (res.status == "failed") {
                                        onShowError("Payment session reported failed.")
                                        pendingSessionId = null
                                    }
                                }
                            }
                        ) {
                            Text("Verify", color = c.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Form Card
            LumenGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!isLiveBackend) {
                        Text(
                            text = "PAYMENT METHOD (SANDBOX PREVIEW)",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textMute
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            mfsOptions.forEach { method ->
                                val active = selectedMfs == method
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) c.accentSoft else c.inputBg)
                                        .border(1.dp, if (active) c.accent else c.line2, RoundedCornerShape(12.dp))
                                        .clickable { selectedMfs = method }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(method, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (active) c.accent else c.textDim)
                                }
                            }
                        }
                    }

                    Text(
                        text = strings.quickSelect.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textMute,
                        letterSpacing = 1.sp
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.chunked(3).forEach { row ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { amt ->
                                    val active = amountText == amt.toString()
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) c.accentSoft else c.inputBg)
                                            .border(1.dp, if (active) c.accent else c.line2, RoundedCornerShape(12.dp))
                                            .clickable { amountText = amt.toString() }
                                            .padding(vertical = 12.dp)
                                            .testTag("preset_amount_$amt"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "৳$amt",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (active) c.accent else c.textDim
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = strings.customAmount.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textMute,
                        letterSpacing = 1.sp
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { input -> amountText = input.filter { it.isDigit() } },
                        leadingIcon = {
                            Text("৳", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.accent)
                        },
                        placeholder = { Text(strings.placeholderAmount) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth().testTag("topup_amount_input")
                    )

                    // Info banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.info.copy(alpha = 0.08f))
                            .border(1.dp, c.info.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = c.info, modifier = Modifier.size(16.dp))
                        Text(strings.paymentAutoInfo, fontSize = 11.sp, color = c.textMute, lineHeight = 16.sp)
                    }

                    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
                    Button(
                        onClick = {
                            if (parsedAmount < 10.0) {
                                onShowError("Minimum recharge amount is ৳10!")
                                return@Button
                            }
                            scope.launch {
                                loading = true
                                onInitiateTopup(parsedAmount, selectedMfs).onSuccess { res ->
                                    if (!res.checkoutUrl.isNullOrBlank()) {
                                        pendingSessionId = res.sessionId
                                        if (!SafeUrlHelper.openExternalUrl(context, res.checkoutUrl)) {
                                            onShowError("Invalid or unsupported checkout URL.")
                                        }
                                    } else if (res.instantTransaction != null) {
                                        completedAmount = res.instantTransaction.amount
                                        completedTxnId = res.instantTransaction.refId
                                    }
                                }
                                loading = false
                            }
                        },
                        enabled = !loading && parsedAmount >= 10.0,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("proceed_payment_button")
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Processing...")
                        } else {
                            Text(strings.proceedPayment, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Security, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Secured payment · Panel Bazaar BD", fontSize = 11.sp, color = c.textFaint)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
