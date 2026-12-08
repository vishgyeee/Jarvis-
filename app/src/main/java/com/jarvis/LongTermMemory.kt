package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray

/** User-controlled encrypted local memory. Facts are explicitly entered by the user. */
object LongTermMemory {
    private const val KEY = "jarvis_long_term_facts"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context, "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    @Synchronized fun all(context: Context): List<String> {
        val data = try { JSONArray(prefs(context).getString(KEY, "[]") ?: "[]") }
            catch (_: Exception) { JSONArray() }
        return (0 until data.length()).mapNotNull { data.optString(it).takeIf(String::isNotBlank) }
    }

    @Synchronized fun add(context: Context, fact: String): Boolean {
        val clean = LongTermMemoryPolicy.cleanFact(fact)
        if (clean.isBlank()) return false
        val current = all(context).toMutableList()
        if (current.any { it.equals(clean, true) }) return false
        current.add(clean)
        while (current.size > 100) current.removeAt(0)
        prefs(context).edit().putString(KEY, JSONArray(current).toString()).apply()
        SafetyCenter.record(context, "LONG_TERM_MEMORY_ITEM_ADDED")
        return true
    }

    @Synchronized fun update(context: Context, index: Int, fact: String): Boolean {
        val clean = fact.trim().take(240)
        if (clean.isBlank()) return false
        val current = all(context).toMutableList()
        if (index !in current.indices) return false
        current[index] = clean
        prefs(context).edit().putString(KEY, JSONArray(current).toString()).apply()
        SafetyCenter.record(context, "LONG_TERM_MEMORY_ITEM_EDITED")
        return true
    }

    @Synchronized fun remove(context: Context, index: Int) {
        val current = all(context).toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            prefs(context).edit().putString(KEY, JSONArray(current).toString()).apply()
            SafetyCenter.record(context, "LONG_TERM_MEMORY_ITEM_REMOVED")
        }
    }


    @Synchronized fun importText(context: Context, text: String): Int {
        val current = all(context)
        val updated = LongTermMemoryPolicy.importLines(current, text)
        val added = updated.size - current.size
        if (added > 0) {
            prefs(context).edit().putString(KEY, JSONArray(updated).toString()).apply()
            SafetyCenter.record(context, "LONG_TERM_MEMORY_IMPORTED")
        }
        return added
    }

    @Synchronized fun exportText(context: Context): String =
        LongTermMemoryPolicy.exportLines(all(context))
\n    @Synchronized fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
        SafetyCenter.record(context, "LONG_TERM_MEMORY_CLEARED")
    }
}
