package com.jarvis

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Blocking Gmail REST calls. Never run these on the main thread.
 *
 * Only two scopes are used (readonly + compose), tokens come from [GmailAuth], and a 401 triggers
 * exactly one refresh attempt before the user is asked to reconnect.
 */
object GmailClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json".toMediaType()

    class GmailException(message: String) : Exception(message)

    internal fun exchangeCode(clientId: String, code: String, verifier: String): GmailPolicy.Tokens {
        val body = GmailPolicy.tokenRequestBody(clientId, code, verifier)
            .toRequestBody("application/x-www-form-urlencoded".toMediaType())
        val request = Request.Builder()
            .url(GmailPolicy.TOKEN_ENDPOINT)
            .post(body)
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val tokens = GmailPolicy.parseTokenResponse(raw, System.currentTimeMillis())
            if (!response.isSuccessful || tokens == null) {
                throw GmailException(
                    if (response.isSuccessful) "Google ne token nahi diya."
                    else GmailParser.errorMessage(raw, response.code)
                )
            }
            return tokens
        }
    }

    private fun refresh(context: Context): GmailPolicy.Tokens {
        val current = GmailAuth.tokens(context)
        val clientId = GmailAuth.clientId(context)
        if (!GmailPolicy.hasRefreshToken(current)) {
            throw GmailException("Gmail dobara connect karna hoga (refresh token nahi hai).")
        }
        val body = GmailPolicy.refreshRequestBody(clientId, current.refresh)
            .toRequestBody("application/x-www-form-urlencoded".toMediaType())
        val request = Request.Builder()
            .url(GmailPolicy.TOKEN_ENDPOINT)
            .post(body)
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val tokens = GmailPolicy.parseTokenResponse(raw, System.currentTimeMillis(), current.refresh)
            if (!response.isSuccessful || tokens == null) {
                throw GmailException(GmailParser.errorMessage(raw, response.code))
            }
            GmailAuth.saveTokens(context, tokens)
            SafetyCenter.record(context, "GMAIL_TOKEN_REFRESHED")
            return tokens
        }
    }

    private fun accessToken(context: Context): String {
        val tokens = GmailAuth.tokens(context)
        if (!GmailPolicy.requiresRefresh(tokens, System.currentTimeMillis())) return tokens.access
        if (!GmailPolicy.hasRefreshToken(tokens)) {
            throw GmailException("Gmail session expire ho gaya — Settings se dobara connect karo.")
        }
        return refresh(context).access
    }

    private fun get(context: Context, url: String): String = authorized(context, "GET", url, null)

    private fun authorized(context: Context, method: String, url: String, body: String?): String {
        var token = accessToken(context)
        repeat(2) { attempt ->
            val builder = Request.Builder().url(url).header("Authorization", "Bearer $token")
            when (method) {
                "POST" -> builder.post(
                    (body ?: "{}").toRequestBody(jsonMedia)
                )
                else -> builder.get()
            }
            http.newCall(builder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code == 401 && attempt == 0) {
                    token = refresh(context).access
                    return@repeat
                }
                if (!response.isSuccessful) {
                    throw GmailException(GmailParser.errorMessage(raw, response.code))
                }
                return raw
            }
        }
        throw GmailException("Gmail request fail ho gayi.")
    }

    fun accountEmail(context: Context): String {
        val raw = get(context, GmailPolicy.profileUrl())
        val email = GmailParser.parseProfileEmail(raw) ?: ""
        if (email.isNotBlank()) GmailAuth.setAccount(context, email)
        return email
    }

    fun unreadCount(context: Context): Int =
        GmailParser.parseUnreadCount(get(context, GmailPolicy.labelUrl("INBOX")))

    /** Newest inbox messages with subject/from/snippet (bodies stay on the phone). */
    fun inbox(context: Context, max: Int = 10): List<GmailParser.MailSummary> {
        val list = GmailParser.parseMessageList(get(context, GmailPolicy.inboxUrl(max)))
        return list.mapNotNull { ref ->
            try {
                GmailParser.parseMessage(get(context, GmailPolicy.messageUrl(ref.id)))
            } catch (error: GmailException) {
                // One unreadable message must not hide the rest of the inbox.
                null
            }
        }
    }

    /** Unread count + 5 newest subjects, cached for the dashboard widget. */
    fun sync(context: Context) {
        val unread = unreadCount(context)
        val latest = try {
            inbox(context, 5).map { summary ->
                (if (summary.unread) "• " else "  ") + summary.subject
            }
        } catch (_: GmailException) {
            emptyList()
        }
        GmailAuth.saveSync(context, unread, latest)
        SafetyCenter.record(context, "GMAIL_SYNCED")
    }

    /**
     * Sends one plain-text mail only after consuming a one-time approval bound to this exact
     * recipient, subject and body. The caller issues the token after the final review screen.
     */
    fun send(context: Context, to: String, subject: String, body: String, approvalToken: String): String {
        if (SafetyCenter.isKillSwitchActive(context)) throw GmailException("Emergency stop active hai.")
        if (!GmailParser.isProbablyEmail(to)) throw GmailException("Email address theek nahi hai.")
        if (body.isBlank()) throw GmailException("Mail ka body khaali hai.")
        val approvalAction = GmailPolicy.sendApprovalAction(to, subject, body)
        if (!SafetyCenter.consumeOneTimeApproval(context, approvalAction, approvalToken)) {
            throw GmailException("Mail approval missing, expired or does not match this message.")
        }
        val raw = GmailParser.encodeForGmail(to, subject, body)
        val payload = JSONObject().put("raw", raw).toString()
        val response = authorized(context, "POST", GmailPolicy.sendUrl(), payload)
        val id = GmailParser.parseSendResponse(response)
        SafetyCenter.record(context, "GMAIL_MAIL_SENT")
        return id ?: "sent"
    }

    /** Token endpoint helper used by the connect screen (no access token yet). */
    fun exchangeRedirect(context: Context, redirectUri: String): GmailAuth.Complete =
        GmailAuth.complete(context, redirectUri)
}
