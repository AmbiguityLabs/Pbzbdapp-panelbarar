package com.example.data.model

data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String?,
    val balance: Double,
    val role: String,
    val referrerId: String?,
    val createdAt: String
)

data class CategoryModel(
    val id: String,
    val name: String,
    val slug: String,
    val sortOrder: Int,
    val isActive: Boolean
)

data class ProductModel(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val imageUrl: String,
    val localDrawableKey: String = "img_panel_pro",
    val isActive: Boolean,
    val sortOrder: Int
)

data class PackageModel(
    val id: String,
    val productId: String,
    val days: Int,
    val price: Double,
    val isActive: Boolean
)

data class StockItemModel(
    val id: String,
    val packageId: String,
    val itemType: String, // "key", "credentials", "custom"
    val keyValue: String?,
    val username: String?,
    val password: String?,
    val isSold: Boolean,
    val soldTo: String? = null,
    val soldAt: String? = null,
    val productName: String? = null,
    val packageDays: Int? = null
) {
    fun formatDeliverable(): String {
        return when (itemType) {
            "credentials" -> "USER: ${username.orEmpty()}\nPASS: ${password.orEmpty()}"
            else -> keyValue.orEmpty()
        }
    }

    fun formatSingleLine(): String {
        return when (itemType) {
            "credentials" -> "USER: ${username.orEmpty()} PASS: ${password.orEmpty()}"
            else -> keyValue.orEmpty()
        }
    }
}

data class BundleComponentModel(
    val id: String,
    val bundleId: String,
    val packageId: String,
    val productName: String,
    val productImageUrl: String,
    val packageDays: Int
)

data class BundleModel(
    val id: String,
    val name: String,
    val description: String,
    val price: Double,
    val isActive: Boolean,
    val components: List<BundleComponentModel>
)

data class OrderModel(
    val id: String,
    val userId: String,
    val userEmail: String? = null,
    val source: String,
    val packageId: String?,
    val bundleId: String?,
    val productName: String,
    val coverUrl: String,
    val daysLabel: String,
    val amountPaid: Double,
    val status: String,
    val createdAt: String,
    val deliveredAt: String?
)

data class DeliveredOrderKeysModel(
    val orderId: String,
    val createdAt: String,
    val amountPaid: Double,
    val productName: String,
    val packLabel: String,
    val packageDays: Int?,
    val items: List<StockItemModel>
)

data class TransactionModel(
    val id: String,
    val userId: String,
    val type: String, // "topup", "purchase", "refund", "bonus"
    val amount: Double,
    val balanceAfter: Double,
    val refId: String?,
    val note: String?,
    val createdAt: String
)

data class StockRequestModel(
    val id: String,
    val userId: String,
    val userEmail: String? = null,
    val productName: String,
    val note: String?,
    val stat: String, // "pending", "done"
    val createdAt: String
)

data class AnnouncementModel(
    val id: String,
    val title: String,
    val message: String,
    val type: String, // "info", "warning", "emergency"
    val isActive: Boolean,
    val createdAt: String
)

data class SiteSettingsModel(
    val siteName: String = "Panel Bazaar BD",
    val siteLogoUrl: String = "",
    val primaryColor: String = "#10b981"
)

data class TopupSessionResult(
    val checkoutUrl: String?,
    val sessionId: String?,
    val instantTransaction: TransactionModel? = null
)

data class TopupStatusModel(
    val status: String, // "pending", "completed", "failed"
    val txnId: String?,
    val amount: Double?
)
