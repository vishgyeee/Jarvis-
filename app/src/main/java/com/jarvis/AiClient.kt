package com.jarvis

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * One place for provider request bodies, HTTP requests and reply parsing.
 *
 * Request building and reply parsing are pure functions so they can be unit tested without
 * network access. [ask] adds the safety checks and the blocking call used by the background
 * voice service.
 */
object AiClient {
    const val MAX_HISTORY_MESSAGES = 20
    const val MAX_REPLY_CHARS = 8_000

    data class Message(val role: String, val content: String)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Blocking chat call used by the foreground voice service (never call on the main thread). */
    fun ask(
        context: Context,
        question: String,
        history: List<Message> = emptyList(),
        guidance: String? = null
    ): String {
        val clean = question.trim()
        require(clean.isNotBlank()) { "Question is empty." }
        if (SafetyCenter.isKillSwitchActive(context)) {
            throw IllegalStateException("Emergency stop is active.")
        }
        require(SafetyCenter.isCloudAiAllowed(context)) { "Cloud AI permission is OFF." }
        val provider = AiProviders.selected(context)
        val key = AiProviders.key(context, provider)
        require(key.isNotBlank()) { "${AiProviders.name(provider)} API key is missing." }
        val model = AiProviders.model(context, provider)
        val messages = bounded(history) + Message("user", clean)
        val body = buildRequestBody(
            provider = provider,
            model = model,
            systemPrompt = AssistantPersona.systemPrompt(context, guidance),
            messages = messages,
            maxTokens = 500
        )
        val request = buildRequest(provider, key, model, body)
        SafetyCenter.record(context, "CLOUD_AI_REQUEST_SENT")
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "${AiProviders.name(provider)} returned HTTP ${response.code}. " +
                        "Check the API key, quota and model ID."
                )
            }
            return parseReply(provider, raw)
        }
    }

    internal fun bounded(history: List<Message>): List<Message> = history
        .filter { it.role in setOf("user", "assistant") && it.content.isNotBlank() }
        .takeLast(MAX_HISTORY_MESSAGES)

    internal fun buildRequestBody(
        provider: Int,
        model: String,
        systemPrompt: String,
        messages: List<Message>,
        maxTokens: Int
    ): String {
        val safeMessages = bounded(messages)
        val boundedTokens = maxTokens.coerceIn(64, 2_000)
        return when (AiProviders.normalize(provider)) {
            AiProviders.CLAUDE -> {
                val array = JSONArray()
                safeMessages.forEach { message ->
                    array.put(
                        JSONObject()
                            .put("role", if (message.role == "assistant") "assistant" else "user")
                            .put("content", message.content)
                    )
                }
                JSONObject()
                    .put("model", model)
                    .put("max_tokens", boundedTokens)
                    .put("system", systemPrompt)
                    .put("messages", array)
                    .toString()
            }
            AiProviders.GEMINI -> {
                val contents = JSONArray()
                safeMessages.forEach { message ->
                    contents.put(
                        JSONObject()
                            .put("role", if (message.role == "assistant") "model" else "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", message.content)))
                    )
                }
                JSONObject()
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                    .put("contents", contents)
                    .put("generationConfig", JSONObject().put("maxOutputTokens", boundedTokens))
                    .toString()
            }
            else -> {
                val array = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                safeMessages.forEach { message ->
                    array.put(
                        JSONObject()
                            .put("role", if (message.role == "assistant") "assistant" else "user")
                            .put("content", message.content)
                    )
                }
                JSONObject()
                    .put("model", model)
                    .put("messages", array)
                    .put("max_tokens", boundedTokens)
                    .toString()
            }
        }
    }

    internal fun buildRequest(provider: Int, apiKey: String, model: String, body: String): Request {
        val json = "application/json".toMediaType()
        return when (AiProviders.normalize(provider)) {
            AiProviders.CLAUDE -> Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .addHeader("x-api-key", apiKey)
                .addHeader("anthropic-version", "2023-06-01")
                .addHeader("content-type", "application/json")
                .post(body.toRequestBody(json))
                .build()
            AiProviders.GEMINI -> Request.Builder()
                .url(
                    "https://generativelanguage.googleapis.com/v1beta/models/" +
                        URLEncoder.encode(model, "UTF-8") + ":generateContent?key=" +
                        URLEncoder.encode(apiKey, "UTF-8")
                )
                .addHeader("content-type", "application/json")
                .post(body.toRequestBody(json))
                .build()
            else -> Request.Builder()
                .url("https://openrouter.ai/api/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("content-type", "application/json")
                .post(body.toRequestBody(json))
                .build()
        }
    }

    internal fun parseReply(provider: Int, raw: String): String {
        if (raw.isBlank()) throw IllegalStateException("The AI provider returned an empty response.")
        val json = try {
            JSONObject(raw)
        } catch (_: Exception) {
            throw IllegalStateException("The AI provider returned an unreadable response.")
        }
        providerErrorMessage(json)?.let { throw IllegalStateException(it) }

        val reply = when (AiProviders.normalize(provider)) {
            AiProviders.CLAUDE -> buildString {
                val content = json.optJSONArray("content")
                if (content != null) {
                    for (i in 0 until content.length()) {
                        val block = content.optJSONObject(i) ?: continue
                        val type = block.optString("type", "text")
                        if (type == "text") append(block.optString("text"))
                    }
                }
            }
            AiProviders.GEMINI -> {
                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }
            }
            else -> json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
        }.trim()

        if (reply.isBlank()) {
            val reason = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optString("finishReason")
                .orEmpty()
            throw IllegalStateException(
                if (reason.isNotBlank()) "The AI reply was blocked (reason: $reason)."
                else "The AI provider returned no text."
            )
        }
        return reply.take(MAX_REPLY_CHARS)
    }

    private fun providerErrorMessage(json: JSONObject): String? {
        val error = json.optJSONObject("error") ?: return null
        val message = error.optString("message").take(200)
        return "AI provider error: " + message.ifBlank { "request failed." }
    }
}
