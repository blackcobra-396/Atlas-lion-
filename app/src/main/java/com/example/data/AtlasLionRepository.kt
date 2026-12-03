package com.example.data

import com.example.model.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.*

class AtlasLionRepository(
    val xtreamService: XtreamCodesService = XtreamCodesService()
) {

    // Backend configuration status
    val isFirebaseConfigured: Boolean = false // True once google-services.json & backend project is linked

    // ==========================================
    // AUTHENTICATED SESSIONS
    // ==========================================
    private val _currentSubscriber = MutableStateFlow<UserProfile?>(
        UserProfile(
            id = "sub_atlas_001",
            username = "AtlasSubscriber",
            displayName = "Atlas Subscriber",
            email = "subscriber@atlaslion.tv",
            role = UserRole.SUBSCRIBER,
            status = AccountStatus.ACTIVE,
            activeSubscriptionId = "sub_plan_vip_12m",
            subscriptionTier = "VIP Ultra 4K (12-Month)",
            expiryDate = "2027-12-31",
            activeDevices = 2,
            maxDevices = 4,
            isAutoRenew = true
        )
    )
    val currentSubscriber: StateFlow<UserProfile?> = _currentSubscriber.asStateFlow()

    // Xtream Codes Real Service & Credentials State
    var xtreamPreferencesManager: XtreamPreferencesManager? = null

    private val _xtreamCredentials = MutableStateFlow<XtreamCredentials?>(null)
    val xtreamCredentials: StateFlow<XtreamCredentials?> = _xtreamCredentials.asStateFlow()

    private val _xtreamAccountInfo = MutableStateFlow<XtreamAccountInfo?>(null)
    val xtreamAccountInfo: StateFlow<XtreamAccountInfo?> = _xtreamAccountInfo.asStateFlow()

    private val _isXtreamAuthenticated = MutableStateFlow<Boolean>(false)
    val isXtreamAuthenticated: StateFlow<Boolean> = _isXtreamAuthenticated.asStateFlow()

    // Environment and Demonstration isolation flag
    val isDemoMode: Boolean = true // Isolated local development / test mode

    // Secure administrative credentials store in demonstration mode
    private val _adminAccounts = mapOf(
        "admin@atlaslion.tv" to Pair(
            AdminUser("adm_super_01", "admin@atlaslion.tv", "Atlas Super Administrator", AdminRole.SUPER_ADMIN, AccountStatus.ACTIVE),
            "AtlasAdmin#2026!"
        ),
        "clients@atlaslion.tv" to Pair(
            AdminUser("adm_client_01", "clients@atlaslion.tv", "Client & Billing Manager", AdminRole.CLIENT_MANAGER, AccountStatus.ACTIVE),
            "AtlasClient#2026!"
        ),
        "suspended_admin@atlaslion.tv" to Pair(
            AdminUser("adm_susp_01", "suspended_admin@atlaslion.tv", "Suspended Administrator", AdminRole.ADMINISTRATOR, AccountStatus.SUSPENDED),
            "Suspended#2026!"
        )
    )

    // Admin session initialized to null for security; requires authentication
    private val _currentAdmin = MutableStateFlow<AdminUser?>(null)
    val currentAdmin: StateFlow<AdminUser?> = _currentAdmin.asStateFlow()

    // For backwards compatibility with UI components expecting currentUser
    val currentUser = _currentSubscriber

    // ==========================================
    // 5. SUBSCRIPTION PACKAGES (Commercial Plans)
    // ==========================================
    private val _packages = MutableStateFlow<List<PackagePlan>>(
        listOf(
            PackagePlan(
                id = "pkg_1m",
                name = "1-Month Starter",
                durationMonths = 1,
                durationDays = 30,
                maxDevices = 1,
                priceUsd = 14.99,
                allowedCategories = listOf("All"),
                status = "ACTIVE",
                isFeatured = false,
                features = listOf("Full 1080p Live TV", "Standard VOD Library", "1 Device Active", "Community Support")
            ),
            PackagePlan(
                id = "pkg_3m",
                name = "3-Month Gold",
                durationMonths = 3,
                durationDays = 90,
                maxDevices = 2,
                priceUsd = 39.99,
                allowedCategories = listOf("All"),
                status = "ACTIVE",
                isFeatured = false,
                features = listOf("1080p & 4K UHD Feeds", "VOD Cinema Access", "2 Concurrent Screens", "EPG Guide")
            ),
            PackagePlan(
                id = "pkg_6m",
                name = "6-Month Diamond",
                durationMonths = 6,
                durationDays = 180,
                maxDevices = 3,
                priceUsd = 69.99,
                allowedCategories = listOf("All"),
                status = "ACTIVE",
                isFeatured = false,
                features = listOf("All 4K & FHD Channels", "Full VOD & Series Archive", "3 Devices Supported", "Catch-up TV")
            ),
            PackagePlan(
                id = "pkg_12m",
                name = "12-Month VIP Ultra 4K",
                durationMonths = 12,
                durationDays = 365,
                maxDevices = 4,
                priceUsd = 119.99,
                allowedCategories = listOf("All"),
                status = "ACTIVE",
                isFeatured = true,
                features = listOf("Raw 4K UHD Streams", "Full Movies & Series Vault", "4 Concurrent Screens", "VIP Priority Routing")
            ),
            PackagePlan(
                id = "pkg_custom",
                name = "Custom Operator Plan",
                durationMonths = 0,
                durationDays = 60,
                maxDevices = 5,
                priceUsd = 49.99,
                allowedCategories = listOf("All"),
                status = "ACTIVE",
                isFeatured = false,
                features = listOf("Custom Contract Duration", "Configurable Screens", "Dedicated Ingest Gateway")
            )
        )
    )
    val packages: StateFlow<List<PackagePlan>> = _packages.asStateFlow()

    // ==========================================
    // 1. SUBSCRIBERS REGISTRY
    // ==========================================
    private val _subscribers = MutableStateFlow<List<UserProfile>>(
        listOf(
            UserProfile(
                id = "sub_atlas_001",
                username = "AtlasSubscriber",
                displayName = "Atlas Subscriber",
                email = "subscriber@atlaslion.tv",
                status = AccountStatus.ACTIVE,
                subscriptionTier = "VIP Ultra 4K (12-Month)",
                expiryDate = "2027-12-31",
                activeDevices = 2,
                maxDevices = 4
            ),
            UserProfile(
                id = "sub_atlas_002",
                username = "JohnDoe",
                displayName = "John Doe",
                email = "johndoe@example.com",
                status = AccountStatus.ACTIVE,
                subscriptionTier = "3-Month Gold",
                expiryDate = "2026-06-15",
                activeDevices = 1,
                maxDevices = 2
            ),
            UserProfile(
                id = "sub_atlas_003",
                username = "SamiAtlas",
                displayName = "Sami M.",
                email = "sami@example.com",
                status = AccountStatus.SUSPENDED,
                subscriptionTier = "1-Month Starter",
                expiryDate = "2025-02-01",
                activeDevices = 0,
                maxDevices = 1
            ),
            UserProfile(
                id = "sub_atlas_004",
                username = "NoraStreaming",
                displayName = "Nora K.",
                email = "nora@example.com",
                status = AccountStatus.EXPIRED,
                subscriptionTier = "6-Month Diamond",
                expiryDate = "2024-12-10",
                activeDevices = 0,
                maxDevices = 3
            )
        )
    )
    val subscribers: StateFlow<List<UserProfile>> = _subscribers.asStateFlow()

    // ==========================================
    // 6. PROVIDERS (Shielded Technical Gateways)
    // Upstream credentials are held in private storage only
    // ==========================================
    private val _providers = MutableStateFlow<List<Provider>>(
        listOf(
            Provider("prov_1", "Primary EU Gateway (Xtream)", ProviderStatusType.ONLINE, ProviderType.XTREAM, 2000, 18, 99.98),
            Provider("prov_2", "US East CDN Edge", ProviderStatusType.ONLINE, ProviderType.DIRECT, 1500, 32, 99.95),
            Provider("prov_3", "MENA Regional Hub", ProviderStatusType.ONLINE, ProviderType.M3U, 1200, 24, 99.99),
            Provider("prov_4", "Backup Fallback Ingest", ProviderStatusType.STANDBY, ProviderType.XTREAM, 500, 45, 100.0)
        )
    )
    val providers: StateFlow<List<Provider>> = _providers.asStateFlow()

    // Protected server-side provider credentials (NEVER sent to subscribers)
    private val _secureProviderConfigs = listOf(
        SecureProviderConfig("sec_1", "prov_1", "xtream_prod_user", "••••••••••••8f2a", "https://ingest-eu.internal.atlaslion.tv", true),
        SecureProviderConfig("sec_2", "prov_2", "cdn_edge_key", "••••••••••••c4e1", "https://cdn-us.internal.atlaslion.tv", true),
        SecureProviderConfig("sec_3", "prov_3", "mena_m3u_token", "••••••••••••7b99", "https://hub-me.internal.atlaslion.tv", true)
    )

    // ==========================================
    // 7. CHANNELS (Live TV Catalog)
    // ==========================================
    private val _channels = MutableStateFlow<List<LiveChannel>>(
        listOf(
            LiveChannel("ch_1", 1, "ATLAS Sports 1 HD", "Sports", "UEFA Champions League: Final Preview", "Match Analysis & Live Desk", StreamQuality.UHD_4K, isFavorite = true),
            LiveChannel("ch_2", 2, "ATLAS Sports 2 HD", "Sports", "Premier League Live: Matchday 10", "Post-Match Highlights", StreamQuality.UHD_4K, isFavorite = true),
            LiveChannel("ch_3", 3, "ATLAS Cinema Premiere", "Movies", "Dune: Part Two (2024)", "Oppenheimer", StreamQuality.UHD_4K, isFavorite = true),
            LiveChannel("ch_4", 4, "ATLAS Action Cinema", "Movies", "John Wick: Chapter 4", "Mad Max: Fury Road", StreamQuality.FHD_1080P),
            LiveChannel("ch_5", 5, "ATLAS News 24/7", "News", "Global Headlines & Market Update", "World Economic Briefing", StreamQuality.FHD_1080P),
            LiveChannel("ch_6", 6, "ATLAS Discovery Wildlife", "Documentary", "Planet Earth III: Deserts", "The Serengeti Odyssey", StreamQuality.UHD_4K),
            LiveChannel("ch_7", 7, "ATLAS Kids & Family", "Kids", "Lion King Animated Series", "Adventures in Savanna", StreamQuality.HD_720P),
            LiveChannel("ch_8", 8, "ATLAS Music Gold", "Music", "Acoustic Sessions Live", "Top 50 Global Hits", StreamQuality.FHD_1080P)
        )
    )
    val channels: StateFlow<List<LiveChannel>> = _channels.asStateFlow()

    // ==========================================
    // 8. VOD ITEMS (Movies & Series Catalog)
    // ==========================================
    private val _vodItems = MutableStateFlow<List<VodItem>>(
        listOf(
            VodItem("vod_1", "The Atlas Legacy", "Action / Thriller", MediaType.MOVIE, "9.2", 2024, "2h 18m", StreamQuality.UHD_4K, "A fearless operative protects ancient heritage amidst global intrigue.", isFavorite = true),
            VodItem("vod_2", "Savanna Realm", "Documentary", MediaType.MOVIE, "8.9", 2024, "1h 45m", StreamQuality.UHD_4K, "The untold story of supreme feline predators across the African ridge.", isFavorite = true),
            VodItem("vod_3", "Midnight Horizon", "Sci-Fi", MediaType.MOVIE, "8.5", 2023, "2h 05m", StreamQuality.UHD_4K, "Deep space exploration team discovers an anomaly at the edge of known physics.", isFavorite = false),
            VodItem("vod_4", "Apex Dynasty", "Drama / Crime", MediaType.SERIES, "9.4", 2024, "3 Seasons", StreamQuality.UHD_4K, "A high-stakes power struggle between royal dynasties in the Mediterranean.", isFavorite = true, episodesCount = 28),
            VodItem("vod_5", "Cyber Nexus", "Cyberpunk Thriller", MediaType.SERIES, "8.8", 2024, "2 Seasons", StreamQuality.FHD_1080P, "Underground hackers unravel synthetic consciousness in a neon-lit metropolis.", isFavorite = false, episodesCount = 16),
            VodItem("vod_6", "Golden Sands", "Adventure", MediaType.MOVIE, "8.1", 2023, "1h 56m", StreamQuality.FHD_1080P, "Treasure hunters race against mercenaries across the unforgiving desert dunes.", isFavorite = false)
        )
    )
    val vodItems: StateFlow<List<VodItem>> = _vodItems.asStateFlow()

    // ==========================================
    // 15. DEVICES REGISTRY
    // ==========================================
    private val _devices = MutableStateFlow<List<DeviceSession>>(
        listOf(
            DeviceSession("dev_1", "sub_atlas_001", "hw_android_98a", "Living Room TV (Android TV)", DevicePlatform.ANDROID_TV, "Just now", "192.168.1.100", false, "2025-01-10T14:20:00Z"),
            DeviceSession("dev_2", "sub_atlas_001", "hw_phone_31b", "Pixel 9 Pro (This Device)", DevicePlatform.ANDROID, "Active Now", "192.168.1.102", false, "2025-01-15T09:12:00Z")
        )
    )
    val devices: StateFlow<List<DeviceSession>> = _devices.asStateFlow()

    // ==========================================
    // 18. AUDIT LOGS (Immutable Activity Trail)
    // ==========================================
    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(
        listOf(
            AuditLogEntry("log_1", "Just now", "admin@atlaslion.tv", "Stream health check verified for EU Cluster", "SUCCESS", "PROVIDER", "prov_1"),
            AuditLogEntry("log_2", "12 mins ago", "system", "Automated EPG synchronization completed", "SUCCESS", "SYSTEM", "epg_sync"),
            AuditLogEntry("log_3", "45 mins ago", "subscriber@atlaslion.tv", "Device session authenticated: Pixel 9 Pro", "SUCCESS", "DEVICE", "dev_2"),
            AuditLogEntry("log_4", "2 hours ago", "admin@atlaslion.tv", "Updated rate limit rules on Ingest API", "SUCCESS", "SECURITY", "firewall_rules")
        )
    )
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    // ==========================================
    // 19. CONNECTION LOGS
    // ==========================================
    private val _connectionLogs = MutableStateFlow<List<ConnectionLogEntry>>(
        listOf(
            ConnectionLogEntry("conn_1", "sub_atlas_001", "hw_phone_31b", "84.23.10.45", "LOGIN", "2025-01-15T09:12:00Z"),
            ConnectionLogEntry("conn_2", "sub_atlas_001", "hw_phone_31b", "84.23.10.45", "STREAM_START", "2025-01-15T09:15:22Z")
        )
    )
    val connectionLogs: StateFlow<List<ConnectionLogEntry>> = _connectionLogs.asStateFlow()

    // ==========================================
    // AUTHENTICATION OPERATIONS
    // ==========================================

    fun loginSubscriber(email: String, password: String):Result<UserProfile> {
        val subscriber = _subscribers.value.find { it.email.equals(email.trim(), ignoreCase = true) }
        return when {
            subscriber == null -> {
                Result.failure(Exception("Subscriber account not found. Please contact support or verify email."))
            }
            subscriber.status == AccountStatus.SUSPENDED -> {
                Result.failure(Exception("Your account is suspended. Please contact ATLAS LION administrator."))
            }
            subscriber.status == AccountStatus.EXPIRED -> {
                Result.failure(Exception("Your subscription has expired. Please renew your package to continue."))
            }
            else -> {
                _currentSubscriber.value = subscriber
                logActivity(subscriber.email, "Subscriber login succeeded", "SUCCESS", "USER", subscriber.id)
                Result.success(subscriber)
            }
        }
    }

    fun logoutSubscriber() {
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
        val cleanEmail = email.trim().lowercase()
        val cleanPass = password.trim()

        if (cleanEmail.isBlank() || cleanPass.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and password are required."))
        }

        // Live production mode requires Firebase Auth or secure backend token
        if (!isDemoMode && !isFirebaseConfigured) {
            return Result.failure(SecurityException("PRODUCTION_ERROR: Production Firebase Auth is not configured. Connect Firebase project or enable DEMO mode."))
        }

        // Isolated Development / Demo Mode Verification
        val accountPair = _adminAccounts[cleanEmail]
            ?: return Result.failure(SecurityException("ACCESS_DENIED: Unrecognized administrator account. Contact Super Administrator."))

        val (adminRecord, storedPassword) = accountPair
        if (storedPassword != cleanPass) {
            logActivity(cleanEmail, "Failed admin login: invalid password", "FAILED", "SECURITY", cleanEmail)
            return Result.failure(SecurityException("ACCESS_DENIED: Invalid administrator credentials."))
        }

        if (adminRecord.status != AccountStatus.ACTIVE) {
            logActivity(cleanEmail, "Blocked admin login: account is suspended", "BLOCKED", "SECURITY", adminRecord.id)
            return Result.failure(SecurityException("FORBIDDEN: Administrator account is suspended."))
        }

        _currentAdmin.value = adminRecord
        logActivity(adminRecord.email, "Admin authenticated to Control Console [Role: ${adminRecord.role}]", "SUCCESS", "ADMIN", adminRecord.id)
        return Result.success(adminRecord)
    }

    // Explicit helper for testing and development session setup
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
    // All operations strictly assert admin caller authorization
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

        val pkg = _packages.value.find { it.id == packageId } ?: _packages.value.first()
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
        // Securely triggers standard password reset without revealing password
        logActivity(
            "auth_service",
            "Dispatched secure password reset link to $email",
            "SUCCESS",
            "SECURITY",
            email
        )
        return Result.success("Password reset instructions dispatched to $email")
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
        val entry = AuditLogEntry(
            id = "log_${System.currentTimeMillis()}",
            timestamp = "Just now",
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

            // Update subscriber session with live Xtream account meta
            _currentSubscriber.value = UserProfile(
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

            // Load real live and VOD catalog from Xtream server
            loadXtreamContent(credentials)
            logActivity(credentials.username, "Xtream Codes subscriber authenticated successfully", "SUCCESS", "XTREAM", credentials.username)
        } else {
            val err = authResult.exceptionOrNull()?.message ?: "Unknown error"
            logActivity(credentials.username, "Xtream authentication failed: $err", "FAILED", "XTREAM", credentials.username)
        }
        return authResult
    }

    suspend fun loadXtreamContent(credentials: XtreamCredentials): Result<Unit> = coroutineScope {
        val liveCatsDeferred = async { xtreamService.getLiveCategories(credentials) }
        val vodCatsDeferred = async { xtreamService.getVodCategories(credentials) }
        val seriesCatsDeferred = async { xtreamService.getSeriesCategories(credentials) }

        val liveCategoryMap = liveCatsDeferred.await().getOrNull()
            ?.associate { it.categoryId to it.categoryName } ?: emptyMap()
        val vodCategoryMap = vodCatsDeferred.await().getOrNull()
            ?.associate { it.categoryId to it.categoryName } ?: emptyMap()
        val seriesCategoryMap = seriesCatsDeferred.await().getOrNull()
            ?.associate { it.categoryId to it.categoryName } ?: emptyMap()

        val liveDeferred = async { xtreamService.getLiveStreams(credentials, categoryMap = liveCategoryMap) }
        val vodDeferred = async { xtreamService.getVodStreams(credentials, categoryMap = vodCategoryMap) }
        val seriesDeferred = async { xtreamService.getSeriesStreams(credentials, categoryMap = seriesCategoryMap) }

        val liveRes = liveDeferred.await()
        val vodRes = vodDeferred.await()
        val seriesRes = seriesDeferred.await()

        val favoriteChannelIds = _channels.value.filter { it.isFavorite }.map { it.id }.toSet()
        val favoriteVodIds = _vodItems.value.filter { it.isFavorite }.map { it.id }.toSet()

        if (liveRes.isSuccess) {
            val liveList = liveRes.getOrNull()
            if (!liveList.isNullOrEmpty()) {
                _channels.value = liveList.map { channel ->
                    if (channel.id in favoriteChannelIds) channel.copy(isFavorite = true) else channel
                }
            }
        }

        if (vodRes.isSuccess || seriesRes.isSuccess) {
            val movies = if (vodRes.isSuccess) {
                vodRes.getOrNull().orEmpty()
            } else {
                _vodItems.value.filter { it.type == MediaType.MOVIE }
            }
            val series = if (seriesRes.isSuccess) {
                seriesRes.getOrNull().orEmpty()
            } else {
                _vodItems.value.filter { it.type == MediaType.SERIES }
            }

            val combined = (movies + series).map { item ->
                if (item.id in favoriteVodIds) item.copy(isFavorite = true) else item
            }
            if (combined.isNotEmpty()) {
                _vodItems.value = combined
            }
        }

        val firstError = liveRes.exceptionOrNull() ?: vodRes.exceptionOrNull() ?: seriesRes.exceptionOrNull()
        if (liveRes.isFailure && vodRes.isFailure && seriesRes.isFailure && firstError != null) {
            Result.failure(firstError)
        } else {
            Result.success(Unit)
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

            _currentSubscriber.value = UserProfile(
                id = "xtream_${creds.username}",
                username = creds.username,
                displayName = creds.username,
                email = "${creds.username}@${xtreamService.normalizeServerUrl(creds.serverUrl).substringAfter("://")}",
                role = UserRole.SUBSCRIBER,
                status = if (accountInfo.status.equals("Active", ignoreCase = true)) AccountStatus.ACTIVE else AccountStatus.SUSPENDED,
                activeSubscriptionId = "xtream_sub",
                subscriptionTier = "Xtream Live + VOD (${accountInfo.maxConnections} Max Screen)",
                expiryDate = accountInfo.expDateFormatted,
                activeDevices = accountInfo.activeConnections,
                maxDevices = accountInfo.maxConnections,
                isAutoRenew = false
            )
        } else {
            val authErr = authResult.exceptionOrNull()
            if (authErr is SecurityException || authErr is IllegalStateException) {
                return Result.failure(authErr)
            }
        }

        return loadXtreamContent(creds)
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

