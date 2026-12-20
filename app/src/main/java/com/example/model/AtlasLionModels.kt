package com.example.model

enum class UserRole {
    SUBSCRIBER
}

enum class AdminRole {
    SUPER_ADMIN,
    ADMINISTRATOR,
    CLIENT_MANAGER,
    CONTENT_MANAGER,
    SUPPORT
}

enum class AccountStatus {
    ACTIVE,
    SUSPENDED,
    EXPIRED
}

enum class SubscriptionStatus {
    ACTIVE,
    EXPIRED,
    SUSPENDED,
    CANCELLED
}

enum class DevicePlatform {
    ANDROID,
    WEB,
    IOS,
    ANDROID_TV
}

enum class ProviderType {
    XTREAM,
    M3U,
    STALKER,
    DIRECT
}

enum class ProviderStatusType {
    ONLINE,
    DEGRADED,
    STANDBY,
    OFFLINE
}

enum class StreamQuality {
    FHD_1080P,
    UHD_4K,
    HD_720P
}

enum class MediaType {
    LIVE_TV,
    MOVIE,
    SERIES
}

// ==========================================
// 1. USERS & SUBSCRIBERS
// ==========================================
data class UserProfile(
    val id: String,
    val username: String = "",
    val email: String,
    val displayName: String = "",
    val status: AccountStatus = AccountStatus.ACTIVE,
    val activeSubscriptionId: String? = null,
    val role: UserRole = UserRole.SUBSCRIBER,
    val subscriptionTier: String = "",
    val expiryDate: String = "",
    val activeDevices: Int = 1,
    val maxDevices: Int = 3,
    val isAutoRenew: Boolean = true,
    val createdAt: String = "2025-01-01T00:00:00Z",
    val updatedAt: String = "2025-01-01T00:00:00Z"
)

// ==========================================
// 2. ADMINISTRATORS
// ==========================================
data class AdminUser(
    val id: String,
    val email: String,
    val displayName: String,
    val role: AdminRole,
    val status: AccountStatus = AccountStatus.ACTIVE,
    val createdAt: String = "2025-01-01T00:00:00Z",
    val updatedAt: String = "2025-01-01T00:00:00Z"
)

// ==========================================
// 3. ROLES & PERMISSIONS
// ==========================================
data class RoleDefinition(
    val id: String,
    val name: String,
    val description: String,
    val permissions: List<String>,
    val isSystem: Boolean = true
)

// ==========================================
// 4. SUBSCRIPTIONS
// ==========================================
data class Subscription(
    val id: String,
    val userId: String,
    val packageId: String,
    val packageName: String,
    val status: SubscriptionStatus,
    val startDate: String,
    val endDate: String,
    val autoRenew: Boolean = true,
    val maxDevices: Int = 2,
    val paymentReference: String = "",
    val createdAt: String = "2025-01-01T00:00:00Z",
    val updatedAt: String = "2025-01-01T00:00:00Z"
)

// ==========================================
// 5. PACKAGES (1, 3, 6, 12 Months & Custom)
// ==========================================
data class PackagePlan(
    val id: String,
    val name: String,
    val durationMonths: Int,
    val durationDays: Int,
    val maxDevices: Int,
    val priceUsd: Double,
    val allowedCategories: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val isFeatured: Boolean = false,
    val features: List<String> = emptyList()
)

// ==========================================
// 6. PROVIDERS (Shielded Architecture)
// ==========================================
data class Provider(
    val id: String,
    val name: String,
    val status: ProviderStatusType,
    val serverType: ProviderType,
    val maxConnections: Int,
    val latencyMs: Int,
    val uptimePercent: Double,
    val updatedAt: String = "2025-01-01T00:00:00Z"
)

// Backwards-compatible provider status model for UI dashboards
typealias ProviderStatus = Provider

data class SecureProviderConfig(
    val id: String,
    val providerId: String,
    val username: String,
    val maskedToken: String,
    val endpointHost: String,
    val isEncrypted: Boolean = true
)

// ==========================================
// 7. CHANNELS (Live TV)
// ==========================================
data class LiveChannel(
    val id: String,
    val number: Int,
    val name: String,
    val category: String,
    val currentProgram: String,
    val nextProgram: String,
    val quality: StreamQuality = StreamQuality.FHD_1080P,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val logoUrl: String? = null,
    val isPublished: Boolean = true,
    val providerId: String? = null,
    val streamUrl: String? = null,
    /** Xtream `category_id` this channel was loaded from, when known. */
    val categoryId: String? = null
)

// ==========================================
// 8. MOVIES & VOD ITEMS
// ==========================================
data class VodItem(
    val id: String,
    val title: String,
    val category: String,
    val type: MediaType,
    val rating: String,
    val year: Int,
    val duration: String,
    val quality: StreamQuality = StreamQuality.UHD_4K,
    val description: String,
    val isFavorite: Boolean = false,
    val episodesCount: Int? = null,
    val isPublished: Boolean = true,
    /** Poster URL: Xtream `movie_image`/`stream_icon` for movies, `cover` for series. */
    val posterUrl: String? = null,
    val streamUrl: String? = null,
    /** Xtream `category_id` this item was loaded from, when known. */
    val categoryId: String? = null,
    val backdropUrl: String? = null
)

// ==========================================
// 9, 10, 11. SERIES, SEASONS & EPISODES
// ==========================================
data class SeriesItem(
    val id: String,
    val title: String,
    val category: String,
    val releaseYear: Int,
    val seasonsCount: Int,
    val totalEpisodes: Int,
    val rating: String,
    val description: String,
    val isPublished: Boolean = true,
    /** Poster URL from Xtream `cover` (fallbacks: `stream_icon`, `movie_image`). */
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val categoryId: String? = null
)

data class SeriesSeason(
    val id: String,
    val seriesId: String,
    val seasonNumber: Int,
    val title: String,
    val episodesCount: Int,
    val releaseYear: Int = 2024,
    val coverUrl: String? = null
)

data class SeriesEpisode(
    val id: String,
    val seriesId: String,
    val seasonId: String,
    val episodeNumber: Int,
    val title: String,
    val durationMinutes: Int,
    val description: String,
    val isPublished: Boolean = true,
    val streamUrl: String? = null,
    val containerExtension: String = "mp4",
    val rating: String? = null,
    /** Episode still URL from Xtream episode `info.movie_image`/`info.cover`, when provided. */
    val posterUrl: String? = null
)

data class SeriesDetails(
    val seriesId: String,
    val title: String,
    val coverUrl: String?,
    val backdropUrl: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val rating: String?,
    val releaseDate: String?,
    val seasons: List<SeriesSeason>,
    val episodesBySeason: Map<Int, List<SeriesEpisode>>
)

// ==========================================
// 12. CATEGORIES
// ==========================================
data class MediaCategory(
    val id: String,
    val name: String,
    val slug: String,
    val mediaType: MediaType,
    val icon: String = "tv",
    val displayOrder: Int = 0,
    val isEnabled: Boolean = true
)

// ==========================================
// 13. FAVORITES
// ==========================================
data class FavoriteItem(
    val id: String,
    val userId: String,
    val itemId: String,
    val itemType: MediaType,
    val addedAt: String
)

// ==========================================
// 14. WATCH HISTORY
// ==========================================
data class WatchHistoryEntry(
    val id: String,
    val userId: String,
    val itemId: String,
    val itemType: MediaType,
    val progressSeconds: Long,
    val totalDurationSeconds: Long,
    val completed: Boolean = false,
    val lastWatchedAt: String
)

// ==========================================
// 15. DEVICES
// ==========================================
data class DeviceSession(
    val id: String,
    val userId: String,
    val deviceId: String,
    val deviceName: String,
    val platform: DevicePlatform,
    val lastActiveAt: String,
    val ipAddress: String,
    val isRevoked: Boolean = false,
    val registeredAt: String
)

// ==========================================
// 16. APP SETTINGS
// ==========================================
data class PlatformSettings(
    val id: String = "global",
    val maintenanceMode: Boolean = false,
    val minSupportedVersion: String = "1.0.0",
    val announcementTitle: String = "Welcome to ATLAS LION",
    val announcementMessage: String = "Connect your own Xtream Codes account to load your catalog.",
    val supportEmail: String = "",
    val allowNewRegistrations: Boolean = true,
    val updatedAt: String = "2025-01-01T00:00:00Z"
)

// ==========================================
// 17. MEDIA ASSETS
// ==========================================
data class MediaAsset(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val publicUrl: String,
    val uploadedBy: String,
    val createdAt: String
)

// ==========================================
// 18. AUDIT / ACTIVITY LOGS
// ==========================================
data class AuditLogEntry(
    val id: String,
    val timestamp: String,
    val user: String,
    val action: String,
    val status: String,
    val resourceType: String = "USER",
    val resourceId: String = "",
    val details: String = ""
)

// ==========================================
// 19. CONNECTION LOGS
// ==========================================
data class ConnectionLogEntry(
    val id: String,
    val userId: String,
    val deviceId: String,
    val ipAddress: String,
    val eventType: String,
    val timestamp: String
)

// ==========================================
// ROUTING
// ==========================================
sealed class AtlasRoute(val routeId: String, val title: String) {
    // Client routes
    object Home : AtlasRoute("home", "Home")
    object LiveTv : AtlasRoute("live", "Live TV")
    object Movies : AtlasRoute("movies", "Movies")
    object Series : AtlasRoute("series", "Series")
    object Favorites : AtlasRoute("favorites", "Favorites")
    object Search : AtlasRoute("search", "Search")
    object History : AtlasRoute("history", "Watch History")
    object Profile : AtlasRoute("profile", "Profile")
    object Settings : AtlasRoute("settings", "Settings")
    object Login : AtlasRoute("login", "Sign In")
    object XtreamLogin : AtlasRoute("xtream_login", "Xtream Codes")
    object Distribution : AtlasRoute("distribution", "Distribution & APK")

    // Admin routes
    object AdminDashboard : AtlasRoute("admin", "Admin Console")
    object AdminClients : AtlasRoute("admin_clients", "Subscribers")
    object AdminPackages : AtlasRoute("admin_packages", "Packages")
    object AdminProviders : AtlasRoute("admin_providers", "Providers")
    object AdminLogs : AtlasRoute("admin_logs", "Audit Logs")
}

// ==========================================
// 20. XTREAM CODES PROTOCOL MODELS
// ==========================================
data class XtreamCredentials(
    val serverUrl: String,
    val username: String,
    val password: String,
    val rememberMe: Boolean = true
)

data class XtreamAccountInfo(
    val username: String,
    val status: String,
    val expDateUnix: Long?,
    val expDateFormatted: String,
    val isTrial: Boolean,
    val activeConnections: Int,
    val maxConnections: Int,
    val serverProtocol: String,
    val serverUrl: String,
    val serverPort: String,
    val timezone: String
)

data class XtreamCategory(
    val categoryId: String,
    val categoryName: String,
    val parentId: Int = 0
)

data class XtreamLiveStream(
    val num: Int,
    val name: String,
    val streamType: String,
    val streamId: Int,
    val streamIcon: String?,
    val epgChannelId: String?,
    val added: String?,
    val categoryId: String?,
    val customSid: String?,
    val tvArchive: Int = 0,
    val directSource: String = ""
)

data class XtreamVodStream(
    val num: Int,
    val name: String,
    val streamType: String,
    val streamId: Int,
    val streamIcon: String?,
    val rating: String?,
    val rating5Based: Double? = null,
    val added: String?,
    val categoryId: String?,
    val containerExtension: String? = "mp4",
    val customSid: String?,
    val directSource: String = "",
    /** Xtream `movie_image`, when the panel provides it alongside `stream_icon`. */
    val movieImage: String? = null
)

data class XtreamSeriesStream(
    val num: Int,
    val name: String,
    val seriesId: Int,
    val cover: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val releaseDate: String?,
    val lastModified: String?,
    val rating: String?,
    val rating5Based: Double? = null,
    val categoryId: String?,
    val backdropUrl: String? = null
)

