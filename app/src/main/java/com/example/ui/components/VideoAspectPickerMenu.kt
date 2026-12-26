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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.VideoAspectMode

@Composable
fun VideoAspectPickerMenu(
    selectedMode: VideoAspectMode,
    onSelectMode: (VideoAspectMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianBase.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .width(228.dp)
            .testTag("aspect_picker_menu")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Text(
                text = stringResource(R.string.browser_aspect_picker_title),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )

            VideoAspectMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                val label = stringResource(aspectModeLabelRes(mode))
                val desc = stringResource(aspectModeDescRes(mode))
                val icon = aspectModeIcon(mode)

                Surface(
                    color = if (isSelected) TealContainer.copy(alpha = 0.92f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = if (isSelected) BorderStroke(1.dp, TealPrimary.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag(aspectModeTestTag(mode))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isSelected) TealPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isSelected) {
                                    TealPrimary.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.browser_aspect_picker_title),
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

fun aspectModeLabelRes(mode: VideoAspectMode): Int = when (mode) {
    VideoAspectMode.FIT -> R.string.browser_aspect_fit
    VideoAspectMode.FILL -> R.string.browser_aspect_fill
    VideoAspectMode.ZOOM -> R.string.browser_aspect_zoom
    VideoAspectMode.MAX -> R.string.browser_aspect_max
}

private fun aspectModeDescRes(mode: VideoAspectMode): Int = when (mode) {
    VideoAspectMode.FIT -> R.string.browser_aspect_fit_desc
    VideoAspectMode.FILL -> R.string.browser_aspect_fill_desc
    VideoAspectMode.ZOOM -> R.string.browser_aspect_zoom_desc
    VideoAspectMode.MAX -> R.string.browser_aspect_max_desc
}

private fun aspectModeIcon(mode: VideoAspectMode): ImageVector = when (mode) {
    VideoAspectMode.FIT -> Icons.Rounded.FitScreen
    VideoAspectMode.FILL -> Icons.Rounded.AspectRatio
    VideoAspectMode.ZOOM -> Icons.Rounded.ZoomIn
    VideoAspectMode.MAX -> Icons.Rounded.OpenInFull
}

private fun aspectModeTestTag(mode: VideoAspectMode): String = when (mode) {
    VideoAspectMode.FIT -> "aspect_option_fit"
    VideoAspectMode.FILL -> "aspect_option_fill"
    VideoAspectMode.ZOOM -> "aspect_option_zoom"
    VideoAspectMode.MAX -> "aspect_option_max"
}
