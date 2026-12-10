package com.jarvis

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * One shared handle to the encrypted "jarvis_secure" preferences.
 * Creating EncryptedSharedPreferences is slow (Keystore + keyset load), so it is created once
 * per process instead of on every voice-loop cycle or command.
 */
object SecurePrefs {
    private const val FILE = "jarvis_secure"

    @Volatile
    private var cached: SharedPreferences? = null

    fun get(context: Context): SharedPreferences {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: create(context.applicationContext).also { cached = it }
        }
    }

    private fun create(context: Context): SharedPreferences = EncryptedSharedPreferences.create(
        context,
        FILE,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
