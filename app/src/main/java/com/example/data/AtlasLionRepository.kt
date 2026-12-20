package com.example.data

import com.example.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Atlas Lion is a player for the user's own Xtream Codes list: there is no
 * bundled/demo catalog, no hardcoded administrator account and no demo
 * subscription. Every list starts empty and is only populated from the
 * server the user signs in to.
 *
 * Catalog loading is progressive: categories are fetched and published first,
 * then content is loaded category by category (`category_id`) with limited
 * parallelism, merged/deduplicated off the main thread and published as it
 * arrives on first load. A dated in-memory cache (per account + type +
 * category) avoids re-downloading fresh data; a manual refresh bypasses it.
 */
class AtlasLionRepository(
    val xtreamService: XtreamCodesService = XtreamCodesService()
) {

    companion object {
        /** How long fetched categories are reused before hitting the server again. */
        const val CATEGORY_CACHE_TTL_MS: Long = 30 * 60 * 1000L

        /** How long fetched per-category content is reused before hitting the server again. */
        const val CONTENT_CACHE_TTL_MS: Long = 30 * 60 * 1000L

        /** Upper bound on simultaneous per-category requests against the user's panel. */
        const val MAX_PARALLEL_CATEGORY_REQUESTS: Int = 4

        /** Stable key used in [loadingCategoryKeys]/[loadedCategoryKeys], e.g. `LIVE_TV:10`. */
        fun categoryKey(mediaType: MediaType, categoryId: String): String = "${mediaType.name}:$categoryId"
    }

    // Backend configuration status
    val isFirebaseConfigured: Boolean = false // True once google-services.json & backend project is linked

    // There is no demo mode anymore: no seeded catalog or accounts.
    val isDemoMode: Boolean = false

    // ==========================================
    // AUTHENTICATED SESSIONS (empty until Xtream login)
    // ==========================================
    private val _currentSubscriber = MutableStateFlow<UserProfile?>(null)
    val currentSubscriber: StateFlow<UserProfile?> = _currentSubscriber.asStateFlow()

    // Xtream Codes Real Service & Credentials State
    var xtreamPreferencesManager: XtreamPreferencesManager? = null

    private val _xtreamCredentials = MutableStateFlow<XtreamCredentials?>(null)
    val xtreamCredentials: StateFlow<XtreamCredentials?> = _xtreamCredentials.asStateFlow()

    private val _xtreamAccountInfo = MutableStateFlow<XtreamAccountInfo?>(null)
    val xtreamAccountInfo: StateFlow<XtreamAccountInfo?> = _xtreamAccountInfo.asStateFlow()

    private val _isXtreamAuthenticated = MutableStateFlow<Boolean>(false)
    val isXtreamAuthenticated: StateFlow<Boolean> = _isXtreamAuthenticated.asStateFlow()

    // No administrator account exists locally; admin routes stay locked until
    // a real backend provides authentication.
    private val _currentAdmin = MutableStateFlow<AdminUser?>(null)
    val currentAdmin: StateFlow<AdminUser?> = _currentAdmin.asStateFlow()

    // For backwards compatibility with UI components expecting currentUser
    val currentUser = _currentSubscriber

    // ==========================================
    // REGISTRIES (no demo data: populated only by a real backend / Xtream)
    // ==========================================
    private val _packages = MutableStateFlow<List<PackagePlan>>(emptyList())
    val packages: StateFlow<List<PackagePlan>> = _packages.asStateFlow()

    private val _subscribers = MutableStateFlow<List<UserProfile>>(emptyList())
    val subscribers: StateFlow<List<UserProfile>> = _subscribers.asStateFlow()

    private val _providers = MutableStateFlow<List<Provider>>(emptyList())
    val providers: StateFlow<List<Provider>> = _providers.asStateFlow()

    private val _channels = MutableStateFlow<List<LiveChannel>>(emptyList())
    val channels: StateFlow<List<LiveChannel>> = _channels.asStateFlow()

    private val _vodItems = MutableStateFlow<List<VodItem>>(emptyList())
    val vodItems: StateFlow<List<VodItem>> = _vodItems.asStateFlow()

    private val _devices = MutableStateFlow<List<DeviceSession>>(emptyList())
    val devices: StateFlow<List<DeviceSession>> = _devices.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    private val _connectionLogs = MutableStateFlow<List<ConnectionLogEntry>>(emptyList())
    val connectionLogs: StateFlow<List<ConnectionLogEntry>> = _connectionLogs.asStateFlow()

    // ==========================================
    // XTREAM CATEGORIES & PROGRESSIVE LOADING STATE
    // Published before any content so the UI can show categories first.
    // ==========================================
    private val _liveCategories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val liveCategories: StateFlow<List<XtreamCategory>> = _liveCategories.asStateFlow()

    private val _vodCategories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val vodCategories: StateFlow<List<XtreamCategory>> = _vodCategories.asStateFlow()

    private val _seriesCategories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val seriesCategories: StateFlow<List<XtreamCategory>> = _seriesCategories.asStateFlow()

    private val _isCatalogLoading = MutableStateFlow<Boolean>(false)
    val isCatalogLoading: StateFlow<Boolean> = _isCatalogLoading.asStateFlow()

    /** Keys (see [categoryKey]) whose content request is currently in flight. */
    private val _loadingCategoryKeys = MutableStateFlow<Set<String>>(emptySet())
    val loadingCategoryKeys: StateFlow<Set<String>> = _loadingCategoryKeys.asStateFlow()

    /** Keys (see [categoryKey]) whose content has been loaded at least once this session. */
    private val _loadedCategoryKeys = MutableStateFlow<Set<String>>(emptySet())
    val loadedCategoryKeys: StateFlow<Set<String>> = _loadedCategoryKeys.asStateFlow()

    /** Epoch millis of the last successful catalog fetch (network or cache), null if never. */
    private val _catalogLastUpdatedAtMs = MutableStateFlow<Long?>(null)
    val catalogLastUpdatedAtMs: StateFlow<Long?> = _catalogLastUpdatedAtMs.asStateFlow()

    // ==========================================
    // DATED IN-MEMORY CACHE
    // Keyed by account (server + username, never the password) so switching
    // accounts can never serve another account's catalog.
    // ==========================================
    private data class CachedEntry<T>(val value: T, val fetchedAtMs: Long) {
        fun isFresh(ttlMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
            nowMs - fetchedAtMs in 0..ttlMs
    }

    private val categoryCache = ConcurrentHashMap<String, CachedEntry<List<XtreamCategory>>>()
    private val channelCache = ConcurrentHashMap<String, CachedEntry<List<LiveChannel>>>()
    private val vodCache = ConcurrentHashMap<String, CachedEntry<List<VodItem>>>()

    /** Serializes full-catalog loads and single-category loads. */
    private val catalogMutex = Mutex()

    /** Account key the currently published catalog belongs to. */
    @Volatile
    private var catalogAccountKey: String? = null

    private fun accountKey(credentials: XtreamCredentials): String =
        "${xtreamService.normalizeServerUrl(credentials.serverUrl)}|${credentials.username.trim().lowercase()}"

    private fun cacheKey(credentials: XtreamCredentials, mediaType: MediaType, categoryId: String?): String =
        "${accountKey(credentials)}|${mediaType.name}|${categoryId ?: "all"}"

    /** Drops every cached category/content entry. Published lists are left untouched. */
    fun clearXtreamCatalogCache() {
        categoryCache.clear()
        channelCache.clear()
        vodCache.clear()
    }

    // ==========================================
    // AUTHENTICATION OPERATIONS
    // Local email/password accounts do not exist: the only sign-in is the
    // user's own Xtream Codes account (see [loginXtream]).
    // ==========================================

    fun loginSubscriber(email: String, password: String): Result<UserProfile> {
        return Result.failure(
            IllegalStateException(
                "Aucun compte local : connectez-vous avec vos identifiants Xtream Codes. " +
                    "(No local account: sign in with your Xtream Codes credentials.)"
            )
        )
    }

    fun logoutSubscriber() {
        if (_isXtreamAuthenticated.value || _xtreamCredentials.value != null) {
            // The subscriber profile only exists through the Xtream session,
            // so signing out must also drop the catalog and credentials.
            logoutXtream()
            return
        }
        val user = _currentSubscriber.value
        if (user != null) {
            logActivity(user.email, "Subscriber logged out", "SUCCESS", "USER", user.id)
        }
        _currentSubscriber.value = null
    }

    // ==========================================
    // ROLE-BASED ACCESS CONTROL (RBAC) GATES
    // ==========================================

    fun assertAdminCaller(
        requiredRoles: List<AdminRole> = listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMINISTRATOR, AdminRole.CLIENT_MANAGER)
    ): Result<AdminUser> {
        val admin = _currentAdmin.value
            ?: return Result.failure(SecurityException("UNAUTHORIZED: Active administrator authentication required."))
        if (admin.status != AccountStatus.ACTIVE) {
            return Result.failure(SecurityException("FORBIDDEN: Administrator account is suspended or inactive."))
        }
        if (admin.role !in requiredRoles && admin.role != AdminRole.SUPER_ADMIN) {
            return Result.failure(SecurityException("FORBIDDEN: Role '${admin.role}' lacks permission for this operation."))
        }
        return Result.success(admin)
    }

    fun loginAdmin(email: String, password: String): Result<AdminUser> {
        // No hardcoded/demo administrator credentials and no admin backend yet:
        // this always fails until a real backend provides authentication.
        logActivity(email.trim().lowercase(), "Admin login rejected: no admin backend configured", "BLOCKED", "SECURITY", "admin_login")
        return Result.failure(
            SecurityException(
                "Console administrateur non configurée : aucun compte administrateur local. " +
                    "Utilisez la connexion Xtream Codes."
            )
        )
    }

    /**
     * Test seam kept for unit tests of the RBAC gates. It is in-process only
     * (nothing remote can call it), but it should move to the test source set
     * or be removed once a real admin backend exists.
     */
    fun setAuthenticatedAdminForTesting(adminUser: AdminUser?) {
        _currentAdmin.value = adminUser
    }

    fun logoutAdmin() {
        val admin = _currentAdmin.value
        if (admin != null) {
            logActivity(admin.email, "Admin logged out from Control Console", "SUCCESS", "ADMIN", admin.id)
        }
        _currentAdmin.value = null
    }

    // ==========================================
    // SUBSCRIBER MANAGEMENT (Protected Administrative Operations)
    // All operations strictly assert admin caller authorization. With no
    // admin backend and no seeded packages/subscribers, these currently
    // fail closed instead of operating on demo data.
    // ==========================================

    fun createSubscriber(email: String, displayName: String, packageId: String): Result<UserProfile> {
        val authCheck = assertAdminCaller(listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMINISTRATOR, AdminRole.CLIENT_MANAGER))
        if (authCheck.isFailure) {
            return Result.failure(authCheck.exceptionOrNull() ?: SecurityException("Unauthorized"))
        }
        val adminCaller = authCheck.getOrThrow()

        if (email.isBlank() || !email.contains("@")) {
            return Result.failure(IllegalArgumentException("Invalid email format."))
        }
        val exists = _subscribers.value.any { it.email.equals(email.trim(), ignoreCase = true) }
        if (exists) {
            return Result.failure(IllegalStateException("A subscriber with this email already exists."))
        }

        val pkg = _packages.value.find { it.id == packageId }
            ?: return Result.failure(NoSuchElementException("Package not found: no subscription packages are configured."))
        val expiry = calculateExpiryDate(pkg.durationDays)

        val newSubscriber = UserProfile(
            id = "sub_atlas_${UUID.randomUUID().toString().take(8)}",
            username = displayName.filter { it.isLetterOrDigit() }.ifBlank { "Subscriber" },
            displayName = displayName,
            email = email.trim().lowercase(),
            status = AccountStatus.ACTIVE,
            activeSubscriptionId = pkg.id,
            subscriptionTier = pkg.name,
            expiryDate = expiry,
            activeDevices = 0,
            maxDevices = pkg.maxDevices
        )

        _subscribers.update { listOf(newSubscriber) + it }
        logActivity(
            adminCaller.email,
            "Created subscriber ${newSubscriber.email} (Package: ${pkg.name})",
            "SUCCESS",
            "USER",
            newSubscriber.id
        )
        return Result.success(newSubscriber)
    }

    fun toggleSubscriberStatus(subscriberId: String): Result<AccountStatus> {
        val authCheck = assertAdminCaller(listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMINISTRATOR, AdminRole.CLIENT_MANAGER))
        if (authCheck.isFailure) {
            return Result.failure(authCheck.exceptionOrNull() ?: SecurityException("Unauthorized"))
        }
        val adminCaller = authCheck.getOrThrow()

        var updatedStatus: AccountStatus? = null
        _subscribers.update { list ->
            list.map { sub ->
                if (sub.id == subscriberId) {
                    val next = if (sub.status == AccountStatus.ACTIVE) AccountStatus.SUSPENDED else AccountStatus.ACTIVE
                    updatedStatus = next
                    sub.copy(status = next)
                } else sub
            }
        }
        val status = updatedStatus ?: return Result.failure(NoSuchElementException("Subscriber not found"))
        logActivity(
            adminCaller.email,
            "Updated subscriber status to $status for ID $subscriberId",
            "SUCCESS",
            "USER",
            subscriberId
        )
        return Result.success(status)
    }

    fun extendSubscriberExpiration(subscriberId: String, additionalDays: Int): Result<String> {
        val authCheck = assertAdminCaller(listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMINISTRATOR, AdminRole.CLIENT_MANAGER))
        if (authCheck.isFailure) {
            return Result.failure(authCheck.exceptionOrNull() ?: SecurityException("Unauthorized"))
        }
        val adminCaller = authCheck.getOrThrow()

        if (additionalDays < 1) {
            return Result.failure(IllegalArgumentException("Additional days must be at least 1."))
        }

        var newExpiry: String? = null
        _subscribers.update { list ->
            list.map { sub ->
                if (sub.id == subscriberId) {
                    val calculated = addDaysToDate(sub.expiryDate, additionalDays)
                    newExpiry = calculated
                    sub.copy(expiryDate = calculated, status = AccountStatus.ACTIVE)
                } else sub
            }
        }
        val expiry = newExpiry ?: return Result.failure(NoSuchElementException("Subscriber not found"))
        logActivity(
            adminCaller.email,
            "Extended subscription for $subscriberId by $additionalDays days. New expiry: $expiry",
            "SUCCESS",
            "SUBSCRIPTION",
            subscriberId
        )
        return Result.success(expiry)
    }

    fun assignPackage(subscriberId: String, packageId: String): Result<UserProfile> {
        val authCheck = assertAdminCaller(listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMINISTRATOR, AdminRole.CLIENT_MANAGER))
        if (authCheck.isFailure) {
            return Result.failure(authCheck.exceptionOrNull() ?: SecurityException("Unauthorized"))
        }
        val adminCaller = authCheck.getOrThrow()

        val pkg = _packages.value.find { it.id == packageId }
            ?: return Result.failure(NoSuchElementException("Package not found"))

        var updatedSub: UserProfile? = null
        _subscribers.update { list ->
            list.map { sub ->
                if (sub.id == subscriberId) {
                    val updated = sub.copy(
                        activeSubscriptionId = pkg.id,
                        subscriptionTier = pkg.name,
                        maxDevices = pkg.maxDevices,
                        expiryDate = calculateExpiryDate(pkg.durationDays),
                        status = AccountStatus.ACTIVE
                    )
                    updatedSub = updated
                    updated
                } else sub
            }
        }
        val result = updatedSub ?: return Result.failure(NoSuchElementException("Subscriber not found"))
        logActivity(
            adminCaller.email,
            "Assigned package ${pkg.name} to subscriber $subscriberId",
            "SUCCESS",
            "SUBSCRIPTION",
            subscriberId
        )
        return Result.success(result)
    }

    fun sendPasswordReset(email: String): Result<String> {
        // Atlas Lion holds no local passwords: account recovery belongs to the
        // user's Xtream provider/reseller, so never fake a dispatched reset.
        return Result.failure(
            IllegalStateException(
                "La récupération de mot de passe est gérée par votre fournisseur Xtream Codes."
            )
        )
    }

    // ==========================================
    // UTILITIES & HELPERS
    // ==========================================

    fun toggleChannelFavorite(channelId: String) {
        _channels.update { list ->
            list.map { if (it.id == channelId) it.copy(isFavorite = !it.isFavorite) else it }
        }
    }

    fun toggleVodFavorite(vodId: String) {
        _vodItems.update { list ->
            list.map { if (it.id == vodId) it.copy(isFavorite = !it.isFavorite) else it }
        }
    }

    private fun logActivity(user: String, action: String, status: String, resourceType: String, resourceId: String) {
        val now = System.currentTimeMillis()
        val entry = AuditLogEntry(
            id = "log_$now",
            timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now)),
            user = user,
            action = action,
            status = status,
            resourceType = resourceType,
            resourceId = resourceId
        )
        _auditLogs.update { listOf(entry) + it.take(49) }
    }

    private fun calculateExpiryDate(days: Int): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, days)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(calendar.time)
    }

    private fun addDaysToDate(baseDate: String, days: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(baseDate) ?: Date()
            val calendar = Calendar.getInstance()
            calendar.time = date
            calendar.add(Calendar.DAY_OF_YEAR, days)
            sdf.format(calendar.time)
        } catch (e: Exception) {
            calculateExpiryDate(days)
        }
    }

    // ==========================================
    // XTREAM CODES REAL PROTOCOL OPERATIONS
    // ==========================================

    suspend fun loginXtream(credentials: XtreamCredentials): Result<XtreamAccountInfo> {
        val authResult = xtreamService.authenticate(credentials)
        if (authResult.isSuccess) {
            val accountInfo = authResult.getOrThrow()
            _xtreamAccountInfo.value = accountInfo
            _xtreamCredentials.value = credentials
            _isXtreamAuthenticated.value = true

            // Save credentials if rememberMe is enabled
            xtreamPreferencesManager?.saveCredentials(credentials)
            xtreamPreferencesManager?.saveAccountMeta(
                accountInfo.expDateFormatted,
                accountInfo.maxConnections,
                accountInfo.status
            )

            _currentSubscriber.value = xtreamSubscriberProfile(credentials, accountInfo)

            // Load the user's catalog progressively (categories first).
            // Fresh cache entries are reused; use refreshXtreamCatalog() to force.
            loadXtreamContent(credentials, forceRefresh = false)
            logActivity(credentials.username, "Xtream Codes subscriber authenticated successfully", "SUCCESS", "XTREAM", credentials.username)
        } else {
            val err = authResult.exceptionOrNull()?.message ?: "Unknown error"
            logActivity(credentials.username, "Xtream authentication failed: $err", "FAILED", "XTREAM", credentials.username)
        }
        return authResult
    }

    private fun xtreamSubscriberProfile(credentials: XtreamCredentials, accountInfo: XtreamAccountInfo): UserProfile =
        UserProfile(
            id = "xtream_${credentials.username}",
            username = credentials.username,
            displayName = credentials.username,
            email = "${credentials.username}@${xtreamService.normalizeServerUrl(credentials.serverUrl).substringAfter("://")}",
            role = UserRole.SUBSCRIBER,
            status = if (accountInfo.status.equals("Active", ignoreCase = true)) AccountStatus.ACTIVE else AccountStatus.SUSPENDED,
            activeSubscriptionId = "xtream_sub",
            subscriptionTier = "Xtream Live + VOD (${accountInfo.maxConnections} Max Screen)",
            expiryDate = accountInfo.expDateFormatted,
            activeDevices = accountInfo.activeConnections,
            maxDevices = accountInfo.maxConnections,
            isAutoRenew = false
        )

    /**
     * Progressive catalog load:
     * 1. categories for live/movies/series are fetched and published first;
     * 2. content is then loaded per category via `category_id`
     *    (live, then movies, then series; limited parallelism), merged and
     *    deduplicated on [Dispatchers.Default];
     * 3. on first load each finished category is published immediately; on
     *    refresh the previous catalog stays visible until the new one is
     *    complete for that media type (atomic swap, no stale mixing);
     * 4. if a panel returns no categories, falls back to the unfiltered
     *    `get_*_streams` call; if a single category fails during refresh,
     *    its previous items are retained.
     *
     * [forceRefresh] bypasses the dated cache (manual refresh button).
     */
    suspend fun loadXtreamContent(
        credentials: XtreamCredentials,
        forceRefresh: Boolean = false
    ): Result<Unit> = catalogMutex.withLock {
        if (credentials.serverUrl.isBlank() || credentials.username.isBlank() || credentials.password.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiants Xtream incomplets"))
        }

        val key = accountKey(credentials)
        val sameAccount = catalogAccountKey == key
        if (!sameAccount) {
            // Never mix two accounts' catalogs (or favorites) together.
            _channels.value = emptyList()
            _vodItems.value = emptyList()
            _liveCategories.value = emptyList()
            _vodCategories.value = emptyList()
            _seriesCategories.value = emptyList()
            _loadedCategoryKeys.value = emptySet()
            catalogAccountKey = key
        }

        val oldChannels = _channels.value
        val oldMovies = _vodItems.value.filter { it.type == MediaType.MOVIE }
        val oldSeries = _vodItems.value.filter { it.type == MediaType.SERIES }
        val favoriteChannelIds = oldChannels.filter { it.isFavorite }.map { it.id }.toSet()
        val favoriteVodIds = _vodItems.value.filter { it.isFavorite }.map { it.id }.toSet()

        _isCatalogLoading.value = true
        try {
            // 1) Categories first, published as soon as each type answers.
            val (liveCategories, vodCategories, seriesCategories) = coroutineScope {
                val liveDeferred = async {
                    fetchCategories(credentials, MediaType.LIVE_TV, forceRefresh).also { result ->
                        result.getOrNull()?.let { _liveCategories.value = it }
                    }
                }
                val vodDeferred = async {
                    fetchCategories(credentials, MediaType.MOVIE, forceRefresh).also { result ->
                        result.getOrNull()?.let { _vodCategories.value = it }
                    }
                }
                val seriesDeferred = async {
                    fetchCategories(credentials, MediaType.SERIES, forceRefresh).also { result ->
                        result.getOrNull()?.let { _seriesCategories.value = it }
                    }
                }
                Triple(
                    liveDeferred.await().getOrNull() ?: _liveCategories.value,
                    vodDeferred.await().getOrNull() ?: _vodCategories.value,
                    seriesDeferred.await().getOrNull() ?: _seriesCategories.value
                )
            }
            val liveCategoryMap = liveCategories.associate { it.categoryId to it.categoryName }
            val vodCategoryMap = vodCategories.associate { it.categoryId to it.categoryName }
            val seriesCategoryMap = seriesCategories.associate { it.categoryId to it.categoryName }

            // 2) Content per category, live first.
            val liveResult = loadContentProgressively(
                mediaType = MediaType.LIVE_TV,
                categories = liveCategories,
                oldItems = oldChannels,
                fetchByCategory = { category ->
                    fetchLiveContent(credentials, category.categoryId, liveCategoryMap, forceRefresh)
                },
                fetchAll = { fetchLiveContent(credentials, null, liveCategoryMap, forceRefresh) },
                idOf = { it.id },
                categoryIdOf = { it.categoryId },
                categoryNameOf = { it.category },
                publish = { items ->
                    _channels.value = items.map {
                        if (it.id in favoriteChannelIds && !it.isFavorite) it.copy(isFavorite = true) else it
                    }
                }
            )

            var currentMovies: List<VodItem> = oldMovies
            var currentSeries: List<VodItem> = oldSeries
            fun publishVod() {
                _vodItems.value = (currentMovies + currentSeries).map {
                    if (it.id in favoriteVodIds && !it.isFavorite) it.copy(isFavorite = true) else it
                }
            }

            val movieResult = loadContentProgressively(
                mediaType = MediaType.MOVIE,
                categories = vodCategories,
                oldItems = oldMovies,
                fetchByCategory = { category ->
                    fetchVodContent(credentials, MediaType.MOVIE, category.categoryId, vodCategoryMap, forceRefresh)
                },
                fetchAll = { fetchVodContent(credentials, MediaType.MOVIE, null, vodCategoryMap, forceRefresh) },
                idOf = { it.id },
                categoryIdOf = { it.categoryId },
                categoryNameOf = { it.category },
                publish = { items -> currentMovies = items; publishVod() }
            )

            val seriesResult = loadContentProgressively(
                mediaType = MediaType.SERIES,
                categories = seriesCategories,
                oldItems = oldSeries,
                fetchByCategory = { category ->
                    fetchVodContent(credentials, MediaType.SERIES, category.categoryId, seriesCategoryMap, forceRefresh)
                },
                fetchAll = { fetchVodContent(credentials, MediaType.SERIES, null, seriesCategoryMap, forceRefresh) },
                idOf = { it.id },
                categoryIdOf = { it.categoryId },
                categoryNameOf = { it.category },
                publish = { items -> currentSeries = items; publishVod() }
            )

            val anySuccess = liveResult.isSuccess || movieResult.isSuccess || seriesResult.isSuccess
            if (anySuccess) {
                _catalogLastUpdatedAtMs.value = System.currentTimeMillis()
                Result.success(Unit)
            } else {
                val firstError = liveResult.exceptionOrNull()
                    ?: movieResult.exceptionOrNull()
                    ?: seriesResult.exceptionOrNull()
                    ?: IOException("Impossible de charger le catalogue Xtream")
                Result.failure(firstError)
            }
        } finally {
            _isCatalogLoading.value = false
            _loadingCategoryKeys.value = emptySet()
        }
    }

    /**
     * Loads (or reloads) a single category on demand and merges it into the
     * published catalog, replacing that category's previous items.
     * Returns the number of items in the category. Fresh cache entries and
     * already-loaded categories short-circuit unless [forceRefresh] is set.
     */
    suspend fun loadXtreamCategoryContent(
        mediaType: MediaType,
        categoryId: String,
        forceRefresh: Boolean = false
    ): Result<Int> = catalogMutex.withLock {
        val credentials = _xtreamCredentials.value ?: xtreamPreferencesManager?.getSavedCredentials()
            ?: return Result.failure(IllegalStateException("Aucun compte Xtream connecté"))
        if (categoryId.isBlank() || categoryId == "All") {
            return Result.failure(IllegalArgumentException("category_id manquant"))
        }

        val key = categoryKey(mediaType, categoryId)
        if (!forceRefresh && key in _loadedCategoryKeys.value && isContentCacheFresh(credentials, mediaType, categoryId)) {
            val existingCount = when (mediaType) {
                MediaType.LIVE_TV -> _channels.value.count { it.categoryId == categoryId }
                else -> _vodItems.value.count { it.type == mediaType && it.categoryId == categoryId }
            }
            return Result.success(existingCount)
        }

        // Categories first if we do not know them yet (needed for names).
        val categories = categoriesFor(mediaType).ifEmpty {
            fetchCategories(credentials, mediaType, forceRefresh = false)
                .getOrNull()
                ?.also { publishCategories(mediaType, it) }
                ?: emptyList()
        }
        val categoryName = categories.firstOrNull { it.categoryId == categoryId }?.categoryName
        val categoryMap = categories.associate { it.categoryId to it.categoryName }

        _loadingCategoryKeys.update { it + key }
        try {
            when (mediaType) {
                MediaType.LIVE_TV -> {
                    val result = fetchLiveContent(credentials, categoryId, categoryMap, forceRefresh)
                    val items = result.getOrElse { return Result.failure(it) }
                    withContext(Dispatchers.Default) {
                        val favoriteIds = _channels.value.filter { it.isFavorite }.map { it.id }.toSet()
                        val retained = _channels.value.filterNot {
                            it.categoryId == categoryId ||
                                (it.categoryId == null && categoryName != null && it.category.equals(categoryName, ignoreCase = true))
                        }
                        _channels.value = (retained + items).distinctBy { it.id }.map {
                            if (it.id in favoriteIds && !it.isFavorite) it.copy(isFavorite = true) else it
                        }
                    }
                    _loadedCategoryKeys.update { it + key }
                    _catalogLastUpdatedAtMs.value = System.currentTimeMillis()
                    Result.success(items.size)
                }
                MediaType.MOVIE, MediaType.SERIES -> {
                    val result = fetchVodContent(credentials, mediaType, categoryId, categoryMap, forceRefresh)
                    val items = result.getOrElse { return Result.failure(it) }
                    withContext(Dispatchers.Default) {
                        val favoriteIds = _vodItems.value.filter { it.isFavorite }.map { it.id }.toSet()
                        val retained = _vodItems.value.filterNot {
                            it.type == mediaType && (
                                it.categoryId == categoryId ||
                                    (it.categoryId == null && categoryName != null && it.category.equals(categoryName, ignoreCase = true))
                                )
                        }
                        _vodItems.value = (retained + items).distinctBy { it.id }.map {
                            if (it.id in favoriteIds && !it.isFavorite) it.copy(isFavorite = true) else it
                        }
                    }
                    _loadedCategoryKeys.update { it + key }
                    _catalogLastUpdatedAtMs.value = System.currentTimeMillis()
                    Result.success(items.size)
                }
            }
        } finally {
            _loadingCategoryKeys.update { it - key }
        }
    }

    private fun categoriesFor(mediaType: MediaType): List<XtreamCategory> = when (mediaType) {
        MediaType.LIVE_TV -> _liveCategories.value
        MediaType.MOVIE -> _vodCategories.value
        MediaType.SERIES -> _seriesCategories.value
    }

    private fun publishCategories(mediaType: MediaType, categories: List<XtreamCategory>) {
        when (mediaType) {
            MediaType.LIVE_TV -> _liveCategories.value = categories
            MediaType.MOVIE -> _vodCategories.value = categories
            MediaType.SERIES -> _seriesCategories.value = categories
        }
    }

    private fun isContentCacheFresh(
        credentials: XtreamCredentials,
        mediaType: MediaType,
        categoryId: String
    ): Boolean {
        val key = cacheKey(credentials, mediaType, categoryId)
        return when (mediaType) {
            MediaType.LIVE_TV -> channelCache[key]?.isFresh(CONTENT_CACHE_TTL_MS) == true
            else -> vodCache[key]?.isFresh(CONTENT_CACHE_TTL_MS) == true
        }
    }

    private suspend fun fetchCategories(
        credentials: XtreamCredentials,
        mediaType: MediaType,
        forceRefresh: Boolean
    ): Result<List<XtreamCategory>> {
        val key = cacheKey(credentials, mediaType, null)
        if (!forceRefresh) {
            categoryCache[key]?.takeIf { it.isFresh(CATEGORY_CACHE_TTL_MS) }?.let {
                return Result.success(it.value)
            }
        }
        val result = when (mediaType) {
            MediaType.LIVE_TV -> xtreamService.getLiveCategories(credentials)
            MediaType.MOVIE -> xtreamService.getVodCategories(credentials)
            MediaType.SERIES -> xtreamService.getSeriesCategories(credentials)
        }
        result.getOrNull()?.let { categories ->
            categoryCache[key] = CachedEntry(categories, System.currentTimeMillis())
        }
        return result
    }

    private suspend fun fetchLiveContent(
        credentials: XtreamCredentials,
        categoryId: String?,
        categoryMap: Map<String, String>,
        forceRefresh: Boolean
    ): Result<List<LiveChannel>> {
        val key = cacheKey(credentials, MediaType.LIVE_TV, categoryId)
        if (!forceRefresh) {
            channelCache[key]?.takeIf { it.isFresh(CONTENT_CACHE_TTL_MS) }?.let {
                return Result.success(it.value)
            }
        }
        val result = xtreamService.getLiveStreams(credentials, categoryId, categoryMap)
        result.getOrNull()?.let { items ->
            channelCache[key] = CachedEntry(items, System.currentTimeMillis())
        }
        return result
    }

    private suspend fun fetchVodContent(
        credentials: XtreamCredentials,
        mediaType: MediaType,
        categoryId: String?,
        categoryMap: Map<String, String>,
        forceRefresh: Boolean
    ): Result<List<VodItem>> {
        val key = cacheKey(credentials, mediaType, categoryId)
        if (!forceRefresh) {
            vodCache[key]?.takeIf { it.isFresh(CONTENT_CACHE_TTL_MS) }?.let {
                return Result.success(it.value)
            }
        }
        val result = when (mediaType) {
            MediaType.SERIES -> xtreamService.getSeriesStreams(credentials, categoryId, categoryMap)
            else -> xtreamService.getVodStreams(credentials, categoryId, categoryMap)
        }
        result.getOrNull()?.let { items ->
            vodCache[key] = CachedEntry(items, System.currentTimeMillis())
        }
        return result
    }

    /**
     * Loads one media type category by category. See [loadXtreamContent].
     * [publish] is invoked on [Dispatchers.Default] with deduplicated
     * snapshots in category order; it must only update StateFlows.
     */
    private suspend fun <T> loadContentProgressively(
        mediaType: MediaType,
        categories: List<XtreamCategory>,
        oldItems: List<T>,
        fetchByCategory: suspend (XtreamCategory) -> Result<List<T>>,
        fetchAll: suspend () -> Result<List<T>>,
        idOf: (T) -> String,
        categoryIdOf: (T) -> String?,
        categoryNameOf: (T) -> String,
        publish: (List<T>) -> Unit
    ): Result<List<T>> {
        if (categories.isEmpty()) {
            // Panel without categories: single unfiltered call.
            val result = fetchAll()
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            return result.onSuccess { items ->
                withContext(Dispatchers.Default) { publish(items.distinctBy(idOf)) }
            }
        }

        val publishIncrementally = oldItems.isEmpty()
        val itemsByCategory = mutableMapOf<String, List<T>>()
        val mergeMutex = Mutex()
        var successCount = 0
        var firstError: Throwable? = null

        fun snapshot(): List<T> =
            categories.flatMap { itemsByCategory[it.categoryId].orEmpty() }.distinctBy(idOf)

        coroutineScope {
            val semaphore = Semaphore(MAX_PARALLEL_CATEGORY_REQUESTS)
            categories.forEach { category ->
                launch {
                    val key = categoryKey(mediaType, category.categoryId)
                    val result = semaphore.withPermit {
                        _loadingCategoryKeys.update { it + key }
                        try {
                            fetchByCategory(category)
                        } finally {
                            _loadingCategoryKeys.update { it - key }
                        }
                    }
                    result.exceptionOrNull()?.let { if (it is CancellationException) throw it }

                    withContext(Dispatchers.Default) {
                        mergeMutex.withLock {
                            if (result.isSuccess) {
                                successCount++
                                itemsByCategory[category.categoryId] = result.getOrDefault(emptyList())
                                _loadedCategoryKeys.update { it + key }
                            } else {
                                if (firstError == null) firstError = result.exceptionOrNull()
                                // Keep this category's previous items on refresh failure.
                                itemsByCategory[category.categoryId] = oldItems.filter { item ->
                                    categoryIdOf(item) == category.categoryId ||
                                        (categoryIdOf(item) == null &&
                                            categoryNameOf(item).equals(category.categoryName, ignoreCase = true))
                                }
                            }
                            if (publishIncrementally) publish(snapshot())
                        }
                    }
                }
            }
        }

        val finalItems = withContext(Dispatchers.Default) { snapshot().also(publish) }
        return if (successCount > 0) {
            Result.success(finalItems)
        } else {
            Result.failure(firstError ?: IOException("Échec du chargement du catalogue"))
        }
    }

    fun hasSavedXtreamCredentials(): Boolean {
        return _xtreamCredentials.value != null || xtreamPreferencesManager?.getSavedCredentials() != null
    }

    suspend fun refreshXtreamCatalog(): Result<Unit> {
        val creds = _xtreamCredentials.value ?: xtreamPreferencesManager?.getSavedCredentials()
            ?: return Result.failure(IllegalStateException("Aucun identifiant Xtream enregistré"))

        val authResult = xtreamService.authenticate(creds)
        if (authResult.isSuccess) {
            val accountInfo = authResult.getOrThrow()
            _xtreamAccountInfo.value = accountInfo
            _xtreamCredentials.value = creds
            _isXtreamAuthenticated.value = true

            xtreamPreferencesManager?.saveAccountMeta(
                accountInfo.expDateFormatted,
                accountInfo.maxConnections,
                accountInfo.status
            )

            _currentSubscriber.value = xtreamSubscriberProfile(creds, accountInfo)
        } else {
            val authErr = authResult.exceptionOrNull()
            if (authErr is SecurityException || authErr is IllegalStateException) {
                return Result.failure(authErr)
            }
        }

        // Manual refresh always bypasses the cache so new provider content shows up.
        return loadXtreamContent(creds, forceRefresh = true)
    }

    suspend fun getSeriesInfo(seriesId: String): Result<SeriesDetails> {
        val creds = _xtreamCredentials.value ?: xtreamPreferencesManager?.getSavedCredentials()
            ?: return Result.failure(IllegalStateException("Aucun compte Xtream connecté"))
        return xtreamService.getSeriesInfo(creds, seriesId)
    }

    fun logoutXtream() {
        val user = _xtreamCredentials.value?.username ?: "subscriber"
        _isXtreamAuthenticated.value = false
        _xtreamCredentials.value = null
        _xtreamAccountInfo.value = null
        _currentSubscriber.value = null
        // Empty state: nothing from the previous account stays visible/cached.
        _channels.value = emptyList()
        _vodItems.value = emptyList()
        _liveCategories.value = emptyList()
        _vodCategories.value = emptyList()
        _seriesCategories.value = emptyList()
        _loadedCategoryKeys.value = emptySet()
        _loadingCategoryKeys.value = emptySet()
        _catalogLastUpdatedAtMs.value = null
        catalogAccountKey = null
        clearXtreamCatalogCache()
        xtreamPreferencesManager?.clearCredentials()
        logActivity(user, "Xtream Codes account disconnected", "SUCCESS", "XTREAM", user)
    }

    fun restoreSavedXtreamSession(): XtreamCredentials? {
        val saved = xtreamPreferencesManager?.getSavedCredentials()
        if (saved != null) {
            _xtreamCredentials.value = saved
            val (expDate, maxCons, status) = xtreamPreferencesManager?.getSavedAccountMeta() ?: Triple(null, 1, null)
            if (expDate != null && status != null) {
                _xtreamAccountInfo.value = XtreamAccountInfo(
                    username = saved.username,
                    status = status,
                    expDateUnix = null,
                    expDateFormatted = expDate,
                    isTrial = false,
                    activeConnections = 0,
                    maxConnections = maxCons,
                    serverProtocol = "http",
                    serverUrl = saved.serverUrl,
                    serverPort = "80",
                    timezone = "UTC"
                )
            }
        }
        return saved
    }
}
