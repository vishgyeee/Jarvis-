package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import java.security.SecureRandom

/**
 * Stores the Gmail OAuth client ID, PKCE verifier/state and the tokens in
 * EncryptedSharedPreferences. Nothing is ever sent to a Jarvis server, because there is none.
 */
object GmailAuth {
    private const val K_CLIENT = "gmail_client_id"
    private const val K_ACCESS = "gmail_access"
    private const val K_REFRESH = "gmail_refresh"
    private const val K_EXPIRES = "gmail_expires_at"
    private const val K_VERIFIER = "gmail_code_verifier"
    private const val K_STATE = "gmail_oauth_state"
    private const val K_EMAIL = "gmail_account"
    private const val K_UNREAD = "gmail_unread"
    private const val K_SYNCED = "gmail_synced_at"
    private const val K_LATEST = "gmail_latest_subjects"

    enum class CompleteResult { CONNECTED, DENIED, STATE_MISMATCH, MALFORMED, NO_CLIENT_ID, TOKEN_FAILED }

    data class Snapshot(
        val clientIdSaved: Boolean,
        val connected: Boolean,
        val account: String,
        val unread: Int,
        val syncedAt: Long,
        val latest: List<String>
    )

    data class Complete(val result: CompleteResult, val message: String = "")

    fun clientId(context: Context): String = prefs(context).getString(K_CLIENT, "").orEmpty()

    fun hasClientId(context: Context): Boolean = GmailPolicy.isValidClientId(clientId(context))

    fun saveClientId(context: Context, raw: String): Boolean {
        if (!GmailPolicy.isValidClientId(raw)) return false
        prefs(context).edit().putString(K_CLIENT, raw.trim()).apply()
        SafetyCenter.record(context, "GMAIL_CLIENT_ID_SAVED")
        return true
    }

    fun clearClientId(context: Context) {
        prefs(context).edit().remove(K_CLIENT).apply()
        SafetyCenter.record(context, "GMAIL_CLIENT_ID_REMOVED")
    }

    fun tokens(context: Context): GmailPolicy.Tokens {
        val prefs = prefs(context)
        return GmailPolicy.Tokens(
            access = prefs.getString(K_ACCESS, "").orEmpty(),
            refresh = prefs.getString(K_REFRESH, "").orEmpty(),
            expiresAt = prefs.getLong(K_EXPIRES, 0L)
        )
    }

    fun saveTokens(context: Context, tokens: GmailPolicy.Tokens) {
        prefs(context).edit()
            .putString(K_ACCESS, tokens.access)
            .putString(K_REFRESH, tokens.refresh)
            .putLong(K_EXPIRES, tokens.expiresAt)
            .apply()
    }

    fun isConnected(context: Context): Boolean {
        val tokens = tokens(context)
        return tokens.access.isNotBlank() || tokens.refresh.isNotBlank()
    }

    fun account(context: Context): String = prefs(context).getString(K_EMAIL, "").orEmpty()

    fun setAccount(context: Context, email: String) {
        prefs(context).edit().putString(K_EMAIL, email.take(200)).apply()
    }

    /** Creates a fresh PKCE verifier + state and returns the consent URL, or null without a client ID. */
    fun beginAuth(context: Context): String? {
        val client = clientId(context)
        if (!GmailPolicy.isValidClientId(client)) return null
        val verifier = newVerifier()
        val state = newState()
        val challenge = GmailPolicy.codeChallenge(verifier)
        prefs(context).edit()
            .putString(K_VERIFIER, verifier)
            .putString(K_STATE, state)
            .apply()
        SafetyCenter.record(context, "GMAIL_AUTH_STARTED")
        return GmailPolicy.buildAuthUrl(client, challenge, state)
    }

    /** Finishes the flow: validates state, exchanges the code, stores tokens. */
    fun complete(context: Context, redirectUri: String): Complete {
        val expectedState = prefs(context).getString(K_STATE, "").orEmpty()
        val verifier = prefs(context).getString(K_VERIFIER, "").orEmpty()
        val redirect = GmailPolicy.parseRedirect(redirectUri, expectedState)
        prefs(context).edit().remove(K_STATE).remove(K_VERIFIER).apply()
        return when (redirect.result) {
            GmailPolicy.RedirectResult.DENIED -> {
                SafetyCenter.record(context, "GMAIL_AUTH_DENIED")
                Complete(CompleteResult.DENIED, "Aapne permission cancel kar di (" + redirect.error + ").")
            }
            GmailPolicy.RedirectResult.STATE_MISMATCH -> {
                SafetyCenter.record(context, "GMAIL_AUTH_STATE_MISMATCH")
                Complete(CompleteResult.STATE_MISMATCH, "State match nahi hui — request cancel kar di.")
            }
            GmailPolicy.RedirectResult.MALFORMED ->
                Complete(CompleteResult.MALFORMED, "Redirect link padhi nahi ja saki.")
            GmailPolicy.RedirectResult.CODE -> {
                if (verifier.isBlank()) {
                    return Complete(CompleteResult.MALFORMED, "PKCE verifier nahi mila — dobara connect karo.")
                }
                val client = clientId(context)
                if (!GmailPolicy.isValidClientId(client)) return Complete(CompleteResult.NO_CLIENT_ID)
                val tokens = try {
                    GmailClient.exchangeCode(client, redirect.code, verifier)
                } catch (error: Exception) {
                    SafetyCenter.record(context, "GMAIL_AUTH_TOKEN_FAILED")
                    return Complete(CompleteResult.TOKEN_FAILED, error.message.orEmpty())
                }
                saveTokens(context, tokens)
                SafetyCenter.record(context, "GMAIL_CONNECTED")
                Complete(CompleteResult.CONNECTED)
            }
        }
    }

    fun disconnect(context: Context) {
        prefs(context).edit()
            .remove(K_ACCESS)
            .remove(K_REFRESH)
            .remove(K_EXPIRES)
            .remove(K_EMAIL)
            .remove(K_UNREAD)
            .remove(K_SYNCED)
            .remove(K_LATEST)
            .apply()
        SafetyCenter.record(context, "GMAIL_DISCONNECTED")
    }

    fun saveSync(context: Context, unread: Int, latest: List<String>) {
        val array = JSONArray()
        latest.take(5).forEach { array.put(it.take(120)) }
        prefs(context).edit()
            .putInt(K_UNREAD, unread.coerceIn(0, 100_000))
            .putLong(K_SYNCED, System.currentTimeMillis())
            .putString(K_LATEST, array.toString())
            .apply()
    }

    fun snapshot(context: Context): Snapshot {
        val prefs = prefs(context)
        val latest = try {
            val array = JSONArray(prefs.getString(K_LATEST, "[]") ?: "[]")
            (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
        return Snapshot(
            clientIdSaved = hasClientId(context),
            connected = isConnected(context),
            account = account(context),
            unread = prefs.getInt(K_UNREAD, 0),
            syncedAt = prefs.getLong(K_SYNCED, 0L),
            latest = latest
        )
    }

    /** 43-character base64url verifier (RFC 7636 allows 43-128). */
    fun newVerifier(random: SecureRandom = SecureRandom()): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return GmailParser.base64UrlEncode(bytes)
    }

    fun newState(random: SecureRandom = SecureRandom()): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return GmailParser.base64UrlEncode(bytes)
    }

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
