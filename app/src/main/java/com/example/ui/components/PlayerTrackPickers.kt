package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionDisabled
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary

data class MediaTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val isSupported: Boolean,
    val isSelected: Boolean
)

@Composable
fun AudioTrackPickerMenu(
    tracks: List<MediaTrackOption>,
    onSelectTrack: (MediaTrackOption) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianBase.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .width(268.dp)
            .testTag("audio_track_picker")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.player_audio_tracks),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )

            if (tracks.isEmpty()) {
                Text(
                    text = stringResource(R.string.player_no_audio_tracks),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                )
            } else {
                tracks.forEach { track ->
                    PickerOptionRow(
                        label = track.label,
                        detail = if (track.isSupported) {
                            track.detail
                        } else {
                            stringResource(R.string.player_track_unsupported)
                        },
                        isSelected = track.isSelected,
                        isWarning = !track.isSupported,
                        icon = if (track.isSupported) Icons.Rounded.Audiotrack else Icons.Rounded.WarningAmber,
                        enabled = track.isSupported,
                        onClick = { onSelectTrack(track) },
                        testTag = "audio_track_option_${track.groupIndex}_${track.trackIndex}"
                    )
                }
            }
        }
    }
}

@Composable
fun SubtitleTrackPickerMenu(
    tracks: List<MediaTrackOption>,
    isSubtitlesOff: Boolean,
    onSelectOff: () -> Unit,
    onSelectTrack: (MediaTrackOption) -> Unit,
    onLoadExternalFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianBase.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .width(276.dp)
            .testTag("subtitle_track_picker")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.player_subtitles),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )

            PickerOptionRow(
                label = stringResource(R.string.player_subtitles_off),
                detail = "",
                isSelected = isSubtitlesOff,
                isWarning = false,
                icon = Icons.Rounded.ClosedCaptionDisabled,
                enabled = true,
                onClick = onSelectOff,
                testTag = "subtitle_option_off"
            )

            if (tracks.isEmpty()) {
                Text(
                    text = stringResource(R.string.player_no_embedded_subs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            } else {
                tracks.forEach { track ->
                    PickerOptionRow(
                        label = track.label,
                        detail = if (track.isSupported) {
                            track.detail
                        } else {
                            stringResource(R.string.player_track_unsupported)
                        },
                        isSelected = !isSubtitlesOff && track.isSelected,
                        isWarning = !track.isSupported,
                        icon = Icons.Rounded.ClosedCaption,
                        enabled = track.isSupported,
                        onClick = { onSelectTrack(track) },
                        testTag = "subtitle_option_${track.groupIndex}_${track.trackIndex}"
                    )
                }
            }

            HorizontalDivider(
                color = ConsoleBorder,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            PickerOptionRow(
                label = stringResource(R.string.player_load_subtitle),
                detail = stringResource(R.string.player_load_subtitle_hint),
                isSelected = false,
                isWarning = false,
                icon = Icons.Rounded.FileOpen,
                enabled = true,
                onClick = onLoadExternalFile,
                testTag = "subtitle_load_file_button"
            )
        }
    }
}

@Composable
fun PlaybackSpeedPickerMenu(
    selectedSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    Surface(
        color = ObsidianBase.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .width(180.dp)
            .testTag("speed_picker_menu")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Text(
                text = stringResource(R.string.player_speed),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
            speeds.forEach { speed ->
                val isSelected = kotlin.math.abs(speed - selectedSpeed) < 0.01f
                PickerOptionRow(
                    label = formatSpeedLabel(speed),
                    detail = "",
                    isSelected = isSelected,
                    isWarning = false,
                    icon = Icons.Rounded.Speed,
                    enabled = true,
                    onClick = { onSelectSpeed(speed) },
                    testTag = "speed_option_${speed}"
                )
            }
        }
    }
}

@Composable
private fun PickerOptionRow(
    label: String,
    detail: String,
    isSelected: Boolean,
    isWarning: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (isSelected) TealContainer.copy(alpha = 0.92f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        border = if (isSelected) BorderStroke(1.dp, TealPrimary.copy(alpha = 0.55f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    isWarning -> AmberParked
                    isSelected -> TealPrimary
                    enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = when {
                        isWarning -> AmberParked
                        isSelected -> TealPrimary
                        enabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (isWarning) AmberParked.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = TealPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

fun formatSpeedLabel(speed: Float): String = when {
    speed == 1.0f -> "1×"
    speed == 2.0f -> "2×"
    speed == 1.5f -> "1.5×"
    speed == 0.5f -> "0.5×"
    speed == 1.25f -> "1.25×"
    speed == 0.75f -> "0.75×"
    else -> String.format(java.util.Locale.US, "%.2g×", speed)
}
