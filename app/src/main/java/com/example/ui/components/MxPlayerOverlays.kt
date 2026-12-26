package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionDisabled
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SubtitleBackgroundStyle
import com.example.data.SubtitleTextColor
import com.example.data.VideoDecoderMode
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.LocalVideoScanner
import java.util.Locale
import kotlin.math.abs

@Composable
fun DecoderModePickerMenu(
    selectedMode: VideoDecoderMode,
    onSelectMode: (VideoDecoderMode) -> Unit,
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
            .testTag("decoder_picker_menu")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Text(
                text = stringResource(R.string.player_decoder_title),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
            VideoDecoderMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                Surface(
                    color = if (isSelected) TealContainer.copy(alpha = 0.92f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = if (isSelected) BorderStroke(1.dp, TealPrimary.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("decoder_option_${mode.name.lowercase(Locale.US)}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            color = if (isSelected) TealPrimary else ConsoleSurfaceHigh,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = mode.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isSelected) ObsidianBase else Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isSelected) TealPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
        }
    }
}

@Composable
fun VerticalMeterHud(
    isBrightness: Boolean,
    fraction: Float,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val percent = (clamped * 100f).toInt()
    val icon = when {
        isBrightness && clamped < 0.35f -> Icons.Rounded.BrightnessLow
        isBrightness -> Icons.Rounded.BrightnessHigh
        clamped <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }
    val accent = if (isBrightness) AmberParked else TealPrimary

    Surface(
        color = ObsidianBase.copy(alpha = 0.86f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ConsoleBorder.copy(alpha = 0.8f)),
        tonalElevation = 8.dp,
        modifier = modifier.testTag(if (isBrightness) "gesture_brightness_hud" else "gesture_volume_hud")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(if (isBrightness) R.string.player_brightness else R.string.player_volume),
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .width(8.dp)
                    .height(128.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((128f * clamped).dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White
            )
        }
    }
}

@Composable
fun SeekPreviewHud(
    targetMs: Long,
    deltaMs: Long,
    modifier: Modifier = Modifier
) {
    val sign = if (deltaMs >= 0L) "+" else "−"
    val formattedDelta = "$sign${LocalVideoScanner.formatDuration(abs(deltaMs))}"
    Surface(
        color = ObsidianBase.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.45f)),
        modifier = modifier.testTag("gesture_seek_hud")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Text(
                text = LocalVideoScanner.formatDuration(targetMs.coerceAtLeast(0L)),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White
            )
            Text(
                text = formattedDelta,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = TealPrimary
            )
        }
    }
}

@Composable
fun DoubleTapSkipBadge(
    isForward: Boolean,
    seconds: Int = 10,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianBase.copy(alpha = 0.78f),
        shape = CircleShape,
        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = if (isForward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                contentDescription = null,
                tint = TealPrimary,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = if (isForward) "+${seconds}s" else "−${seconds}s",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White
            )
        }
    }
}

@Composable
fun SubtitleStyleSyncMenu(
    tracks: List<MediaTrackOption>,
    isSubtitlesOff: Boolean,
    fontSizeSp: Float,
    textColor: SubtitleTextColor,
    backgroundStyle: SubtitleBackgroundStyle,
    syncOffsetMs: Long,
    onSelectOff: () -> Unit,
    onSelectTrack: (MediaTrackOption) -> Unit,
    onLoadExternalFile: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onTextColorChange: (SubtitleTextColor) -> Unit,
    onBackgroundStyleChange: (SubtitleBackgroundStyle) -> Unit,
    onSyncOffsetChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Surface(
        color = ObsidianBase.copy(alpha = 0.95f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .width(308.dp)
            .testTag("subtitle_style_sync_menu")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Two-tab segmented toggle: Tracks | Style & Sync
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(ConsoleSurfaceHigh)
                    .padding(4.dp)
            ) {
                SubTabPill(
                    label = stringResource(R.string.player_subs_tab_tracks),
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subtitle_tab_tracks")
                )
                SubTabPill(
                    label = stringResource(R.string.player_subs_tab_style),
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subtitle_tab_style")
                )
            }

            if (selectedTab == 0) {
                CompactOptionRow(
                    label = stringResource(R.string.player_subtitles_off),
                    detail = "",
                    isSelected = isSubtitlesOff,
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
                        CompactOptionRow(
                            label = track.label,
                            detail = if (track.isSupported) track.detail else stringResource(R.string.player_track_unsupported),
                            isSelected = !isSubtitlesOff && track.isSelected,
                            icon = Icons.Rounded.ClosedCaption,
                            enabled = track.isSupported,
                            onClick = { onSelectTrack(track) },
                            testTag = "subtitle_option_${track.groupIndex}_${track.trackIndex}"
                        )
                    }
                }
                HorizontalDivider(color = ConsoleBorder, modifier = Modifier.padding(vertical = 2.dp))
                CompactOptionRow(
                    label = stringResource(R.string.player_load_subtitle),
                    detail = stringResource(R.string.player_load_subtitle_hint),
                    isSelected = false,
                    icon = Icons.Rounded.FileOpen,
                    enabled = true,
                    onClick = onLoadExternalFile,
                    testTag = "subtitle_load_file_button"
                )
            } else {
                // Live preview strip
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    val previewBg = if (backgroundStyle == SubtitleBackgroundStyle.BOX) {
                        Color.Black.copy(alpha = 0.65f)
                    } else {
                        Color.Transparent
                    }
                    Text(
                        text = stringResource(R.string.player_sub_preview),
                        color = Color(textColor.argb),
                        fontSize = (fontSizeSp * 0.72f).coerceIn(12f, 22f).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(previewBg, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Font size slider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.player_sub_size),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${fontSizeSp.toInt()} sp",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = TealPrimary
                    )
                }
                Slider(
                    value = fontSizeSp,
                    onValueChange = onFontSizeChange,
                    valueRange = 14f..36f,
                    colors = SliderDefaults.colors(
                        thumbColor = TealPrimary,
                        activeTrackColor = TealPrimary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitle_size_slider")
                )

                // Sync delay steppers
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.player_sub_sync),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatSyncOffset(syncOffsetMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (syncOffsetMs == 0L) MaterialTheme.colorScheme.onSurfaceVariant else AmberParked
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SyncStepChip("−0.5s", { onSyncOffsetChange((syncOffsetMs - 500L).coerceIn(-30_000L, 30_000L)) }, Modifier.weight(1f))
                    SyncStepChip("−0.1s", { onSyncOffsetChange((syncOffsetMs - 100L).coerceIn(-30_000L, 30_000L)) }, Modifier.weight(1f))
                    SyncStepChip(stringResource(R.string.player_sub_sync_reset), { onSyncOffsetChange(0L) }, Modifier.weight(1f), highlighted = syncOffsetMs != 0L)
                    SyncStepChip("+0.1s", { onSyncOffsetChange((syncOffsetMs + 100L).coerceIn(-30_000L, 30_000L)) }, Modifier.weight(1f))
                    SyncStepChip("+0.5s", { onSyncOffsetChange((syncOffsetMs + 500L).coerceIn(-30_000L, 30_000L)) }, Modifier.weight(1f))
                }

                // Text color swatches
                Text(
                    text = stringResource(R.string.player_sub_color),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SubtitleTextColor.entries.forEach { preset ->
                        val selected = preset == textColor
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) TealContainer else ConsoleSurfaceHigh)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) TealPrimary else ConsoleBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onTextColorChange(preset) }
                                .testTag("subtitle_color_${preset.name.lowercase(Locale.US)}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.argb))
                                    .border(1.dp, Color.Black.copy(alpha = 0.4f), CircleShape)
                            )
                        }
                    }
                }

                // Background style chips
                Text(
                    text = stringResource(R.string.player_sub_background),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SubtitleBackgroundStyle.entries.forEach { style ->
                        val selected = style == backgroundStyle
                        Surface(
                            color = if (selected) TealContainer else ConsoleSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) TealPrimary else ConsoleBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onBackgroundStyleChange(style) }
                                .testTag("subtitle_bg_${style.name.lowercase(Locale.US)}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) TealPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) TealPrimary else Color.Transparent,
        shape = CircleShape,
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) ObsidianBase else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SyncStepChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Surface(
        color = if (highlighted) TealContainer else ConsoleSurfaceHigh,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (highlighted) TealPrimary.copy(alpha = 0.6f) else ConsoleBorder),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (highlighted) TealPrimary else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactOptionRow(
    label: String,
    detail: String,
    isSelected: Boolean,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

private fun formatSyncOffset(offsetMs: Long): String {
    if (offsetMs == 0L) return "0.0 s"
    val sign = if (offsetMs > 0L) "+" else "−"
    val seconds = abs(offsetMs) / 1000.0
    return String.format(Locale.US, "%s%.1f s", sign, seconds)
}
