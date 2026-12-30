package com.jarvis

import org.json.JSONObject
import java.net.URLEncoder

/**
 * Pure rules for the Gmail connection: OAuth URL building, redirect parsing, token lifetime and the
 * REST endpoints.
 *
 * Important honest boundary: Jarvis has no server and no bundled Google credentials. The user must
 * create their own Google Cloud OAuth client (Android / "Desktop" public client, PKCE, no secret),
 * put its client ID here, and register [REDIRECT_URI] in that project. Tokens stay on the phone in
 * EncryptedSharedPreferences.
 */
object GmailPolicy {
    const val REDIRECT_SCHEME = "com.jarvis.app"
    const val REDIRECT_URI = "com.jarvis.app://oauth2redirect"
    const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    const val API_BASE = "https://gmail.googleapis.com/gmail/v1/users/me"

    /** Read-only inbox + compose/send. Nothing else is requested. */
    const val SCOPE = "https://www.googleapis.com/auth/gmail.readonly " +
        "https://www.googleapis.com/auth/gmail.compose"

    const val MAX_MESSAGES = 20
    const val MAX_BODY_CHARS = 20_000
    const val EXPIRY_SKEW_MS = 60_000L
    const val DEFAULT_EXPIRES_IN = 3_600

    enum class RedirectResult { CODE, DENIED, STATE_MISMATCH, MALFORMED }

    data class Redirect(
        val result: RedirectResult,
        val code: String = "",
        val state: String = "",
        val error: String = ""
    )

    data class Tokens(val access: String, val refresh: String, val expiresAt: Long)

    /** Google client IDs look like `123456789012-abcdef.apps.googleusercontent.com`. */
    fun isValidClientId(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.length < 30 || clean.length > 200) return false
        if (!clean.endsWith(".apps.googleusercontent.com")) return false
        if (!clean.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }) return false
        val body = clean.removeSuffix(".apps.googleusercontent.com")
        val dash = body.indexOf('-')
        if (dash < 6) return false
        if (!body.substring(0, dash).all { it.isDigit() }) return false
        return body.substring(dash + 1).length >= 6
    }

    fun isValidState(state: String): Boolean =
        state.length >= 16 && state.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    fun buildAuthUrl(clientId: String, codeChallenge: String, state: String): String {
        val params = listOf(
            "client_id" to clientId.trim(),
            "redirect_uri" to REDIRECT_URI,
            "response_type" to "code",
            "scope" to SCOPE,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
            "access_type" to "offline",
            "prompt" to "consent",
            "include_granted_scopes" to "true",
            "state" to state
        )
        return AUTH_ENDPOINT + "?" + params.joinToString("&") { (key, value) ->
            encode(key) + "=" + encode(value)
        }
    }

    /** Parses `com.jarvis.app://oauth2redirect?code=…&state=…` (or `?error=access_denied`). */
    fun parseRedirect(rawUri: String, expectedState: String): Redirect {
        if (rawUri.isBlank() || !rawUri.startsWith(REDIRECT_SCHEME, ignoreCase = true)) {
            return Redirect(RedirectResult.MALFORMED)
        }
        val query = rawUri.substringAfter('?', "")
        if (query.isBlank()) return Redirect(RedirectResult.MALFORMED)
        val params = query.split('&').mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val name = decode(pair.substringBefore('='))
            val value = decode(pair.substringAfter('=', ""))
            if (name.isBlank()) null else name to value
        }.toMap()
        val error = params["error"].orEmpty()
        if (error.isNotBlank()) {
            return Redirect(RedirectResult.DENIED, error = error.take(80))
        }
        val code = params["code"].orEmpty()
        val state = params["state"].orEmpty()
        if (code.isBlank()) return Redirect(RedirectResult.MALFORMED)
        if (!isValidState(state) || state != expectedState) {
            return Redirect(RedirectResult.STATE_MISMATCH, state = state.take(80))
        }
        return Redirect(RedirectResult.CODE, code = code, state = state)
    }

    /** Binds a one-time send approval to the exact recipient, subject and body. */
    fun sendApprovalAction(to: String, subject: String, body: String): String {
        val material = "${to.length}:$to${subject.length}:$subject${body.length}:$body"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
        return "send_email_gmail:" + GmailParser.base64UrlEncode(digest)
    }

    /** S256 PKCE challenge: base64url(SHA-256(verifier)), no padding. */
    fun codeChallenge(verifier: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return GmailParser.base64UrlEncode(digest.digest(verifier.toByteArray(Charsets.US_ASCII)))
    }

    fun tokenRequestBody(clientId: String, code: String, codeVerifier: String): String =
        "grant_type=authorization_code" +
            "&code=" + encode(code) +
            "&client_id=" + encode(clientId.trim()) +
            "&redirect_uri=" + encode(REDIRECT_URI) +
            "&code_verifier=" + encode(codeVerifier)

    fun refreshRequestBody(clientId: String, refreshToken: String): String =
        "grant_type=refresh_token" +
            "&refresh_token=" + encode(refreshToken) +
            "&client_id=" + encode(clientId.trim())

    /**
     * Reads a Google token response. [previousRefresh] keeps the old refresh token when Google only
     * returns an access token (it does that on every refresh call).
     */
    fun parseTokenResponse(raw: String, now: Long, previousRefresh: String = ""): Tokens? {
        if (raw.isBlank()) return null
        val json = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return null
        }
        val access = json.optString("access_token").trim()
        if (access.isBlank()) return null
        val refresh = json.optString("refresh_token").trim().ifBlank { previousRefresh }
        val expiresIn = json.optInt("expires_in", DEFAULT_EXPIRES_IN).let {
            if (it in 60..86_400) it else DEFAULT_EXPIRES_IN
        }
        return Tokens(access = access, refresh = refresh, expiresAt = now + expiresIn * 1000L)
    }

    fun requiresRefresh(tokens: Tokens, now: Long): Boolean =
        tokens.access.isBlank() || tokens.expiresAt - now <= EXPIRY_SKEW_MS

    fun hasRefreshToken(tokens: Tokens): Boolean = tokens.refresh.isNotBlank()

    fun apiUrl(path: String): String = API_BASE + "/" + path.trimStart('/')

    fun inboxUrl(maxResults: Int, query: String = ""): String {
        val capped = maxResults.coerceIn(1, MAX_MESSAGES)
        val base = apiUrl("messages?labelIds=INBOX&maxResults=$capped")
        return if (query.isBlank()) base else base + "&q=" + encode(query)
    }

    fun messageUrl(id: String): String = apiUrl("messages/" + encode(id) + "?format=full")

    fun sendUrl(): String = apiUrl("messages/send")

    fun labelUrl(label: String = "INBOX"): String = apiUrl("labels/" + encode(label))

    fun profileUrl(): String = apiUrl("profile")

    /** Never show a whole token in the UI or the activity log. */
    fun redact(secret: String): String =
        if (secret.length <= 6) "hidden" else "…" + secret.takeLast(4)

    fun describe(): String =
        "Gmail ke liye aapke apne Google Cloud project ka OAuth client ID chahiye (PKCE, koi client " +
            "secret nahi). Scope sirf inbox padhna aur mail compose/send karna hai. Access token " +
            "phone par encrypted rehta hai aur bina aapke tap ke koi mail nahi jaata. Bina client ID " +
            "ke ye module connect nahi hota — main nakli inbox nahi dikhata."

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun decode(value: String): String = try {
        java.net.URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        value
    }
}
