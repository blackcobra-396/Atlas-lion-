package com.example

import com.example.data.AtlasLionRepository
import com.example.model.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Stage 3.1 Security & Subscription Automated Test Suite
 * Validates zero-trust RBAC, prevention of privilege escalation,
 * authorization gates on all administrative mutations, and subscription workflows.
 */
class SecurityAndSubscriptionTest {

    private lateinit var repository: AtlasLionRepository

    @Before
    fun setUp() {
        repository = AtlasLionRepository()
        // Ensure clean state: no admin logged in by default
        repository.setAuthenticatedAdminForTesting(null)
    }

    // ==========================================
    // 1. UNAUTHORIZED ACCESS & PRIVILEGE ESCALATION
    // ==========================================

    @Test
    fun test_unauthenticated_caller_blocked_from_all_admin_mutations() {
        // Attempting admin operations without an authenticated admin session MUST fail
        val createResult = repository.createSubscriber("attacker@evil.com", "Attacker", "pkg_12m")
        assertTrue("createSubscriber without admin must fail", createResult.isFailure)
        assertTrue(createResult.exceptionOrNull() is SecurityException)

        val toggleResult = repository.toggleSubscriberStatus("sub_atlas_001")
        assertTrue("toggleSubscriberStatus without admin must fail", toggleResult.isFailure)
        assertTrue(toggleResult.exceptionOrNull() is SecurityException)

        val extendResult = repository.extendSubscriberExpiration("sub_atlas_001", 30)
        assertTrue("extendSubscriberExpiration without admin must fail", extendResult.isFailure)
        assertTrue(extendResult.exceptionOrNull() is SecurityException)

        val assignResult = repository.assignPackage("sub_atlas_001", "pkg_6m")
        assertTrue("assignPackage without admin must fail", assignResult.isFailure)
        assertTrue(assignResult.exceptionOrNull() is SecurityException)
    }

    @Test
    fun test_email_matching_privilege_escalation_is_blocked() {
        // Attempting to gain admin rights by merely having 'admin' or '@atlaslion.tv' in email MUST fail
        val fakeAdminLogin = repository.loginAdmin("fake_admin@example.com", "wrongpass")
        assertTrue("Fake admin email must be rejected", fakeAdminLogin.isFailure)

        val unauthenticatedDomainLogin = repository.loginAdmin("intruder@atlaslion.tv", "badpass")
        assertTrue("Unknown admin email on domain must be rejected", unauthenticatedDomainLogin.isFailure)

        // Stolen admin email with wrong password MUST fail
        val badPasswordLogin = repository.loginAdmin("admin@atlaslion.tv", "WrongPassword123")
        assertTrue("Admin login with bad password must be rejected", badPasswordLogin.isFailure)
    }

    @Test
    fun test_suspended_administrator_is_blocked_from_operations() {
        val suspendedAdmin = AdminUser(
            id = "adm_suspended",
            email = "suspended_admin@atlaslion.tv",
            displayName = "Suspended Admin",
            role = AdminRole.SUPER_ADMIN,
            status = AccountStatus.SUSPENDED
        )
        repository.setAuthenticatedAdminForTesting(suspendedAdmin)

        val createResult = repository.createSubscriber("newuser@example.com", "New User", "pkg_1m")
        assertTrue("Suspended admin cannot create subscriber", createResult.isFailure)
        assertTrue(createResult.exceptionOrNull()?.message?.contains("FORBIDDEN") == true)
    }

    // ==========================================
    // 2. AUTHENTICATION & LOGIN ENFORCEMENT
    // ==========================================

    @Test
    fun test_authorized_administrator_login_succeeds() {
        val result = repository.loginAdmin("admin@atlaslion.tv", "AtlasAdmin#2026!")
        assertTrue("Valid admin credentials must authenticate", result.isSuccess)
        val admin = result.getOrThrow()
        assertEquals(AdminRole.SUPER_ADMIN, admin.role)
        assertEquals(AccountStatus.ACTIVE, admin.status)
        assertEquals(admin, repository.currentAdmin.value)
    }

    @Test
    fun test_subscriber_login_rejects_suspended_accounts() {
        // sub_atlas_003 is SUSPENDED in repository seed data
        val result = repository.loginSubscriber("sami@example.com", "any_pass")
        assertTrue("Suspended subscriber must be blocked at login", result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("suspended") == true)
    }

    @Test
    fun test_subscriber_login_rejects_expired_accounts() {
        // sub_atlas_004 is EXPIRED in repository seed data
        val result = repository.loginSubscriber("nora@example.com", "any_pass")
        assertTrue("Expired subscriber must be blocked at login", result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("expired") == true)
    }

    @Test
    fun test_active_subscriber_login_succeeds() {
        val result = repository.loginSubscriber("subscriber@atlaslion.tv", "any_pass")
        assertTrue("Active subscriber must authenticate", result.isSuccess)
        val subscriber = result.getOrThrow()
        assertEquals(AccountStatus.ACTIVE, subscriber.status)
    }

    // ==========================================
    // 3. SECURE SUBSCRIBER OPERATIONS
    // ==========================================

    @Test
    fun test_authorized_admin_can_create_subscriber() {
        // Authenticate legitimate admin
        val login = repository.loginAdmin("admin@atlaslion.tv", "AtlasAdmin#2026!")
        assertTrue(login.isSuccess)

        val newEmail = "test_subscriber_${System.currentTimeMillis()}@example.com"
        val result = repository.createSubscriber(newEmail, "Test Subscriber", "pkg_3m")

        assertTrue("Subscriber creation by active admin must succeed", result.isSuccess)
        val newSub = result.getOrThrow()
        assertEquals(newEmail, newSub.email)
        assertEquals(AccountStatus.ACTIVE, newSub.status)
        assertEquals("3-Month Gold", newSub.subscriptionTier)
        assertEquals(2, newSub.maxDevices)
        assertNotNull(newSub.expiryDate)

        // Verify audit log entry was created
        val logs = repository.auditLogs.value
        val logForSub = logs.find { it.resourceId == newSub.id }
        assertNotNull("Creation audit log must exist", logForSub)
    }

    @Test
    fun test_subscriber_suspension_and_activation_cycle() {
        val login = repository.loginAdmin("admin@atlaslion.tv", "AtlasAdmin#2026!")
        assertTrue(login.isSuccess)

        // sub_atlas_001 starts ACTIVE
        val suspendResult = repository.toggleSubscriberStatus("sub_atlas_001")
        assertTrue(suspendResult.isSuccess)
        assertEquals(AccountStatus.SUSPENDED, suspendResult.getOrThrow())

        // Sub cannot login while suspended
        val loginWhileSuspended = repository.loginSubscriber("subscriber@atlaslion.tv", "pass")
        assertTrue(loginWhileSuspended.isFailure)

        // Reactivate
        val reactivateResult = repository.toggleSubscriberStatus("sub_atlas_001")
        assertTrue(reactivateResult.isSuccess)
        assertEquals(AccountStatus.ACTIVE, reactivateResult.getOrThrow())

        // Sub can login again
        val loginAfterReactivation = repository.loginSubscriber("subscriber@atlaslion.tv", "pass")
        assertTrue(loginAfterReactivation.isSuccess)
    }

    @Test
    fun test_subscription_extension_calculates_dates() {
        val login = repository.loginAdmin("admin@atlaslion.tv", "AtlasAdmin#2026!")
        assertTrue(login.isSuccess)

        val subBefore = repository.subscribers.value.first { it.id == "sub_atlas_001" }
        val oldExpiry = subBefore.expiryDate

        val extendResult = repository.extendSubscriberExpiration("sub_atlas_001", 30)
        assertTrue(extendResult.isSuccess)
        val newExpiry = extendResult.getOrThrow()

        assertNotEquals(oldExpiry, newExpiry)
        assertTrue(newExpiry > oldExpiry)
    }
}
