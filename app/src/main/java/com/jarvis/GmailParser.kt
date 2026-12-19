package com.jarvis

import org.json.JSONObject
import java.util.Base64

/**
 * Pure Gmail JSON/MIME helpers: message summaries, inbox listing, RFC 822 building and base64url.
 *
 * Kept free of Android classes so every branch is unit tested.
 */
object GmailParser {

    data class MessageRef(val id: String, val threadId: String)

    data class MailSummary(
        val id: String,
        val subject: String,
        val from: String,
        val snippet: String,
        val date: String,
        val unread: Boolean,
        val body: String = ""
    )

    fun parseProfileEmail(raw: String): String? {
        val json = safeObject(raw) ?: return null
        val email = json.optString("emailAddress").trim()
        return if (isProbablyEmail(email)) email else null
    }

    fun parseUnreadCount(raw: String): Int {
        val json = safeObject(raw) ?: return 0
        val messages = json.optInt("messagesUnread", 0)
        val threads = json.optInt("threadsUnread", 0)
        return maxOf(messages, threads).coerceIn(0, 100_000)
    }

    fun parseMessageList(raw: String): List<MessageRef> {
        val json = safeObject(raw) ?: return emptyList()
        val array = json.optJSONArray("messages") ?: return emptyList()
        val result = ArrayList<MessageRef>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            if (id.isBlank()) continue
            result.add(MessageRef(id, item.optString("threadId").trim()))
            if (result.size >= GmailPolicy.MAX_MESSAGES) break
        }
        return result
    }

    fun parseMessage(raw: String): MailSummary? {
        val json = safeObject(raw) ?: return null
        val id = json.optString("id").trim()
        if (id.isBlank()) return null
        val payload = json.optJSONObject("payload")
        val headers = headerMap(payload)
        val labels = json.optJSONArray("labelIds")
        var unread = false
        if (labels != null) {
            for (index in 0 until labels.length()) {
                if (labels.optString(index).equals("UNREAD", ignoreCase = true)) unread = true
            }
        }
        val body = bodyText(payload)
        return MailSummary(
            id = id,
            subject = headers["subject"].orEmpty().ifBlank { "(no subject)" }.take(200),
            from = headers["from"].orEmpty().take(200),
            snippet = json.optString("snippet").take(400),
            date = headers["date"].orEmpty().take(80),
            unread = unread,
            body = body.take(GmailPolicy.MAX_BODY_CHARS)
        )
    }

    /** Gmail `internalDate` in millis, or 0 when absent. */
    fun internalDate(raw: String): Long {
        val json = safeObject(raw) ?: return 0L
        return json.optString("internalDate").toLongOrNull() ?: 0L
    }

    fun parseSendResponse(raw: String): String? {
        val json = safeObject(raw) ?: return null
        val id = json.optString("id").trim()
        return id.ifBlank { null }
    }

    /** Google error text without leaking the token that was used. */
    fun errorMessage(raw: String, code: Int): String {
        val json = safeObject(raw)
        val message = json?.optJSONObject("error")?.optString("message").orEmpty().take(200)
        return when {
            code == 401 -> "Gmail session expire ho gaya. Dobara connect karo."
            code == 403 -> "Gmail permission nahi mili. " + message.ifBlank { "Scope ya quota check karo." }
            code == 429 -> "Gmail rate limit. Thodi der baad try karo."
            message.isNotBlank() -> "Gmail error ($code): $message"
            else -> "Gmail error ($code)."
        }
    }

    fun isProbablyEmail(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.length !in 5..254) return false
        if (clean.any { it.isWhitespace() }) return false
        val at = clean.indexOf('@')
        if (at <= 0 || at != clean.lastIndexOf('@')) return false
        val domain = clean.substring(at + 1)
        return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.') &&
            domain.all { it.isLetterOrDigit() || it == '.' || it == '-' }
    }

    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    fun base64UrlEncode(text: String): String = base64UrlEncode(text.toByteArray(Charsets.UTF_8))

    fun base64UrlDecode(text: String): String = try {
        val normalized = text.trim().replace('-', '+').replace('_', '/')
        String(Base64.getDecoder().decode(normalized), Charsets.UTF_8)
    } catch (_: Exception) {
        ""
    }

    /** Strips CR/LF so a subject or name can never inject extra headers. */
    fun sanitizeHeader(value: String): String = value
        .replace("\r", " ")
        .replace("\n", " ")
        .replace(Regex("[\\u0000-\\u001F]"), " ")
        .trim()
        .take(300)

    /** RFC 2047 encoded-word, needed when the subject/name has non-ASCII (Hindi) characters. */
    fun encodeHeader(value: String): String {
        val clean = sanitizeHeader(value)
        if (clean.all { it.code in 32..126 }) return clean
        return "=?UTF-8?B?" + Base64.getEncoder().encodeToString(clean.toByteArray(Charsets.UTF_8)) + "?="
    }

    fun buildRfc822(to: String, subject: String, body: String): String = buildString {
        append("To: ").append(sanitizeHeader(to)).append("\r\n")
        append("Subject: ").append(encodeHeader(subject)).append("\r\n")
        append("MIME-Version: 1.0\r\n")
        append("Content-Type: text/plain; charset=UTF-8\r\n")
        append("Content-Transfer-Encoding: 8bit\r\n")
        append("\r\n")
        append(body.take(GmailPolicy.MAX_BODY_CHARS))
    }

    /** Base64url body for `POST /messages/send`. */
    fun encodeForGmail(to: String, subject: String, body: String): String =
        base64UrlEncode(buildRfc822(to, subject, body))

    private fun safeObject(raw: String): JSONObject? {
        if (raw.isBlank()) return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun headerMap(payload: JSONObject?): Map<String, String> {
        val headers = payload?.optJSONArray("headers") ?: return emptyMap()
        val map = HashMap<String, String>()
        for (index in 0 until headers.length()) {
            val item = headers.optJSONObject(index) ?: continue
            val name = item.optString("name").trim().lowercase()
            if (name.isBlank() || map.containsKey(name)) continue
            map[name] = item.optString("value").trim()
        }
        return map
    }

    private fun bodyText(payload: JSONObject?): String {
        payload ?: return ""
        val mime = payload.optString("mimeType").lowercase()
        val data = payload.optJSONObject("body")?.optString("data").orEmpty()
        if (mime == "text/plain" && data.isNotBlank()) return base64UrlDecode(data)
        val parts = payload.optJSONArray("parts")
        if (parts != null) {
            for (index in 0 until parts.length()) {
                val text = bodyText(parts.optJSONObject(index))
                if (text.isNotBlank()) return text
            }
        }
        return if (data.isNotBlank()) base64UrlDecode(data) else ""
    }
}
