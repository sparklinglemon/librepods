package me.kavishdevar.librepods.services

import me.kavishdevar.librepods.core.devices.*
import me.kavishdevar.librepods.data.app.AccessibilitySettings
import me.kavishdevar.librepods.data.app.ConnectionFeedback
import me.kavishdevar.librepods.data.app.ConnectionFeedback.*
import me.kavishdevar.librepods.database.Converters
import org.junit.Assert.*
import org.junit.Test

class ConnectionAlertsTest {
    private val sessions = ConnectionSessions()

    @Test fun onlyOneAlertUntilDisconnected() {
        assertTrue(sessions.connect("a", false, true))
        assertFalse(sessions.connect("a", false, true))
        assertTrue(sessions.disconnect("a"))
        assertFalse(sessions.disconnect("a"))
        assertTrue(sessions.connect("a", false, true))
    }

    @Test fun restartOrChangingModeDoesNotReplay() {
        assertFalse(sessions.connect("a", true, true))
        assertFalse(sessions.connect("b", false, false))
        assertFalse(sessions.connect("b", false, true))
        sessions.clear()
        assertTrue(sessions.connect("b", false, true))
    }

    @Test fun disconnectOfPreviousDeviceKeepsLatestAlert() {
        assertTrue(sessions.connect("a", false, true))
        assertTrue(sessions.connect("b", false, true))
        assertFalse(sessions.disconnect("a"))
        assertTrue(sessions.disconnect("b"))
    }

    @Test fun legacySwitchCombinations() {
        assertEquals(SYSTEM, ConnectionFeedback.migrate(false, emptyList()))
        assertEquals(POPUPS, ConnectionFeedback.migrate(true, emptyList()))
        assertEquals(OFF, ConnectionFeedback.migrate(true, listOf(false to false)))
        assertEquals(POPUPS, ConnectionFeedback.migrate(true, listOf(true to false)))
        assertEquals(POPUPS, ConnectionFeedback.migrate(true, listOf(false to true)))
        assertEquals(POPUPS, ConnectionFeedback.migrate(true, listOf(true to true)))
        assertEquals(POPUPS, ConnectionFeedback.migrate(true, listOf(false to false, true to false)))
    }

    @Test fun oldSettingsCanBeReadAndNewModePersists() {
        assertNull(Converters.bytesToAccessibilitySettings(byteArrayOf(0xbf.toByte(), 0xff.toByte())).connectionFeedback)
        for (mode in ConnectionFeedback.entries) {
            val settings = AccessibilitySettings(haptics = false, connectionFeedback = mode)
            assertEquals(settings, Converters.bytesToAccessibilitySettings(Converters.accessibilitySettingsToBytes(settings)))
        }
    }

    @Test fun omitStaleInvalidOrMissingReadingsAndKeepRealZero() {
        fun reading(part: BatteryComponent, level: Int, age: Long, status: BatteryStatus = BatteryStatus.NOT_CHARGING) =
            Battery(part, level, status, BatterySource.AACP, 100_000L - age)
        val single = reading(BatteryComponent.LEFT, 0, 1)
        val readings = setOf(single, reading(BatteryComponent.RIGHT, 101, 1),
            reading(BatteryComponent.CASE, 50, 61_000), reading(BatteryComponent.RIGHT, 87, 2),
            reading(BatteryComponent.HEADSET, 50, 0, BatteryStatus.DISCONNECTED))
        assertEquals(listOf(single), currentReadings(readings, 100_000L))
        assertTrue(currentReadings(emptySet(), 100_000L).isEmpty())
    }
}
