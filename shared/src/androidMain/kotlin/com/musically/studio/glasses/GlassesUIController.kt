package com.musically.studio.glasses

import com.meta.wearable.dat.display.Display
import com.meta.wearable.dat.display.views.ButtonStyle
import com.meta.wearable.dat.display.views.FlexBoxBackground
import com.meta.wearable.dat.display.views.IconName
import com.meta.wearable.dat.display.views.TextColor
import com.meta.wearable.dat.display.views.TextStyle
import com.meta.wearable.dat.display.views.IconStyle

import timber.log.Timber

import com.meta.wearable.dat.core.types.DeviceType

/**
 * Controller for managing the UI displayed on the Meta Wearables glasses.
 * Adheres to the AGENTS.md rule: exactly one root view (flexBox or video) per sendContent.
 */
class GlassesUIController(
    private val display: Display,
    private val deviceType: DeviceType?
) {

    // Helper to determine optimal padding/gap based on the hardware
    private val defaultPadding: Int
        get() = when (deviceType) {
            DeviceType.RAYBAN_META -> 16
            DeviceType.META_GLASSES -> 24
            else -> 16
        }

    private val defaultGap: Int
        get() = when (deviceType) {
            DeviceType.RAYBAN_META -> 8
            DeviceType.META_GLASSES -> 12
            else -> 8
        }

    /**
     * Shows a status card on the glasses while the AI is listening or generating.
     */
    suspend fun showStatusCard(status: String, description: String, iconName: IconName = IconName.GEAR, onClick: (() -> Unit)? = null) {
        display.sendContent {
            flexBox(
                gap = defaultGap,
                padding = defaultPadding,
                background = FlexBoxBackground.CARD,
                onClick = onClick ?: { Timber.d("GlassesUIController: Status card clicked") }
            ) {
                icon(name = iconName, style = IconStyle.FILLED)
                text(status, style = TextStyle.HEADING)
                text(description, style = TextStyle.BODY, color = TextColor.SECONDARY)
            }
        }.onFailure { error, _ ->
            Timber.e("GlassesUIController: Failed to show status card: $error")
        }
    }

    suspend fun showMusicPlayerCard(title: String, subtitle: String? = null, isPlaying: Boolean = false, onClick: (() -> Unit)? = null) {
        display.sendContent {
            flexBox(
                gap = defaultGap,
                padding = defaultPadding,
                background = FlexBoxBackground.CARD,
                onClick = onClick ?: { Timber.d("GlassesUIController: Music player card clicked") }
            ) {
                icon(name = IconName.MUSIC_NOTE, style = IconStyle.FILLED)
                text(title, style = TextStyle.HEADING)
                if (!subtitle.isNullOrEmpty()) {
                    text(subtitle, style = TextStyle.BODY, color = TextColor.SECONDARY)
                }
            }
        }.onFailure { error, _ ->
            Timber.e("GlassesUIController: Failed to show player card: $error")
        }
    }

    suspend fun showSteeringNotice(bpm: Int, densityPercent: Int, brightnessPercent: Int, onClick: (() -> Unit)? = null) {
        showStatusCard("$bpm BPM", "Density: $densityPercent% • Brightness: $brightnessPercent%", IconName.GEAR, onClick)
    }

    suspend fun clearDisplay() {
        display.clearDisplay().onFailure { error, _ ->
            Timber.e("GlassesUIController: Failed to clear display: $error")
        }
    }

    /**
     * Shows a completed track card with interactive buttons routed back to the phone.
     */
    suspend fun showTrackCompleteCard(trackName: String, onPlayClick: () -> Unit, onRemixClick: () -> Unit) {
        display.sendContent {
            flexBox(
                gap = defaultGap,
                padding = defaultPadding,
                background = FlexBoxBackground.CARD,
                onClick = { Timber.d("GlassesUIController: Track complete card body clicked") }
            ) {
                icon(name = IconName.CHECKMARK, style = IconStyle.FILLED)
                text(trackName, style = TextStyle.HEADING)
                
                button(
                    label = "Play",
                    style = ButtonStyle.PRIMARY,
                    iconName = IconName.MUSIC_NOTE,
                    onClick = onPlayClick
                )
                
                button(
                    label = "Remix (Steer)",
                    style = ButtonStyle.SECONDARY,
                    iconName = IconName.GEAR,
                    onClick = onRemixClick
                )
            }
        }.onFailure { error, _ ->
            Timber.e("GlassesUIController: Failed to show track complete card: $error")
        }
    }
}
