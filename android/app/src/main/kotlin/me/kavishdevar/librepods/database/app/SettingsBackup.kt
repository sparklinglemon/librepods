package me.kavishdevar.librepods.database.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.AppleSettings
import java.io.InputStream
import kotlin.time.Duration.Companion.milliseconds

object ArgbSerializer : KSerializer<Color> {
    override val descriptor = PrimitiveSerialDescriptor("ARGB", PrimitiveKind.INT)
    override fun serialize(encoder: Encoder, value: Color) = encoder.encodeInt(value.toArgb())
    override fun deserialize(decoder: Decoder) = Color(decoder.decodeInt())
}

// Only preferences belong in this format. In particular, AppleCache contains pairing keys.
@Serializable
data class SettingsBackup(
    val app: AppSettingsEntity,
    val devices: Map<MacAddress, AppleSettings>
) {
    @Serializable
    private data class File(val format: String, val version: Int, val settings: SettingsBackup)

    fun encode(): ByteArray {
        validate()
        return json.encodeToString(File(FORMAT, VERSION, this)).encodeToByteArray().also {
            require(it.size <= MAX_BYTES)
        }
    }

    private fun validate() {
        require(app.id == 0 && app.bleScanMode in 0..2 && app.bleReportDelay in 0L..2500L)
        require(app.contrastLevel in -1.0..1.0 && app.hazePerformanceMode in 0f..1f)
        with(app.islandSettings) {
            require(fontSize in 12f..28f)
            require(compactBackgroundAlpha in 0f..1f && expandedBackgroundAlpha in 0f..1f)
            require(compactBorderWidth in 0f..4f && expandedBorderWidth in 0f..4f)
            require(compactBorderRadius in 0f..150f && expandedBorderRadius in 0f..150f)
            require(offsetX in -16384f..16384f && offsetY in 0f..16384f)
            require(listOf(compactWidth, compactHeight, expandedWidth, expandedHeight).all { it in 0f..16384f })
        }
        with(app.proximityCardSettings) {
            require(width in 0f..16384f && height in 0f..16384f && offsetY in 0f..16384f)
            require(backgroundAlpha in 0f..1f && borderWidth in 0f..4f && borderRadius in 0f..150f)
        }
        devices.values.forEach {
            require(it.headTrackingInterval in 10.milliseconds..200.milliseconds)
            require(it.hrmAlertThreshold in 120..200 && it.postureAlertThreshold in 0..180)
            require(it.conversationAwarenessVolume in 0f..100f && it.conversationAwarenessReducedVolume in 0f..100f)
        }
    }

    companion object {
        private const val FORMAT = "LibrePods settings"
        private const val VERSION = 1
        private const val MAX_BYTES = 1024 * 1024
        private val json = Json { encodeDefaults = true; prettyPrint = true }

        fun read(input: InputStream): SettingsBackup {
            val bytes = input.readNBytes(MAX_BYTES + 1)
            require(bytes.size <= MAX_BYTES)
            val file = json.decodeFromString<File>(bytes.decodeToString(throwOnInvalidSequence = true))
            require(file.format == FORMAT && file.version == VERSION)
            return file.settings.also { it.validate() }
        }
    }
}
