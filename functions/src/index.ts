import * as functions from 'firebase-functions';
import * as admin from 'firebase-admin';
import { assertAdminCaller, recordAuditLog } from './security';
import { 
  calculateServerExpiryDate, 
  extendExpiryDate, 
  validateSubscriberStatus, 
  SERVER_PACKAGES 
} from './subscriptionService';
import { 
  CreateSubscriberPayload, 
  AssignPackagePayload, 
  ExtendSubscriptionPayload, 
  ToggleStatusPayload,
  AccountStatus 
} from './types';

// Initialize Firebase Admin SDK safely
if (admin.apps.length === 0) {
  admin.initializeApp();
}

const db = admin.firestore();

/**
 * 1. SECURE SUBSCRIBER CREATION
 * Strictly callable by CLIENT_MANAGER or SUPER_ADMIN.
 * Server creates user in auth/firestore, assigns package, computes expiration, and audits action.
 */
export const createSubscriberSecure = functions.https.onCall(async (data: CreateSubscriberPayload, context) => {
  const adminCaller = await assertAdminCaller(db, context.auth?.uid, ['CLIENT_MANAGER', 'ADMINISTRATOR']);

  const { email, displayName, packageId } = data;
  if (!email || !email.includes('@')) {
    throw new functions.https.HttpsError('invalid-argument', 'Valid subscriber email address is required.');
  }

  // Retrieve package configuration
  let pkg = SERVER_PACKAGES[packageId];
  if (!pkg) {
    const pkgDoc = await db.collection('packages').doc(packageId).get();
    if (pkgDoc.exists) {
      pkg = pkgDoc.data() as any;
    } else {
      pkg = SERVER_PACKAGES['pkg_1m']; // Default fallback starter
    }
  }

  // Check email uniqueness
  const existingSnapshot = await db.collection('users').where('email', '==', email.trim().toLowerCase()).get();
  if (!existingSnapshot.empty) {
    throw new functions.https.HttpsError('already-exists', 'A subscriber with this email address already exists.');
  }

  const subscriberRef = db.collection('users').doc();
  const subscriptionRef = db.collection('subscriptions').doc();
  const now = new Date();
  const expiryDate = calculateServerExpiryDate(pkg.durationDays, now);

  const subscriberData = {
    id: subscriberRef.id,
    email: email.trim().toLowerCase(),
    displayName: displayName?.trim() || 'ATLAS Subscriber',
    role: 'SUBSCRIBER',
    status: 'ACTIVE' as AccountStatus,
    activeSubscriptionId: subscriptionRef.id,
    subscriptionTier: pkg.name,
    expiresAt: expiryDate,
    maxConcurrentDevices: pkg.maxDevices,
    activeDevicesCount: 0,
    createdAt: now.toISOString(),
    updatedAt: now.toISOString()
  };

  const subscriptionData = {
    id: subscriptionRef.id,
    userId: subscriberRef.id,
    packageId: pkg.id,
    status: 'ACTIVE',
    startDate: now.toISOString(),
    endDate: expiryDate,
    autoRenew: true,
    maxDevices: pkg.maxDevices,
    createdAt: now.toISOString(),
    updatedAt: now.toISOString()
  };

  // Atomic batch write
  const batch = db.batch();
  batch.set(subscriberRef, subscriberData);
  batch.set(subscriptionRef, subscriptionData);
  await batch.commit();

  await recordAuditLog(
    db,
    adminCaller,
    'CREATE_SUBSCRIBER',
    'USER',
    subscriberRef.id,
    `Registered new subscriber ${email} with plan ${pkg.name}. Expiration: ${expiryDate}`
  );

  return { success: true, subscriber: subscriberData };
});

/**
 * 2. SECURE STATUS TOGGLE (SUSPEND / ACTIVATE)
 * Strictly callable by authorized administrators.
 */
export const toggleSubscriberStatusSecure = functions.https.onCall(async (data: ToggleStatusPayload, context) => {
  const adminCaller = await assertAdminCaller(db, context.auth?.uid, ['CLIENT_MANAGER', 'ADMINISTRATOR']);
  const { subscriberId, targetStatus } = data;

  const subscriberRef = db.collection('users').doc(subscriberId);
  const subscriberDoc = await subscriberRef.get();
  if (!subscriberDoc.exists) {
    throw new functions.https.HttpsError('not-found', 'Subscriber document not found.');
  }

  const current = subscriberDoc.data()!;
  const nextStatus: AccountStatus = targetStatus || (current.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE');

  await subscriberRef.update({
    status: nextStatus,
    updatedAt: new Date().toISOString()
  });

  await recordAuditLog(
    db,
    adminCaller,
    'TOGGLE_STATUS',
    'USER',
    subscriberId,
    `Changed subscriber ${current.email} status from ${current.status} to ${nextStatus}. Reason: ${data.reason || 'Admin action'}`
  );

  return { success: true, subscriberId, newStatus: nextStatus };
});

/**
 * 3. SECURE SUBSCRIPTION EXTENSION
 * Server computes trusted date arithmetic and commits update.
 */
export const extendSubscriptionSecure = functions.https.onCall(async (data: ExtendSubscriptionPayload, context) => {
  const adminCaller = await assertAdminCaller(db, context.auth?.uid, ['CLIENT_MANAGER', 'ADMINISTRATOR']);
  const { subscriberId, additionalDays } = data;

  if (!additionalDays || additionalDays < 1) {
    throw new functions.https.HttpsError('invalid-argument', 'Additional extension days must be greater than 0.');
  }

  const subscriberRef = db.collection('users').doc(subscriberId);
  const subscriberDoc = await subscriberRef.get();
  if (!subscriberDoc.exists) {
    throw new functions.https.HttpsError('not-found', 'Subscriber document not found.');
  }

  const current = subscriberDoc.data()!;
  const newExpiry = extendExpiryDate(current.expiresAt || new Date().toISOString().split('T')[0], additionalDays);

  await subscriberRef.update({
    expiresAt: newExpiry,
    status: 'ACTIVE',
    updatedAt: new Date().toISOString()
  });

  await recordAuditLog(
    db,
    adminCaller,
    'EXTEND_SUBSCRIPTION',
    'SUBSCRIPTION',
    subscriberId,
    `Extended subscription for ${current.email} by ${additionalDays} days. New expiration: ${newExpiry}`
  );

  return { success: true, subscriberId, newExpiry };
});

/**
 * 4. SECURE PACKAGE ASSIGNMENT
 * Server fetches package duration, recalculates dates, and applies device limits.
 */
export const assignPackageSecure = functions.https.onCall(async (data: AssignPackagePayload, context) => {
  const adminCaller = await assertAdminCaller(db, context.auth?.uid, ['CLIENT_MANAGER', 'ADMINISTRATOR']);
  const { subscriberId, packageId } = data;

  const pkg = SERVER_PACKAGES[packageId];
  if (!pkg) {
    throw new functions.https.HttpsError('invalid-argument', `Unknown package plan: ${packageId}`);
  }

  const subscriberRef = db.collection('users').doc(subscriberId);
  const subscriberDoc = await subscriberRef.get();
  if (!subscriberDoc.exists) {
    throw new functions.https.HttpsError('not-found', 'Subscriber not found.');
  }

  const newExpiry = calculateServerExpiryDate(pkg.durationDays);
  await subscriberRef.update({
    activeSubscriptionId: pkg.id,
    subscriptionTier: pkg.name,
    maxConcurrentDevices: pkg.maxDevices,
    expiresAt: newExpiry,
    status: 'ACTIVE',
    updatedAt: new Date().toISOString()
  });

  await recordAuditLog(
    db,
    adminCaller,
    'ASSIGN_PACKAGE',
    'SUBSCRIPTION',
    subscriberId,
    `Assigned plan '${pkg.name}' (${pkg.durationDays}d, max ${pkg.maxDevices} devices) to subscriber ${subscriberDoc.data()?.email}`
  );

  return { success: true, subscriberId, package: pkg.name, newExpiry };
});

/**
 * 5. STREAMING ACCESS VALIDATION (Called prior to playback)
 */
export const validateSubscriberAccessSecure = functions.https.onCall(async (_data, context) => {
  if (!context.auth?.uid) {
    throw new functions.https.HttpsError('unauthenticated', 'Subscriber must be authenticated to stream.');
  }

  const userDoc = await db.collection('users').doc(context.auth.uid).get();
  if (!userDoc.exists) {
    throw new functions.https.HttpsError('permission-denied', 'Subscriber profile does not exist.');
  }

  const user = userDoc.data()!;
  const result = validateSubscriberStatus(
    user.status,
    user.expiresAt,
    user.activeDevicesCount || 0,
    user.maxConcurrentDevices || 1
  );

  if (!result.allowed) {
    throw new functions.https.HttpsError('permission-denied', result.reason || 'Streaming access denied.');
  }

  return { allowed: true, streamSessionId: `stream_${Date.now()}` };
});
