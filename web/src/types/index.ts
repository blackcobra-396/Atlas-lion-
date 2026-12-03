export type UserRole = 'SUBSCRIBER';

export type AdminRole = 
  | 'SUPER_ADMIN'
  | 'ADMINISTRATOR'
  | 'CLIENT_MANAGER'
  | 'CONTENT_MANAGER'
  | 'SUPPORT';

export type AccountStatus = 'ACTIVE' | 'SUSPENDED' | 'EXPIRED';

export type SubscriptionStatus = 'ACTIVE' | 'EXPIRED' | 'SUSPENDED' | 'CANCELLED';

export type DevicePlatform = 'ANDROID' | 'WEB' | 'IOS' | 'ANDROID_TV';

export type ProviderType = 'XTREAM' | 'M3U' | 'STALKER' | 'DIRECT';

export type ProviderStatusType = 'ONLINE' | 'DEGRADED' | 'STANDBY' | 'OFFLINE';

export type StreamResolution = '4K' | '1080p' | '720p';

// 1. User profile
export interface UserProfile {
  id: string;
  email: string;
  displayName: string;
  role: UserRole;
  status: AccountStatus;
  activeSubscriptionId?: string;
  subscriptionTier: string;
  expiresAt: string;
  activeDevices: number;
  maxDevices: number;
  createdAt: string;
  updatedAt: string;
}

// 2. Admin profile
export interface AdminUser {
  id: string;
  email: string;
  displayName: string;
  role: AdminRole;
  status: AccountStatus;
  createdAt: string;
  updatedAt: string;
}

// 3. Role definition
export interface RoleDefinition {
  id: string;
  name: string;
  description: string;
  permissions: string[];
  isSystem: boolean;
}

// 4. Subscription
export interface Subscription {
  id: string;
  userId: string;
  packageId: string;
  packageName: string;
  status: SubscriptionStatus;
  startDate: string;
  endDate: string;
  autoRenew: boolean;
  maxDevices: number;
  paymentReference: string;
  createdAt: string;
  updatedAt: string;
}

// 5. Commercial Package (1, 3, 6, 12 Months and Custom)
export interface PackagePlan {
  id: string;
  name: string;
  durationMonths: number;
  durationDays: number;
  maxDevices: number;
  priceUsd: number;
  allowedCategories: string[];
  status: 'ACTIVE' | 'ARCHIVED';
  isFeatured: boolean;
  features: string[];
}

// 6. Upstream Provider
export interface ProviderHealth {
  id: string;
  name: string;
  endpoint: string;
  status: ProviderStatusType;
  serverType: ProviderType;
  latencyMs: number;
  activeStreams: number;
  uptime: number;
}

// Secure provider representation (credentials never exposed to client)
export interface SecureProviderConfig {
  id: string;
  providerId: string;
  username: string;
  maskedToken: string;
  endpointHost: string;
  isEncrypted: boolean;
}

// 7. Live TV Channel
export interface LiveChannel {
  id: string;
  number: number;
  name: string;
  category: string;
  streamUrl?: string;
  logoUrl?: string;
  currentProgram: string;
  nextProgram: string;
  resolution: StreamResolution;
  isFavorite?: boolean;
  isPublished: boolean;
}

// 8. VOD Item (Movie or Series)
export interface VodItem {
  id: string;
  title: string;
  category: string;
  type: 'movie' | 'series';
  rating: string;
  releaseYear: number;
  duration: string;
  quality: '4K' | '1080p';
  description: string;
  posterUrl?: string;
  seasonsCount?: number;
  isFavorite?: boolean;
  isPublished?: boolean;
}

// 9, 10, 11. Series, Season, Episode
export interface SeriesItem {
  id: string;
  title: string;
  category: string;
  releaseYear: number;
  seasonsCount: number;
  totalEpisodes: number;
  rating: string;
  description: string;
  isPublished: boolean;
}

export interface SeriesSeason {
  id: string;
  seriesId: string;
  seasonNumber: number;
  title: string;
  episodesCount: number;
}

export interface SeriesEpisode {
  id: string;
  seriesId: string;
  seasonId: string;
  episodeNumber: number;
  title: string;
  durationMinutes: number;
  isPublished: boolean;
}

// 12. Category
export interface MediaCategory {
  id: string;
  name: string;
  slug: string;
  mediaType: 'LIVE_TV' | 'MOVIE' | 'SERIES';
  icon: string;
  displayOrder: number;
  isEnabled: boolean;
}

// 13. Favorite
export interface FavoriteItem {
  id: string;
  userId: string;
  itemId: string;
  itemType: 'CHANNEL' | 'MOVIE' | 'SERIES';
  addedAt: string;
}

// 14. Watch history
export interface WatchHistoryEntry {
  id: string;
  userId: string;
  itemId: string;
  itemType: 'MOVIE' | 'SERIES' | 'CHANNEL';
  progressSeconds: number;
  totalDurationSeconds: number;
  completed: boolean;
  lastWatchedAt: string;
}

// 15. Registered Device
export interface DeviceSession {
  id: string;
  userId: string;
  deviceId: string;
  deviceName: string;
  platform: DevicePlatform;
  lastActiveAt: string;
  ipAddress: string;
  isRevoked: boolean;
  registeredAt: string;
}

// 16. App Settings
export interface PlatformSettings {
  id: string;
  maintenanceMode: boolean;
  minSupportedVersion: string;
  announcementTitle: string;
  announcementMessage: string;
  supportEmail: string;
  allowNewRegistrations: boolean;
  updatedAt: string;
}

// 17. Media Asset
export interface MediaAsset {
  id: string;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  publicUrl: string;
  uploadedBy: string;
  createdAt: string;
}

// 18. Audit log
export interface AuditLog {
  id: string;
  timestamp: string;
  user: string;
  action: string;
  ip: string;
  status: 'SUCCESS' | 'FAILED';
  resourceType?: string;
  resourceId?: string;
  details?: string;
}

// 19. Connection log
export interface ConnectionLog {
  id: string;
  userId: string;
  deviceId: string;
  ipAddress: string;
  eventType: 'LOGIN' | 'LOGOUT' | 'STREAM_START' | 'STREAM_END' | 'LIMIT_EXCEEDED';
  timestamp: string;
}

// 20. Xtream Codes Protocol Models
export interface XtreamCredentials {
  serverUrl: string;
  username: string;
  password: string;
  rememberMe?: boolean;
}

export interface XtreamAccountInfo {
  username: string;
  status: string;
  expDateUnix: number | null;
  expDateFormatted: string;
  isTrial: boolean;
  activeConnections: number;
  maxConnections: number;
  serverProtocol: string;
  serverUrl: string;
  serverPort: string;
  timezone: string;
}

export interface XtreamCategory {
  categoryId: string;
  categoryName: string;
  parentId?: number;
}

export interface XtreamLiveStream {
  num: number;
  name: string;
  streamType: string;
  streamId: number;
  streamIcon: string | null;
  epgChannelId: string | null;
  categoryId: string | null;
  directSource?: string;
}

export interface XtreamVodStream {
  num: number;
  name: string;
  streamType: string;
  streamId: number;
  streamIcon: string | null;
  rating?: string;
  categoryId: string | null;
  containerExtension?: string;
  directSource?: string;
}

