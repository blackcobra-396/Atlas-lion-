import test from 'node:test';
import assert from 'node:assert/strict';

// Logic under test
function calculateServerExpiryDate(durationDays, fromDate = new Date()) {
  if (durationDays < 1) {
    throw new Error('INVALID_ARGUMENT: Duration days must be at least 1.');
  }
  const expiry = new Date(fromDate.getTime());
  expiry.setUTCDate(expiry.getUTCDate() + durationDays);
  return expiry.toISOString().split('T')[0];
}

function extendExpiryDate(currentExpiryDateStr, additionalDays) {
  if (additionalDays < 1) {
    throw new Error('INVALID_ARGUMENT: Additional days must be at least 1.');
  }
  const currentExpiry = new Date(currentExpiryDateStr + 'T23:59:59Z');
  const now = new Date();
  const baseDate = currentExpiry > now ? currentExpiry : now;
  baseDate.setUTCDate(baseDate.getUTCDate() + additionalDays);
  return baseDate.toISOString().split('T')[0];
}

function validateSubscriberStatus(status, expiresAt, activeDevicesCount, maxConcurrentDevices) {
  if (status === 'SUSPENDED') {
    return { allowed: false, reason: 'ACCOUNT_SUSPENDED: Your account has been suspended by administration.' };
  }
  if (status === 'CANCELLED') {
    return { allowed: false, reason: 'ACCOUNT_CANCELLED: Your subscription has been cancelled.' };
  }
  if (status === 'PENDING') {
    return { allowed: false, reason: 'ACCOUNT_PENDING: Account is awaiting activation by administration.' };
  }
  const today = new Date().toISOString().split('T')[0];
  if (expiresAt < today) {
    return { allowed: false, reason: 'SUBSCRIPTION_EXPIRED: Your subscription expired on ' + expiresAt };
  }
  if (activeDevicesCount >= maxConcurrentDevices) {
    return {
      allowed: false,
      reason: `CONCURRENT_LIMIT_EXCEEDED: Maximum screen limit of ${maxConcurrentDevices} reached.`
    };
  }
  return { allowed: true };
}

function assertAdminCallerMock(authUid, adminRecord, allowedRoles) {
  if (!authUid) {
    throw new Error('UNAUTHENTICATED: Caller authentication credentials missing or invalid.');
  }
  if (!adminRecord) {
    throw new Error('PERMISSION_DENIED: Caller does not possess an administrator profile.');
  }
  if (adminRecord.status !== 'ACTIVE') {
    throw new Error('FORBIDDEN: Administrator account is suspended or inactive.');
  }
  if (!allowedRoles.includes(adminRecord.role) && adminRecord.role !== 'SUPER_ADMIN') {
    throw new Error(`FORBIDDEN: Role '${adminRecord.role}' is not authorized to execute this operation.`);
  }
  return adminRecord;
}

// ==========================================
// TEST SUITE: SERVER-SIDE SECURITY & PERMISSIONS
// ==========================================

test('1. Security: Block unauthenticated callers from executing admin operations', () => {
  assert.throws(
    () => assertAdminCallerMock(undefined, null, ['CLIENT_MANAGER']),
    /UNAUTHENTICATED/
  );
});

test('2. Security: Block ordinary subscribers from escalating to admin functions', () => {
  // Caller has UID but no admin record exists in /admins
  assert.throws(
    () => assertAdminCallerMock('sub_user_999', null, ['CLIENT_MANAGER']),
    /PERMISSION_DENIED/
  );
});

test('3. Security: Block suspended administrators from performing operations', () => {
  const suspendedAdmin = {
    id: 'adm_1',
    email: 'badadmin@atlaslion.tv',
    role: 'SUPER_ADMIN',
    status: 'SUSPENDED'
  };
  assert.throws(
    () => assertAdminCallerMock('adm_1', suspendedAdmin, ['CLIENT_MANAGER']),
    /FORBIDDEN: Administrator account is suspended/
  );
});

test('4. Security: Enforce strict role authorization (Content Manager cannot manage subscriptions)', () => {
  const contentManager = {
    id: 'adm_content',
    email: 'content@atlaslion.tv',
    role: 'CONTENT_MANAGER',
    status: 'ACTIVE'
  };
  assert.throws(
    () => assertAdminCallerMock('adm_content', contentManager, ['CLIENT_MANAGER']),
    /is not authorized to execute this operation/
  );
});

test('5. Security: Super Admin and Client Manager are permitted to execute subscription operations', () => {
  const clientManager = {
    id: 'adm_client',
    email: 'clients@atlaslion.tv',
    role: 'CLIENT_MANAGER',
    status: 'ACTIVE'
  };
  const verified = assertAdminCallerMock('adm_client', clientManager, ['CLIENT_MANAGER']);
  assert.equal(verified.role, 'CLIENT_MANAGER');

  const superAdmin = {
    id: 'adm_super',
    email: 'root@atlaslion.tv',
    role: 'SUPER_ADMIN',
    status: 'ACTIVE'
  };
  const superVerified = assertAdminCallerMock('adm_super', superAdmin, ['CLIENT_MANAGER']);
  assert.equal(superVerified.role, 'SUPER_ADMIN');
});

test('6. Business Logic: Server calculates trusted expiration dates correctly', () => {
  const baseDate = new Date('2026-01-01T00:00:00Z');
  
  // 30 days
  const expiry30 = calculateServerExpiryDate(30, baseDate);
  assert.equal(expiry30, '2026-01-31');

  // 365 days
  const expiry365 = calculateServerExpiryDate(365, baseDate);
  assert.equal(expiry365, '2027-01-01');

  // Negative days must throw
  assert.throws(() => calculateServerExpiryDate(0), /INVALID_ARGUMENT/);
  assert.throws(() => calculateServerExpiryDate(-10), /INVALID_ARGUMENT/);
});

test('7. Business Logic: Expiration extension arithmetic works for active and past dates', () => {
  // Active future subscription
  const futureExpiry = '2027-01-01';
  const extended = extendExpiryDate(futureExpiry, 30);
  assert.equal(extended, '2027-01-31');

  // Past subscription (extends from now)
  const pastExpiry = '2020-01-01';
  const extendedFromPast = extendExpiryDate(pastExpiry, 30);
  assert.ok(extendedFromPast > '2026-10-01');

  // Extension of 0 or negative days must throw
  assert.throws(() => extendExpiryDate(futureExpiry, 0), /INVALID_ARGUMENT/);
});

test('8. Access Control: Block streaming access for suspended subscribers', () => {
  const result = validateSubscriberStatus('SUSPENDED', '2027-12-31', 0, 2);
  assert.equal(result.allowed, false);
  assert.match(result.reason, /ACCOUNT_SUSPENDED/);
});

test('9. Access Control: Block streaming access for expired subscribers', () => {
  const result = validateSubscriberStatus('ACTIVE', '2020-01-01', 0, 2);
  assert.equal(result.allowed, false);
  assert.match(result.reason, /SUBSCRIPTION_EXPIRED/);
});

test('10. Access Control: Block streaming access for pending (unapproved) signups', () => {
  const result = validateSubscriberStatus('PENDING', '2027-12-31', 0, 2);
  assert.equal(result.allowed, false);
  assert.match(result.reason, /ACCOUNT_PENDING/);
});

test('11. Concurrency: Block stream when active screen limit is reached', () => {
  const result = validateSubscriberStatus('ACTIVE', '2027-12-31', 2, 2);
  assert.equal(result.allowed, false);
  assert.match(result.reason, /CONCURRENT_LIMIT_EXCEEDED/);
});

test('12. Access Control: Grant access for valid, active, unexpired subscriber', () => {
  const result = validateSubscriberStatus('ACTIVE', '2027-12-31', 1, 2);
  assert.equal(result.allowed, true);
  assert.equal(result.reason, undefined);
});
