package com.jarvis

/** Pure policy helpers for user-controlled memory import/export and configurable retention. */
object LongTermMemoryPolicy {
    const val MAX_ITEMS = 100
    const val MAX_FACT_LENGTH = 240
    const val MAX_PROMPT_FACTS = 20
    const val MAX_PROMPT_CHARS = 2_400
    val RETENTION_LIMITS = listOf(25, 50, 100)

    fun cleanFact(fact: String): String =
        fact.replace(Regex("[\\u0000-\\u001F\\u007F]"), " ")
            .replace(Regex("\\s+"), " ").trim().take(MAX_FACT_LENGTH)

    /** Builds a small, deterministic context slice, prioritizing the newest facts. */
    fun promptFacts(facts: List<String>, maxItems: Int = MAX_PROMPT_FACTS): List<String> {
        val itemLimit = maxItems.coerceIn(0, MAX_PROMPT_FACTS)
        val selected = facts.map(::cleanFact).filter(String::isNotBlank)
            .distinctBy { it.lowercase() }.takeLast(itemLimit)
        val newestFirst = ArrayList<String>(selected.size)
        var used = 0
        for (fact in selected.asReversed()) {
            val remaining = MAX_PROMPT_CHARS - used
            if (remaining <= 0) break
            // Keep facts atomic: never send a truncated fragment of an older fact.
            if (fact.length > remaining) break
            if (fact.isNotBlank()) {
                newestFirst.add(fact)
                used += fact.length
            }
        }
        return newestFirst.asReversed()
    }

    fun normalizeLimit(limit: Int): Int =
        RETENTION_LIMITS.firstOrNull { it == limit } ?: MAX_ITEMS

    fun trimToLimit(facts: List<String>, limit: Int = MAX_ITEMS): List<String> =
        facts.map(::cleanFact).filter(String::isNotBlank).distinctBy { it.lowercase() }
            .takeLast(normalizeLimit(limit))

    fun canAdd(existing: List<String>, fact: String): Boolean {
        val clean = cleanFact(fact)
        return clean.isNotBlank() && existing.none { it.equals(clean, ignoreCase = true) }
    }

    fun update(existing: List<String>, index: Int, fact: String): List<String>? {
        val clean = cleanFact(fact)
        if (clean.isBlank() || index !in existing.indices) return null
        if (existing.indices.any { it != index && existing[it].equals(clean, ignoreCase = true) }) return null
        return existing.toMutableList().also { it[index] = clean }
    }

    fun importLines(existing: List<String>, text: String, limit: Int = MAX_ITEMS): List<String> {
        val bounded = trimToLimit(existing, limit).toMutableList()
        text.lineSequence().map(::cleanFact).filter(String::isNotBlank).forEach { fact ->
            if (canAdd(bounded, fact)) {
                bounded.add(fact)
                while (bounded.size > normalizeLimit(limit)) bounded.removeAt(0)
            }
        }
        return bounded
    }

    fun exportLines(facts: List<String>): String =
        trimToLimit(facts).joinToString("\n")
}
