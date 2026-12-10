package com.jarvis

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Shared cloud-AI settings. Model IDs live here so they are easy to update when a provider
 * retires a model (for example gemini-2.0-flash was shut down on 2026-06-01).
 */
object AiHttp {
    const val CLAUDE_MODEL = "claude-opus-5-5"
    const val GEMINI_MODEL = "gemini-3.8-flash"
    const val OPENROUTER_MODEL = "qwen/qwen3.6-plus-preview:free"
    const val GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent"

    /** LLM replies can take longer than OkHttp's 10 second default read timeout. */
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    /** Friendly, non-leaky explanation of a provider HTTP status (never echoes the response body). */
    fun describeError(code: Int): String = when (code) {
        400 -> "Request galat thi ya model ab supported nahi hai (HTTP 400)."
        401, 403 -> "API key galat/expire hai ya access nahi hai (HTTP $code). Nayi key save karo."
        404 -> "Model ya endpoint nahi mila (HTTP 404). Provider ne model band kar diya ho sakta hai."
        408 -> "Provider ne time out kiya (HTTP 408). Dobara try karo."
        429 -> "Quota ya rate limit khatam ho gayi (HTTP 429). Thodi der baad try karo."
        in 500..599 -> "Provider ka server abhi problem mein hai (HTTP $code). Baad mein try karo."
        else -> "Provider ne error diya (HTTP $code)."
    }
}
