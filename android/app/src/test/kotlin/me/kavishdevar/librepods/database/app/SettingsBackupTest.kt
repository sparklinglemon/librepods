package me.kavishdevar.librepods.database.app

import androidx.compose.ui.graphics.Color
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.AppleSettings
import me.kavishdevar.librepods.data.app.IslandSettings
import me.kavishdevar.librepods.data.app.OverlayBackgroundColor
import me.kavishdevar.librepods.database.Converters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class SettingsBackupTest {
    private val backup = SettingsBackup(
        app = AppSettingsEntity(
            amoledMode = true,
            overrideMaterialColor = Color(0xFF118844),
            islandSettings = IslandSettings(
                compactBackgroundColor = OverlayBackgroundColor.Surface,
                expandedBackgroundColor = OverlayBackgroundColor.Custom(0xFF111111)
            )
        ),
        devices = mapOf(
            MacAddress("00:11:22:33:44:55") to AppleSettings(headGesturesEnabled = false),
            MacAddress("AA:BB:CC:DD:EE:FF") to AppleSettings(earDetectionEnabled = false)
        )
    )

    @Test fun roundTrip() {
        val data = backup.encode()
        assertEquals(backup, SettingsBackup.read(data.inputStream()))
        val text = data.decodeToString()
        for (field in listOf("magicKeys", "controlStates", "serialNumber", "recordings", "heartRateSamples")) {
            assertFalse(text.contains(field))
        }
        val island = backup.app.islandSettings
        assertEquals(island, Converters.bytesToIslandSettings(Converters.islandSettingsToByte(island)))
    }

    @Test fun freshInstallWithoutDevices() {
        val fresh = SettingsBackup(AppSettingsEntity(), emptyMap())
        assertEquals(fresh, SettingsBackup.read(fresh.encode().inputStream()))
    }

    @Test fun rejectsInvalidFilesBeforeRestore() {
        val text = backup.encode().decodeToString()
        for (invalid in listOf(
            "{}", text.dropLast(4), text.replace("\"version\": 1", "\"version\": 9"),
            text.replace("00:11:22:33:44:55", "invalid"),
            text.replace("\"bleScanMode\": 1", "\"bleScanMode\": 99"),
            text.replace("\"bleReportDelay\": 0", "\"bleReportDelay\": -1"),
            text + " ".repeat(1024 * 1024)
        )) {
            assertThrows(IllegalArgumentException::class.java) {
                SettingsBackup.read(invalid.byteInputStream())
            }
        }
    }
}
