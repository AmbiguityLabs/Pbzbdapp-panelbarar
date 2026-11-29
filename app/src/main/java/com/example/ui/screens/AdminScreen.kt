package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.LumenStatusBadge
import com.example.ui.components.ProductCoverImage
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTaka
import com.example.ui.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import com.example.ui.theme.parseHexColorOrNull

private enum class AdminTab(val label: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Outlined.BarChart),
    PRODUCTS("Products", Icons.Outlined.Layers),
    CATEGORIES("Categories", Icons.Outlined.Label),
    PACKAGES("Packages", Icons.Outlined.Inventory2),
    STOCK("Stock", Icons.Outlined.Dns),
    ORDERS("Orders", Icons.Outlined.ShoppingBag),
    REQUESTS("Requests", Icons.Outlined.HelpOutline),
    ANNOUNCEMENTS("Notices", Icons.Outlined.Campaign),
    BRANDING("Branding", Icons.Outlined.AutoAwesome)
}

@Composable
fun AdminScreen(
    user: UserProfile?,
    products: List<ProductModel>,
    categories: List<CategoryModel>,
    packages: List<PackageModel>,
    stockItems: List<StockItemModel>,
    orders: List<OrderModel>,
    requests: List<StockRequestModel>,
    announcements: List<AnnouncementModel>,
    siteSettings: SiteSettingsModel,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onRefreshAdmin: () -> Unit,
    onSaveProduct: (String?, String, String, String, String, Boolean, Int) -> Unit,
    onToggleProduct: (String, Boolean) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onAddCategory: (String, String, Int) -> Unit,
    onToggleCategory: (String, Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSavePackage: (String?, String, Int, Double, Boolean) -> Unit,
    onDeletePackage: (String) -> Unit,
    onAddStock: (String, String, Boolean, String, String, String, String) -> Unit,
    onDeleteStock: (String) -> Unit,
    onMarkRequestDone: (String) -> Unit,
    onSaveAnnouncement: (String?, String, String, String, Boolean) -> Unit,
    onToggleAnnouncement: (String, Boolean) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onSaveBranding: (String, String, String) -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current

    if (user == null || user.role != "admin") {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.danger, modifier = Modifier.size(44.dp))
                Text("Unauthorized — Admin access required", fontWeight = FontWeight.Bold, color = c.danger)
                Button(
                    onClick = onBackHome,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(strings.goHome) }
            }
        }
        return
    }

    LaunchedEffect(Unit) { onRefreshAdmin() }

    var activeTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var productSearch by remember { mutableStateOf("") }
    var stockSearch by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf("available") } // "all", "available", "sold"

    // Dialog states
    var showProdDialog by remember { mutableStateOf(false) }
    var editingProd by remember { mutableStateOf<ProductModel?>(null) }

    var showCatDialog by remember { mutableStateOf(false) }

    var showPkgDialog by remember { mutableStateOf(false) }
    var editingPkg by remember { mutableStateOf<PackageModel?>(null) }

    var showStockDialog by remember { mutableStateOf(false) }

    var showAnnDialog by remember { mutableStateOf(false) }
    var editingAnn by remember { mutableStateOf<AnnouncementModel?>(null) }

    var pendingDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val revenue = remember(orders) { orders.filter { it.status == "completed" }.sumOf { it.amountPaid } }
    val activeProductCount = remember(products) { products.count { it.isActive } }
    val availableStockCount = remember(stockItems) { stockItems.count { !it.isSold } }
    val soldStockCount = remember(stockItems) { stockItems.count { it.isSold } }
    val pendingReqCount = remember(requests) { requests.count { it.stat == "pending" } }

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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.accentSoft)
                        .border(1.dp, c.line, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(strings.adminPanel, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = c.text)
                    Text(siteSettings.siteName, fontSize = 12.sp, color = c.textMute)
                }
            }
            OutlinedButton(
                onClick = onRefreshAdmin,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp).testTag("admin_refresh_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = c.accent, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Refresh", fontSize = 12.sp, color = c.textDim)
            }
        }

        // Zero-Scroll 3x3 Navigation Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.bg1)
                .border(1.dp, c.line, RoundedCornerShape(14.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AdminTab.entries.chunked(3).forEach { rowTabs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rowTabs.forEach { tab ->
                        val selected = activeTab == tab
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) c.accentSoft else Color.Transparent)
                                .border(1.dp, if (selected) c.accent.copy(alpha = 0.35f) else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { activeTab = tab }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .testTag("admin_tab_${tab.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(tab.icon, contentDescription = tab.label, tint = if (selected) c.accent else c.textMute, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) c.accent else c.textDim,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // ── Tab Content ──
        when (activeTab) {
            AdminTab.OVERVIEW -> {
                val stats = listOf(
                    Triple("Revenue", formatTaka(revenue), c.accent),
                    Triple("Products", "$activeProductCount", c.info),
                    Triple("Available", "$availableStockCount", c.accent),
                    Triple("Sold", "$soldStockCount", c.danger),
                    Triple("Orders", "${orders.size}", c.warning),
                    Triple("Requests", "$pendingReqCount", c.warning)
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Quick Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingProd = null; showProdDialog = true },
                            modifier = Modifier.weight(1f).height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("+ Product", fontSize = 11.sp, color = c.text, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showCatDialog = true },
                            modifier = Modifier.weight(1f).height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("+ Category", fontSize = 11.sp, color = c.text, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showStockDialog = true },
                            modifier = Modifier.weight(1f).height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("+ Stock", fontSize = 11.sp, color = c.accent, maxLines = 1)
                        }
                    }
                    stats.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (label, value, color) ->
                                LumenGlassCard(modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = label,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.textMute
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = value,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = color
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LumenGlassCard {
                    Column {
                        Text(
                            text = "Recent Orders",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = c.text,
                            modifier = Modifier.padding(16.dp)
                        )
                        HorizontalDivider(color = c.line)
                        if (orders.isEmpty()) {
                            Text("No orders yet.", fontSize = 12.sp, color = c.textMute, modifier = Modifier.padding(20.dp))
                        } else {
                            orders.take(8).forEachIndexed { idx, o ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("#${o.id.takeLast(5).uppercase()}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.textMute)
                                        Text(o.userEmail?.substringBefore("@") ?: o.userId.take(8), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(formatTaka(o.amountPaid), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.accent)
                                        LumenStatusBadge(
                                            label = o.status,
                                            color = if (o.status == "completed") c.accent else if (o.status == "pending") c.warning else c.textMute
                                        )
                                    }
                                }
                                if (idx < orders.take(8).lastIndex) HorizontalDivider(color = c.line)
                            }
                        }
                    }
                }
            }

            AdminTab.PRODUCTS -> {
                AdminSectionHeader(title = "Products (${products.size})", onAdd = {
                    editingProd = null; showProdDialog = true
                })
                products.forEach { p ->
                    LumenGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProductCoverImage(
                                imageUrl = p.imageUrl,
                                fallbackKey = p.localDrawableKey,
                                contentDescription = p.name,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(p.category, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.textMute)
                            }
                            FilterChip(
                                selected = p.isActive,
                                onClick = { onToggleProduct(p.id, p.isActive) },
                                label = { Text(if (p.isActive) "On" else "Off", fontSize = 10.sp) }
                            )
                            IconButton(onClick = { editingProd = p; showProdDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = c.textDim, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { pendingDelete = "Delete product '${p.name}'?" to { onDeleteProduct(p.id) } }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            AdminTab.CATEGORIES -> {
                AdminSectionHeader(title = "Categories (${categories.size})", onAdd = { showCatDialog = true })
                categories.forEach { cat ->
                    LumenGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                Text("/${cat.slug} · order: ${cat.sortOrder}", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.textMute)
                            }
                            FilterChip(
                                selected = cat.isActive,
                                onClick = { onToggleCategory(cat.id, cat.isActive) },
                                label = { Text(if (cat.isActive) "Active" else "Off", fontSize = 10.sp) }
                            )
                            IconButton(onClick = { pendingDelete = "Delete category '${cat.name}'?" to { onDeleteCategory(cat.id) } }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            AdminTab.PACKAGES -> {
                AdminSectionHeader(title = "Packages (${packages.size})", onAdd = {
                    editingPkg = null; showPkgDialog = true
                })
                packages.forEach { pk ->
                    val prodName = products.find { it.id == pk.productId }?.name ?: "Product"
                    LumenGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prodName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                Text("${pk.days}d · ${formatTaka(pk.price)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.accent)
                            }
                            LumenStatusBadge(label = if (pk.isActive) "Active" else "Off", color = if (pk.isActive) c.accent else c.textMute)
                            IconButton(onClick = { editingPkg = pk; showPkgDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = c.textDim, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { pendingDelete = "Delete package (${pk.days}d)?" to { onDeletePackage(pk.id) } }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            AdminTab.STOCK -> {
                AdminSectionHeader(
                    title = "Stock ($availableStockCount free / $soldStockCount sold)",
                    onAdd = { showStockDialog = true }
                )
                stockItems.take(80).forEach { s ->
                    LumenGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.formatSingleLine(),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${s.productName ?: "Package"} · ${s.packageDays ?: 0}d · ${s.itemType}",
                                    fontSize = 11.sp,
                                    color = c.textMute
                                )
                            }
                            LumenStatusBadge(label = if (s.isSold) "Sold" else "Free", color = if (s.isSold) c.danger else c.accent)
                            if (!s.isSold) {
                                IconButton(onClick = { pendingDelete = "Delete unsold stock item?" to { onDeleteStock(s.id) } }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.ORDERS -> {
                Text("Orders (${orders.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text)
                orders.forEach { o ->
                    LumenGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("#${o.id.takeLast(5).uppercase()}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.textMute)
                                Text(o.userEmail?.substringBefore("@") ?: o.userId.take(8), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                Text(formatShortDate(o.createdAt), fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.textFaint)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(formatTaka(o.amountPaid), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.accent)
                                LumenStatusBadge(
                                    label = o.status,
                                    color = if (o.status == "completed") c.accent else if (o.status == "pending") c.warning else c.textMute
                                )
                            }
                        }
                    }
                }
            }

            AdminTab.REQUESTS -> {
                Text("Stock Requests ($pendingReqCount pending)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text)
                if (requests.isEmpty()) {
                    LumenGlassCard { Text("No requests yet.", color = c.textMute, modifier = Modifier.padding(24.dp)) }
                } else {
                    requests.forEach { r ->
                        val isDone = r.stat == "done"
                        LumenGlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        LumenStatusBadge(label = if (isDone) "Done" else "Pending", color = if (isDone) c.accent else c.warning)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(r.productName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                        Text("${r.userEmail ?: r.userId.take(8)} · ${formatShortDate(r.createdAt)}", fontSize = 11.sp, color = c.textMute)
                                    }
                                    if (!isDone) {
                                        Button(
                                            onClick = { onMarkRequestDone(r.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (!r.note.isNullOrBlank()) {
                                    Text(r.note, fontSize = 12.sp, color = c.textDim)
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.ANNOUNCEMENTS -> {
                AdminSectionHeader(title = "Announcements (${announcements.size})", onAdd = {
                    editingAnn = null; showAnnDialog = true
                })
                announcements.forEach { a ->
                    LumenGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                Text(a.message, fontSize = 11.sp, color = c.textMute, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            FilterChip(
                                selected = a.isActive,
                                onClick = { onToggleAnnouncement(a.id, a.isActive) },
                                label = { Text(if (a.isActive) "On" else "Off", fontSize = 10.sp) }
                            )
                            IconButton(onClick = { editingAnn = a; showAnnDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = c.textDim, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { pendingDelete = "Delete announcement '${a.title}'?" to { onDeleteAnnouncement(a.id) } }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            AdminTab.BRANDING -> {
                var brandName by remember(siteSettings.siteName) { mutableStateOf(siteSettings.siteName) }
                var brandLogo by remember(siteSettings.siteLogoUrl) { mutableStateOf(siteSettings.siteLogoUrl) }
                var brandColor by remember(siteSettings.primaryColor) { mutableStateOf(siteSettings.primaryColor) }
                val swatchHexes = listOf("#10b981", "#6366f1", "#f59e0b", "#ef4444", "#ec4899", "#06b6d4")

                LumenGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Site Branding", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text)
                        OutlinedTextField(
                            value = brandName,
                            onValueChange = { brandName = it },
                            label = { Text("Site Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = brandLogo,
                            onValueChange = { brandLogo = it },
                            label = { Text("Logo URL (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = brandColor,
                            onValueChange = { brandColor = it },
                            label = { Text("Primary Accent Hex") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            swatchHexes.forEach { hex ->
                                val col = parseHexColorOrNull(hex) ?: c.accent
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            width = if (brandColor.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp,
                                            color = if (brandColor.equals(hex, ignoreCase = true)) Color.White else c.line2,
                                            shape = CircleShape
                                        )
                                        .clickable { brandColor = hex }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (brandName.isNotBlank()) {
                                    onSaveBranding(brandName.trim(), brandLogo.trim(), brandColor.trim())
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Branding", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    // ── CRUD Dialogs ──
    if (showProdDialog) {
        var name by remember(editingProd) { mutableStateOf(editingProd?.name.orEmpty()) }
        var desc by remember(editingProd) { mutableStateOf(editingProd?.description.orEmpty()) }
        var cat by remember(editingProd) { mutableStateOf(editingProd?.category ?: categories.firstOrNull()?.name.orEmpty()) }
        var img by remember(editingProd) { mutableStateOf(editingProd?.imageUrl.orEmpty()) }
        var sort by remember(editingProd) { mutableStateOf((editingProd?.sortOrder ?: 0).toString()) }
        var active by remember(editingProd) { mutableStateOf(editingProd?.isActive ?: true) }

        AlertDialog(
            onDismissRequest = { showProdDialog = false },
            title = { Text(if (editingProd != null) "Edit Product" else "Add Product", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 3)
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = img, onValueChange = { img = it }, label = { Text("Image URL") }, singleLine = true)
                    OutlinedTextField(
                        value = sort,
                        onValueChange = { sort = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Sort Order") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = active, onCheckedChange = { active = it })
                        Text("Active (visible to customers)")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveProduct(editingProd?.id, name.trim(), desc.trim(), cat.trim(), img.trim(), active, sort.toIntOrNull() ?: 0)
                        showProdDialog = false
                    }
                }) { Text(if (editingProd != null) "Update" else "Create") }
            },
            dismissButton = { TextButton(onClick = { showProdDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCatDialog) {
        var name by remember { mutableStateOf("") }
        var slug by remember { mutableStateOf("") }
        var sort by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showCatDialog = false },
            title = { Text("Add Category", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = slug, onValueChange = { slug = it }, label = { Text("Slug (optional)") }, singleLine = true)
                    OutlinedTextField(
                        value = sort,
                        onValueChange = { sort = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Sort Order") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddCategory(name.trim(), slug.trim(), sort.toIntOrNull() ?: 0)
                        showCatDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCatDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPkgDialog) {
        var prodId by remember(editingPkg, products) { mutableStateOf(editingPkg?.productId ?: products.firstOrNull()?.id.orEmpty()) }
        var days by remember(editingPkg) { mutableStateOf((editingPkg?.days ?: 30).toString()) }
        var price by remember(editingPkg) { mutableStateOf((editingPkg?.price?.toInt() ?: 0).toString()) }
        var active by remember(editingPkg) { mutableStateOf(editingPkg?.isActive ?: true) }
        var expandedProd by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPkgDialog = false },
            title = { Text(if (editingPkg != null) "Edit Package" else "Add Package", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expandedProd = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(products.find { it.id == prodId }?.name ?: "Select Product", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = expandedProd, onDismissRequest = { expandedProd = false }) {
                            products.forEach { pr ->
                                DropdownMenuItem(text = { Text(pr.name) }, onClick = { prodId = pr.id; expandedProd = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = days,
                        onValueChange = { days = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Duration (days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Price (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = active, onCheckedChange = { active = it })
                        Text("Active")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (prodId.isNotBlank()) {
                        onSavePackage(editingPkg?.id, prodId, days.toIntOrNull() ?: 30, price.toDoubleOrNull() ?: 0.0, active)
                        showPkgDialog = false
                    }
                }) { Text(if (editingPkg != null) "Update" else "Create") }
            },
            dismissButton = { TextButton(onClick = { showPkgDialog = false }) { Text("Cancel") } }
        )
    }

    if (showStockDialog) {
        var pkgId by remember(packages) { mutableStateOf(packages.firstOrNull()?.id.orEmpty()) }
        var type by remember { mutableStateOf("key") }
        var bulk by remember { mutableStateOf(false) }
        var keyVal by remember { mutableStateOf("") }
        var uName by remember { mutableStateOf("") }
        var uPass by remember { mutableStateOf("") }
        var bulkLines by remember { mutableStateOf("") }
        var expandedPkg by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showStockDialog = false },
            title = { Text("Add Stock", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        val selectedPkg = packages.find { it.id == pkgId }
                        val prodName = selectedPkg?.let { pk -> products.find { it.id == pk.productId }?.name } ?: "Select Package"
                        OutlinedButton(onClick = { expandedPkg = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("$prodName (${selectedPkg?.days ?: 0}d)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = expandedPkg, onDismissRequest = { expandedPkg = false }) {
                            packages.forEach { pk ->
                                val pn = products.find { it.id == pk.productId }?.name ?: "Product"
                                DropdownMenuItem(
                                    text = { Text("$pn — ${pk.days}d — ${formatTaka(pk.price)}") },
                                    onClick = { pkgId = pk.id; expandedPkg = false }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("key", "credentials", "custom").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t, fontSize = 11.sp) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = bulk, onCheckedChange = { bulk = it })
                        Text("Bulk insert (one per line)")
                    }
                    if (bulk) {
                        OutlinedTextField(
                            value = bulkLines,
                            onValueChange = { bulkLines = it },
                            label = { Text("Values (one per line)") },
                            minLines = 4
                        )
                    } else if (type == "credentials") {
                        OutlinedTextField(value = uName, onValueChange = { uName = it }, label = { Text("Username") }, singleLine = true)
                        OutlinedTextField(value = uPass, onValueChange = { uPass = it }, label = { Text("Password") }, singleLine = true)
                    } else {
                        OutlinedTextField(value = keyVal, onValueChange = { keyVal = it }, label = { Text("Key Value") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pkgId.isNotBlank()) {
                        onAddStock(pkgId, type, bulk, keyVal, uName, uPass, bulkLines)
                        showStockDialog = false
                    }
                }) { Text("Add Stock") }
            },
            dismissButton = { TextButton(onClick = { showStockDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAnnDialog) {
        var title by remember(editingAnn) { mutableStateOf(editingAnn?.title.orEmpty()) }
        var msg by remember(editingAnn) { mutableStateOf(editingAnn?.message.orEmpty()) }
        var type by remember(editingAnn) { mutableStateOf(editingAnn?.type ?: "info") }
        var active by remember(editingAnn) { mutableStateOf(editingAnn?.isActive ?: true) }

        AlertDialog(
            onDismissRequest = { showAnnDialog = false },
            title = { Text(if (editingAnn != null) "Edit Announcement" else "Add Announcement", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Message") }, minLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("info", "warning", "emergency").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t, fontSize = 11.sp) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = active, onCheckedChange = { active = it })
                        Text("Active")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && msg.isNotBlank()) {
                        onSaveAnnouncement(editingAnn?.id, title.trim(), msg.trim(), type, active)
                        showAnnDialog = false
                    }
                }) { Text(if (editingAnn != null) "Update" else "Create") }
            },
            dismissButton = { TextButton(onClick = { showAnnDialog = false }) { Text("Cancel") } }
        )
    }

    pendingDelete?.let { (message, action) ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Confirm Delete", fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = {
                Button(
                    onClick = { action(); pendingDelete = null },
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminSectionHeader(title: String, onAdd: () -> Unit) {
    val c = LocalLumenColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text)
        Button(
            onClick = onAdd,
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.height(38.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
