package com.jarvis

import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException

/** Friendly Hinglish explanations for cloud AI provider failures. */
object ProviderErrors {
    fun describe(code: Int): String = when (code) {
        400 -> "Request galat thi (400). Conversation ya model setting check karo."
        401, 403 -> "API key galat ya expire hai ($code). Sahi key dobara save karo."
        404 -> "Model ya endpoint nahi mila (404). App ka model setting update karna pad sakta hai."
        408 -> "Request time out ho gayi (408). Dobara try karo."
        429 -> "Provider ki limit ya quota poori ho gayi (429). Thodi der baad try karo."
        in 500..599 -> "Provider abhi busy ya down hai ($code). Thodi der baad try karo."
        else -> "Provider ne error $code diya."
    }

    fun describeNetwork(error: IOException): String = when (error) {
        is InterruptedIOException -> "Provider ne time par jawab nahi diya. Dobara try karo."
        is UnknownHostException -> "Internet connection nahi mila. Network check karo."
        else -> "Network error: " + (error.message ?: "unknown")
    }
}
