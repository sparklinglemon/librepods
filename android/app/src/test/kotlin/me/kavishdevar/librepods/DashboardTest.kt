package me.kavishdevar.librepods

import me.kavishdevar.librepods.core.devices.*
import me.kavishdevar.librepods.data.app.*
import me.kavishdevar.librepods.database.Converters
import me.kavishdevar.librepods.database.app.AppSettingsEntity
import me.kavishdevar.librepods.database.app.SettingsBackup
import me.kavishdevar.librepods.presentation.components.apple.pairedReading
import org.junit.Assert.*
import org.junit.Test

class DashboardTest {
    @Test fun visibleButtonsRetainCommandNumbers() {
        val commands = listOf(1, 3, 4, 2)
        assertEquals(commands, visibleModes(true, true, null).map { it.command })
        ListeningOption.entries.forEach { hidden ->
            assertEquals(commands - hidden.command, visibleModes(true, true, hidden).map { it.command })
        }
        assertEquals(listOf(3, 2), visibleModes(false, false, ListeningOption.CANCELLATION).map { it.command })
        assertEquals(listOf(3, 4, 2), visibleModes(false, true, ListeningOption.ADAPTIVE).map { it.command })
    }

    @Test fun backupAndRoomKeepModeAndFeedbackPreferences() {
        val preferences = AccessibilitySettings(hiddenMode = ListeningOption.OFF, haptics = false, reduceMotion = true)
        val backup = SettingsBackup(AppSettingsEntity(accessibilitySettings = preferences), emptyMap())
        assertEquals(backup, SettingsBackup.read(backup.encode().inputStream()))
        assertEquals(preferences, Converters.bytesToAccessibilitySettings(Converters.accessibilitySettingsToBytes(preferences)))
        assertEquals(AccessibilitySettings(), Converters.bytesToAccessibilitySettings(byteArrayOf(0xbf.toByte(), 0xff.toByte())))
    }

    @Test fun caseUsesLowerCurrentEarbudCharge() {
        val left = Battery(BatteryComponent.LEFT, 86, BatteryStatus.NOT_CHARGING, BatterySource.AACP, 10)
        val right = left.copy(component = BatteryComponent.RIGHT, level = 82)
        val case = left.copy(component = BatteryComponent.CASE, level = 5)
        assertEquals(right, setOf(left, right, case, right.copy(timestamp = 5, level = 9)).pairedReading())
        assertEquals(0, setOf(left, right.copy(level = 0)).pairedReading()?.level)
        assertEquals(left, setOf(left, right.copy(status = BatteryStatus.DISCONNECTED)).pairedReading())
        assertNull(setOf(case).pairedReading())
    }
}
