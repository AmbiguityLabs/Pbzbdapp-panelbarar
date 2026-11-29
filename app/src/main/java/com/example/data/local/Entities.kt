package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String,
    val password: String,
    val displayName: String?,
    val balance: Double,
    val role: String, // "user" or "admin"
    val referrerId: String?,
    val createdAt: Long
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slug: String,
    val sortOrder: Int,
    val isActive: Boolean,
    val createdAt: Long
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: String,
    val imageUrl: String,
    val localDrawableKey: String,
    val isActive: Boolean,
    val sortOrder: Int,
    val createdAt: Long
)

@Entity(tableName = "packages")
data class PackageEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val days: Int,
    val price: Double,
    val isActive: Boolean
)

@Entity(tableName = "stock_items")
data class StockItemEntity(
    @PrimaryKey val id: String,
    val packageId: String,
    val itemType: String, // "key", "credentials", "custom"
    val keyValue: String?,
    val username: String?,
    val password: String?,
    val isSold: Boolean,
    val soldTo: String?,
    val soldAt: Long?,
    val createdAt: Long
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val source: String, // "package" or "bundle"
    val packageId: String?,
    val bundleId: String?,
    val amountPaid: Double,
    val status: String, // "pending", "completed", "delivered", "cancelled"
    val createdAt: Long,
    val deliveredAt: Long?
)

@Entity(tableName = "order_items")
data class OrderItemEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val stockItemId: String
)

@Entity(tableName = "custom_bundles")
data class BundleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val price: Double,
    val isActive: Boolean,
    val createdAt: Long
)

@Entity(tableName = "bundle_components")
data class BundleComponentEntity(
    @PrimaryKey val id: String,
    val bundleId: String,
    val packageId: String
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String, // "topup", "purchase", "refund", "bonus"
    val amount: Double,
    val balanceAfter: Double,
    val refId: String?,
    val note: String?,
    val createdAt: Long
)

@Entity(tableName = "stock_requests")
data class StockRequestEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val productName: String,
    val note: String?,
    val stat: String, // "pending", "done"
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "announcements")
data class AnnouncementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val type: String, // "info", "warning", "emergency"
    val isActive: Boolean,
    val createdAt: Long
)

@Entity(tableName = "site_settings")
data class SiteSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val siteName: String = "Panel Bazaar BD",
    val siteLogoUrl: String = "",
    val primaryColor: String = "#10b981"
)
