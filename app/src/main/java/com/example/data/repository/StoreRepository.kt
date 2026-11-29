package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.remote.SignUpOutcome
import com.example.data.remote.SupabaseClient
import com.example.data.remote.SupabaseHttpException
import com.example.security.CryptoManager
import com.example.security.JwtHelper
import com.example.ui.localization.AppLang
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class RegisterResult {
    data class LoggedIn(val profile: UserProfile) : RegisterResult()
    data class ConfirmationRequired(val email: String, val message: String) : RegisterResult()
}

class StoreRepository(
    private val db: PanelBazaarDatabase,
    private val prefs: PrefsDataStore,
    val remote: SupabaseClient = SupabaseClient()
) {
    private val dao = db.dao()

    val isLiveBackend: Boolean get() = remote.isConfigured

    // Remote reactive caches
    private val _remoteUser = MutableStateFlow<UserProfile?>(null)
    val remoteUser = _remoteUser.asStateFlow()

    private val _remoteSettings = MutableStateFlow(SiteSettingsModel())
    val remoteSettings = _remoteSettings.asStateFlow()

    private val _remoteCategories = MutableStateFlow<List<CategoryModel>>(emptyList())
    val remoteCategories = _remoteCategories.asStateFlow()

    private val _remoteProducts = MutableStateFlow<List<ProductModel>>(emptyList())
    val remoteProducts = _remoteProducts.asStateFlow()

    private val _remotePackages = MutableStateFlow<List<PackageModel>>(emptyList())
    val remotePackages = _remotePackages.asStateFlow()

    private val _remoteStockCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val remoteStockCounts = _remoteStockCounts.asStateFlow()

    private val _remoteAnnouncements = MutableStateFlow<List<AnnouncementModel>>(emptyList())
    val remoteAnnouncements = _remoteAnnouncements.asStateFlow()

    private val _remoteBundles = MutableStateFlow<List<BundleModel>>(emptyList())
    val remoteBundles = _remoteBundles.asStateFlow()

    private val _remoteOrders = MutableStateFlow<List<OrderModel>>(emptyList())
    val remoteOrders = _remoteOrders.asStateFlow()

    private val _remoteKeys = MutableStateFlow<List<DeliveredOrderKeysModel>>(emptyList())
    val remoteKeys = _remoteKeys.asStateFlow()

    private val _remoteTransactions = MutableStateFlow<List<TransactionModel>>(emptyList())
    val remoteTransactions = _remoteTransactions.asStateFlow()

    private val _remoteRequests = MutableStateFlow<List<StockRequestModel>>(emptyList())
    val remoteRequests = _remoteRequests.asStateFlow()

    // Admin caches
    private val _adminProducts = MutableStateFlow<List<ProductModel>>(emptyList())
    val adminProducts = _adminProducts.asStateFlow()

    private val _adminCategories = MutableStateFlow<List<CategoryModel>>(emptyList())
    val adminCategories = _adminCategories.asStateFlow()

    private val _adminPackages = MutableStateFlow<List<PackageModel>>(emptyList())
    val adminPackages = _adminPackages.asStateFlow()

    private val _adminStockItems = MutableStateFlow<List<StockItemModel>>(emptyList())
    val adminStockItems = _adminStockItems.asStateFlow()

    private val _adminOrders = MutableStateFlow<List<OrderModel>>(emptyList())
    val adminOrders = _adminOrders.asStateFlow()

    private val _adminRequests = MutableStateFlow<List<StockRequestModel>>(emptyList())
    val adminRequests = _adminRequests.asStateFlow()

    private val _adminAnnouncements = MutableStateFlow<List<AnnouncementModel>>(emptyList())
    val adminAnnouncements = _adminAnnouncements.asStateFlow()

    val currentUserId: Flow<String?> = prefs.currentUserId
    val isDarkTheme: Flow<Boolean> = prefs.isDarkTheme
    val language: Flow<AppLang> = prefs.language

    suspend fun setDarkTheme(isDark: Boolean) = prefs.setDarkTheme(isDark)
    suspend fun setLanguage(lang: AppLang) = prefs.setLanguage(lang)

    // Local Room Flows
    fun observeLocalUser(userId: String) = dao.observeUser(userId)
    fun observeLocalSiteSettings() = dao.observeSiteSettings()
    fun observeLocalCategories() = dao.observeActiveCategories()
    fun observeLocalAllCategories() = dao.observeAllCategories()
    fun observeLocalProducts() = dao.observeActiveProducts()
    fun observeLocalAllProducts() = dao.observeAllProducts()
    fun observeLocalPackages() = dao.observeActivePackages()
    fun observeLocalAllPackages() = dao.observeAllPackages()
    fun observeLocalAvailableStock() = dao.observeAvailableStockItems()
    fun observeLocalAllStock() = dao.observeAllStockItems()
    fun observeLocalBundles() = dao.observeActiveBundles()
    fun observeLocalBundleComponents() = dao.observeAllBundleComponents()
    fun observeLocalAnnouncements() = dao.observeActiveAnnouncements()
    fun observeLocalAllAnnouncements() = dao.observeAllAnnouncements()
    fun observeLocalUserOrders(userId: String) = dao.observeUserOrders(userId)
    fun observeLocalAllOrders() = dao.observeAllOrders()
    fun observeLocalAllOrderItems() = dao.observeAllOrderItems()
    fun observeLocalTransactions(userId: String) = dao.observeUserTransactions(userId)
    fun observeLocalUserRequests(userId: String) = dao.observeUserStockRequests(userId)
    fun observeLocalAllRequests() = dao.observeAllStockRequests()
    fun observeLocalAllUsers() = dao.observeAllUsers()

    suspend fun initialize(): Result<Unit> {
        if (!isLiveBackend) {
            seedDatabaseIfEmpty(dao)
            return Result.success(Unit)
        }
        return refreshPublicCatalog()
    }

    private suspend fun clearRemoteSessionState() {
        prefs.setSession(null, null, null)
        _remoteUser.value = null
        _remoteOrders.value = emptyList()
        _remoteKeys.value = emptyList()
        _remoteTransactions.value = emptyList()
        _remoteRequests.value = emptyList()
    }

    private fun isAuthRejection(err: Throwable?): Boolean {
        return err is SupabaseHttpException && err.statusCode in listOf(400, 401, 403)
    }

    private suspend fun getValidTokenOrRefresh(): String? {
        val token = prefs.getAccessTokenOnce()
        val refresh = prefs.getRefreshTokenOnce()
        if (!token.isNullOrBlank() && !JwtHelper.isTokenExpired(token)) {
            return token
        }
        if (!refresh.isNullOrBlank()) {
            val res = remote.refreshSession(refresh)
            if (res.isSuccess) {
                val s = res.getOrThrow()
                prefs.setSession(s.userId, s.accessToken, s.refreshToken)
                return s.accessToken
            } else if (isAuthRejection(res.exceptionOrNull())) {
                clearRemoteSessionState()
            }
        } else if (!token.isNullOrBlank()) {
            // Token expired and no refresh token available
            clearRemoteSessionState()
        }
        return null
    }

    private suspend fun <T> withRefreshedToken(block: suspend (String) -> Result<T>): Result<T> {
        val token = getValidTokenOrRefresh()
            ?: return Result.failure(IllegalStateException("Session expired. Please sign in."))
        val first = block(token)
        if (first.isSuccess) return first
        val err = first.exceptionOrNull()
        val errMsg = err?.message.orEmpty()
        val isUnauthorized = (err is SupabaseHttpException && err.statusCode == 401) ||
            errMsg.contains("401") ||
            errMsg.contains("JWT", ignoreCase = true) ||
            errMsg.contains("expired", ignoreCase = true)
        if (isUnauthorized) {
            val refresh = prefs.getRefreshTokenOnce()
            if (refresh.isNullOrBlank()) {
                clearRemoteSessionState()
                return first
            }
            val refreshed = remote.refreshSession(refresh)
            if (refreshed.isSuccess) {
                val s = refreshed.getOrThrow()
                prefs.setSession(s.userId, s.accessToken, s.refreshToken)
                return block(s.accessToken)
            } else if (isAuthRejection(refreshed.exceptionOrNull())) {
                clearRemoteSessionState()
            }
        }
        return first
    }

    suspend fun refreshPublicCatalog(): Result<Unit> {
        if (!isLiveBackend) return Result.success(Unit)
        remote.fetchSiteSettings()?.let { _remoteSettings.value = it }
        remote.fetchCategories(true).onSuccess { _remoteCategories.value = it }
        val prodRes = remote.fetchProducts(true).onSuccess { _remoteProducts.value = it }
        remote.fetchPackages(true).onSuccess { _remotePackages.value = it }
        remote.fetchAvailableStockCounts().onSuccess { _remoteStockCounts.value = it }
        remote.fetchAnnouncements(true).onSuccess { _remoteAnnouncements.value = it }
        remote.fetchBundles().onSuccess { _remoteBundles.value = it }
        return if (prodRes.isFailure) Result.failure(prodRes.exceptionOrNull()!!) else Result.success(Unit)
    }

    suspend fun refreshCurrentUser(): Result<UserProfile?> {
        if (!isLiveBackend) return Result.success(null)
        val uid = prefs.getCurrentUserIdOnce() ?: return Result.success(null)
        return withRefreshedToken { token ->
            remote.fetchUserProfile(uid, token)
        }.onSuccess { profile ->
            _remoteUser.value = profile
        }
    }

    suspend fun refreshUserData(includeProfile: Boolean = true): Result<Unit> {
        if (!isLiveBackend) return Result.success(Unit)
        val uid = prefs.getCurrentUserIdOnce() ?: return Result.success(Unit)
        return withRefreshedToken { token ->
            if (includeProfile) {
                remote.fetchUserProfile(uid, token).onSuccess { _remoteUser.value = it }
            }
            remote.fetchUserOrders(uid, token).onSuccess { _remoteOrders.value = it }
            remote.fetchDeliveredKeys(uid, token).onSuccess { _remoteKeys.value = it }
            remote.fetchTransactions(uid, token).onSuccess { _remoteTransactions.value = it }
            remote.fetchUserStockRequests(uid, token).onSuccess { _remoteRequests.value = it }
            Result.success(Unit)
        }
    }

    suspend fun refreshAdminData(): Result<Unit> {
        if (!isLiveBackend) return Result.success(Unit)
        val uid = prefs.getCurrentUserIdOnce()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return withRefreshedToken { token ->
            val profile = remote.fetchUserProfile(uid, token).getOrElse {
                return@withRefreshedToken Result.failure(it)
            }
            _remoteUser.value = profile
            if (profile.role != "admin") {
                return@withRefreshedToken Result.failure(IllegalAccessException("Admin privileges required"))
            }
            remote.fetchProducts(false).onSuccess { _adminProducts.value = it }
            remote.fetchCategories(false).onSuccess { _adminCategories.value = it }
            remote.fetchPackages(false).onSuccess { _adminPackages.value = it }
            remote.fetchAdminStockItems(token).onSuccess { _adminStockItems.value = it }
            remote.fetchAdminOrders(token).onSuccess { _adminOrders.value = it }
            remote.fetchAdminStockRequests(token).onSuccess { _adminRequests.value = it }
            remote.fetchAnnouncements(false).onSuccess { _adminAnnouncements.value = it }
            remote.fetchSiteSettings()?.let { _remoteSettings.value = it }
            Result.success(Unit)
        }
    }

    // ── Auth ──
    suspend fun signIn(email: String, password: String): Result<UserProfile> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter both email and password."))
        }
        if (isLiveBackend) {
            return remote.signIn(cleanEmail, password).mapCatching { session ->
                prefs.setSession(session.userId, session.accessToken, session.refreshToken)
                val fetched = remote.fetchUserProfile(session.userId, session.accessToken)
                val profile = fetched.getOrElse {
                    remote.ensureProfileRecord(session.userId, session.email.ifBlank { cleanEmail }, null, null, session.accessToken)
                    remote.fetchUserProfile(session.userId, session.accessToken).getOrElse {
                        UserProfile(session.userId, session.email.ifBlank { cleanEmail }, null, 0.0, "user", null, "")
                    }
                }
                _remoteUser.value = profile
                runCatching { refreshUserData(includeProfile = false) }
                profile
            }
        }
        seedDatabaseIfEmpty(dao)
        val user = dao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("No preview account found for $cleanEmail."))
        val passwordOk = if (user.password.contains(":")) {
            CryptoManager.verifyPassword(password, user.password)
        } else {
            user.password == password
        }
        if (!passwordOk) {
            return Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
        }
        prefs.setCurrentUserId(user.id)
        return Result.success(user.toDomain())
    }

    suspend fun register(
        displayName: String,
        email: String,
        password: String,
        referrerId: String?
    ): Result<RegisterResult> {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        if (isLiveBackend) {
            return remote.signUp(cleanName, cleanEmail, password, referrerId).mapCatching { outcome ->
                when (outcome) {
                    is SignUpOutcome.SignedIn -> {
                        val session = outcome.session
                        prefs.setSession(session.userId, session.accessToken, session.refreshToken)
                        val profile = remote.fetchUserProfile(session.userId, session.accessToken)
                            .getOrElse {
                                UserProfile(session.userId, session.email.ifBlank { cleanEmail }, cleanName, 0.0, "user", referrerId, "")
                            }
                        _remoteUser.value = profile
                        runCatching { refreshUserData(includeProfile = false) }
                        RegisterResult.LoggedIn(profile)
                    }
                    is SignUpOutcome.ConfirmationRequired -> {
                        RegisterResult.ConfirmationRequired(outcome.email, outcome.message)
                    }
                }
            }
        }
        seedDatabaseIfEmpty(dao)
        if (dao.getUserByEmail(cleanEmail) != null) {
            return Result.failure(IllegalArgumentException("An account with this email already exists."))
        }
        val newUser = UserEntity(
            id = "usr-${UUID.randomUUID().toString().take(8)}",
            email = cleanEmail,
            password = CryptoManager.hashPassword(password),
            displayName = cleanName,
            balance = 0.0,
            role = "user",
            referrerId = referrerId?.trim()?.takeIf { it.isNotBlank() },
            createdAt = System.currentTimeMillis()
        )
        dao.upsertUser(newUser)
        prefs.setCurrentUserId(newUser.id)
        return Result.success(RegisterResult.LoggedIn(newUser.toDomain()))
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your email address."))
        }
        if (!isLiveBackend) {
            return Result.failure(IllegalStateException("Offline preview mode: use Customer (password123) or Admin (admin123)."))
        }
        return remote.sendPasswordReset(cleanEmail)
    }

    suspend fun resendConfirmationEmail(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your email address."))
        }
        if (!isLiveBackend) {
            return Result.failure(IllegalStateException("Email verification is only used with a live backend."))
        }
        return remote.resendConfirmationEmail(cleanEmail)
    }

    suspend fun signOut() {
        if (isLiveBackend) {
            prefs.getAccessTokenOnce()?.let { remote.signOut(it) }
            clearRemoteSessionState()
        } else {
            prefs.setCurrentUserId(null)
        }
    }

    suspend fun updateDisplayName(userId: String, name: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.updateDisplayName(userId, name, token)
            }.onSuccess {
                _remoteUser.value = _remoteUser.value?.copy(displayName = name.trim())
            }
        }
        dao.updateDisplayName(userId, name.trim())
        return Result.success(Unit)
    }

    suspend fun updatePassword(userId: String, newPassword: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.updatePassword(token, newPassword)
            }
        }
        dao.updatePassword(userId, CryptoManager.hashPassword(newPassword))
        return Result.success(Unit)
    }

    // ── Purchases ──
    suspend fun purchasePackage(userId: String, packageId: String): Result<StockItemModel> {
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.purchasePackage(packageId, token)
            }.onSuccess {
                refreshPublicCatalog()
                refreshUserData()
            }
        }
        return db.withTransaction {
            val user = dao.getUserById(userId)
                ?: return@withTransaction Result.failure(IllegalStateException("Please log in to purchase."))
            val pkg = dao.getPackageById(packageId)
                ?: return@withTransaction Result.failure(IllegalStateException("Selected package is unavailable."))
            val product = dao.getProductById(pkg.productId)
            if (user.balance < pkg.price) {
                return@withTransaction Result.failure(IllegalStateException("Insufficient wallet balance! Please add funds."))
            }
            val stockItem = dao.getFirstAvailableStock(packageId)
                ?: return@withTransaction Result.failure(IllegalStateException("This package is currently out of stock."))

            val now = System.currentTimeMillis()
            val newBalance = user.balance - pkg.price
            val orderId = "ord-${UUID.randomUUID().toString().take(8)}"

            dao.updateBalance(userId, newBalance)
            dao.markStockSold(stockItem.id, userId, now)
            dao.insertOrder(
                OrderEntity(
                    id = orderId,
                    userId = userId,
                    source = "package",
                    packageId = pkg.id,
                    bundleId = null,
                    amountPaid = pkg.price,
                    status = "completed",
                    createdAt = now,
                    deliveredAt = now
                )
            )
            dao.insertOrderItems(
                listOf(OrderItemEntity(id = "oi-${UUID.randomUUID().toString().take(8)}", orderId = orderId, stockItemId = stockItem.id))
            )
            dao.insertTransaction(
                TransactionEntity(
                    id = "txn-${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    type = "purchase",
                    amount = -pkg.price,
                    balanceAfter = newBalance,
                    refId = orderId,
                    note = "Purchased ${product?.name ?: "Product"} (${pkg.days} Days)",
                    createdAt = now
                )
            )
            Result.success(stockItem.toDomain())
        }
    }

    suspend fun purchaseBundle(userId: String, bundle: BundleModel, currentBalance: Double): Result<List<Pair<String, StockItemModel>>> {
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.purchaseBundle(userId, bundle, currentBalance, token)
            }.onSuccess {
                refreshPublicCatalog()
                refreshUserData()
            }
        }
        return db.withTransaction {
            val user = dao.getUserById(userId)
                ?: return@withTransaction Result.failure(IllegalStateException("Please log in to purchase."))
            if (user.balance < bundle.price) {
                return@withTransaction Result.failure(IllegalStateException("Insufficient wallet balance! Please add funds."))
            }
            val components = dao.getComponentsForBundle(bundle.id)
            if (components.isEmpty()) {
                return@withTransaction Result.failure(IllegalStateException("This bundle has no component packages."))
            }
            val claimed = mutableListOf<Pair<String, StockItemEntity>>()
            for (comp in components) {
                val pkg = dao.getPackageById(comp.packageId)
                    ?: return@withTransaction Result.failure(IllegalStateException("A component package is inactive."))
                val prod = dao.getProductById(pkg.productId)
                val stock = dao.getFirstAvailableStock(pkg.id)
                    ?: return@withTransaction Result.failure(
                        IllegalStateException("Component \"${prod?.name ?: "item"}\" is currently out of stock.")
                    )
                claimed.add((prod?.name ?: "Product Key") to stock)
            }
            val now = System.currentTimeMillis()
            val newBalance = user.balance - bundle.price
            val orderId = "ord-${UUID.randomUUID().toString().take(8)}"

            dao.updateBalance(userId, newBalance)
            claimed.forEach { (_, stk) -> dao.markStockSold(stk.id, userId, now) }
            dao.insertOrder(
                OrderEntity(
                    id = orderId,
                    userId = userId,
                    source = "bundle",
                    packageId = null,
                    bundleId = bundle.id,
                    amountPaid = bundle.price,
                    status = "completed",
                    createdAt = now,
                    deliveredAt = now
                )
            )
            dao.insertOrderItems(
                claimed.map { (_, stk) ->
                    OrderItemEntity(id = "oi-${UUID.randomUUID().toString().take(8)}", orderId = orderId, stockItemId = stk.id)
                }
            )
            dao.insertTransaction(
                TransactionEntity(
                    id = "txn-${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    type = "purchase",
                    amount = -bundle.price,
                    balanceAfter = newBalance,
                    refId = orderId,
                    note = "Purchased Bundle Pack: ${bundle.name}",
                    createdAt = now
                )
            )
            Result.success(claimed.map { (name, stk) -> name to stk.toDomain() })
        }
    }

    // ── Wallet Topup ──
    suspend fun initiateTopup(userId: String, amount: Double, mfsMethod: String): Result<TopupSessionResult> {
        if (amount < 10.0) return Result.failure(IllegalArgumentException("Minimum recharge amount is ৳10!"))
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.createTopupSession(amount, token)
            }
        }
        // Local preview mode fallback
        return db.withTransaction {
            val user = dao.getUserById(userId)
                ?: return@withTransaction Result.failure(IllegalStateException("User not found"))
            val newBalance = user.balance + amount
            val refId = "${mfsMethod.uppercase()}-${UUID.randomUUID().toString().take(6).uppercase()}"
            val now = System.currentTimeMillis()
            dao.updateBalance(userId, newBalance)
            val txn = TransactionEntity(
                id = "txn-${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                type = "topup",
                amount = amount,
                balanceAfter = newBalance,
                refId = refId,
                note = "Wallet Top-up via $mfsMethod",
                createdAt = now
            )
            dao.insertTransaction(txn)
            Result.success(TopupSessionResult(null, null, txn.toDomain()))
        }
    }

    suspend fun checkTopupSession(sessionId: String): Result<TopupStatusModel> {
        if (!isLiveBackend) return Result.success(TopupStatusModel("completed", null, null))
        return withRefreshedToken { token ->
            remote.checkTopupSession(sessionId, token)
        }
    }

    // ── Stock Requests ──
    suspend fun submitStockRequest(userId: String, productName: String, note: String?): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.submitStockRequest(userId, productName, note, token)
            }.onSuccess { refreshUserData() }
        }
        val now = System.currentTimeMillis()
        dao.insertStockRequest(
            StockRequestEntity(
                id = "req-${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                productName = productName.trim(),
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                stat = "pending",
                createdAt = now,
                updatedAt = now
            )
        )
        return Result.success(Unit)
    }

    // ── Admin Operations ──
    suspend fun saveProduct(
        existingId: String?,
        name: String,
        description: String,
        category: String,
        imageUrl: String,
        isActive: Boolean,
        sortOrder: Int
    ): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token ->
                remote.saveProduct(existingId, name, description, category, imageUrl, isActive, sortOrder, token)
            }.onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        val existing = existingId?.let { dao.getProductById(it) }
        dao.upsertProduct(
            ProductEntity(
                id = existingId ?: "prod-${UUID.randomUUID().toString().take(8)}",
                name = name.trim(),
                description = description.trim(),
                category = category.ifBlank { "NON ROOT" },
                imageUrl = imageUrl.trim(),
                localDrawableKey = existing?.localDrawableKey ?: "img_panel_pro",
                isActive = isActive,
                sortOrder = sortOrder,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleProductActive(id: String, current: Boolean): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.toggleProductActive(id, current, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.setProductActive(id, !current)
        return Result.success(Unit)
    }

    suspend fun deleteProduct(id: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.deleteProduct(id, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.deleteProduct(id)
        return Result.success(Unit)
    }

    suspend fun addCategory(name: String, slug: String, sortOrder: Int): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.addCategory(name, slug, sortOrder, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        val finalSlug = slug.trim().ifBlank {
            name.trim().lowercase().replace(Regex("\\s+"), "-").replace(Regex("[^a-z0-9-]"), "")
        }
        dao.upsertCategory(
            CategoryEntity(
                id = "cat-${UUID.randomUUID().toString().take(8)}",
                name = name.trim(),
                slug = finalSlug,
                sortOrder = sortOrder,
                isActive = true,
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleCategoryActive(id: String, current: Boolean): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.toggleCategoryActive(id, current, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.setCategoryActive(id, !current)
        return Result.success(Unit)
    }

    suspend fun deleteCategory(id: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.deleteCategory(id, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.deleteCategory(id)
        return Result.success(Unit)
    }

    suspend fun savePackage(
        existingId: String?,
        productId: String,
        days: Int,
        price: Double,
        isActive: Boolean
    ): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.savePackage(existingId, productId, days, price, isActive, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.upsertPackage(
            PackageEntity(
                id = existingId ?: "pkg-${UUID.randomUUID().toString().take(8)}",
                productId = productId,
                days = days,
                price = price,
                isActive = isActive
            )
        )
        return Result.success(Unit)
    }

    suspend fun deletePackage(id: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.deletePackage(id, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.deletePackage(id)
        return Result.success(Unit)
    }

    suspend fun addStock(
        packageId: String,
        itemType: String,
        bulkMode: Boolean,
        keyValue: String,
        username: String,
        password: String,
        bulkLines: String
    ): Result<Int> {
        if (isLiveBackend) {
            val objs = if (bulkMode) {
                val lines = bulkLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
                if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Enter stock values"))
                lines.map { line ->
                    JSONObject().apply {
                        put("package_id", packageId)
                        put("item_type", itemType)
                        put("is_sold", false)
                        if (itemType == "key" || itemType == "custom") {
                            put("key_value", line)
                        } else {
                            val parts = line.split(Regex("[:\\s]+"), limit = 2)
                            put("username", parts.getOrElse(0) { "" })
                            put("password", parts.getOrElse(1) { "" })
                        }
                    }
                }
            } else {
                listOf(
                    JSONObject().apply {
                        put("package_id", packageId)
                        put("item_type", itemType)
                        put("is_sold", false)
                        if (itemType == "key" || itemType == "custom") put("key_value", keyValue.trim())
                        else {
                            put("username", username.trim())
                            put("password", password.trim())
                        }
                    }
                )
            }
            return withRefreshedToken { token -> remote.addStockItems(objs, token) }
                .map { objs.size }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }

        return if (bulkMode) {
            val lines = bulkLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Enter stock values"))
            val now = System.currentTimeMillis()
            val items = lines.mapIndexed { idx, line ->
                if (itemType == "credentials") {
                    val parts = line.split(Regex("[:\\s]+"), limit = 2)
                    StockItemEntity(
                        id = "stk-${UUID.randomUUID().toString().take(8)}",
                        packageId = packageId,
                        itemType = itemType,
                        keyValue = null,
                        username = parts.getOrElse(0) { "" },
                        password = parts.getOrElse(1) { "" },
                        isSold = false,
                        soldTo = null,
                        soldAt = null,
                        createdAt = now + idx
                    )
                } else {
                    StockItemEntity(
                        id = "stk-${UUID.randomUUID().toString().take(8)}",
                        packageId = packageId,
                        itemType = itemType,
                        keyValue = line,
                        username = null,
                        password = null,
                        isSold = false,
                        soldTo = null,
                        soldAt = null,
                        createdAt = now + idx
                    )
                }
            }
            dao.insertStockItems(items)
            Result.success(items.size)
        } else {
            dao.insertStockItem(
                StockItemEntity(
                    id = "stk-${UUID.randomUUID().toString().take(8)}",
                    packageId = packageId,
                    itemType = itemType,
                    keyValue = if (itemType == "credentials") null else keyValue.trim(),
                    username = if (itemType == "credentials") username.trim() else null,
                    password = if (itemType == "credentials") password.trim() else null,
                    isSold = false,
                    soldTo = null,
                    soldAt = null,
                    createdAt = System.currentTimeMillis()
                )
            )
            Result.success(1)
        }
    }

    suspend fun deleteUnsoldStock(id: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.deleteStockItem(id, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.deleteUnsoldStock(id)
        return Result.success(Unit)
    }

    suspend fun markStockRequestDone(id: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.markRequestDone(id, token) }
                .onSuccess { refreshAdminData() }
        }
        dao.markStockRequestDone(id, System.currentTimeMillis())
        return Result.success(Unit)
    }

    suspend fun saveAnnouncement(
        existingId: String?,
        title: String,
        message: String,
        type: String,
        isActive: Boolean
    ): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.saveAnnouncement(existingId, title, message, type, isActive, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.upsertAnnouncement(
            AnnouncementEntity(
                id = existingId ?: "ann-${UUID.randomUUID().toString().take(8)}",
                title = title.trim(),
                message = message.trim(),
                type = type,
                isActive = isActive,
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleAnnouncementActive(id: String, current: Boolean): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.toggleAnnouncementActive(id, current, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.setAnnouncementActive(id, !current)
        return Result.success(Unit)
    }

    suspend fun deleteAnnouncement(id: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.deleteAnnouncement(id, token) }
                .onSuccess { refreshAdminData(); refreshPublicCatalog() }
        }
        dao.deleteAnnouncement(id)
        return Result.success(Unit)
    }

    suspend fun saveSiteSettings(siteName: String, logoUrl: String, primaryColor: String): Result<Unit> {
        if (isLiveBackend) {
            return withRefreshedToken { token -> remote.saveSiteSettings(siteName, logoUrl, primaryColor, token) }
                .onSuccess { refreshPublicCatalog() }
        }
        dao.upsertSiteSettings(
            SiteSettingsEntity(
                id = 1,
                siteName = siteName.trim().ifBlank { "Panel Bazaar BD" },
                siteLogoUrl = logoUrl.trim(),
                primaryColor = primaryColor.trim().ifBlank { "#10b981" }
            )
        )
        return Result.success(Unit)
    }
}

fun Long.toFormattedIso(): String {
    val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US)
    return sdf.format(Date(this))
}

fun UserEntity.toDomain() = UserProfile(
    id = id,
    email = email,
    displayName = displayName,
    balance = balance,
    role = role,
    referrerId = referrerId,
    createdAt = createdAt.toFormattedIso()
)

fun CategoryEntity.toDomain() = CategoryModel(id, name, slug, sortOrder, isActive)

fun ProductEntity.toDomain() = ProductModel(
    id = id,
    name = name,
    description = description,
    category = category,
    imageUrl = imageUrl,
    localDrawableKey = localDrawableKey,
    isActive = isActive,
    sortOrder = sortOrder
)

fun PackageEntity.toDomain() = PackageModel(id, productId, days, price, isActive)

fun StockItemEntity.toDomain(productName: String? = null, packageDays: Int? = null) = StockItemModel(
    id = id,
    packageId = packageId,
    itemType = itemType,
    keyValue = keyValue,
    username = username,
    password = password,
    isSold = isSold,
    soldTo = soldTo,
    soldAt = soldAt?.toFormattedIso(),
    productName = productName,
    packageDays = packageDays
)

fun TransactionEntity.toDomain() = TransactionModel(
    id = id,
    userId = userId,
    type = type,
    amount = amount,
    balanceAfter = balanceAfter,
    refId = refId,
    note = note,
    createdAt = createdAt.toFormattedIso()
)

fun StockRequestEntity.toDomain(userEmail: String? = null) = StockRequestModel(
    id = id,
    userId = userId,
    userEmail = userEmail,
    productName = productName,
    note = note,
    stat = stat,
    createdAt = createdAt.toFormattedIso()
)

fun AnnouncementEntity.toDomain() = AnnouncementModel(
    id = id,
    title = title,
    message = message,
    type = type,
    isActive = isActive,
    createdAt = createdAt.toFormattedIso()
)

fun SiteSettingsEntity.toDomain() = SiteSettingsModel(siteName, siteLogoUrl, primaryColor)
