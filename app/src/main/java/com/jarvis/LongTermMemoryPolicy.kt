package com.jarvis

/** Pure policy helpers for user-controlled memory import/export and configurable retention. */
object LongTermMemoryPolicy {
    const val MAX_ITEMS = 100
    const val MAX_FACT_LENGTH = 240
    val RETENTION_LIMITS = listOf(25, 50, 100)

    fun cleanFact(fact: String): String =
        fact.replace(Regex("\\s+"), " ").trim().take(MAX_FACT_LENGTH)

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
