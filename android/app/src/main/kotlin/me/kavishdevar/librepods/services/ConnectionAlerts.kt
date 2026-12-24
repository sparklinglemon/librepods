package me.kavishdevar.librepods.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationCompat
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.core.devices.Battery
import me.kavishdevar.librepods.core.devices.BatteryComponent
import me.kavishdevar.librepods.core.devices.BatteryStatus
import me.kavishdevar.librepods.presentation.activities.MainActivity
import java.text.NumberFormat

// Only live A2DP broadcasts enter this tracker. Never synthesize events from
// restored devices, AACP state, ear detection or cached battery updates.
internal class ConnectionSessions {
    private val connected = mutableSetOf<String>()
    private var owner: String? = null

    fun connect(address: String, wasConnected: Boolean, enabled: Boolean): Boolean {
        if (!connected.add(address) || wasConnected || !enabled) return false
        owner = address
        return true
    }

    fun disconnect(address: String): Boolean {
        connected.remove(address)
        if (owner != address) return false
        owner = null
        return true
    }

    fun clear() {
        connected.clear()
        owner = null
    }
}

internal fun currentReadings(batteries: Set<Battery>, now: Long): List<Battery> =
    BatteryComponent.entries.mapNotNull { part ->
        batteries.filter { it.component == part }.maxByOrNull { it.timestamp }?.takeIf {
            it.level in 0..100 && now - it.timestamp in 0L..60_000L &&
                it.status != BatteryStatus.DISCONNECTED && it.status != BatteryStatus.UNKNOWN
        }
    }

internal class ConnectionAlerts(private val context: Context) {
    companion object {
        const val CHANNEL = "connection_alerts"
        private const val ID = 7
    }

    private val manager = context.getSystemService(NotificationManager::class.java)
    private val sessions = ConnectionSessions()

    init {
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.connection_alerts), NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        })
        cancel()
    }

    fun cancel() = manager.cancel(CHANNEL, ID)

    fun clear() {
        sessions.clear()
        cancel()
    }

    fun disconnect(address: String) {
        if (sessions.disconnect(address)) cancel()
    }

    fun connect(device: AppleDevice, wasConnected: Boolean, enabled: Boolean) {
        if (!sessions.connect(device.macAddress.value, wasConnected, enabled)) return
        cancel()
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ||
            !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return

        val name = device.metadata.value.name.ifBlank { "AirPods" }
        val formatter = NumberFormat.getPercentInstance()
        val details = currentReadings(device.state.value.battery, System.currentTimeMillis()).joinToString(" · ") {
            val label = when (it.component) {
                BatteryComponent.LEFT -> R.string.left
                BatteryComponent.RIGHT -> R.string.right
                BatteryComponent.CASE -> R.string.case_alt
                BatteryComponent.HEADSET -> R.string.battery
            }
            context.getString(R.string.connection_reading, context.getString(label), formatter.format(it.level / 100.0))
        }
        val timeout = context.getSystemService(AccessibilityManager::class.java)
            .getRecommendedTimeoutMillis(15_000, AccessibilityManager.FLAG_CONTENT_TEXT or
                AccessibilityManager.FLAG_CONTENT_ICONS or AccessibilityManager.FLAG_CONTENT_CONTROLS)
        val open = PendingIntent.getActivity(context, ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        fun base() = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_airpods)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(timeout.toLong())
            .setCategory(Notification.CATEGORY_STATUS)

        val notification = base()
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(base().setContentTitle(context.getString(R.string.connection_private)).build())
            .setContentTitle(context.getString(R.string.connection_title, name))
            .setContentText(details.takeIf { it.isNotEmpty() })
            .build()
        manager.notify(CHANNEL, ID, notification)
    }
}
