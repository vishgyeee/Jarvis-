package com.jarvis

/** Pure policy helpers for user-controlled memory import/export and bounded retention. */
object LongTermMemoryPolicy {
    const val MAX_ITEMS = 100
    const val MAX_FACT_LENGTH = 240

    fun cleanFact(fact: String): String =
        fact.replace(Regex("\\s+"), " ").trim().take(MAX_FACT_LENGTH)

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

    fun importLines(existing: List<String>, text: String): List<String> {
        val merged = existing.toMutableList()
        text.lineSequence().map(::cleanFact).filter(String::isNotBlank).forEach { fact ->
            if (canAdd(merged, fact)) {
                merged.add(fact)
                while (merged.size > MAX_ITEMS) merged.removeAt(0)
            }
        }
        return merged
    }

    fun exportLines(facts: List<String>): String =
        facts.map(::cleanFact).filter(String::isNotBlank).takeLast(MAX_ITEMS).joinToString("\\n")
}
