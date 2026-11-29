package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PanelBazaarDatabase
import com.example.data.local.PrefsDataStore
import com.example.data.model.*
import com.example.data.repository.RegisterResult
import com.example.data.repository.StoreRepository
import com.example.data.repository.toDomain
import com.example.data.repository.toFormattedIso
import com.example.ui.localization.AppLang
import com.example.ui.localization.AppStrings
import com.example.ui.localization.StringsBn
import com.example.ui.localization.StringsEn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ToastEvent(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = PanelBazaarDatabase.getInstance(application)
    private val prefs = PrefsDataStore(application)
    private val repo = StoreRepository(db, prefs)

    val isLiveBackend: Boolean = repo.isLiveBackend

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    val isDarkTheme: StateFlow<Boolean> = repo.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val lang: StateFlow<AppLang> = repo.language
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLang.BN)

    val strings: StateFlow<AppStrings> = lang.map {
        if (it == AppLang.BN) StringsBn else StringsEn
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StringsBn)

    val siteSettings: StateFlow<SiteSettingsModel> = if (isLiveBackend) {
        repo.remoteSettings
    } else {
        repo.observeLocalSiteSettings()
            .map { it?.toDomain() ?: SiteSettingsModel() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SiteSettingsModel())
    }

    val currentUser: StateFlow<UserProfile?> = if (isLiveBackend) {
        repo.remoteUser
    } else {
        repo.currentUserId.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(null)
            else repo.observeLocalUser(uid).map { it?.toDomain() }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    val categories: StateFlow<List<CategoryModel>> = if (isLiveBackend) {
        repo.remoteCategories
    } else {
        repo.observeLocalCategories()
            .map { list -> list.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val products: StateFlow<List<ProductModel>> = if (isLiveBackend) {
        repo.remoteProducts
    } else {
        repo.observeLocalProducts()
            .map { list -> list.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val packages: StateFlow<List<PackageModel>> = if (isLiveBackend) {
        repo.remotePackages
    } else {
        repo.observeLocalPackages()
            .map { list -> list.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val stockCounts: StateFlow<Map<String, Int>> = if (isLiveBackend) {
        repo.remoteStockCounts
    } else {
        repo.observeLocalAvailableStock()
            .map { items -> items.groupingBy { it.packageId }.eachCount() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    }

    val announcements: StateFlow<List<AnnouncementModel>> = if (isLiveBackend) {
        repo.remoteAnnouncements
    } else {
        repo.observeLocalAnnouncements()
            .map { list -> list.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val bundles: StateFlow<List<BundleModel>> = if (isLiveBackend) {
        repo.remoteBundles
    } else {
        combine(
            repo.observeLocalBundles(),
            repo.observeLocalBundleComponents(),
            repo.observeLocalAllPackages(),
            repo.observeLocalAllProducts()
        ) { bList, compList, pkgList, prodList ->
            val pkgMap = pkgList.associateBy { it.id }
            val prodMap = prodList.associateBy { it.id }
            bList.map { b ->
                val comps = compList.filter { it.bundleId == b.id }.mapNotNull { c ->
                    val pkg = pkgMap[c.packageId] ?: return@mapNotNull null
                    val prod = prodMap[pkg.productId]
                    BundleComponentModel(
                        id = c.id,
                        bundleId = b.id,
                        packageId = c.packageId,
                        productName = prod?.name ?: "Product",
                        productImageUrl = prod?.imageUrl.orEmpty(),
                        packageDays = pkg.days
                    )
                }
                BundleModel(b.id, b.name, b.description, b.price, b.isActive, comps)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val userOrders: StateFlow<List<OrderModel>> = if (isLiveBackend) {
        repo.remoteOrders
    } else {
        repo.currentUserId.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else combine(
                repo.observeLocalUserOrders(uid),
                repo.observeLocalAllPackages(),
                repo.observeLocalAllProducts(),
                repo.observeLocalBundles()
            ) { orders, pkgs, prods, bnds ->
                val pkgMap = pkgs.associateBy { it.id }
                val prodMap = prods.associateBy { it.id }
                val bndMap = bnds.associateBy { it.id }
                orders.map { o ->
                    val pkg = o.packageId?.let { pkgMap[it] }
                    val prod = pkg?.let { prodMap[it.productId] }
                    val bnd = o.bundleId?.let { bndMap[it] }
                    OrderModel(
                        id = o.id,
                        userId = o.userId,
                        source = o.source,
                        packageId = o.packageId,
                        bundleId = o.bundleId,
                        productName = when {
                            o.source == "bundle" && bnd != null -> bnd.name
                            prod != null -> prod.name
                            else -> "Digital Item"
                        },
                        coverUrl = prod?.imageUrl.orEmpty(),
                        daysLabel = when {
                            o.source == "bundle" && bnd != null -> "Package Bundle"
                            pkg != null -> "${pkg.days} Days Validity"
                            else -> ""
                        },
                        amountPaid = o.amountPaid,
                        status = o.status,
                        createdAt = o.createdAt.toFormattedIso(),
                        deliveredAt = o.deliveredAt?.toFormattedIso()
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val deliveredKeys: StateFlow<List<DeliveredOrderKeysModel>> = if (isLiveBackend) {
        repo.remoteKeys
    } else {
        repo.currentUserId.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else combine(
                repo.observeLocalUserOrders(uid),
                repo.observeLocalAllOrderItems(),
                repo.observeLocalAllStock(),
                repo.observeLocalAllPackages(),
                repo.observeLocalAllProducts(),
                repo.observeLocalBundles()
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val orders = values[0] as List<com.example.data.local.OrderEntity>
                @Suppress("UNCHECKED_CAST")
                val orderItems = values[1] as List<com.example.data.local.OrderItemEntity>
                @Suppress("UNCHECKED_CAST")
                val stocks = values[2] as List<com.example.data.local.StockItemEntity>
                @Suppress("UNCHECKED_CAST")
                val pkgs = values[3] as List<com.example.data.local.PackageEntity>
                @Suppress("UNCHECKED_CAST")
                val prods = values[4] as List<com.example.data.local.ProductEntity>
                @Suppress("UNCHECKED_CAST")
                val bnds = values[5] as List<com.example.data.local.BundleEntity>

                val stockMap = stocks.associateBy { it.id }
                val pkgMap = pkgs.associateBy { it.id }
                val prodMap = prods.associateBy { it.id }
                val bndMap = bnds.associateBy { it.id }

                orders.filter { it.status == "completed" || it.status == "delivered" }.map { o ->
                    val pkg = o.packageId?.let { pkgMap[it] }
                    val prod = pkg?.let { prodMap[it.productId] }
                    val bnd = o.bundleId?.let { bndMap[it] }
                    val pName = prod?.name ?: bnd?.name ?: "Digital License Pack"
                    val label = when {
                        pkg != null -> "$pName — ${pkg.days} Days Validity"
                        bnd != null -> "$pName (Custom Bundle)"
                        else -> pName
                    }
                    val items = orderItems.filter { it.orderId == o.id }
                        .mapNotNull { stockMap[it.stockItemId]?.toDomain() }
                    DeliveredOrderKeysModel(
                        orderId = o.id,
                        createdAt = o.createdAt.toFormattedIso(),
                        amountPaid = o.amountPaid,
                        productName = pName,
                        packLabel = label,
                        packageDays = pkg?.days,
                        items = items
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val transactions: StateFlow<List<TransactionModel>> = if (isLiveBackend) {
        repo.remoteTransactions
    } else {
        repo.currentUserId.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else repo.observeLocalTransactions(uid).map { list -> list.map { it.toDomain() } }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val userStockRequests: StateFlow<List<StockRequestModel>> = if (isLiveBackend) {
        repo.remoteRequests
    } else {
        repo.currentUserId.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else repo.observeLocalUserRequests(uid).map { list -> list.map { it.toDomain() } }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    // ── Admin Flows ──
    val adminProducts: StateFlow<List<ProductModel>> = if (isLiveBackend) {
        repo.adminProducts
    } else {
        repo.observeLocalAllProducts().map { l -> l.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val adminCategories: StateFlow<List<CategoryModel>> = if (isLiveBackend) {
        repo.adminCategories
    } else {
        repo.observeLocalAllCategories().map { l -> l.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val adminPackages: StateFlow<List<PackageModel>> = if (isLiveBackend) {
        repo.adminPackages
    } else {
        repo.observeLocalAllPackages().map { l -> l.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val adminStockItems: StateFlow<List<StockItemModel>> = if (isLiveBackend) {
        repo.adminStockItems
    } else {
        combine(
            repo.observeLocalAllStock(),
            repo.observeLocalAllPackages(),
            repo.observeLocalAllProducts()
        ) { stocks, pkgs, prods ->
            val pkgMap = pkgs.associateBy { it.id }
            val prodMap = prods.associateBy { it.id }
            stocks.map { s ->
                val pkg = pkgMap[s.packageId]
                val prod = pkg?.let { prodMap[it.productId] }
                s.toDomain(productName = prod?.name, packageDays = pkg?.days)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val adminOrders: StateFlow<List<OrderModel>> = if (isLiveBackend) {
        repo.adminOrders
    } else {
        combine(
            repo.observeLocalAllOrders(),
            repo.observeLocalAllUsers()
        ) { orders, users ->
            val userMap = users.associateBy { it.id }
            orders.map { o ->
                OrderModel(
                    id = o.id,
                    userId = o.userId,
                    userEmail = userMap[o.userId]?.email,
                    source = o.source,
                    packageId = o.packageId,
                    bundleId = o.bundleId,
                    productName = o.source,
                    coverUrl = "",
                    daysLabel = "",
                    amountPaid = o.amountPaid,
                    status = o.status,
                    createdAt = o.createdAt.toFormattedIso(),
                    deliveredAt = o.deliveredAt?.toFormattedIso()
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val adminRequests: StateFlow<List<StockRequestModel>> = if (isLiveBackend) {
        repo.adminRequests
    } else {
        combine(
            repo.observeLocalAllRequests(),
            repo.observeLocalAllUsers()
        ) { reqs, users ->
            val userMap = users.associateBy { it.id }
            reqs.map { r -> r.toDomain(userEmail = userMap[r.userId]?.email) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val adminAnnouncements: StateFlow<List<AnnouncementModel>> = if (isLiveBackend) {
        repo.adminAnnouncements
    } else {
        repo.observeLocalAllAnnouncements().map { l -> l.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    init {
        viewModelScope.launch {
            _isLoading.value = true
            repo.initialize().onFailure {
                showToast(it.message ?: "Failed to load catalog", isError = true)
            }
            if (isLiveBackend) {
                val restored = repo.refreshCurrentUser().getOrNull()
                if (restored != null) {
                    repo.refreshUserData(includeProfile = false)
                }
            }
            _isLoading.value = false
        }
    }

    fun showToast(message: String, isError: Boolean = false) {
        _toastEvents.tryEmit(ToastEvent(message, isError))
    }

    fun toggleTheme() {
        viewModelScope.launch { repo.setDarkTheme(!isDarkTheme.value) }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            repo.setLanguage(if (lang.value == AppLang.BN) AppLang.EN else AppLang.BN)
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            repo.refreshPublicCatalog().onFailure { showToast(it.message ?: "Refresh failed", true) }
            if (currentUser.value != null) {
                repo.refreshUserData()
                showToast("Balance & records updated")
            }
        }
    }

    fun refreshBalanceOnly() {
        viewModelScope.launch {
            if (isLiveBackend) {
                repo.refreshCurrentUser()
                    .onSuccess { showToast("Balance updated") }
                    .onFailure { showToast("Failed to refresh balance", true) }
            } else {
                showToast("Balance updated")
            }
        }
    }

    fun refreshAdmin() {
        viewModelScope.launch {
            repo.refreshAdminData().onFailure { showToast(it.message ?: "Failed to load admin data", true) }
        }
    }

    suspend fun signIn(email: String, password: String): Result<UserProfile> {
        return repo.signIn(email, password).onSuccess {
            showToast("Successfully logged in! Welcome back.")
        }
    }

    suspend fun register(
        displayName: String,
        email: String,
        password: String,
        referrerId: String?
    ): Result<RegisterResult> {
        return repo.register(displayName, email, password, referrerId).onSuccess { res ->
            when (res) {
                is RegisterResult.LoggedIn -> showToast("Account registered successfully! Welcome aboard.")
                is RegisterResult.ConfirmationRequired -> showToast("Verification email sent to ${res.email}")
            }
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return repo.sendPasswordReset(email).onSuccess {
            showToast("Password reset link sent to ${email.trim()}")
        }
    }

    suspend fun resendConfirmationEmail(email: String): Result<Unit> {
        return repo.resendConfirmationEmail(email).onSuccess {
            showToast("Verification email resent to ${email.trim()}")
        }
    }

    fun signOut(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.signOut()
            showToast("Logged out successfully")
            onDone()
        }
    }

    suspend fun purchasePackage(packageId: String): Result<StockItemModel> {
        val uid = currentUser.value?.id ?: return Result.failure(IllegalStateException("Please log in"))
        return repo.purchasePackage(uid, packageId).onSuccess {
            showToast("Purchase completed successfully!")
        }.onFailure {
            showToast(it.message ?: "Purchase failed", true)
        }
    }

    suspend fun purchaseBundle(bundle: BundleModel): Result<List<Pair<String, StockItemModel>>> {
        val user = currentUser.value ?: return Result.failure(IllegalStateException("Please log in"))
        return repo.purchaseBundle(user.id, bundle, user.balance).onSuccess {
            showToast("Bundle purchased successfully!")
        }.onFailure {
            showToast(it.message ?: "Bundle purchase failed", true)
        }
    }

    suspend fun initiateTopup(amount: Double, mfsMethod: String): Result<TopupSessionResult> {
        val uid = currentUser.value?.id ?: return Result.failure(IllegalStateException("Please log in"))
        return repo.initiateTopup(uid, amount, mfsMethod).onSuccess {
            if (it.instantTransaction != null) {
                showToast("৳${amount.toInt()} added to your wallet!")
            } else {
                showToast("Redirecting to payment...")
            }
        }.onFailure {
            showToast(it.message ?: "Payment session failed", true)
        }
    }

    suspend fun pollTopupSession(sessionId: String): TopupStatusModel {
        repeat(10) {
            val res = repo.checkTopupSession(sessionId).getOrNull()
            if (res != null && res.status == "completed") {
                repo.refreshUserData()
                showToast("Current balance topped up successfully!")
                return res
            } else if (res != null && res.status == "failed") {
                return res
            }
            delay(2000)
        }
        repo.refreshUserData()
        return TopupStatusModel("pending", null, null)
    }

    suspend fun submitStockRequest(productName: String, note: String?): Result<Unit> {
        val uid = currentUser.value?.id ?: return Result.failure(IllegalStateException("Please log in"))
        return repo.submitStockRequest(uid, productName, note).onSuccess {
            showToast("Your stock request has been submitted!")
        }.onFailure {
            showToast(it.message ?: "Failed to submit request", true)
        }
    }

    suspend fun updateDisplayName(name: String): Result<Unit> {
        val uid = currentUser.value?.id ?: return Result.failure(IllegalStateException("Not logged in"))
        return repo.updateDisplayName(uid, name).onSuccess {
            showToast("Profile name updated successfully!")
        }.onFailure {
            showToast(it.message ?: "Failed to update name", true)
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> {
        val uid = currentUser.value?.id ?: return Result.failure(IllegalStateException("Not logged in"))
        return repo.updatePassword(uid, newPassword).onSuccess {
            showToast("Password updated successfully!")
        }.onFailure {
            showToast(it.message ?: "Failed to update password", true)
        }
    }

    // ── Admin Actions ──
    fun saveProduct(existingId: String?, name: String, desc: String, cat: String, img: String, active: Boolean, sort: Int) {
        viewModelScope.launch {
            repo.saveProduct(existingId, name, desc, cat, img, active, sort)
                .onSuccess { showToast(if (existingId != null) "Product updated!" else "Product added!") }
                .onFailure { showToast(it.message ?: "Save failed", true) }
        }
    }

    fun toggleProductActive(id: String, cur: Boolean) {
        viewModelScope.launch {
            repo.toggleProductActive(id, cur)
                .onSuccess { showToast("Product ${if (!cur) "shown" else "hidden"}") }
                .onFailure { showToast(it.message ?: "Update failed", true) }
        }
    }

    fun deleteProduct(id: String) {
        viewModelScope.launch {
            repo.deleteProduct(id)
                .onSuccess { showToast("Deleted") }
                .onFailure { showToast(it.message ?: "Delete failed", true) }
        }
    }

    fun addCategory(name: String, slug: String, sort: Int) {
        viewModelScope.launch {
            repo.addCategory(name, slug, sort)
                .onSuccess { showToast("Category added!") }
                .onFailure { showToast(it.message ?: "Add failed", true) }
        }
    }

    fun toggleCategoryActive(id: String, cur: Boolean) {
        viewModelScope.launch {
            repo.toggleCategoryActive(id, cur)
                .onSuccess { showToast("Category ${if (!cur) "enabled" else "disabled"}") }
                .onFailure { showToast(it.message ?: "Update failed", true) }
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            repo.deleteCategory(id)
                .onSuccess { showToast("Deleted") }
                .onFailure { showToast(it.message ?: "Delete failed", true) }
        }
    }

    fun savePackage(existingId: String?, productId: String, days: Int, price: Double, active: Boolean) {
        viewModelScope.launch {
            repo.savePackage(existingId, productId, days, price, active)
                .onSuccess { showToast(if (existingId != null) "Package updated!" else "Package added!") }
                .onFailure { showToast(it.message ?: "Save failed", true) }
        }
    }

    fun deletePackage(id: String) {
        viewModelScope.launch {
            repo.deletePackage(id)
                .onSuccess { showToast("Deleted") }
                .onFailure { showToast(it.message ?: "Delete failed", true) }
        }
    }

    fun addStock(pkgId: String, type: String, bulk: Boolean, keyVal: String, user: String, pass: String, bulkLines: String) {
        viewModelScope.launch {
            repo.addStock(pkgId, type, bulk, keyVal, user, pass, bulkLines)
                .onSuccess { count -> showToast("$count stock item(s) added!") }
                .onFailure { showToast(it.message ?: "Add stock failed", true) }
        }
    }

    fun deleteStock(id: String) {
        viewModelScope.launch {
            repo.deleteUnsoldStock(id)
                .onSuccess { showToast("Deleted") }
                .onFailure { showToast(it.message ?: "Delete failed", true) }
        }
    }

    fun markRequestDone(id: String) {
        viewModelScope.launch {
            repo.markStockRequestDone(id)
                .onSuccess { showToast("Marked done") }
                .onFailure { showToast(it.message ?: "Update failed", true) }
        }
    }

    fun saveAnnouncement(existingId: String?, title: String, message: String, type: String, active: Boolean) {
        viewModelScope.launch {
            repo.saveAnnouncement(existingId, title, message, type, active)
                .onSuccess { showToast(if (existingId != null) "Announcement updated!" else "Announcement added!") }
                .onFailure { showToast(it.message ?: "Save failed", true) }
        }
    }

    fun toggleAnnouncementActive(id: String, cur: Boolean) {
        viewModelScope.launch {
            repo.toggleAnnouncementActive(id, cur)
                .onSuccess { showToast("Announcement ${if (!cur) "activated" else "deactivated"}") }
                .onFailure { showToast(it.message ?: "Update failed", true) }
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            repo.deleteAnnouncement(id)
                .onSuccess { showToast("Deleted") }
                .onFailure { showToast(it.message ?: "Delete failed", true) }
        }
    }

    fun saveBranding(siteName: String, logoUrl: String, primaryColor: String) {
        viewModelScope.launch {
            repo.saveSiteSettings(siteName, logoUrl, primaryColor)
                .onSuccess { showToast("Branding saved!") }
                .onFailure { showToast(it.message ?: "Save failed", true) }
        }
    }
}
