export type AccountStatus = 'ACTIVE' | 'SUSPENDED' | 'EXPIRED' | 'PENDING' | 'CANCELLED';

export type AdminRole = 'SUPER_ADMIN' | 'ADMINISTRATOR' | 'CLIENT_MANAGER' | 'CONTENT_MANAGER' | 'SUPPORT';

export interface AdminUserRecord {
  id: string;
  email: string;
  displayName: string;
  role: AdminRole;
  status: 'ACTIVE' | 'SUSPENDED';
}

export interface PackageRecord {
  id: string;
  name: string;
  durationMonths: number;
  durationDays: number;
  maxDevices: number;
  priceUsd: number;
  allowedCategories: string[];
  status: 'ACTIVE' | 'ARCHIVED';
}

export interface SubscriberRecord {
  id: string;
  email: string;
  displayName: string;
  role: 'SUBSCRIBER';
  status: AccountStatus;
  activeSubscriptionId?: string;
  subscriptionTier?: string;
  expiresAt: string;
  maxConcurrentDevices: number;
  activeDevicesCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateSubscriberPayload {
  email: string;
  displayName: string;
  packageId: string;
  notes?: string;
}

export interface ExtendSubscriptionPayload {
  subscriberId: string;
  additionalDays: number;
  reason?: string;
}

export interface AssignPackagePayload {
  subscriberId: string;
  packageId: string;
  reason?: string;
}

export interface ToggleStatusPayload {
  subscriberId: string;
  targetStatus?: AccountStatus;
  reason?: string;
}
