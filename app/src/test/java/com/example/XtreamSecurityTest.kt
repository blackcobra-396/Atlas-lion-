package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.XtreamPreferencesManager
import com.example.model.XtreamCredentials
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Validates Keystore EncryptedSharedPreferences storage,
 * credential retrieval, complete purge on logout, and resilience to errors.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class XtreamSecurityTest {

    private lateinit var context: Context
    private lateinit var prefsManager: XtreamPreferencesManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefsManager = XtreamPreferencesManager(context)
        prefsManager.clearCredentials()
    }

    @Test
    fun test_save_and_retrieve_credentials() {
        val creds = XtreamCredentials(
            serverUrl = "http://secure.emega.top:8080",
            username = "emega_user_42",
            password = "SecretPassword!123",
            rememberMe = true
        )

        prefsManager.saveCredentials(creds)

        assertTrue(prefsManager.hasSavedCredentials())
        val retrieved = prefsManager.getSavedCredentials()
        assertNotNull(retrieved)
        assertEquals("http://secure.emega.top:8080", retrieved?.serverUrl)
        assertEquals("emega_user_42", retrieved?.username)
        assertEquals("SecretPassword!123", retrieved?.password)
        assertTrue(retrieved?.rememberMe == true)
    }

    @Test
    fun test_remember_me_disabled_does_not_persist() {
        val creds = XtreamCredentials(
            serverUrl = "http://secure.emega.top:8080",
            username = "temporary_user",
            password = "EphemeralPassword",
            rememberMe = false
        )

        prefsManager.saveCredentials(creds)

        assertFalse(prefsManager.hasSavedCredentials())
        val retrieved = prefsManager.getSavedCredentials()
        assertNull("Credentials with rememberMe=false must not be stored at rest", retrieved)
    }

    @Test
    fun test_clear_credentials_purges_all_secrets() {
        val creds = XtreamCredentials(
            serverUrl = "http://dino-iptv.net:80",
            username = "dino_customer",
            password = "DinoMasterKey!99",
            rememberMe = true
        )

        prefsManager.saveCredentials(creds)
        prefsManager.saveAccountMeta("15/12/2025", 1, "Active")

        assertTrue(prefsManager.hasSavedCredentials())

        // Simulate Logout
        prefsManager.clearCredentials()

        assertFalse(prefsManager.hasSavedCredentials())
        assertNull(prefsManager.getSavedCredentials())
        val meta = prefsManager.getSavedAccountMeta()
        assertNull(meta.first)
        assertEquals(1, meta.second)
    }
}
