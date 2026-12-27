package com.jarvis

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.util.Locale

/**
 * Real device status for the dashboard: battery, network and storage.
 * Every value is read from Android; when a reading is unavailable it is reported as unknown
 * instead of being invented.
 */
object SystemStatus {
    data class Status(
        val batteryPercent: Int,
        val charging: Boolean,
        val online: Boolean,
        val networkLabel: String,
        val freeStorageGb: Double,
        val totalStorageGb: Double
    )

    fun read(context: Context): Status {
        val battery = battery(context)
        val network = network(context)
        val storage = storage()
        return Status(
            batteryPercent = battery.first,
            charging = battery.second,
            online = network.first,
            networkLabel = network.second,
            freeStorageGb = storage.first,
            totalStorageGb = storage.second
        )
    }

    /** One-line summary used by voice ("status batao"). */
    fun summary(status: Status): String = buildString {
        if (status.batteryPercent >= 0) {
            append("Battery ").append(status.batteryPercent).append("%")
            if (status.charging) append(" (charging)")
        } else {
            append("Battery level nahi mila")
        }
        append(", network ").append(status.networkLabel)
        if (status.totalStorageGb > 0) {
            append(", storage ").append(formatGb(status.freeStorageGb)).append(" GB free")
        }
        append(".")
    }

    fun formatGb(value: Double): String = String.format(Locale.US, "%.1f", value)

    private fun battery(context: Context): Pair<Int, Boolean> {
        val manager = try {
            context.getSystemService(BatteryManager::class.java)
        } catch (_: Exception) {
            null
        }
        val percent = try {
            manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        } catch (_: Exception) {
            -1
        }
        val charging = try {
            manager?.isCharging() ?: false
        } catch (_: Exception) {
            false
        }
        return percent to charging
    }

    private fun network(context: Context): Pair<Boolean, String> {
        return try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false to "unknown"
            val network = manager.activeNetwork ?: return false to "offline"
            val caps = manager.getNetworkCapabilities(network) ?: return false to "offline"
            val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val label = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "offline"
            }
            online to label
        } catch (_: Exception) {
            false to "unknown"
        }
    }

    private fun storage(): Pair<Double, Double> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            val gb = 1024.0 * 1024.0 * 1024.0
            (stat.availableBytes / gb) to (stat.totalBytes / gb)
        } catch (_: Exception) {
            0.0 to 0.0
        }
    }
}
