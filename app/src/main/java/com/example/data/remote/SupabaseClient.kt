package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.*
import com.example.security.SafeUrlHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String
)

sealed class SignUpOutcome {
    data class SignedIn(val session: AuthSession) : SignUpOutcome()
    data class ConfirmationRequired(val email: String, val message: String) : SignUpOutcome()
}

class SupabaseHttpException(
    val statusCode: Int,
    val errorCode: String? = null,
    override val message: String
) : IllegalStateException(message)

class SupabaseClient {
    val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            anonKey.isNotBlank() &&
            anonKey != "MY_SUPABASE_ANON_KEY"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private suspend fun executeRaw(
        method: String,
        url: String,
        bodyJson: String? = null,
        bearerToken: String? = null,
        prefer: String? = null
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .addHeader("apikey", anonKey)
            .addHeader("Authorization", "Bearer ${bearerToken ?: anonKey}")
            .addHeader("Content-Type", "application/json")
        if (prefer != null) {
            builder.addHeader("Prefer", prefer)
        }
        val reqBody = bodyJson?.toRequestBody(jsonMedia)
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMedia))
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
            "DELETE" -> if (reqBody != null) builder.delete(reqBody) else builder.delete()
        }
        try {
            client.newCall(builder.build()).execute().use { resp ->
                val respText = resp.body?.string().orEmpty()
                resp.code to respText
            }
        } catch (e: SocketTimeoutException) {
            -1 to JSONObject().apply {
                put("error_code", "network_timeout")
                put("msg", "Connection timed out. Please check your internet and try again.")
            }.toString()
        } catch (e: UnknownHostException) {
            -1 to JSONObject().apply {
                put("error_code", "network_offline")
                put("msg", "Unable to reach server. Please check your internet connection.")
            }.toString()
        } catch (e: IOException) {
            -1 to JSONObject().apply {
                put("error_code", "network_error")
                put("msg", e.message?.takeIf { it.isNotBlank() } ?: "Network connection error. Please try again.")
            }.toString()
        } catch (e: Exception) {
            -1 to JSONObject().apply {
                put("error_code", "client_error")
                put("msg", e.message ?: "Unexpected request error.")
            }.toString()
        }
    }

    private fun extractErrorCode(raw: String): String? {
        return runCatching {
            val obj = JSONObject(raw)
            obj.optString("error_code").takeIf { it.isNotBlank() }
                ?: obj.optString("code").takeIf { it.isNotBlank() }
                ?: obj.optString("error").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun extractError(code: Int, raw: String): String {
        if (code == -1) {
            return runCatching { JSONObject(raw).optString("msg") }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "Network error. Please check your internet connection."
        }
        val errCode = extractErrorCode(raw)?.lowercase().orEmpty()
        val rawMsg = runCatching {
            val obj = JSONObject(raw)
            obj.optString("msg").takeIf { it.isNotBlank() }
                ?: obj.optString("error_description").takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optString("error").takeIf { it.isNotBlank() }
        }.getOrNull().orEmpty()

        return when {
            errCode == "invalid_credentials" ||
                errCode == "invalid_grant" ||
                rawMsg.contains("Invalid login credentials", ignoreCase = true) ->
                "Invalid email or password. Please check your credentials and try again."
            errCode == "email_not_confirmed" ||
                rawMsg.contains("Email not confirmed", ignoreCase = true) ->
                "Email not confirmed yet. Please check your inbox or resend the verification email."
            errCode == "user_already_exists" ||
                rawMsg.contains("already registered", ignoreCase = true) ->
                "An account with this email already exists. Please sign in instead."
            errCode == "weak_password" ->
                rawMsg.ifBlank { "Password is too weak. Use at least 6 characters." }
            errCode == "over_email_send_rate_limit" || code == 429 ->
                "Too many attempts right now. Please wait a minute and try again."
            rawMsg.contains("Invalid API key", ignoreCase = true) ->
                "Backend configuration error: invalid Supabase API key."
            rawMsg.isNotBlank() -> rawMsg
            else -> "Request failed ($code)"
        }
    }

    private fun failureFor(code: Int, raw: String): SupabaseHttpException {
        return SupabaseHttpException(
            statusCode = code,
            errorCode = extractErrorCode(raw),
            message = extractError(code, raw)
        )
    }

    // ── Auth ──
    suspend fun signIn(email: String, password: String): Result<AuthSession> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Backend API key is not configured."))
        }
        val cleanEmail = email.trim()
        val payload = JSONObject().apply {
            put("email", cleanEmail)
            put("password", password)
        }.toString()
        val (code, body) = executeRaw("POST", "$baseUrl/auth/v1/token?grant_type=password", payload)
        if (code !in 200..299) return Result.failure(failureFor(code, body))
        return parseAuthSession(body)
    }

    suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
        referrerId: String?
    ): Result<SignUpOutcome> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Backend API key is not configured."))
        }
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        val cleanRef = referrerId?.trim()?.takeIf { it.isNotBlank() }
        val meta = JSONObject().apply {
            put("display_name", cleanName)
            if (cleanRef != null) put("referrer_id", cleanRef)
        }
        val payload = JSONObject().apply {
            put("email", cleanEmail)
            put("password", password)
            put("data", meta)
        }.toString()
        val (code, body) = executeRaw("POST", "$baseUrl/auth/v1/signup", payload)
        if (code !in 200..299) return Result.failure(failureFor(code, body))

        val parsed = parseAuthSession(body)
        if (parsed.isSuccess) {
            val s = parsed.getOrThrow()
            ensureProfileRecord(s.userId, cleanEmail, cleanName, cleanRef, s.accessToken)
            return Result.success(SignUpOutcome.SignedIn(s))
        }

        // Supabase returns user object without access_token when email confirmation is enabled
        val createdUserId = runCatching {
            val obj = JSONObject(body)
            obj.optString("id").takeIf { it.isNotBlank() }
                ?: obj.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }
        }.getOrNull()

        return if (createdUserId != null) {
            Result.success(
                SignUpOutcome.ConfirmationRequired(
                    email = cleanEmail,
                    message = "Account created! Please check your email inbox to confirm your address before signing in."
                )
            )
        } else {
            Result.failure(parsed.exceptionOrNull() ?: IllegalStateException("Registration failed."))
        }
    }

    suspend fun ensureProfileRecord(
        userId: String,
        email: String,
        displayName: String?,
        referrerId: String?,
        accessToken: String
    ) {
        val profile = JSONObject().apply {
            put("id", userId)
            put("email", email.trim())
            if (!displayName.isNullOrBlank()) put("display_name", displayName.trim())
            if (!referrerId.isNullOrBlank()) put("referrer_id", referrerId.trim())
        }
        val (code, _) = executeRaw(
            "POST",
            "$baseUrl/rest/v1/users",
            JSONArray().put(profile).toString(),
            bearerToken = accessToken,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
        if (code !in 200..299 && !displayName.isNullOrBlank()) {
            val patchObj = JSONObject().apply { put("display_name", displayName.trim()) }
            executeRaw(
                "PATCH",
                "$baseUrl/rest/v1/users?id=eq.${urlEncode(userId)}",
                patchObj.toString(),
                bearerToken = accessToken
            )
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Password reset requires a live Supabase backend."))
        }
        val payload = JSONObject().apply { put("email", email.trim()) }.toString()
        val (code, body) = executeRaw("POST", "$baseUrl/auth/v1/recover", payload)
        return if (code in 200..299) Result.success(Unit)
        else Result.failure(failureFor(code, body))
    }

    suspend fun resendConfirmationEmail(email: String): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Email verification requires a live Supabase backend."))
        }
        val payload = JSONObject().apply {
            put("type", "signup")
            put("email", email.trim())
        }.toString()
        val (code, body) = executeRaw("POST", "$baseUrl/auth/v1/resend", payload)
        return if (code in 200..299) Result.success(Unit)
        else Result.failure(failureFor(code, body))
    }

    suspend fun refreshSession(refreshToken: String): Result<AuthSession> {
        val payload = JSONObject().apply {
            put("refresh_token", refreshToken)
        }.toString()
        val (code, body) = executeRaw("POST", "$baseUrl/auth/v1/token?grant_type=refresh_token", payload)
        if (code !in 200..299) return Result.failure(failureFor(code, body))
        return parseAuthSession(body)
    }

    suspend fun updatePassword(accessToken: String, newPassword: String): Result<Unit> {
        val payload = JSONObject().apply { put("password", newPassword) }.toString()
        val (code, body) = executeRaw("PUT", "$baseUrl/auth/v1/user", payload, bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit)
        else Result.failure(failureFor(code, body))
    }

    suspend fun signOut(accessToken: String) {
        runCatching {
            executeRaw("POST", "$baseUrl/auth/v1/logout", "{}", bearerToken = accessToken)
        }
    }

    private fun parseAuthSession(raw: String): Result<AuthSession> {
        return try {
            val obj = JSONObject(raw)
            val access = obj.optString("access_token")
            val refresh = obj.optString("refresh_token")
            val userObj = obj.optJSONObject("user")
            val uid = userObj?.optString("id").orEmpty()
            val email = userObj?.optString("email").orEmpty()
            if (access.isBlank() || uid.isBlank()) {
                Result.failure(IllegalStateException("Account created. Please confirm your email or sign in."))
            } else {
                Result.success(AuthSession(access, refresh, uid, email))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Site Settings ──
    suspend fun fetchSiteSettings(): SiteSettingsModel? {
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/site_settings?select=*")
        if (code !in 200..299) return null
        return try {
            val arr = JSONArray(body)
            if (arr.length() == 0) return null
            val first = arr.getJSONObject(0)
            if (first.has("key") && first.has("value")) {
                var name = "Panel Bazaar BD"
                var logo = ""
                var color = "#10b981"
                for (i in 0 until arr.length()) {
                    val row = arr.getJSONObject(i)
                    when (row.optString("key")) {
                        "site_name" -> name = row.optString("value", name)
                        "site_logo_url" -> logo = SafeUrlHelper.normalizeImageUrl(row.optString("value", logo), baseUrl)
                        "primary_color" -> color = row.optString("value", color)
                    }
                }
                SiteSettingsModel(name, logo, color)
            } else {
                SiteSettingsModel(
                    siteName = first.optString("site_name").ifBlank { "Panel Bazaar BD" },
                    siteLogoUrl = SafeUrlHelper.normalizeImageUrl(first.optString("site_logo_url"), baseUrl),
                    primaryColor = first.optString("primary_color").ifBlank { "#10b981" }
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    // ── Profile & Balance ──
    suspend fun fetchUserProfile(userId: String, accessToken: String): Result<UserProfile> {
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/users?id=eq.${urlEncode(userId)}&select=*",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            if (arr.length() == 0) return Result.failure(IllegalStateException("User profile not found"))
            val obj = arr.getJSONObject(0)
            Result.success(
                UserProfile(
                    id = obj.optString("id"),
                    email = obj.optString("email"),
                    displayName = obj.optString("display_name").takeIf { it.isNotBlank() && it != "null" },
                    balance = obj.optDouble("balance", 0.0),
                    role = obj.optString("role", "user"),
                    referrerId = obj.optString("referrer_id").takeIf { it.isNotBlank() && it != "null" },
                    createdAt = obj.optString("created_at")
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(userId: String, name: String, accessToken: String): Result<Unit> {
        val payload = JSONObject().apply { put("display_name", name.trim()) }.toString()
        val (code, body) = executeRaw(
            "PATCH",
            "$baseUrl/rest/v1/users?id=eq.${urlEncode(userId)}",
            payload,
            bearerToken = accessToken
        )
        return if (code in 200..299) Result.success(Unit)
        else Result.failure(IllegalStateException(extractError(code, body)))
    }

    // ── Storefront Catalog ──
    suspend fun fetchCategories(activeOnly: Boolean = true): Result<List<CategoryModel>> {
        val filter = if (activeOnly) "is_active=eq.true&" else ""
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/categories?${filter}select=*&order=sort_order.asc")
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CategoryModel(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    slug = o.optString("slug"),
                    sortOrder = o.optInt("sort_order", 0),
                    isActive = o.optBoolean("is_active", true)
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchProducts(activeOnly: Boolean = true): Result<List<ProductModel>> {
        val filter = if (activeOnly) "is_active=eq.true&" else ""
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/products?${filter}select=*&order=sort_order.asc")
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val cat = o.optString("category")
                val name = o.optString("name")
                val rawImg = o.optString("image_url")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: o.optString("thumbnail_url").takeIf { it.isNotBlank() && it != "null" }
                    ?: o.optString("image").takeIf { it.isNotBlank() && it != "null" }
                    ?: o.optString("img_url").takeIf { it.isNotBlank() && it != "null" }
                ProductModel(
                    id = o.optString("id"),
                    name = name,
                    description = o.optString("description").let { if (it == "null") "" else it },
                    category = cat,
                    imageUrl = SafeUrlHelper.normalizeImageUrl(rawImg, baseUrl),
                    localDrawableKey = inferCategoryFallbackKey(cat, name),
                    isActive = o.optBoolean("is_active", true),
                    sortOrder = o.optInt("sort_order", 0)
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun inferCategoryFallbackKey(category: String, name: String): String {
        val hay = "$category $name".lowercase()
        return when {
            hay.contains("stream") || hay.contains("netflix") || hay.contains("spotify") || hay.contains("youtube") || hay.contains("prime") -> "img_streaming_vip"
            hay.contains("vpn") || hay.contains("security") || hay.contains("shield") || hay.contains("antivirus") -> "img_security_shield"
            hay.contains("pc") || hay.contains("game") || hay.contains("steam") || hay.contains("emulator") -> "img_gaming_key"
            else -> "img_panel_pro"
        }
    }

    suspend fun fetchPackages(activeOnly: Boolean = true): Result<List<PackageModel>> {
        val filter = if (activeOnly) "is_active=eq.true&" else ""
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/packages?${filter}select=*")
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PackageModel(
                    id = o.optString("id"),
                    productId = o.optString("product_id"),
                    days = o.optInt("days", 30),
                    price = o.optDouble("price", 0.0),
                    isActive = o.optBoolean("is_active", true)
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAvailableStockCounts(): Result<Map<String, Int>> {
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/stock_items?select=package_id&is_sold=eq.false")
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val map = mutableMapOf<String, Int>()
            for (i in 0 until arr.length()) {
                val pkgId = arr.getJSONObject(i).optString("package_id")
                if (pkgId.isNotBlank()) map[pkgId] = (map[pkgId] ?: 0) + 1
            }
            Result.success(map)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAnnouncements(activeOnly: Boolean = true): Result<List<AnnouncementModel>> {
        val filter = if (activeOnly) "is_active=eq.true&" else ""
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/announcements?${filter}select=*&order=created_at.desc")
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AnnouncementModel(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    message = o.optString("message"),
                    type = o.optString("type", "info"),
                    isActive = o.optBoolean("is_active", true),
                    createdAt = o.optString("created_at")
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchBundles(): Result<List<BundleModel>> {
        val select = urlEncode("*,bundle_components(id,package_id,packages:package_id(id,days,price,products:product_id(id,name,image_url)))")
        val (code, body) = executeRaw("GET", "$baseUrl/rest/v1/custom_bundles?select=$select&is_active=eq.true")
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val compsArr = o.optJSONArray("bundle_components") ?: JSONArray()
                val comps = (0 until compsArr.length()).mapNotNull { j ->
                    val c = compsArr.getJSONObject(j)
                    val pkg = c.optJSONObject("packages") ?: return@mapNotNull null
                    val prod = pkg.optJSONObject("products")
                    BundleComponentModel(
                        id = c.optString("id"),
                        bundleId = o.optString("id"),
                        packageId = c.optString("package_id"),
                        productName = prod?.optString("name") ?: "Product",
                        productImageUrl = SafeUrlHelper.normalizeImageUrl(prod?.optString("image_url"), baseUrl),
                        packageDays = pkg.optInt("days", 30)
                    )
                }
                BundleModel(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    description = o.optString("description").let { if (it == "null") "" else it },
                    price = o.optDouble("price", 0.0),
                    isActive = o.optBoolean("is_active", true),
                    components = comps
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Purchases ──
    suspend fun purchasePackage(packageId: String, accessToken: String): Result<StockItemModel> {
        val payload = JSONObject().apply { put("package_id_param", packageId) }.toString()
        val (code, body) = executeRaw(
            "POST",
            "$baseUrl/rest/v1/rpc/purchase_package",
            payload,
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val o = JSONObject(body)
            Result.success(parseStockItem(o))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun purchaseBundle(
        userId: String,
        bundle: BundleModel,
        currentBalance: Double,
        accessToken: String
    ): Result<List<Pair<String, StockItemModel>>> {
        if (bundle.components.isEmpty()) {
            return Result.failure(IllegalStateException("This bundle has no component items attached!"))
        }

        // Prefer server-side atomic RPC when available on the Supabase backend
        val rpcPayload = JSONObject().apply { put("bundle_id_param", bundle.id) }.toString()
        val (rpcCode, rpcBody) = executeRaw(
            "POST",
            "$baseUrl/rest/v1/rpc/purchase_bundle",
            rpcPayload,
            bearerToken = accessToken
        )
        if (rpcCode in 200..299) {
            return runCatching {
                val arr = JSONArray(rpcBody)
                (0 until arr.length()).map { idx ->
                    val obj = arr.getJSONObject(idx)
                    val pName = obj.optString("product_name").ifBlank {
                        bundle.components.getOrNull(idx)?.productName ?: "Bundle Item"
                    }
                    pName to parseStockItem(obj)
                }
            }
        }
        val rpcNotFound = rpcCode == 404 || rpcBody.contains("PGRST202", ignoreCase = true)
        if (!rpcNotFound) {
            return Result.failure(IllegalStateException(extractError(rpcCode, rpcBody)))
        }

        // Re-fetch authoritative balance & bundle price from server before executing fallback
        val serverProfile = fetchUserProfile(userId, accessToken).getOrElse {
            return Result.failure(it)
        }
        val serverBalance = serverProfile.balance
        val (bCode, bBody) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/custom_bundles?id=eq.${urlEncode(bundle.id)}&is_active=eq.true&select=price",
            bearerToken = accessToken
        )
        val serverPrice = if (bCode in 200..299) {
            runCatching { JSONArray(bBody).getJSONObject(0).optDouble("price", bundle.price) }
                .getOrDefault(bundle.price)
        } else {
            return Result.failure(IllegalStateException(extractError(bCode, bBody)))
        }

        if (serverBalance < serverPrice) {
            return Result.failure(IllegalStateException("Insufficient wallet balance! Please add funds."))
        }
        val claimed = mutableListOf<Pair<String, StockItemModel>>()
        for (comp in bundle.components) {
            val (cCode, cBody) = executeRaw(
                "GET",
                "$baseUrl/rest/v1/stock_items?select=*&package_id=eq.${urlEncode(comp.packageId)}&is_sold=eq.false&limit=1",
                bearerToken = accessToken
            )
            if (cCode !in 200..299) return Result.failure(IllegalStateException(extractError(cCode, cBody)))
            val arr = JSONArray(cBody)
            if (arr.length() == 0) {
                return Result.failure(IllegalStateException("Component \"${comp.productName}\" is currently out of stock!"))
            }
            claimed.add(comp.productName to parseStockItem(arr.getJSONObject(0)))
        }

        val newBalance = serverBalance - serverPrice
        val (dCode, dBody) = executeRaw(
            "PATCH",
            "$baseUrl/rest/v1/users?id=eq.${urlEncode(userId)}",
            JSONObject().apply { put("balance", newBalance) }.toString(),
            bearerToken = accessToken
        )
        if (dCode !in 200..299) return Result.failure(IllegalStateException(extractError(dCode, dBody)))

        val nowIso = java.time.Instant.now().toString()
        for ((_, stk) in claimed) {
            val (sCode, sBody) = executeRaw(
                "PATCH",
                "$baseUrl/rest/v1/stock_items?id=eq.${urlEncode(stk.id)}",
                JSONObject().apply {
                    put("is_sold", true)
                    put("sold_to", userId)
                    put("sold_at", nowIso)
                }.toString(),
                bearerToken = accessToken
            )
            if (sCode !in 200..299) {
                executeRaw(
                    "PATCH",
                    "$baseUrl/rest/v1/users?id=eq.${urlEncode(userId)}",
                    JSONObject().apply { put("balance", serverBalance) }.toString(),
                    bearerToken = accessToken
                )
                return Result.failure(IllegalStateException(extractError(sCode, sBody)))
            }
        }

        val orderPayload = JSONArray().put(
            JSONObject().apply {
                put("user_id", userId)
                put("source", "bundle")
                put("bundle_id", bundle.id)
                put("amount_paid", serverPrice)
                put("stat", "completed")
                put("delivered_at", nowIso)
            }
        ).toString()
        val (oCode, oBody) = executeRaw(
            "POST",
            "$baseUrl/rest/v1/orders",
            orderPayload,
            bearerToken = accessToken,
            prefer = "return=representation"
        )
        if (oCode in 200..299) {
            val orderId = runCatching { JSONArray(oBody).getJSONObject(0).optString("id") }.getOrNull()
            if (!orderId.isNullOrBlank()) {
                val oiArr = JSONArray()
                claimed.forEach { (_, stk) ->
                    oiArr.put(JSONObject().apply {
                        put("order_id", orderId)
                        put("stock_item_id", stk.id)
                    })
                }
                executeRaw("POST", "$baseUrl/rest/v1/order_items", oiArr.toString(), bearerToken = accessToken)
            }
        }

        val txnArr = JSONArray().put(
            JSONObject().apply {
                put("user_id", userId)
                put("type", "purchase")
                put("amount", -serverPrice)
                put("balance_after", newBalance)
                put("note", "Purchased Bundle Pack: ${bundle.name}")
            }
        )
        executeRaw("POST", "$baseUrl/rest/v1/transactions", txnArr.toString(), bearerToken = accessToken)

        return Result.success(claimed)
    }

    // ── Topup Edge Function & Polling ──
    suspend fun createTopupSession(amount: Double, accessToken: String): Result<TopupSessionResult> {
        if (!amount.isFinite() || amount < 10.0 || amount > 100_000.0) {
            return Result.failure(IllegalArgumentException("Enter a valid amount between ৳10 and ৳100,000."))
        }
        val payload = JSONObject().apply { put("amount", amount) }.toString()
        val (code, body) = executeRaw(
            "POST",
            "$baseUrl/functions/v1/create-topup-session",
            payload,
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val o = JSONObject(body)
            val checkoutUrl = o.optString("checkout_url").takeIf { it.isNotBlank() && it != "null" }
                ?: return Result.failure(IllegalStateException("Checkout URL not received!"))
            val parsedUri = android.net.Uri.parse(checkoutUrl)
            if (!parsedUri.scheme.equals("https", ignoreCase = true) || parsedUri.host.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Rejected unsafe checkout URL from server."))
            }
            val sessionId = o.optString("session_id").takeIf { it.isNotBlank() && it != "null" }
                ?: parsedUri.getQueryParameter("session_id")
            Result.success(TopupSessionResult(checkoutUrl = checkoutUrl, sessionId = sessionId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkTopupSession(sessionId: String, accessToken: String): Result<TopupStatusModel> {
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/topup_sessions?id=eq.${urlEncode(sessionId)}&select=*",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            if (arr.length() == 0) return Result.success(TopupStatusModel("pending", null, null))
            val o = arr.getJSONObject(0)
            Result.success(
                TopupStatusModel(
                    status = o.optString("status", "pending"),
                    txnId = o.optString("txn_id").takeIf { it.isNotBlank() && it != "null" },
                    amount = if (o.has("amount") && !o.isNull("amount")) o.optDouble("amount") else null
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Orders, Keys, Transactions, Stock Requests ──
    suspend fun fetchUserOrders(userId: String, accessToken: String): Result<List<OrderModel>> {
        val select = urlEncode("id,user_id,source,package_id,bundle_id,amount_paid,status:stat,created_at,delivered_at,packages:package_id(days,price,product_id,products:product_id(name,image_url)),custom_bundles:bundle_id(name)")
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/orders?select=$select&user_id=eq.${urlEncode(userId)}&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val source = o.optString("source", "package")
                val pkg = o.optJSONObject("packages")
                val bnd = o.optJSONObject("custom_bundles")
                val prod = pkg?.optJSONObject("products")
                val productName = when {
                    source == "bundle" && bnd != null -> bnd.optString("name", "Custom Bundle")
                    prod != null -> prod.optString("name", "Product")
                    else -> "Digital Item"
                }
                val coverUrl = SafeUrlHelper.normalizeImageUrl(prod?.optString("image_url"), baseUrl)
                val daysLabel = when {
                    source == "bundle" && bnd != null -> "Package Bundle"
                    pkg != null -> "${pkg.optInt("days", 30)} Days Validity"
                    else -> ""
                }
                OrderModel(
                    id = o.optString("id"),
                    userId = o.optString("user_id"),
                    source = source,
                    packageId = o.optString("package_id").takeIf { it.isNotBlank() && it != "null" },
                    bundleId = o.optString("bundle_id").takeIf { it.isNotBlank() && it != "null" },
                    productName = productName,
                    coverUrl = coverUrl,
                    daysLabel = daysLabel,
                    amountPaid = o.optDouble("amount_paid", 0.0),
                    status = o.optString("status", "pending"),
                    createdAt = o.optString("created_at"),
                    deliveredAt = o.optString("delivered_at").takeIf { it.isNotBlank() && it != "null" }
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchDeliveredKeys(userId: String, accessToken: String): Result<List<DeliveredOrderKeysModel>> {
        val select = urlEncode("id,created_at,amount_paid,stat,packages:package_id(days,products:product_id(name)),custom_bundles:bundle_id(name),order_items(stock_items:stock_item_id(id,item_type,key_value,username,password))")
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/orders?select=$select&user_id=eq.${urlEncode(userId)}&stat=in.(delivered,completed)&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val pkg = o.optJSONObject("packages")
                val prod = pkg?.optJSONObject("products")
                val bnd = o.optJSONObject("custom_bundles")
                val productName: String
                val packLabel: String
                val pkgDays: Int?
                if (pkg != null) {
                    productName = prod?.optString("name") ?: "Product"
                    pkgDays = pkg.optInt("days", 30)
                    packLabel = "$productName — $pkgDays Days Validity"
                } else if (bnd != null) {
                    productName = bnd.optString("name", "Custom Bundle")
                    pkgDays = null
                    packLabel = "$productName (Custom Bundle)"
                } else {
                    productName = "Digital License Pack"
                    pkgDays = null
                    packLabel = "Digital License Pack"
                }
                val oiArr = o.optJSONArray("order_items") ?: JSONArray()
                val stockList = (0 until oiArr.length()).mapNotNull { j ->
                    val stk = oiArr.getJSONObject(j).optJSONObject("stock_items") ?: return@mapNotNull null
                    parseStockItem(stk)
                }
                DeliveredOrderKeysModel(
                    orderId = o.optString("id"),
                    createdAt = o.optString("created_at"),
                    amountPaid = o.optDouble("amount_paid", 0.0),
                    productName = productName,
                    packLabel = packLabel,
                    packageDays = pkgDays,
                    items = stockList
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchTransactions(userId: String, accessToken: String): Result<List<TransactionModel>> {
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/transactions?user_id=eq.${urlEncode(userId)}&select=*&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TransactionModel(
                    id = o.optString("id"),
                    userId = o.optString("user_id"),
                    type = o.optString("type"),
                    amount = o.optDouble("amount", 0.0),
                    balanceAfter = o.optDouble("balance_after", 0.0),
                    refId = o.optString("ref_id").takeIf { it.isNotBlank() && it != "null" },
                    note = o.optString("note").takeIf { it.isNotBlank() && it != "null" },
                    createdAt = o.optString("created_at")
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchUserStockRequests(userId: String, accessToken: String): Result<List<StockRequestModel>> {
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/stock_requests?user_id=eq.${urlEncode(userId)}&select=*&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StockRequestModel(
                    id = o.optString("id"),
                    userId = o.optString("user_id"),
                    productName = o.optString("product_name"),
                    note = o.optString("note").takeIf { it.isNotBlank() && it != "null" },
                    stat = o.optString("stat", "pending"),
                    createdAt = o.optString("created_at")
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitStockRequest(userId: String, productName: String, note: String?, accessToken: String): Result<Unit> {
        val payload = JSONArray().put(
            JSONObject().apply {
                put("user_id", userId)
                put("product_name", productName.trim())
                if (!note.isNullOrBlank()) put("note", note.trim())
                put("stat", "pending")
            }
        ).toString()
        val (code, body) = executeRaw("POST", "$baseUrl/rest/v1/stock_requests", payload, bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit)
        else Result.failure(IllegalStateException(extractError(code, body)))
    }

    // ── Admin Methods ──
    suspend fun fetchAdminStockItems(accessToken: String): Result<List<StockItemModel>> {
        val select = urlEncode("*,packages:package_id(days,products:product_id(name))")
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/stock_items?select=$select&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val pkg = o.optJSONObject("packages")
                val prod = pkg?.optJSONObject("products")
                parseStockItem(o).copy(
                    productName = prod?.optString("name"),
                    packageDays = pkg?.optInt("days")
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAdminOrders(accessToken: String): Result<List<OrderModel>> {
        val select = urlEncode("id,user_id,source,package_id,bundle_id,amount_paid,status:stat,created_at,delivered_at,users:user_id(email)")
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/orders?select=$select&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val u = o.optJSONObject("users")
                OrderModel(
                    id = o.optString("id"),
                    userId = o.optString("user_id"),
                    userEmail = u?.optString("email"),
                    source = o.optString("source", "package"),
                    packageId = o.optString("package_id").takeIf { it.isNotBlank() && it != "null" },
                    bundleId = o.optString("bundle_id").takeIf { it.isNotBlank() && it != "null" },
                    productName = o.optString("source", "package"),
                    coverUrl = "",
                    daysLabel = "",
                    amountPaid = o.optDouble("amount_paid", 0.0),
                    status = o.optString("status", "pending"),
                    createdAt = o.optString("created_at"),
                    deliveredAt = o.optString("delivered_at").takeIf { it.isNotBlank() && it != "null" }
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAdminStockRequests(accessToken: String): Result<List<StockRequestModel>> {
        val select = urlEncode("*,users:user_id(email)")
        val (code, body) = executeRaw(
            "GET",
            "$baseUrl/rest/v1/stock_requests?select=$select&order=created_at.desc",
            bearerToken = accessToken
        )
        if (code !in 200..299) return Result.failure(IllegalStateException(extractError(code, body)))
        return try {
            val arr = JSONArray(body)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val u = o.optJSONObject("users")
                StockRequestModel(
                    id = o.optString("id"),
                    userId = o.optString("user_id"),
                    userEmail = u?.optString("email"),
                    productName = o.optString("product_name"),
                    note = o.optString("note").takeIf { it.isNotBlank() && it != "null" },
                    stat = o.optString("stat", "pending"),
                    createdAt = o.optString("created_at")
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        existingId: String?,
        name: String,
        description: String,
        category: String,
        imageUrl: String,
        isActive: Boolean,
        sortOrder: Int,
        accessToken: String
    ): Result<Unit> {
        val obj = JSONObject().apply {
            put("name", name.trim())
            put("description", description.trim())
            put("category", category)
            put("image_url", imageUrl.trim())
            put("is_active", isActive)
            put("sort_order", sortOrder)
        }
        val (code, body) = if (existingId != null) {
            executeRaw("PATCH", "$baseUrl/rest/v1/products?id=eq.${urlEncode(existingId)}", obj.toString(), bearerToken = accessToken)
        } else {
            executeRaw("POST", "$baseUrl/rest/v1/products", JSONArray().put(obj).toString(), bearerToken = accessToken)
        }
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun toggleProductActive(id: String, current: Boolean, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw(
            "PATCH",
            "$baseUrl/rest/v1/products?id=eq.${urlEncode(id)}",
            JSONObject().apply { put("is_active", !current) }.toString(),
            bearerToken = accessToken
        )
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun deleteProduct(id: String, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw("DELETE", "$baseUrl/rest/v1/products?id=eq.${urlEncode(id)}", bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun addCategory(name: String, slug: String, sortOrder: Int, accessToken: String): Result<Unit> {
        val finalSlug = slug.trim().ifBlank {
            name.trim().lowercase().replace(Regex("\\s+"), "-").replace(Regex("[^a-z0-9-]"), "")
        }
        val obj = JSONObject().apply {
            put("name", name.trim())
            put("slug", finalSlug)
            put("sort_order", sortOrder)
            put("is_active", true)
        }
        val (code, body) = executeRaw("POST", "$baseUrl/rest/v1/categories", JSONArray().put(obj).toString(), bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun toggleCategoryActive(id: String, current: Boolean, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw(
            "PATCH",
            "$baseUrl/rest/v1/categories?id=eq.${urlEncode(id)}",
            JSONObject().apply { put("is_active", !current) }.toString(),
            bearerToken = accessToken
        )
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun deleteCategory(id: String, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw("DELETE", "$baseUrl/rest/v1/categories?id=eq.${urlEncode(id)}", bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun savePackage(
        existingId: String?,
        productId: String,
        days: Int,
        price: Double,
        isActive: Boolean,
        accessToken: String
    ): Result<Unit> {
        val obj = JSONObject().apply {
            put("product_id", productId)
            put("days", days)
            put("price", price)
            put("is_active", isActive)
        }
        val (code, body) = if (existingId != null) {
            executeRaw("PATCH", "$baseUrl/rest/v1/packages?id=eq.${urlEncode(existingId)}", obj.toString(), bearerToken = accessToken)
        } else {
            executeRaw("POST", "$baseUrl/rest/v1/packages", JSONArray().put(obj).toString(), bearerToken = accessToken)
        }
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun deletePackage(id: String, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw("DELETE", "$baseUrl/rest/v1/packages?id=eq.${urlEncode(id)}", bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun addStockItems(items: List<JSONObject>, accessToken: String): Result<Unit> {
        val arr = JSONArray().apply { items.forEach { put(it) } }
        val (code, body) = executeRaw("POST", "$baseUrl/rest/v1/stock_items", arr.toString(), bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun deleteStockItem(id: String, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw("DELETE", "$baseUrl/rest/v1/stock_items?id=eq.${urlEncode(id)}", bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun markRequestDone(id: String, accessToken: String): Result<Unit> {
        val obj = JSONObject().apply {
            put("stat", "done")
            put("updated_at", java.time.Instant.now().toString())
        }
        val (code, body) = executeRaw("PATCH", "$baseUrl/rest/v1/stock_requests?id=eq.${urlEncode(id)}", obj.toString(), bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun saveAnnouncement(
        existingId: String?,
        title: String,
        message: String,
        type: String,
        isActive: Boolean,
        accessToken: String
    ): Result<Unit> {
        val obj = JSONObject().apply {
            put("title", title.trim())
            put("message", message.trim())
            put("type", type)
            put("is_active", isActive)
        }
        val (code, body) = if (existingId != null) {
            executeRaw("PATCH", "$baseUrl/rest/v1/announcements?id=eq.${urlEncode(existingId)}", obj.toString(), bearerToken = accessToken)
        } else {
            executeRaw("POST", "$baseUrl/rest/v1/announcements", JSONArray().put(obj).toString(), bearerToken = accessToken)
        }
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun toggleAnnouncementActive(id: String, current: Boolean, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw(
            "PATCH",
            "$baseUrl/rest/v1/announcements?id=eq.${urlEncode(id)}",
            JSONObject().apply { put("is_active", !current) }.toString(),
            bearerToken = accessToken
        )
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun deleteAnnouncement(id: String, accessToken: String): Result<Unit> {
        val (code, body) = executeRaw("DELETE", "$baseUrl/rest/v1/announcements?id=eq.${urlEncode(id)}", bearerToken = accessToken)
        return if (code in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(code, body)))
    }

    suspend fun saveSiteSettings(
        siteName: String,
        logoUrl: String,
        primaryColor: String,
        accessToken: String
    ): Result<Unit> {
        val rowPayload = JSONObject().apply {
            put("id", 1)
            put("site_name", siteName.trim())
            put("site_logo_url", logoUrl.trim())
            put("primary_color", primaryColor.trim())
        }.toString()
        val (code, _) = executeRaw(
            "POST",
            "$baseUrl/rest/v1/site_settings",
            rowPayload,
            bearerToken = accessToken,
            prefer = "resolution=merge-duplicates"
        )
        if (code in 200..299) return Result.success(Unit)
        val kvArr = JSONArray()
            .put(JSONObject().apply { put("key", "site_name"); put("value", siteName.trim()) })
            .put(JSONObject().apply { put("key", "site_logo_url"); put("value", logoUrl.trim()) })
            .put(JSONObject().apply { put("key", "primary_color"); put("value", primaryColor.trim()) })
        val (kCode, kBody) = executeRaw(
            "POST",
            "$baseUrl/rest/v1/site_settings?on_conflict=key",
            kvArr.toString(),
            bearerToken = accessToken,
            prefer = "resolution=merge-duplicates"
        )
        return if (kCode in 200..299) Result.success(Unit) else Result.failure(IllegalStateException(extractError(kCode, kBody)))
    }

    private fun parseStockItem(o: JSONObject): StockItemModel {
        return StockItemModel(
            id = o.optString("id"),
            packageId = o.optString("package_id"),
            itemType = o.optString("item_type", "key"),
            keyValue = o.optString("key_value").takeIf { it.isNotBlank() && it != "null" },
            username = o.optString("username").takeIf { it.isNotBlank() && it != "null" },
            password = o.optString("password").takeIf { it.isNotBlank() && it != "null" },
            isSold = o.optBoolean("is_sold", false),
            soldTo = o.optString("sold_to").takeIf { it.isNotBlank() && it != "null" },
            soldAt = o.optString("sold_at").takeIf { it.isNotBlank() && it != "null" }
        )
    }
}
