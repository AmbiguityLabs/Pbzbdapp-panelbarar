package com.example.ui.components

import android.content.Context
import android.util.Base64
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.R
import com.example.data.model.ProductModel
import com.example.data.model.SiteSettingsModel
import com.example.data.model.UserProfile
import com.example.security.SafeUrlHelper
import com.example.ui.localization.AppLang
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import okhttp3.OkHttpClient
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

object LumenImageLoaderProvider {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildLoader(appContext: Context): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept", "image/avif,image/webp,image/png,image/jpeg,image/*,*/*;q=0.8")
                    .removeHeader("Referer")
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(appContext)
            .okHttpClient(okHttp)
            .crossfade(true)
            .respectCacheHeaders(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }
}

fun formatTaka(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }
    return "৳${nf.format(amount)}"
}

fun formatShortDate(raw: String): String {
    if (raw.isBlank()) return ""
    return if (raw.contains("T")) {
        raw.substringBefore(".").replace("T", " ")
    } else raw
}

@DrawableRes
fun resolveProductDrawable(key: String): Int = when (key) {
    "img_streaming_vip" -> R.drawable.img_streaming_vip
    "img_security_shield" -> R.drawable.img_security_shield
    "img_gaming_key" -> R.drawable.img_gaming_key
    else -> R.drawable.img_panel_pro
}

@Composable
fun LumenShimmerBox(modifier: Modifier = Modifier) {
    val c = LocalLumenColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val base = c.bg3
    val highlight = if (c.isDark) Color(0xFF1F2429) else Color(0xFFF6F8FC)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(shift, 0f),
                end = Offset(shift + 320f, 320f)
            )
        )
    )
}

@Composable
fun ProductCoverImage(
    imageUrl: String,
    fallbackKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fallbackRes = resolveProductDrawable(fallbackKey)
    val normalized = remember(imageUrl) {
        SafeUrlHelper.normalizeImageUrl(imageUrl, BuildConfig.SUPABASE_URL)
    }

    val decodedModel: Any? = remember(normalized) {
        when {
            normalized.isBlank() -> null
            normalized.startsWith("data:image/", ignoreCase = true) -> {
                val b64 = normalized.substringAfter("base64,", "")
                if (b64.isNotBlank()) runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() else null
            }
            else -> normalized
        }
    }

    if (decodedModel != null) {
        val imageLoader = remember(context) { LumenImageLoaderProvider.get(context) }
        val request = remember(decodedModel) {
            ImageRequest.Builder(context)
                .data(decodedModel)
                .crossfade(250)
                .allowHardware(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            imageLoader = imageLoader,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        ) {
            when (painter.state) {
                is AsyncImagePainter.State.Loading -> {
                    LumenShimmerBox(modifier = Modifier.fillMaxSize())
                }
                is AsyncImagePainter.State.Error -> {
                    Image(
                        painter = painterResource(fallbackRes),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    SubcomposeAsyncImageContent()
                }
            }
        }
    } else {
        Image(
            painter = painterResource(fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
fun LumenAmbientBackground(modifier: Modifier = Modifier) {
    val c = LocalLumenColors.current
    Canvas(modifier = modifier.fillMaxSize().background(c.bg)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.accent.copy(alpha = if (c.isDark) 0.14f else 0.08f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.14f, size.height * 0.10f),
                radius = size.maxDimension * 0.58f
            ),
            radius = size.maxDimension * 0.58f,
            center = Offset(size.width * 0.14f, size.height * 0.10f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.info.copy(alpha = if (c.isDark) 0.10f else 0.05f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.90f, size.height * 0.72f),
                radius = size.maxDimension * 0.52f
            ),
            radius = size.maxDimension * 0.52f,
            center = Offset(size.width * 0.90f, size.height * 0.72f)
        )
    }
}

@Composable
fun LumenTopBar(
    siteSettings: SiteSettingsModel,
    user: UserProfile?,
    lang: AppLang,
    isDark: Boolean,
    strings: AppStrings,
    onToggleLang: () -> Unit,
    onToggleTheme: () -> Unit,
    onRefreshBalance: () -> Unit,
    onOpenDrawer: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateLogin: () -> Unit,
    onNavigateRegister: () -> Unit
) {
    val c = LocalLumenColors.current
    val context = LocalContext.current
    val imageLoader = remember(context) { LumenImageLoaderProvider.get(context) }
    val normalizedLogo = remember(siteSettings.siteLogoUrl) {
        SafeUrlHelper.normalizeImageUrl(siteSettings.siteLogoUrl, BuildConfig.SUPABASE_URL)
    }

    Surface(
        color = c.bg.copy(alpha = 0.94f),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand Mark
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onNavigateHome() }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (normalizedLogo.isNotBlank()) {
                        SubcomposeAsyncImage(
                            model = normalizedLogo,
                            imageLoader = imageLoader,
                            contentDescription = siteSettings.siteName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(c.accentSoft, c.accent.copy(alpha = 0.24f))
                                    )
                                )
                                .border(1.dp, c.accentGlow, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = siteSettings.siteName,
                                tint = c.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Text(
                        text = siteSettings.siteName,
                        fontFamily = FrauncesFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Right actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.glass)
                            .border(1.dp, c.line2, RoundedCornerShape(10.dp))
                            .clickable { onToggleLang() }
                            .testTag("lang_toggle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == AppLang.BN) "EN" else "বাং",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textDim
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.glass)
                            .border(1.dp, c.line2, RoundedCornerShape(10.dp))
                            .clickable { onToggleTheme() }
                            .testTag("theme_toggle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Outlined.WbSunny else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = c.textDim,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    if (user != null) {
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(c.accentSoft)
                                .border(1.dp, c.accentGlow, CircleShape)
                                .clickable { onRefreshBalance() }
                                .padding(horizontal = 11.dp)
                                .testTag("topbar_balance_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = formatTaka(user.balance),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = c.accent
                            )
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh balance",
                                tint = c.accent.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.glass)
                                .border(1.dp, c.line2, RoundedCornerShape(10.dp))
                                .clickable { onOpenDrawer() }
                                .testTag("menu_drawer_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Menu,
                                contentDescription = "Menu",
                                tint = c.textDim,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        TextButton(
                            onClick = onNavigateLogin,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .border(1.dp, c.line2, RoundedCornerShape(10.dp))
                                .testTag("topbar_login_button")
                        ) {
                            Text(strings.login, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.textDim)
                        }
                        Button(
                            onClick = onNavigateRegister,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("topbar_register_button")
                        ) {
                            Text(strings.register, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            HorizontalDivider(color = c.line, thickness = 1.dp)
        }
    }
}

data class BottomTabItem(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
)

@Composable
fun LumenBottomBar(
    currentRoute: String,
    strings: AppStrings,
    onNavigate: (String) -> Unit
) {
    val c = LocalLumenColors.current
    val tabs = listOf(
        BottomTabItem("home", strings.home, Icons.Filled.Home, Icons.Outlined.Home),
        BottomTabItem("add-fund", strings.funds, Icons.Filled.CreditCard, Icons.Outlined.CreditCard),
        BottomTabItem("orders", strings.orders, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
        BottomTabItem("codes", strings.keys, Icons.Filled.VpnKey, Icons.Outlined.VpnKey),
        BottomTabItem("account", strings.account, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
    )

    Surface(
        color = c.bg1.copy(alpha = 0.97f),
        tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = c.line, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val active = currentRoute == tab.route
                    val tint by animateColorAsState(
                        targetValue = if (active) c.accent else c.textFaint,
                        label = "tabTint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) c.accentSoft else Color.Transparent)
                            .clickable { onNavigate(tab.route) }
                            .testTag("bottom_tab_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (active) tab.activeIcon else tab.inactiveIcon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LumenDrawerContent(
    siteSettings: SiteSettingsModel,
    user: UserProfile?,
    strings: AppStrings,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    onClose: () -> Unit
) {
    val c = LocalLumenColors.current
    ModalDrawerSheet(
        drawerContainerColor = c.bg1,
        drawerContentColor = c.text,
        modifier = Modifier.widthIn(max = 300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = siteSettings.siteName,
                        fontFamily = FrauncesFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = c.text
                    )
                    if (user != null) {
                        Text(
                            text = user.email,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = c.textMute,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = c.textMute)
                }
            }

            HorizontalDivider(color = c.line)

            if (user != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "WALLET",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textMute,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatTaka(user.balance),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accent
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onClose(); onNavigate("add-fund") },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("+ ${strings.addFunds}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                HorizontalDivider(color = c.line)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val links = buildList {
                    add(Triple("home", strings.home, Icons.Outlined.Home))
                    add(Triple("bundles", strings.bundles, Icons.Outlined.Inventory2))
                    if (user != null) {
                        add(Triple("add-fund", strings.funds, Icons.Outlined.CreditCard))
                        add(Triple("orders", strings.orders, Icons.Outlined.ShoppingBag))
                        add(Triple("codes", strings.keys, Icons.Outlined.VpnKey))
                        add(Triple("stock-request", strings.stockRequest, Icons.Outlined.Send))
                        add(Triple("account", strings.account, Icons.Outlined.Person))
                        if (user.role == "admin") {
                            add(Triple("admin", strings.adminPanel, Icons.Outlined.AdminPanelSettings))
                        }
                    }
                }
                links.forEach { (route, label, icon) ->
                    val active = currentRoute == route
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) c.accentSoft else Color.Transparent)
                            .clickable { onClose(); onNavigate(route) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("drawer_link_$route"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (active) c.accent else c.textMute,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) c.accent else c.textDim
                        )
                    }
                }
            }

            HorizontalDivider(color = c.line)
            Box(modifier = Modifier.padding(16.dp)) {
                if (user != null) {
                    OutlinedButton(
                        onClick = { onClose(); onLogout() },
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.3f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = c.danger.copy(alpha = 0.08f),
                            contentColor = c.danger
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Logout, contentDescription = strings.logout, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.logout, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onClose(); onNavigate("login") },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.login) }
                        Button(
                            onClick = { onClose(); onNavigate("register") },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.register) }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductPosterCard(
    product: ProductModel,
    minPrice: Double?,
    totalStock: Int,
    strings: AppStrings,
    onClick: () -> Unit
) {
    val c = LocalLumenColors.current
    val hasStock = totalStock > 0
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(c.cardBg, if (c.isDark) c.bg2 else c.bg1)
                )
            )
            .border(1.dp, if (hasStock) c.cardBorder else c.line, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag("product_card_${product.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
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
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                            startY = 60f
                        )
                    )
            )

            // Category pill bottom-left
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = product.category.uppercase(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Stock / Soon badge top-right
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                if (hasStock) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(1.dp, c.accentGlow, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(c.accent.copy(alpha = pulseAlpha))
                        )
                        Text(
                            text = "${strings.stockBadge.uppercase()} · $totalStock",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(1.dp, c.danger.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = strings.soonBadge.uppercase(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.danger
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = product.name,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.5.sp,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = product.description.replace(Regex("https?://\\S+"), "").trim()
                    .ifBlank { strings.instantDelivery },
                fontSize = 11.sp,
                color = c.textMute,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = c.line, thickness = 1.dp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (minPrice != null) formatTaka(minPrice) else "৳--",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = c.accent
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (hasStock) c.accent else c.glass)
                        .border(1.dp, if (hasStock) c.accent else c.line2, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (hasStock) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "BUY",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = "SOON",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = c.textFaint
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LumenGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalLumenColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.cardBg)
            .border(1.dp, borderColor ?: c.cardBorder, RoundedCornerShape(20.dp)),
        content = content
    )
}

@Composable
fun LumenStatusBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label.uppercase(),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
