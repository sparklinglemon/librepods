package me.kavishdevar.librepods.data.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
sealed interface OverlayBackgroundColor {
    @Serializable @SerialName("Surface")
    data object Surface: OverlayBackgroundColor
    @Serializable @SerialName("SurfaceContainer")
    data object SurfaceContainer: OverlayBackgroundColor
    @Serializable @SerialName("Custom")
    data class Custom(val colorValue: Long): OverlayBackgroundColor

    @Serializable @SerialName("Default")
    data class Default(val overlayType: OverlayType): OverlayBackgroundColor
}

@Composable
fun OverlayBackgroundColor.resolve(): Color {
    return when (this) {
        OverlayBackgroundColor.Surface -> MaterialTheme.colorScheme.surface
        OverlayBackgroundColor.SurfaceContainer -> MaterialTheme.colorScheme.surfaceContainer
        is OverlayBackgroundColor.Custom -> Color(colorValue.toULong())
        is OverlayBackgroundColor.Default -> {
            when (this.overlayType) {
                OverlayType.Island -> Color.Black
                OverlayType.ProximityCard -> if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.White else Color(0xFF1C1B1E) // apple's transparency channel in prox loop...
            }
        }
    }
}

enum class OverlayBatteryStyle {
    NONE,
    TEXT,
    CIRCLE,
    CIRCLE_TEXT,
}

enum class OverlayType {
    Island,
    ProximityCard
}
