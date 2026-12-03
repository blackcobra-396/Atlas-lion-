import { PackageRecord, AccountStatus } from './types';

/**
 * Calculates a trusted UTC expiration date string given duration in days.
 * Strictly computed server-side to prevent client tampering.
 */
export function calculateServerExpiryDate(durationDays: number, fromDate: Date = new Date()): string {
  if (durationDays < 1) {
    throw new Error('INVALID_ARGUMENT: Duration days must be at least 1.');
  }
  const expiry = new Date(fromDate.getTime());
  expiry.setUTCDate(expiry.getUTCDate() + durationDays);
  return expiry.toISOString().split('T')[0];
}

/**
 * Extends an existing expiration date by a given number of days.
 * If the current expiry date is in the past, extension starts from now.
 */
export function extendExpiryDate(currentExpiryDateStr: string, additionalDays: number): string {
  if (additionalDays < 1) {
    throw new Error('INVALID_ARGUMENT: Additional days must be at least 1.');
  }
  const currentExpiry = new Date(currentExpiryDateStr + 'T23:59:59Z');
  const now = new Date();
  const baseDate = currentExpiry > now ? currentExpiry : now;

  baseDate.setUTCDate(baseDate.getUTCDate() + additionalDays);
  return baseDate.toISOString().split('T')[0];
}

/**
 * Validates subscriber streaming access based on status, expiration date, and concurrency limits.
 */
export function validateSubscriberStatus(
  status: AccountStatus,
  expiresAt: string,
  activeDevicesCount: number,
  maxConcurrentDevices: number
): { allowed: boolean; reason?: string } {
  if (status === 'SUSPENDED') {
    return { allowed: false, reason: 'ACCOUNT_SUSPENDED: Your account has been suspended by administration.' };
  }

  if (status === 'CANCELLED') {
    return { allowed: false, reason: 'ACCOUNT_CANCELLED: Your subscription has been cancelled.' };
  }

  if (status === 'PENDING') {
    return { allowed: false, reason: 'ACCOUNT_PENDING: Account is awaiting activation by administration.' };
  }

  // Check date expiration
  const today = new Date().toISOString().split('T')[0];
  if (expiresAt < today) {
    return { allowed: false, reason: 'SUBSCRIPTION_EXPIRED: Your subscription expired on ' + expiresAt };
  }

  // Check concurrent devices limit
  if (activeDevicesCount >= maxConcurrentDevices) {
    return {
      allowed: false,
      reason: `CONCURRENT_LIMIT_EXCEEDED: Maximum screen limit of ${maxConcurrentDevices} reached.`
    };
  }

  return { allowed: true };
}

/**
 * Standard package definitions used for validation and default fallbacks.
 */
export const SERVER_PACKAGES: Record<string, PackageRecord> = {
  pkg_1m: {
    id: 'pkg_1m',
    name: '1-Month Starter',
    durationMonths: 1,
    durationDays: 30,
    maxDevices: 1,
    priceUsd: 14.99,
    allowedCategories: ['All'],
    status: 'ACTIVE'
  },
  pkg_3m: {
    id: 'pkg_3m',
    name: '3-Month Gold',
    durationMonths: 3,
    durationDays: 90,
    maxDevices: 2,
    priceUsd: 39.99,
    allowedCategories: ['All'],
    status: 'ACTIVE'
  },
  pkg_6m: {
    id: 'pkg_6m',
    name: '6-Month Diamond',
    durationMonths: 6,
    durationDays: 180,
    maxDevices: 3,
    priceUsd: 69.99,
    allowedCategories: ['All'],
    status: 'ACTIVE'
  },
  pkg_12m: {
    id: 'pkg_12m',
    name: '12-Month VIP Ultra 4K',
    durationMonths: 12,
    durationDays: 365,
    maxDevices: 4,
    priceUsd: 119.99,
    allowedCategories: ['All'],
    status: 'ACTIVE'
  }
};
