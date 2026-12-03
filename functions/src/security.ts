import * as admin from 'firebase-admin';
import { AdminRole, AdminUserRecord } from './types';

/**
 * Asserts that the caller is an authenticated administrator with ACTIVE status
 * and one of the permitted roles.
 */
export async function assertAdminCaller(
  db: admin.firestore.Firestore,
  authUid: string | undefined,
  allowedRoles: AdminRole[]
): Promise<AdminUserRecord> {
  if (!authUid) {
    throw new Error('UNAUTHENTICATED: Caller authentication credentials missing or invalid.');
  }

  const adminDoc = await db.collection('admins').doc(authUid).get();
  if (!adminDoc.exists) {
    throw new Error('PERMISSION_DENIED: Caller does not possess an administrator profile.');
  }

  const adminData = adminDoc.data() as AdminUserRecord;
  if (adminData.status !== 'ACTIVE') {
    throw new Error('FORBIDDEN: Administrator account is suspended or inactive.');
  }

  if (!allowedRoles.includes(adminData.role) && adminData.role !== 'SUPER_ADMIN') {
    throw new Error(`FORBIDDEN: Role '${adminData.role}' is not authorized to execute this operation.`);
  }

  return adminData;
}

/**
 * Writes an immutable audit entry to the /activity_logs collection.
 * The security rules prevent any modification or deletion of these logs.
 */
export async function recordAuditLog(
  db: admin.firestore.Firestore,
  admin: AdminUserRecord,
  action: string,
  resourceType: string,
  resourceId: string,
  details: string,
  ipAddress: string = 'server-cloud-function'
): Promise<string> {
  const logRef = db.collection('activity_logs').doc();
  const entry = {
    id: logRef.id,
    adminId: admin.id,
    adminEmail: admin.email,
    action,
    resourceType,
    resourceId,
    details,
    ipAddress,
    timestamp: new Date().toISOString()
  };

  await logRef.set(entry);
  return logRef.id;
}
