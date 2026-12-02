package com.mamadcraft.mobile.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.mamadcraft.mobile.core.model.RemoteCredentials
import com.mamadcraft.mobile.core.ssh.FingerprintStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Stores RCON/SSH passwords in EncryptedSharedPreferences (AES256-GCM values,
 * AES256-SIV keys, master key in the Android Keystore). Also backs the SSH
 * host-key pinning used by SshOperations.
 *
 * The backing file is excluded from cloud backups and device transfer via
 * res/xml/data_extraction_rules.xml.
 */
class CredentialStore(context: Context) : FingerprintStore {

    private val json = Json { ignoreUnknownKeys = true }

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun saveRemoteCredentials(serverId: String, credentials: RemoteCredentials) {
        prefs.edit().putString(credKey(serverId), json.encodeToString(credentials)).apply()
    }

    fun loadRemoteCredentials(serverId: String): RemoteCredentials? {
        val raw = prefs.getString(credKey(serverId), null) ?: return null
        return runCatching { json.decodeFromString<RemoteCredentials>(raw) }.getOrNull()
    }

    fun clearRemoteCredentials(serverId: String) {
        prefs.edit().remove(credKey(serverId)).apply()
    }

    override fun fingerprintsFor(host: String): Set<String> =
        prefs.getStringSet(fpKey(host), emptySet()).orEmpty()

    override fun rememberFingerprint(host: String, fingerprint: String) {
        val updated = fingerprintsFor(host) + fingerprint
        prefs.edit().putStringSet(fpKey(host), updated).apply()
    }

    fun forgetFingerprints(host: String) {
        prefs.edit().remove(fpKey(host)).apply()
    }

    private fun credKey(serverId: String) = "cred_$serverId"

    private fun fpKey(host: String) = "sshfp_$host"

    companion object {
        private const val PREFS_FILE = "mamad_secure_prefs"
    }
}
