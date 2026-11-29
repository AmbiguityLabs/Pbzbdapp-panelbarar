package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.security.CryptoManager
import java.util.UUID

@Database(
    entities = [
        UserEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        PackageEntity::class,
        StockItemEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        BundleEntity::class,
        BundleComponentEntity::class,
        TransactionEntity::class,
        StockRequestEntity::class,
        AnnouncementEntity::class,
        SiteSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PanelBazaarDatabase : RoomDatabase() {
    abstract fun dao(): PanelBazaarDao

    companion object {
        @Volatile
        private var INSTANCE: PanelBazaarDatabase? = null

        fun getInstance(context: Context): PanelBazaarDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PanelBazaarDatabase::class.java,
                    "panel_bazaar_db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

suspend fun seedDatabaseIfEmpty(dao: PanelBazaarDao) {
    if (dao.getProductCount() > 0) return

    val now = System.currentTimeMillis()

    // Seed Demo Customer & Admin Accounts
    val demoUserId = "user-demo-001"
    val adminUserId = "user-admin-001"
    dao.upsertUser(
        UserEntity(
            id = demoUserId,
            email = "demo@panelbazaar.bd",
            password = CryptoManager.hashPassword("password123"),
            displayName = "Rafiqul Islam",
            balance = 1500.0,
            role = "user",
            referrerId = null,
            createdAt = now - 86400000L * 45
        )
    )
    dao.upsertUser(
        UserEntity(
            id = adminUserId,
            email = "admin@panelbazaar.bd",
            password = CryptoManager.hashPassword("admin123"),
            displayName = "Admin BD",
            balance = 5000.0,
            role = "admin",
            referrerId = null,
            createdAt = now - 86400000L * 90
        )
    )

    // Seed Site Settings
    dao.upsertSiteSettings(
        SiteSettingsEntity(
            id = 1,
            siteName = "Panel Bazaar BD",
            siteLogoUrl = "",
            primaryColor = "#10b981"
        )
    )

    // Seed Categories
    val categories = listOf(
        CategoryEntity("cat-1", "NON ROOT", "non-root", 1, true, now),
        CategoryEntity("cat-2", "ROOT", "root", 2, true, now),
        CategoryEntity("cat-3", "STREAMING", "streaming", 3, true, now),
        CategoryEntity("cat-4", "VPN & TOOLS", "vpn-tools", 4, true, now),
        CategoryEntity("cat-5", "PC PANELS", "pc-panels", 5, true, now)
    )
    dao.insertCategories(categories)

    // Seed Products
    val products = listOf(
        ProductEntity(
            id = "prod-1",
            name = "Apex Android Panel Pro",
            description = "Non-root Android optimization & overlay panel with instant license key delivery.\n\nSetup guide: https://www.youtube.com/watch?v=dQw4w9WgXcQ\nSupports Android 11–15 devices with anti-lag presets.",
            category = "NON ROOT",
            imageUrl = "",
            localDrawableKey = "img_panel_pro",
            isActive = true,
            sortOrder = 1,
            createdAt = now - 86400000L * 10
        ),
        ProductEntity(
            id = "prod-2",
            name = "Netflix 4K Ultra VIP",
            description = "Private 4K HDR streaming profile with PIN lock and full warranty.\nInstant credential delivery in My Keys.",
            category = "STREAMING",
            imageUrl = "",
            localDrawableKey = "img_streaming_vip",
            isActive = true,
            sortOrder = 2,
            createdAt = now - 86400000L * 9
        ),
        ProductEntity(
            id = "prod-3",
            name = "Express Shield VPN Elite",
            description = "High-speed low-ping encrypted VPN license for BD & SG routing.\nWorks on Android, iOS, and Windows.",
            category = "VPN & TOOLS",
            imageUrl = "",
            localDrawableKey = "img_security_shield",
            isActive = true,
            sortOrder = 3,
            createdAt = now - 86400000L * 8
        ),
        ProductEntity(
            id = "prod-4",
            name = "Titan PC Emulator Panel",
            description = "Precision PC emulator suite with custom sensitivity curves and instant activation.\nIncludes 24/7 WhatsApp support.",
            category = "PC PANELS",
            imageUrl = "",
            localDrawableKey = "img_gaming_key",
            isActive = true,
            sortOrder = 4,
            createdAt = now - 86400000L * 7
        ),
        ProductEntity(
            id = "prod-5",
            name = "Kernel Root Injector X",
            description = "Rooted Magisk module & kernel performance suite for competitive mobile gaming.\nRequires unlocked bootloader & Magisk.",
            category = "ROOT",
            imageUrl = "",
            localDrawableKey = "img_panel_pro",
            isActive = true,
            sortOrder = 5,
            createdAt = now - 86400000L * 6
        ),
        ProductEntity(
            id = "prod-6",
            name = "Spotify Duo & Premium Key",
            description = "Ad-free lossless audio streaming voucher redeemable directly on your personal account.",
            category = "STREAMING",
            imageUrl = "",
            localDrawableKey = "img_streaming_vip",
            isActive = true,
            sortOrder = 6,
            createdAt = now - 86400000L * 5
        )
    )
    dao.insertProducts(products)

    // Seed Packages
    val packages = listOf(
        PackageEntity("pkg-1a", "prod-1", 1, 80.0, true),
        PackageEntity("pkg-1b", "prod-1", 7, 250.0, true),
        PackageEntity("pkg-1c", "prod-1", 30, 650.0, true),

        PackageEntity("pkg-2a", "prod-2", 7, 150.0, true),
        PackageEntity("pkg-2b", "prod-2", 30, 380.0, true),

        PackageEntity("pkg-3a", "prod-3", 15, 190.0, true),
        PackageEntity("pkg-3b", "prod-3", 30, 320.0, true),

        PackageEntity("pkg-4a", "prod-4", 3, 180.0, true),
        PackageEntity("pkg-4b", "prod-4", 30, 890.0, true),

        PackageEntity("pkg-5a", "prod-5", 7, 290.0, true),
        PackageEntity("pkg-5b", "prod-5", 30, 720.0, true),

        PackageEntity("pkg-6a", "prod-6", 30, 220.0, true)
    )
    dao.insertPackages(packages)

    // Seed Stock Items (leave pkg-6a out of stock so "Soon" / Stock Request flow is testable too)
    val stockItems = mutableListOf<StockItemEntity>()
    val stockedPackages = listOf(
        Triple("pkg-1a", "key", "APEX-1D-94F2-88KA"),
        Triple("pkg-1a", "key", "APEX-1D-77B1-30MP"),
        Triple("pkg-1b", "key", "APEX-7D-55C9-21ZX"),
        Triple("pkg-1b", "key", "APEX-7D-88E4-44QR"),
        Triple("pkg-1c", "key", "APEX-30D-VIP-9921"),
        Triple("pkg-2a", "credentials", "nf_vip_bd01@mail.com|Pass#4K90"),
        Triple("pkg-2b", "credentials", "nf_ultra_bd09@mail.com|Ultra#30D"),
        Triple("pkg-2b", "credentials", "nf_ultra_bd10@mail.com|Ultra#31D"),
        Triple("pkg-3a", "key", "EXPVPN-15D-8201-BD"),
        Triple("pkg-3b", "key", "EXPVPN-30D-9940-SG"),
        Triple("pkg-4a", "key", "TITAN-PC-3D-4410"),
        Triple("pkg-4b", "key", "TITAN-PC-30D-8812"),
        Triple("pkg-5a", "key", "KRNL-ROOT-7D-3011"),
        Triple("pkg-5b", "key", "KRNL-ROOT-30D-7745")
    )
    stockedPackages.forEachIndexed { idx, (pkgId, type, raw) ->
        if (type == "credentials") {
            val parts = raw.split("|")
            stockItems.add(
                StockItemEntity(
                    id = "stk-${idx + 1}",
                    packageId = pkgId,
                    itemType = type,
                    keyValue = null,
                    username = parts[0],
                    password = parts.getOrElse(1) { "" },
                    isSold = false,
                    soldTo = null,
                    soldAt = null,
                    createdAt = now - idx * 60000L
                )
            )
        } else {
            stockItems.add(
                StockItemEntity(
                    id = "stk-${idx + 1}",
                    packageId = pkgId,
                    itemType = type,
                    keyValue = raw,
                    username = null,
                    password = null,
                    isSold = false,
                    soldTo = null,
                    soldAt = null,
                    createdAt = now - idx * 60000L
                )
            )
        }
    }
    dao.insertStockItems(stockItems)

    // Seed Bundles
    dao.insertBundles(
        listOf(
            BundleEntity(
                id = "bnd-1",
                name = "Pro Gamer + VPN Combo",
                description = "Apex Android Panel Pro (7d) + Express Shield VPN (15d) at 15% savings",
                price = 370.0,
                isActive = true,
                createdAt = now - 86400000L * 3
            ),
            BundleEntity(
                id = "bnd-2",
                name = "Streamer Ultimate 30D",
                description = "Netflix 4K Ultra (30d) + Express Shield VPN (30d) bundled",
                price = 590.0,
                isActive = true,
                createdAt = now - 86400000L * 2
            )
        )
    )
    dao.insertBundleComponents(
        listOf(
            BundleComponentEntity("bc-1", "bnd-1", "pkg-1b"),
            BundleComponentEntity("bc-2", "bnd-1", "pkg-3a"),
            BundleComponentEntity("bc-3", "bnd-2", "pkg-2b"),
            BundleComponentEntity("bc-4", "bnd-2", "pkg-3b")
        )
    )

    // Seed Sample Historical Topup & Order for Demo User so Account/Orders/Keys look rich immediately
    val soldStockId = "stk-demo-delivered-1"
    dao.insertStockItem(
        StockItemEntity(
            id = soldStockId,
            packageId = "pkg-1b",
            itemType = "key",
            keyValue = "APEX-7D-DEMO-7788-BD",
            username = null,
            password = null,
            isSold = true,
            soldTo = demoUserId,
            soldAt = now - 86400000L * 2,
            createdAt = now - 86400000L * 4
        )
    )
    val sampleOrderId = "ord-demo-10001"
    dao.insertOrder(
        OrderEntity(
            id = sampleOrderId,
            userId = demoUserId,
            source = "package",
            packageId = "pkg-1b",
            bundleId = null,
            amountPaid = 250.0,
            status = "completed",
            createdAt = now - 86400000L * 2,
            deliveredAt = now - 86400000L * 2
        )
    )
    dao.insertOrderItems(
        listOf(OrderItemEntity(id = "oi-${UUID.randomUUID()}", orderId = sampleOrderId, stockItemId = soldStockId))
    )
    dao.insertTransaction(
        TransactionEntity(
            id = "txn-demo-1",
            userId = demoUserId,
            type = "topup",
            amount = 1750.0,
            balanceAfter = 1750.0,
            refId = "BKASH-883920",
            note = "Wallet Top-up via bKash",
            createdAt = now - 86400000L * 3
        )
    )
    dao.insertTransaction(
        TransactionEntity(
            id = "txn-demo-2",
            userId = demoUserId,
            type = "purchase",
            amount = -250.0,
            balanceAfter = 1500.0,
            refId = sampleOrderId,
            note = "Purchased Apex Android Panel Pro (7 Days)",
            createdAt = now - 86400000L * 2
        )
    )

    // Seed Active Announcement
    dao.insertAnnouncements(
        listOf(
            AnnouncementEntity(
                id = "ann-1",
                title = "Instant Delivery Active 24/7",
                message = "All bKash, Nagad & Rocket wallet top-ups are credited instantly. Need help? Call or WhatsApp 01832538739.",
                type = "info",
                isActive = true,
                createdAt = now - 3600000L
            )
        )
    )
}
