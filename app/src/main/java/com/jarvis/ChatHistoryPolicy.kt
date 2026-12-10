package com.jarvis

/**
 * Keeps cloud chat history valid for provider APIs: bounded in size and always starting
 * with a user turn (Claude and Gemini reject a history that starts with the assistant).
 */
object ChatHistoryPolicy {
    const val MAX_TURNS = 20

    data class Turn(val role: String, val content: String)

    fun trim(turns: List<Turn>, maxTurns: Int = MAX_TURNS): List<Turn> {
        val limit = maxTurns.coerceAtLeast(1)
        val cleaned = turns.filter {
            (it.role == "user" || it.role == "assistant") && it.content.isNotBlank()
        }
        val bounded = if (cleaned.size > limit) cleaned.takeLast(limit) else cleaned
        return bounded.dropWhile { it.role != "user" }
    }
}
