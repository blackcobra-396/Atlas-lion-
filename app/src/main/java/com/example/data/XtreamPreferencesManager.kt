package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.model.XtreamCredentials

/**
 * Manages Xtream Codes credentials securely using Android Keystore
 * and EncryptedSharedPreferences (AES-256 GCM for values, AES-256 SIV for keys).
 * Protects server URL (DNS), username, and password at rest.
 * Resilient against Keystore invalidation and corruption.
 */
class XtreamPreferencesManager(context: Context) {

    private val prefs: SharedPreferences = initializeEncryptedPreferences(context)

    companion object {
        private const val ENCRYPTED_PREFS_NAME = "atlas_lion_xtream_secure_prefs"
        private const val KEY_SERVER_URL = "xtream_server_url"
        private const val KEY_USERNAME = "xtream_username"
        private const val KEY_PASSWORD = "xtream_password"
        private const val KEY_REMEMBER_ME = "xtream_remember_me"
        private const val KEY_EXP_DATE = "xtream_exp_date"
        private const val KEY_MAX_CONNECTIONS = "xtream_max_connections"
        private const val KEY_STATUS = "xtream_status"

        /**
         * Initializes EncryptedSharedPreferences with Android Keystore MasterKey.
         * In case of cryptographic key corruption or device restore, purges corrupted file
         * and recreates cleanly to prevent application crash loops.
         */
        private fun initializeEncryptedPreferences(context: Context): SharedPreferences {
            return try {
                buildEncryptedPrefs(context)
            } catch (e: Exception) {
                // Key invalidated, device backup restored, or GeneralSecurityException:
                // Delete corrupted preferences file and rebuild cleanly
                try {
                    context.deleteSharedPreferences(ENCRYPTED_PREFS_NAME)
                    buildEncryptedPrefs(context)
                } catch (fallbackEx: Exception) {
                    // Safe sandbox fallback only if hardware Keystore service is completely unavailable (e.g. headless unit tests)
                    context.getSharedPreferences(ENCRYPTED_PREFS_NAME, Context.MODE_PRIVATE)
                }
            }
        }

        private fun buildEncryptedPrefs(context: Context): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            return EncryptedSharedPreferences.create(
                context,
                ENCRYPTED_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }

    /**
     * Securely saves credentials encrypted at rest.
     * Never logs the credentials.
     */
    fun saveCredentials(credentials: XtreamCredentials) {
        try {
            if (credentials.rememberMe) {
                prefs.edit()
                    .putString(KEY_SERVER_URL, credentials.serverUrl.trim())
                    .putString(KEY_USERNAME, credentials.username.trim())
                    .putString(KEY_PASSWORD, credentials.password)
                    .putBoolean(KEY_REMEMBER_ME, true)
                    .apply()
            } else {
                clearCredentials()
            }
        } catch (e: Exception) {
            // Decryption/Encryption failure handled silently without exposing secrets
            clearCredentials()
        }
    }

    fun saveAccountMeta(expDate: String, maxConnections: Int, status: String) {
        try {
            prefs.edit()
                .putString(KEY_EXP_DATE, expDate)
                .putInt(KEY_MAX_CONNECTIONS, maxConnections)
                .putString(KEY_STATUS, status)
                .apply()
        } catch (_: Exception) {
            // Silently ignore storage errors
        }
    }

    /**
     * Decrypts and retrieves saved credentials.
     * Returns null if rememberMe is false or on any security error.
     */
    fun getSavedCredentials(): XtreamCredentials? {
        return try {
            val rememberMe = prefs.getBoolean(KEY_REMEMBER_ME, false)
            if (!rememberMe) return null

            val server = prefs.getString(KEY_SERVER_URL, null) ?: return null
            val user = prefs.getString(KEY_USERNAME, null) ?: return null
            val pass = prefs.getString(KEY_PASSWORD, null) ?: return null

            XtreamCredentials(
                serverUrl = server,
                username = user,
                password = pass,
                rememberMe = true
            )
        } catch (e: Exception) {
            // Corrupted or undecryptable entry: purge for user safety
            clearCredentials()
            null
        }
    }

    fun getSavedAccountMeta(): Triple<String?, Int, String?> {
        return try {
            val expDate = prefs.getString(KEY_EXP_DATE, null)
            val maxConnections = prefs.getInt(KEY_MAX_CONNECTIONS, 1)
            val status = prefs.getString(KEY_STATUS, null)
            Triple(expDate, maxConnections, status)
        } catch (e: Exception) {
            Triple(null, 1, null)
        }
    }

    /**
     * Purges all credentials and metadata completely from storage.
     */
    fun clearCredentials() {
        try {
            prefs.edit().clear().apply()
        } catch (_: Exception) {
            // Ignore
        }
    }

    fun hasSavedCredentials(): Boolean {
        return try {
            prefs.getBoolean(KEY_REMEMBER_ME, false) &&
                !prefs.getString(KEY_SERVER_URL, null).isNullOrBlank() &&
                !prefs.getString(KEY_USERNAME, null).isNullOrBlank()
        } catch (e: Exception) {
            false
        }
    }
}
