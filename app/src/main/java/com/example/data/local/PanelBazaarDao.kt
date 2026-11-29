package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PanelBazaarDao {

    // ── Users ──
    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("UPDATE users SET displayName = :displayName WHERE id = :userId")
    suspend fun updateDisplayName(userId: String, displayName: String)

    @Query("UPDATE users SET password = :newPassword WHERE id = :userId")
    suspend fun updatePassword(userId: String, newPassword: String)

    @Query("UPDATE users SET balance = :balance WHERE id = :userId")
    suspend fun updateBalance(userId: String, balance: Double)

    // ── Categories ──
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isActive = 1 ORDER BY sortOrder ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET isActive = :isActive WHERE id = :id")
    suspend fun setCategoryActive(id: String, isActive: Boolean)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    // ── Products ──
    @Query("SELECT * FROM products ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY sortOrder ASC")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getProductCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Query("UPDATE products SET isActive = :isActive WHERE id = :id")
    suspend fun setProductActive(id: String, isActive: Boolean)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProduct(id: String)

    // ── Packages ──
    @Query("SELECT * FROM packages ORDER BY days ASC")
    fun observeAllPackages(): Flow<List<PackageEntity>>

    @Query("SELECT * FROM packages WHERE isActive = 1 ORDER BY days ASC")
    fun observeActivePackages(): Flow<List<PackageEntity>>

    @Query("SELECT * FROM packages WHERE productId = :productId AND isActive = 1 ORDER BY days ASC")
    fun observePackagesForProduct(productId: String): Flow<List<PackageEntity>>

    @Query("SELECT * FROM packages WHERE id = :id LIMIT 1")
    suspend fun getPackageById(id: String): PackageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackage(pkg: PackageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPackages(packages: List<PackageEntity>)

    @Query("DELETE FROM packages WHERE id = :id")
    suspend fun deletePackage(id: String)

    // ── Stock Items ──
    @Query("SELECT * FROM stock_items ORDER BY createdAt DESC")
    fun observeAllStockItems(): Flow<List<StockItemEntity>>

    @Query("SELECT * FROM stock_items WHERE isSold = 0")
    fun observeAvailableStockItems(): Flow<List<StockItemEntity>>

    @Query("SELECT * FROM stock_items WHERE packageId = :packageId AND isSold = 0 ORDER BY createdAt ASC LIMIT 1")
    suspend fun getFirstAvailableStock(packageId: String): StockItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockItem(item: StockItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockItems(items: List<StockItemEntity>)

    @Query("UPDATE stock_items SET isSold = 1, soldTo = :userId, soldAt = :soldAt WHERE id = :stockId")
    suspend fun markStockSold(stockId: String, userId: String, soldAt: Long)

    @Query("DELETE FROM stock_items WHERE id = :id AND isSold = 0")
    suspend fun deleteUnsoldStock(id: String)

    // ── Bundles ──
    @Query("SELECT * FROM custom_bundles WHERE isActive = 1 ORDER BY createdAt DESC")
    fun observeActiveBundles(): Flow<List<BundleEntity>>

    @Query("SELECT * FROM bundle_components")
    fun observeAllBundleComponents(): Flow<List<BundleComponentEntity>>

    @Query("SELECT * FROM bundle_components WHERE bundleId = :bundleId")
    suspend fun getComponentsForBundle(bundleId: String): List<BundleComponentEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBundles(bundles: List<BundleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBundleComponents(components: List<BundleComponentEntity>)

    // ── Orders & Order Items ──
    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserOrders(userId: String): Flow<List<OrderEntity>>

    @Query("SELECT * FROM order_items")
    fun observeAllOrderItems(): Flow<List<OrderItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    // ── Transactions ──
    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserTransactions(userId: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    // ── Stock Requests ──
    @Query("SELECT * FROM stock_requests ORDER BY createdAt DESC")
    fun observeAllStockRequests(): Flow<List<StockRequestEntity>>

    @Query("SELECT * FROM stock_requests WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserStockRequests(userId: String): Flow<List<StockRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockRequest(request: StockRequestEntity)

    @Query("UPDATE stock_requests SET stat = 'done', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markStockRequestDone(id: String, updatedAt: Long)

    // ── Announcements ──
    @Query("SELECT * FROM announcements ORDER BY createdAt DESC")
    fun observeAllAnnouncements(): Flow<List<AnnouncementEntity>>

    @Query("SELECT * FROM announcements WHERE isActive = 1 ORDER BY createdAt DESC")
    fun observeActiveAnnouncements(): Flow<List<AnnouncementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnouncement(announcement: AnnouncementEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAnnouncements(announcements: List<AnnouncementEntity>)

    @Query("UPDATE announcements SET isActive = :isActive WHERE id = :id")
    suspend fun setAnnouncementActive(id: String, isActive: Boolean)

    @Query("DELETE FROM announcements WHERE id = :id")
    suspend fun deleteAnnouncement(id: String)

    // ── Site Settings ──
    @Query("SELECT * FROM site_settings WHERE id = 1 LIMIT 1")
    fun observeSiteSettings(): Flow<SiteSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteSettings(settings: SiteSettingsEntity)
}
