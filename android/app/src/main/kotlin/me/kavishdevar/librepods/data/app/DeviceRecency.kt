package me.kavishdevar.librepods.data.app

import android.content.Context
import me.kavishdevar.librepods.core.devices.Battery
import me.kavishdevar.librepods.core.bluetooth.MacAddress

/** Track successful connections, never scan sightings or battery updates. */
object DeviceRecency {
    fun preferences(context: Context) = context.getSharedPreferences("device_recency", Context.MODE_PRIVATE)

    fun summary(batteries: Set<Battery>) = batteries.filter { it.level in 0..100 }
        .sortedBy { it.component.ordinal }.joinToString("  ") { "${it.component.name.first()} ${it.level}%" }

    fun rememberCharge(context: Context, address: MacAddress, readings: Set<Battery>) {
        val summary = summary(readings)
        if (summary.isNotEmpty()) preferences(context).edit().putString("charge:${address.value}", summary).apply()
    }

    fun connected(context: Context, address: MacAddress) {
        preferences(context).edit().putLong(address.value, System.currentTimeMillis()).apply()
    }
}
