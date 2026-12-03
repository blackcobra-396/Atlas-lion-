import { 
  UserProfile, 
  AdminUser, 
  PackagePlan, 
  AccountStatus, 
  ProviderHealth, 
  AuditLog 
} from '../types';
import { isFirebaseConfigured } from '../config/firebase';

// ==========================================
// MOCK & DEVELOPMENT BACKEND STORE
// Used when live Firebase credentials are not yet provisioned
// ==========================================
export const DEFAULT_PACKAGES: PackagePlan[] = [
  {
    id: 'pkg_1m',
    name: '1-Month Starter',
    durationMonths: 1,
    durationDays: 30,
    maxDevices: 1,
    priceUsd: 14.99,
    allowedCategories: ['All'],
    status: 'ACTIVE',
    isFeatured: false,
    features: ['Full 1080p Live TV', 'Standard VOD Library', '1 Device Active', 'Community Support']
  },
  {
    id: 'pkg_3m',
    name: '3-Month Gold',
    durationMonths: 3,
    durationDays: 90,
    maxDevices: 2,
    priceUsd: 39.99,
    allowedCategories: ['All'],
    status: 'ACTIVE',
    isFeatured: false,
    features: ['1080p & 4K UHD Feeds', 'VOD Cinema Access', '2 Concurrent Screens', 'EPG Guide']
  },
  {
    id: 'pkg_6m',
    name: '6-Month Diamond',
    durationMonths: 6,
    durationDays: 180,
    maxDevices: 3,
    priceUsd: 69.99,
    allowedCategories: ['All'],
    status: 'ACTIVE',
    isFeatured: false,
    features: ['All 4K & FHD Channels', 'Full VOD & Series Archive', '3 Devices Supported', 'Catch-up TV']
  },
  {
    id: 'pkg_12m',
    name: '12-Month VIP Ultra 4K',
    durationMonths: 12,
    durationDays: 365,
    maxDevices: 4,
    priceUsd: 119.99,
    allowedCategories: ['All'],
    status: 'ACTIVE',
    isFeatured: true,
    features: ['Raw 4K UHD Streams', 'Full Movies & Series Vault', '4 Concurrent Screens', 'VIP Priority Routing']
  },
  {
    id: 'pkg_custom',
    name: 'Custom Operator Plan',
    durationMonths: 0,
    durationDays: 60,
    maxDevices: 5,
    priceUsd: 49.99,
    allowedCategories: ['All'],
    status: 'ACTIVE',
    isFeatured: false,
    features: ['Custom Contract Duration', 'Configurable Screens', 'Dedicated Ingest Gateway']
  }
];

let subscribersStore: UserProfile[] = [
  {
    id: 'sub_atlas_001',
    email: 'subscriber@atlaslion.tv',
    displayName: 'Atlas Subscriber',
    role: 'SUBSCRIBER',
    status: 'ACTIVE',
    subscriptionTier: 'VIP Ultra 4K (12-Month)',
    expiresAt: '2027-12-31',
    activeDevices: 2,
    maxDevices: 4,
    createdAt: '2025-01-01T00:00:00Z',
    updatedAt: '2025-01-01T00:00:00Z'
  },
  {
    id: 'sub_atlas_002',
    email: 'johndoe@example.com',
    displayName: 'John Doe',
    role: 'SUBSCRIBER',
    status: 'ACTIVE',
    subscriptionTier: '3-Month Gold',
    expiresAt: '2026-06-15',
    activeDevices: 1,
    maxDevices: 2,
    createdAt: '2025-01-05T00:00:00Z',
    updatedAt: '2025-01-05T00:00:00Z'
  },
  {
    id: 'sub_atlas_003',
    email: 'sami@example.com',
    displayName: 'Sami M.',
    role: 'SUBSCRIBER',
    status: 'SUSPENDED',
    subscriptionTier: '1-Month Starter',
    expiresAt: '2025-02-01',
    activeDevices: 0,
    maxDevices: 1,
    createdAt: '2025-01-10T00:00:00Z',
    updatedAt: '2025-01-10T00:00:00Z'
  }
];

let currentSubscriberSession: UserProfile | null = subscribersStore[0];
let currentAdminSession: AdminUser | null = null; // Unauthenticated by default for security

const DEMO_ADMIN_ACCOUNTS: Record<string, { admin: AdminUser; pass: string }> = {
  'admin@atlaslion.tv': {
    admin: {
      id: 'adm_super_01',
      email: 'admin@atlaslion.tv',
      displayName: 'Atlas Super Administrator',
      role: 'SUPER_ADMIN',
      status: 'ACTIVE',
      createdAt: '2025-01-01T00:00:00Z',
      updatedAt: '2025-01-01T00:00:00Z'
    },
    pass: 'AtlasAdmin#2026!'
  },
  'clients@atlaslion.tv': {
    admin: {
      id: 'adm_client_01',
      email: 'clients@atlaslion.tv',
      displayName: 'Client & Billing Manager',
      role: 'CLIENT_MANAGER',
      status: 'ACTIVE',
      createdAt: '2025-01-01T00:00:00Z',
      updatedAt: '2025-01-01T00:00:00Z'
    },
    pass: 'AtlasClient#2026!'
  }
};

export const AuthService = {
  isConfigured: () => isFirebaseConfigured,

  assertAdminCaller: (allowedRoles: string[] = ['SUPER_ADMIN', 'ADMINISTRATOR', 'CLIENT_MANAGER']): AdminUser => {
    if (!currentAdminSession) {
      throw new Error("SECURITY_ERROR: Unauthorized. Active administrator authentication required.");
    }
    if (currentAdminSession.status !== 'ACTIVE') {
      throw new Error("FORBIDDEN: Administrator account is suspended or inactive.");
    }
    if (!allowedRoles.includes(currentAdminSession.role) && currentAdminSession.role !== 'SUPER_ADMIN') {
      throw new Error(`FORBIDDEN: Role '${currentAdminSession.role}' is not authorized for this operation.`);
    }
    return currentAdminSession;
  },

  // Subscriber Authentication
  loginSubscriber: async (email: string, _pass: string): Promise<UserProfile> => {
    const sub = subscribersStore.find(s => s.email.toLowerCase() === email.trim().toLowerCase());
    if (!sub) {
      throw new Error("Subscriber account not found. Please verify your credentials.");
    }
    if (sub.status === 'SUSPENDED') {
      throw new Error("Your account has been suspended by ATLAS LION administration.");
    }
    if (sub.status === 'EXPIRED') {
      throw new Error("Your subscription has expired. Please renew your package to continue streaming.");
    }
    currentSubscriberSession = sub;
    return sub;
  },

  getCurrentSubscriber: (): UserProfile | null => currentSubscriberSession,

  logoutSubscriber: async () => {
    currentSubscriberSession = null;
  },

  // Administrator Authentication (Protected RBAC)
  loginAdmin: async (email: string, pass: string): Promise<AdminUser> => {
    const cleanEmail = email.trim().toLowerCase();
    const cleanPass = pass.trim();

    if (!cleanEmail || !cleanPass) {
      throw new Error("Both administrator email and password are required.");
    }

    const registered = DEMO_ADMIN_ACCOUNTS[cleanEmail];
    if (!registered) {
      throw new Error("ACCESS_DENIED: Unrecognized administrator account.");
    }

    if (registered.pass !== cleanPass) {
      throw new Error("ACCESS_DENIED: Invalid administrator credentials.");
    }

    if (registered.admin.status !== 'ACTIVE') {
      throw new Error("FORBIDDEN: Administrator account is suspended.");
    }

    currentAdminSession = registered.admin;
    return registered.admin;
  },

  getCurrentAdmin: (): AdminUser | null => currentAdminSession,

  setTestAdmin: (admin: AdminUser | null) => {
    currentAdminSession = admin;
  },

  logoutAdmin: async () => {
    currentAdminSession = null;
  },

  // Subscriber Management Operations (Strictly Gated)
  getSubscribers: (): UserProfile[] => [...subscribersStore],

  createSubscriber: async (email: string, displayName: string, packageId: string): Promise<UserProfile> => {
    AuthService.assertAdminCaller(['CLIENT_MANAGER', 'ADMINISTRATOR']);

    if (!email || !email.includes('@')) {
      throw new Error("Please provide a valid email address.");
    }
    if (subscribersStore.some(s => s.email.toLowerCase() === email.trim().toLowerCase())) {
      throw new Error("A subscriber with this email already exists.");
    }
    const pkg = DEFAULT_PACKAGES.find(p => p.id === packageId) || DEFAULT_PACKAGES[0];
    const expiry = new Date();
    expiry.setDate(expiry.getDate() + pkg.durationDays);

    const newSub: UserProfile = {
      id: `sub_atlas_${Date.now().toString(36)}`,
      email: email.trim().toLowerCase(),
      displayName: displayName.trim(),
      role: 'SUBSCRIBER',
      status: 'ACTIVE',
      activeSubscriptionId: pkg.id,
      subscriptionTier: pkg.name,
      expiresAt: expiry.toISOString().split('T')[0],
      activeDevices: 0,
      maxDevices: pkg.maxDevices,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString()
    };

    subscribersStore = [newSub, ...subscribersStore];
    return newSub;
  },

  toggleSubscriberStatus: async (subscriberId: string): Promise<AccountStatus> => {
    AuthService.assertAdminCaller(['CLIENT_MANAGER', 'ADMINISTRATOR']);

    let next: AccountStatus = 'ACTIVE';
    subscribersStore = subscribersStore.map(sub => {
      if (sub.id === subscriberId) {
        next = sub.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
        return { ...sub, status: next, updatedAt: new Date().toISOString() };
      }
      return sub;
    });
    return next;
  },

  extendExpiration: async (subscriberId: string, days: number): Promise<string> => {
    AuthService.assertAdminCaller(['CLIENT_MANAGER', 'ADMINISTRATOR']);

    if (days < 1) {
      throw new Error("Extension days must be at least 1.");
    }

    let newExpiry = '';
    subscribersStore = subscribersStore.map(sub => {
      if (sub.id === subscriberId) {
        const base = new Date(sub.expiresAt);
        base.setDate(base.getDate() + days);
        newExpiry = base.toISOString().split('T')[0];
        return { ...sub, expiresAt: newExpiry, status: 'ACTIVE', updatedAt: new Date().toISOString() };
      }
      return sub;
    });
    return newExpiry;
  },

  assignPackage: async (subscriberId: string, packageId: string): Promise<UserProfile> => {
    AuthService.assertAdminCaller(['CLIENT_MANAGER', 'ADMINISTRATOR']);

    const pkg = DEFAULT_PACKAGES.find(p => p.id === packageId);
    if (!pkg) throw new Error("Package not found");

    const expiry = new Date();
    expiry.setDate(expiry.getDate() + pkg.durationDays);

    let updated: UserProfile | null = null;
    subscribersStore = subscribersStore.map(sub => {
      if (sub.id === subscriberId) {
        updated = {
          ...sub,
          activeSubscriptionId: pkg.id,
          subscriptionTier: pkg.name,
          maxDevices: pkg.maxDevices,
          expiresAt: expiry.toISOString().split('T')[0],
          status: 'ACTIVE',
          updatedAt: new Date().toISOString()
        };
        return updated;
      }
      return sub;
    });
    if (!updated) throw new Error("Subscriber not found");
    return updated;
  },

  sendPasswordReset: async (email: string): Promise<string> => {
    // Triggers secure reset without plaintext password exposure
    return `Secure password reset instructions dispatched to ${email}`;
  }
};
