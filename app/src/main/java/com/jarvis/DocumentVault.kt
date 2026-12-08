package com.jarvis

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.provider.OpenableColumns
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores user-selected plain-text documents encrypted with an Android Keystore AES-GCM key. */
object DocumentVault {
    private const val ALIAS = "jarvis_document_vault_v1"
    private const val INDEX = "document_vault_index"

    data class Entry(val id: String, val name: String, val size: Long)

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context, "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    fun list(context: Context): List<Entry> {
        val array = try { JSONArray(prefs(context).getString(INDEX, "[]") ?: "[]") }
            catch (_: Exception) { JSONArray() }
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            Entry(item.optString("id"), item.optString("name"), item.optLong("size"))
        }
    }

    fun importText(context: Context, uri: Uri): Entry {
        val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
        } ?: "document.txt"
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= 2 * 1024 * 1024) { "Text file 2 MB se chhoti honi chahiye." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IllegalArgumentException("File read nahi ho payi.")
        val id = UUID.randomUUID().toString()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(bytes)
        File(context.filesDir, "vault_$id.bin").writeBytes(encrypted)
        val entry = Entry(id, name.take(120), bytes.size.toLong())
        val current = list(context).toMutableList()
        current.add(entry)
        val array = JSONArray()
        current.forEach { array.put(JSONObject().put("id", it.id).put("name", it.name).put("size", it.size)) }
        prefs(context).edit().putString(INDEX, array.toString()).apply()
        SafetyCenter.record(context, "DOCUMENT_VAULT_IMPORT")
        return entry
    }

    fun readText(context: Context, id: String): String {
        require(id.matches(Regex("[a-f0-9-]{36}"))) { "Invalid document id" }
        val encrypted = File(context.filesDir, "vault_$id.bin").readBytes()
        require(encrypted.size >= 13) { "Encrypted file invalid" }
        val iv = encrypted.copyOfRange(0, 12)
        val payload = encrypted.copyOfRange(12, encrypted.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(payload).toString(Charsets.UTF_8)
    }

    fun delete(context: Context, id: String) {
        require(id.matches(Regex("[a-f0-9-]{36}"))) { "Invalid document id" }
        File(context.filesDir, "vault_$id.bin").delete()
        val array = JSONArray()
        list(context).filterNot { it.id == id }.forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name).put("size", it.size))
        }
        prefs(context).edit().putString(INDEX, array.toString()).apply()
        SafetyCenter.record(context, "DOCUMENT_VAULT_DELETE")
    }
}
