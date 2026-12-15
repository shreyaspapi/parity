package com.spapinwar.parity.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.parityDataStore: DataStore<Preferences> by preferencesDataStore(name = "parity")

/**
 * Saved servers, settings and session flags in DataStore. API keys are encrypted with an
 * AES-GCM key that lives in the Android Keystore; only the ciphertext is written to disk.
 */
class Storage(context: Context) {
    private val dataStore = context.applicationContext.parityDataStore
    private val cipher = KeystoreCipher()

    private object Keys {
        val servers = stringPreferencesKey("unraid.servers")
        val activeServerId = stringPreferencesKey("unraid.activeServerId")
        val demoMode = booleanPreferencesKey("unraid.demoMode")
        val lastDashboard = stringPreferencesKey("unraid.lastDashboard")
        val pollingSeconds = intPreferencesKey("settings.pollingSeconds")
        val theme = stringPreferencesKey("settings.theme")
        val locale = stringPreferencesKey("settings.locale")
        fun apiKey(serverId: String) = stringPreferencesKey("unraid.apiKey.$serverId")
    }

    private val serverListSerializer = ListSerializer(SavedServer.serializer())

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            pollingSeconds = prefs[Keys.pollingSeconds] ?: AppSettings().pollingSeconds,
            theme = prefs[Keys.theme]?.let { runCatching { AppTheme.valueOf(it) }.getOrNull() } ?: AppTheme.SYSTEM,
            localeTag = prefs[Keys.locale],
        )
    }

    suspend fun currentSettings(): AppSettings = settings.first()

    suspend fun saveSettings(settings: AppSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.pollingSeconds] = settings.pollingSeconds
            prefs[Keys.theme] = settings.theme.name
            if (settings.localeTag != null) prefs[Keys.locale] = settings.localeTag else prefs.remove(Keys.locale)
        }
    }

    suspend fun servers(): List<SavedServer> {
        val raw = dataStore.data.first()[Keys.servers] ?: return emptyList()
        return runCatching { ParityJson.decodeFromString(serverListSerializer, raw) }.getOrDefault(emptyList())
    }

    suspend fun addServer(server: SavedServer, apiKey: String, makeActive: Boolean) {
        val encrypted = cipher.encrypt(apiKey)
        val updated = servers().filter { it.id != server.id } + server
        dataStore.edit { prefs ->
            prefs[Keys.servers] = ParityJson.encodeToString(serverListSerializer, updated)
            prefs[Keys.apiKey(server.id)] = encrypted
            if (makeActive) prefs[Keys.activeServerId] = server.id
        }
    }

    suspend fun removeServer(id: String) {
        val updated = servers().filter { it.id != id }
        dataStore.edit { prefs ->
            prefs[Keys.servers] = ParityJson.encodeToString(serverListSerializer, updated)
            prefs.remove(Keys.apiKey(id))
            if (prefs[Keys.activeServerId] == id) prefs.remove(Keys.activeServerId)
        }
    }

    suspend fun activeServerId(): String? = dataStore.data.first()[Keys.activeServerId]

    suspend fun setActiveServerId(id: String?) {
        dataStore.edit { prefs -> if (id != null) prefs[Keys.activeServerId] = id else prefs.remove(Keys.activeServerId) }
    }

    suspend fun activeServer(): SavedServer? {
        val id = activeServerId() ?: return null
        return servers().firstOrNull { it.id == id }
    }

    /** Throws when the key is missing or can't be decrypted (for example after a restore to a new device). */
    suspend fun credentials(server: SavedServer): UnraidCredentials {
        val encrypted = dataStore.data.first()[Keys.apiKey(server.id)] ?: throw ParityError.MissingCredentials()
        return UnraidCredentials(server.serverURL, cipher.decrypt(encrypted), server.allowsSelfSignedCertificate)
    }

    suspend fun isDemoMode(): Boolean = dataStore.data.first()[Keys.demoMode] ?: false

    suspend fun setDemoMode(enabled: Boolean) {
        dataStore.edit { it[Keys.demoMode] = enabled }
    }

    suspend fun saveLastDashboard(dashboard: DashboardData?) {
        dataStore.edit { prefs ->
            if (dashboard == null) prefs.remove(Keys.lastDashboard)
            else prefs[Keys.lastDashboard] = ParityJson.encodeToString(DashboardData.serializer(), dashboard)
        }
    }

    suspend fun lastDashboard(): DashboardData? {
        val raw = dataStore.data.first()[Keys.lastDashboard] ?: return null
        return runCatching { ParityJson.decodeFromString(DashboardData.serializer(), raw) }.getOrNull()
    }

    suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.activeServerId)
            prefs[Keys.demoMode] = false
            prefs.remove(Keys.lastDashboard)
        }
    }
}

/** AES-256-GCM with a non-exportable key in the Android Keystore. Output is base64(iv || ciphertext). */
private class KeystoreCipher(private val alias: String = "parity.apiKeys") {
    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String {
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
