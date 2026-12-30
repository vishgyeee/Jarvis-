package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Local allow-list of apps Jarvis is permitted to open/drive. Banking apps are always excluded. */
object AppControlStore {
    private const val KEY_ALLOW_ALL = "app_control_allow_all"
    private const val KEY_ALLOWED = "app_control_allowed"

    fun allowAll(context: Context): Boolean = prefs(context).getBoolean(KEY_ALLOW_ALL, false)

    fun setAllowAll(context: Context, allowAll: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALLOW_ALL, allowAll).apply()
        SafetyCenter.record(context, if (allowAll) "APP_CONTROL_ALLOW_ALL" else "APP_CONTROL_SELECTED_ONLY")
    }

    fun allowed(context: Context): Set<String> =
        AppControlPolicy.parseAllowed(prefs(context).getString(KEY_ALLOWED, ""))

    fun setAllowed(context: Context, packageName: String, allow: Boolean) {
        val next = AppControlPolicy.setAllowed(allowed(context), packageName, allow)
        prefs(context).edit().putString(KEY_ALLOWED, AppControlPolicy.serializeAllowed(next)).apply()
        SafetyCenter.record(context, "APP_CONTROL_UPDATED")
    }

    /** Switches from allow-all to a bounded explicit list in one preference write. */
    fun setSelectedPackages(context: Context, packages: Set<String>) {
        val selected = packages.map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(AppControlPolicy.MAX_ALLOWED)
            .toSet()
        prefs(context).edit()
            .putBoolean(KEY_ALLOW_ALL, false)
            .putString(KEY_ALLOWED, AppControlPolicy.serializeAllowed(selected))
            .apply()
        SafetyCenter.record(context, "APP_CONTROL_SELECTED_ONLY")
    }

    fun isControlAllowed(context: Context, packageName: String): Boolean =
        AppControlPolicy.canControl(packageName, allowed(context), allowAll(context))

    fun reason(context: Context, packageName: String): String =
        AppControlPolicy.reason(packageName, allowed(context), allowAll(context))

    fun reset(context: Context) {
        prefs(context).edit().remove(KEY_ALLOWED).putBoolean(KEY_ALLOW_ALL, false).apply()
        SafetyCenter.record(context, "APP_CONTROL_RESET")
    }

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
