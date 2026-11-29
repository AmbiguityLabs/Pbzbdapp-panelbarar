package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PackageModel
import com.example.data.model.ProductModel
import com.example.data.model.StockItemModel
import com.example.data.model.UserProfile
import com.example.security.SafeUrlHelper
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.ProductCoverImage
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import kotlinx.coroutines.launch

@Composable
fun ProductDetailScreen(
    product: ProductModel?,
    packages: List<PackageModel>,
    stockCounts: Map<String, Int>,
    user: UserProfile?,
    strings: AppStrings,
    onBack: () -> Unit,
    onNavigateLogin: () -> Unit,
    onNavigateAddFund: () -> Unit,
    onNavigateMyKeys: () -> Unit,
    onPurchasePackage: suspend (String) -> Result<StockItemModel>,
    onShowInfo: (String) -> Unit
) {
    BackHandler { onBack() }

    val c = LocalLumenColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPackage by remember(packages, stockCounts) {
        mutableStateOf(packages.firstOrNull { (stockCounts[it.id] ?: 0) > 0 } ?: packages.firstOrNull())
    }
    var promoCode by remember { mutableStateOf("") }
    var purchasing by remember { mutableStateOf(false) }
    var deliveredItem by remember { mutableStateOf<StockItemModel?>(null) }
    var copied by remember { mutableStateOf(false) }

    if (product == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = c.danger, modifier = Modifier.size(44.dp))
                Text(strings.productNotFound, color = c.danger, fontWeight = FontWeight.Bold)
                TextButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = c.accent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.returnGallery, color = c.accent)
                }
            }
        }
        return
    }

    // ── Purchase Success Receipt ──
    if (deliveredItem != null) {
        val item = deliveredItem!!
        val deliveryStr = item.formatDeliverable()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            LumenGlassCard(
                modifier = Modifier.widthIn(max = 480.dp),
                borderColor = c.accentGlow
            ) {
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
                        Icon(Icons.Outlined.Verified, contentDescription = null, tint = c.accent, modifier = Modifier.size(38.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = strings.purchaseComplete,
                        fontFamily = FrauncesFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.keyDelivered,
                        fontSize = 13.sp,
                        color = c.textMute,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    // Code box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.codeBg)
                            .border(1.dp, c.line2, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "ACTIVATION CODE · ${item.itemType.uppercase()}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textMute
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = deliveryStr,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(item.formatSingleLine()))
                            copied = true
                            onShowInfo("Credentials copied to clipboard!")
                        },
                        border = BorderStroke(1.dp, if (copied) c.accent else c.line2),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (copied) c.accentSoft else c.glass,
                            contentColor = if (copied) c.accent else c.textDim
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("copy_delivered_code_button")
                    ) {
                        Icon(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (copied) strings.copied else strings.copyCode, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onBack,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text(strings.goHome, color = c.textDim, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onNavigateMyKeys,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text(strings.myKeys, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    val youtubeUrl = remember(product.description) {
        Regex("(https?://(?:www\\.)?(?:youtube\\.com|youtu\\.be)/\\S+)").find(product.description)?.value
    }
    val cleanDescription = remember(product.description) {
        product.description.replace(Regex("https?://\\S+"), "").trim()
    }
    val selectedStock = selectedPackage?.let { stockCounts[it.id] ?: 0 } ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Back button
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(c.glass)
                .border(1.dp, c.line2, RoundedCornerShape(10.dp))
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag("product_detail_back"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.returnGallery, tint = c.accent, modifier = Modifier.size(16.dp))
            Text(strings.returnGallery, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMute)
        }

        // Product Hero Card
        LumenGlassCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(c.bg2)
            ) {
                ProductCoverImage(
                    imageUrl = product.imageUrl,
                    fallbackKey = product.localDrawableKey,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)), startY = 100f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = product.category.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = product.name,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Authorized License Keys Store",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.accent
                )

                if (cleanDescription.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = c.line)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.description.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textMute
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.inputBg)
                            .border(1.dp, c.line, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = cleanDescription,
                            fontSize = 13.sp,
                            color = c.textDim,
                            lineHeight = 20.sp
                        )
                    }
                }

                if (youtubeUrl != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            if (!SafeUrlHelper.openExternalUrl(context, youtubeUrl)) {
                                onShowInfo("Unable to open setup link.")
                            }
                        },
                        border = BorderStroke(1.dp, c.accentGlow),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.accentSoft, contentColor = c.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.watchSetup, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Trust Badges
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Icons.Outlined.Shield to strings.genuine,
                Icons.Filled.Bolt to strings.instantDelivery,
                Icons.Outlined.AccountBalanceWallet to strings.walletPayment
            ).forEach { (icon, label) ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.accentSoft)
                        .border(1.dp, c.accentGlow, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.accent)
                }
            }
        }

        // User Balance Banner
        if (user != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accentGlow, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.yourBalance, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMute)
                Text(
                    text = formatTaka(user.balance),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent
                )
            }
        }

        // Package Selection
        LumenGlassCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.selectPackage.uppercase(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textMute,
                    letterSpacing = 1.sp
                )
                if (packages.isEmpty()) {
                    Text(strings.noPackages, color = c.textMute, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    packages.forEach { pkg ->
                        val count = stockCounts[pkg.id] ?: 0
                        val inStock = count > 0
                        val selected = selectedPackage?.id == pkg.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) c.accentSoft else c.inputBg)
                                .border(1.dp, if (selected) c.accentGlow else c.line2, RoundedCornerShape(14.dp))
                                .clickable(enabled = inStock) { selectedPackage = pkg }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("package_option_${pkg.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${pkg.days} ${strings.days}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (!inStock) c.textFaint else if (selected) c.accent else c.text
                                )
                                Text(
                                    text = if (inStock) "$count ${strings.inStock}" else strings.outOfStock,
                                    fontSize = 11.sp,
                                    color = if (inStock) c.textMute else c.danger
                                )
                            }
                            Text(
                                text = formatTaka(pkg.price),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = if (!inStock) c.textFaint else if (selected) c.accent else c.text
                            )
                        }
                    }
                }
            }
        }

        // Promo Code
        LumenGlassCard {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = promoCode,
                    onValueChange = { promoCode = it },
                    placeholder = { Text(strings.promoCode, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (promoCode.isNotBlank()) {
                            onShowInfo("This promo code is either expired or not applicable to this product category.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.apply, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Purchase Summary & Action
        if (selectedPackage != null) {
            val pkg = selectedPackage!!
            LumenGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${product.name} · ${pkg.days} ${strings.days}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textMute,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatTaka(pkg.price),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = c.text
                        )
                    }
                    HorizontalDivider(color = c.line)

                    when {
                        user == null -> {
                            Button(
                                onClick = onNavigateLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_to_purchase_button")
                            ) {
                                Text(strings.loginToPurchase, fontWeight = FontWeight.Bold)
                            }
                        }
                        selectedStock <= 0 -> {
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text(strings.outOfStock, fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            Button(
                                onClick = {
                                    scope.launch {
                                        purchasing = true
                                        onPurchasePackage(pkg.id).onSuccess { deliveredItem = it }
                                        purchasing = false
                                    }
                                },
                                enabled = !purchasing,
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("buy_now_button")
                            ) {
                                if (purchasing) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Processing...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${strings.buyNow} · ${formatTaka(pkg.price)}", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (user != null && user.balance < pkg.price && selectedStock > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.warning.copy(alpha = 0.1f))
                                .clickable { onNavigateAddFund() }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = c.warning, modifier = Modifier.size(15.dp))
                                Text(strings.insufficientBalance, fontSize = 11.sp, color = c.warning)
                            }
                            Text("${strings.addFunds} →", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
