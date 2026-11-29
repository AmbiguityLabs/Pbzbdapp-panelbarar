package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnnouncementModel
import com.example.data.model.CategoryModel
import com.example.data.model.PackageModel
import com.example.data.model.ProductModel
import com.example.security.SafeUrlHelper
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.LumenShimmerBox
import com.example.ui.components.ProductPosterCard
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors

@Composable
fun HomeScreen(
    isLiveBackend: Boolean,
    isLoading: Boolean,
    products: List<ProductModel>,
    categories: List<CategoryModel>,
    packages: List<PackageModel>,
    stockCounts: Map<String, Int>,
    announcements: List<AnnouncementModel>,
    strings: AppStrings,
    onProductClick: (String) -> Unit,
    onBundlesClick: () -> Unit,
    onRefresh: () -> Unit
) {
    val c = LocalLumenColors.current
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("All") }

    val categoryNames = remember(categories) {
        listOf("All") + categories.map { it.name }
    }

    val productMetrics = remember(products, packages, stockCounts) {
        products.associate { prod ->
            val pkgs = packages.filter { it.productId == prod.id }
            var minPrice: Double? = null
            var totalStock = 0
            pkgs.forEach { pk ->
                if (minPrice == null || pk.price < minPrice!!) minPrice = pk.price
                totalStock += (stockCounts[pk.id] ?: 0)
            }
            prod.id to (minPrice to totalStock)
        }
    }

    val filteredProducts = remember(products, searchQuery, activeCategory) {
        products.filter { p ->
            val catMatch = activeCategory == "All" || p.category.equals(activeCategory, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val queryMatch = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.description.lowercase().contains(q) ||
                p.category.lowercase().contains(q)
            catMatch && queryMatch
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Redesigned Editorial Hero Showcase Card ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    c.accent.copy(alpha = if (c.isDark) 0.20f else 0.12f),
                                    c.cardBg,
                                    c.info.copy(alpha = if (c.isDark) 0.14f else 0.08f)
                                )
                            )
                        )
                        .border(1.dp, c.accentGlow.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Status & Refresh Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.accentSoft)
                                .border(1.dp, c.accentGlow, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = c.accent, modifier = Modifier.size(12.dp))
                            Text(
                                text = strings.heroEyebrow.uppercase(),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = c.accent
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!isLiveBackend) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.warning.copy(alpha = 0.16f))
                                        .border(1.dp, c.warning.copy(alpha = 0.4f), CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "PREVIEW",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.warning
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.accentSoft)
                                        .border(1.dp, c.accentGlow, CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "LIVE",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.accent
                                    )
                                }
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(c.glass)
                                    .border(1.dp, c.line2, CircleShape)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh catalog", tint = c.textDim, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    // Editorial Display Heading
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Panel Bazaar ",
                                fontFamily = FrauncesFamily,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Bold,
                                fontSize = 29.sp,
                                color = c.text
                            )
                            Text(
                                text = "BD",
                                fontFamily = FrauncesFamily,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Bold,
                                fontSize = 29.sp,
                                color = c.accent
                            )
                        }
                        Text(
                            text = "${strings.genuine} · ${strings.instantDelivery} · ${strings.trusted}",
                            fontSize = 12.sp,
                            color = c.textMute,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Spotlight Quick CTA Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onBundlesClick,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("hero_bundles_button")
                        ) {
                            Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.bundles, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                        }

                        OutlinedButton(
                            onClick = { SafeUrlHelper.openExternalUrl(context, "https://wa.me/8801832538739") },
                            border = BorderStroke(1.dp, c.line2),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.glass, contentColor = c.textDim),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("hero_support_button")
                        ) {
                            Icon(Icons.Outlined.SupportAgent, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }

            // ── Support Concierge Banner Card (Polished Notice Banner) ──
            LumenGlassCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                borderColor = c.accentGlow.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.accentSoft)
                            .border(1.dp, c.accentGlow, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.HeadsetMic, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "24/7 Direct Support · 01832538739",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = c.text
                        )
                        Text(
                            text = strings.heroNotice,
                            fontSize = 11.sp,
                            color = c.textMute,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { SafeUrlHelper.openExternalUrl(context, "tel:01832538739", allowTel = true) },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(c.accentSoft)
                                .border(1.dp, c.accentGlow, RoundedCornerShape(11.dp))
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Call support", tint = c.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // ── Active Announcements ──
            AnimatedVisibility(visible = announcements.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    announcements.forEach { ann ->
                        val annColor = when (ann.type) {
                            "emergency" -> c.danger
                            "warning" -> c.warning
                            else -> c.info
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(annColor.copy(alpha = 0.09f))
                                .border(1.dp, annColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(annColor)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Campaign,
                                contentDescription = null,
                                tint = annColor,
                                modifier = Modifier.size(19.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ann.title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = c.text)
                                Text(ann.message, fontSize = 11.sp, color = c.textMute, lineHeight = 16.sp)
                            }
                        }
                    }
                }
            }

            // ── Search & Category Filter Bar ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(c.inputBg)
                        .border(1.dp, c.line2, RoundedCornerShape(15.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = c.accent, modifier = Modifier.size(19.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(strings.searchPlaceholder, color = c.textFaint, fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth().testTag("home_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = c.textMute, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    categoryNames.forEach { cat ->
                        val active = activeCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.accent else c.glass)
                                .border(1.dp, if (active) c.accent else c.line2, CircleShape)
                                .clickable { activeCategory = cat }
                                .padding(horizontal = 15.dp, vertical = 8.dp)
                                .testTag("category_pill_$cat")
                        ) {
                            Text(
                                text = if (cat == "All") strings.all else cat,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else c.textMute
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.accentSoft)
                            .border(1.dp, c.accentGlow, CircleShape)
                            .clickable { onBundlesClick() }
                            .padding(horizontal = 15.dp, vertical = 8.dp)
                            .testTag("bundles_shortcut_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                        Text(
                            text = strings.bundles,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent
                        )
                    }
                }
            }

            // ── Product Grid or Shimmer Skeleton ──
            if (isLoading) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(2) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(columns) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(c.cardBg)
                                        .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                                ) {
                                    LumenShimmerBox(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        LumenShimmerBox(modifier = Modifier.fillMaxWidth(0.75f).height(14.dp).clip(RoundedCornerShape(6.dp)))
                                        LumenShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(10.dp).clip(RoundedCornerShape(6.dp)))
                                        LumenShimmerBox(modifier = Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(8.dp)))
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (filteredProducts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(40.dp))
                    Text(strings.nothingFound, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.textDim)
                    if (searchQuery.isNotEmpty() || activeCategory != "All") {
                        OutlinedButton(
                            onClick = { searchQuery = ""; activeCategory = "All" },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(strings.resetFilters, color = c.accent)
                        }
                    } else {
                        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(10.dp)) {
                            Text("Refresh", color = c.accent)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(17.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.accent)
                    )
                    Text(
                        text = if (activeCategory == "All") strings.allProducts else activeCategory,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = c.text
                    )
                    Text(
                        text = "${filteredProducts.size}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = c.textMute
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    filteredProducts.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { product ->
                                val metrics = productMetrics[product.id] ?: (null to 0)
                                Box(modifier = Modifier.weight(1f)) {
                                    ProductPosterCard(
                                        product = product,
                                        minPrice = metrics.first,
                                        totalStock = metrics.second,
                                        strings = strings,
                                        onClick = { onProductClick(product.id) }
                                    )
                                }
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
