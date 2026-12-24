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
import me.kavishdevar.librepods.data.app.ConnectionFeedback
import java.text.NumberFormat
import java.util.UUID

// Only live A2DP broadcasts enter this tracker. Never synthesize events from
// restored devices, AACP state, ear detection or cached battery updates.
internal class ConnectionSessions {
    private val connected = mutableSetOf<String>()
    private var owner: String? = null
    var liveToken: String? = null
        private set

    fun isTracking(address: String) = owner == address && liveToken != null

    fun dismiss() {
        owner = null
        liveToken = null
    }

    fun unpin(token: String?): Boolean {
        if (token == null || token != liveToken) return false
        dismiss()
        return true
    }

    fun connect(address: String, wasConnected: Boolean, mode: ConnectionFeedback): Boolean {
        if (!connected.add(address) || wasConnected) return false
        if (mode != ConnectionFeedback.SYSTEM && mode != ConnectionFeedback.LIVE) return false
        liveToken = if (mode == ConnectionFeedback.LIVE) UUID.randomUUID().toString() else null
        owner = address
        return true
    }

    fun disconnect(address: String): Boolean {
        connected.remove(address)
        if (owner != address) return false
        dismiss()
        return true
    }

    fun clear() {
        connected.clear()
        dismiss()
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
        const val UNPIN = "me.kavishdevar.librepods.UNPIN_CONNECTION"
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

    fun cancel() {
        sessions.dismiss()
        manager.cancel(CHANNEL, ID)
    }

    fun unpin(token: String?) {
        if (sessions.unpin(token)) manager.cancel(CHANNEL, ID)
    }

    fun clear() {
        sessions.clear()
        manager.cancel(CHANNEL, ID)
    }

    fun disconnect(address: String) {
        if (sessions.disconnect(address)) manager.cancel(CHANNEL, ID)
    }

    fun connect(device: AppleDevice, wasConnected: Boolean, mode: ConnectionFeedback) {
        if (!sessions.connect(device.macAddress.value, wasConnected, mode)) return
        manager.cancel(CHANNEL, ID)
        post(device)
    }

    fun refresh(device: AppleDevice) {
        if (sessions.isTracking(device.macAddress.value)) post(device)
    }

    private fun post(device: AppleDevice) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ||
            !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        ) {
            cancel()
            return
        }

        val name = device.metadata.value.name.ifBlank { "AirPods" }
        val formatter = NumberFormat.getPercentInstance()
        val readings = currentReadings(device.state.value.battery, System.currentTimeMillis())
        val details = readings.joinToString(" · ") {
            val label = when (it.component) {
                BatteryComponent.LEFT -> R.string.left
                BatteryComponent.RIGHT -> R.string.right
                BatteryComponent.CASE -> R.string.case_alt
                BatteryComponent.HEADSET -> R.string.battery
            }
            context.getString(R.string.connection_reading, context.getString(label), formatter.format(it.level / 100.0))
        }
        val open = PendingIntent.getActivity(context, ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        fun base() = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_airpods)
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_STATUS)

        val builder = base()
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(base().setContentTitle(context.getString(R.string.connection_private)).build())
            .setContentTitle(context.getString(R.string.connection_title, name))
            .setContentText(details.takeIf { it.isNotEmpty() })
        val token = sessions.liveToken
        if (token == null) {
            val timeout = context.getSystemService(AccessibilityManager::class.java)
                .getRecommendedTimeoutMillis(15_000, AccessibilityManager.FLAG_CONTENT_TEXT or
                    AccessibilityManager.FLAG_CONTENT_ICONS or AccessibilityManager.FLAG_CONTENT_CONTROLS)
            builder.setAutoCancel(true).setTimeoutAfter(timeout.toLong())
        } else {
            // A delayed dismissal from the previous connection must not stop this session.
            val unpin = PendingIntent.getService(context, ID,
                Intent(context, LibrePodsService::class.java).apply {
                    action = UNPIN
                    identifier = token
                }, PendingIntent.FLAG_IMMUTABLE)
            val level = readings.filter { it.component != BatteryComponent.CASE }.minOfOrNull { it.level }
            builder.setOngoing(true)
                .setRequestPromotedOngoing(true)
                .apply { if (level != null) setShortCriticalText(formatter.format(level / 100.0)) }
                .setOnlyAlertOnce(true)
                .setDeleteIntent(unpin)
                .addAction(0, context.getString(R.string.connection_unpin), unpin)
        }
        manager.notify(CHANNEL, ID, builder.build())
    }
}
