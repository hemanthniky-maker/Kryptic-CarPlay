package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.state.VideoPlayerState
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.OnTeal
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.VideoAspectMode
import kotlinx.coroutines.delay

@Composable
fun CarVideoPlayerHud(
    playerState: VideoPlayerState,
    fallbackTitle: String,
    aspectMode: VideoAspectMode,
    isAdShieldEnabled: Boolean,
    blockedAdsCount: Int,
    onPlayPause: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onSkipBy: (Double) -> Unit,
    onToggleMute: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSelectAspectMode: (VideoAspectMode) -> Unit,
    onToggleAdShield: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hudVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragSeconds by remember { mutableFloatStateOf(0f) }
    var showAspectPicker by remember { mutableStateOf(false) }

    fun bumpAutoHide() {
        hudVisible = true
        interactionTick++
    }

    BackHandler(enabled = showAspectPicker) {
        showAspectPicker = false
        bumpAutoHide()
    }

    LaunchedEffect(hudVisible, interactionTick, isDraggingSlider, showAspectPicker, playerState.isPlaying) {
        if (hudVisible && !isDraggingSlider && !showAspectPicker && playerState.isPlaying) {
            delay(4000L)
            hudVisible = false
        }
    }

    val displayTitle = playerState.videoTitle
        .ifBlank { fallbackTitle }
        .ifBlank { "YouTube" }

    val durationSec = playerState.durationSec.coerceAtLeast(0.0)
    val effectiveCurrentSec = if (isDraggingSlider) {
        dragSeconds.toDouble()
    } else {
        playerState.currentTimeSec.coerceIn(0.0, if (durationSec > 0.0) durationSec else Double.MAX_VALUE)
    }

    val aspectLabel = stringResource(aspectModeLabelRes(aspectMode))

    val shieldLabel = when {
        !isAdShieldEnabled -> stringResource(R.string.browser_shield_off)
        blockedAdsCount > 0 -> "${stringResource(R.string.browser_shield_on)} · $blockedAdsCount"
        else -> stringResource(R.string.browser_shield_on)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (showAspectPicker) {
                    showAspectPicker = false
                    bumpAutoHide()
                } else if (hudVisible) {
                    hudVisible = false
                } else {
                    bumpAutoHide()
                }
            }
            .testTag("car_player_backdrop")
    ) {
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top scrim for crisp contrast over bright video scenes
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.80f),
                                    Color.Black.copy(alpha = 0.36f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Bottom scrim for readable scrub bar and secondary transport pills
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.86f)
                                )
                            )
                        )
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Top bar: Back, Title, Ad Shield pill, Fill/Zoom/Fit pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HudCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.browser_exit_fullscreen),
                            containerColor = ObsidianBase.copy(alpha = 0.72f),
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            buttonSize = 52.dp,
                            iconSize = 26.dp,
                            onClick = {
                                bumpAutoHide()
                                onExit()
                            },
                            testTag = "car_player_back_button"
                        )

                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        HudPillButton(
                            label = shieldLabel,
                            icon = Icons.Rounded.Shield,
                            containerColor = if (isAdShieldEnabled) {
                                TealContainer.copy(alpha = 0.90f)
                            } else {
                                ObsidianBase.copy(alpha = 0.72f)
                            },
                            contentColor = if (isAdShieldEnabled) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                bumpAutoHide()
                                onToggleAdShield()
                            },
                            testTag = "car_player_shield_button"
                        )

                        HudPillButton(
                            label = aspectLabel,
                            icon = Icons.Rounded.AspectRatio,
                            containerColor = if (showAspectPicker) {
                                TealContainer.copy(alpha = 0.94f)
                            } else {
                                ObsidianBase.copy(alpha = 0.76f)
                            },
                            contentColor = TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                showAspectPicker = !showAspectPicker
                            },
                            testTag = "car_player_aspect_button"
                        )
                    }

                    // Center hero transport controls (-10s, 72dp Play/Pause, +10s)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HudCircleButton(
                            icon = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.player_rewind_10),
                            containerColor = ObsidianBase.copy(alpha = 0.72f),
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            buttonSize = 58.dp,
                            iconSize = 30.dp,
                            onClick = {
                                bumpAutoHide()
                                onSkipBy(-10.0)
                            },
                            testTag = "car_player_rewind_button"
                        )

                        HudCircleButton(
                            icon = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (playerState.isPlaying) R.string.player_pause else R.string.player_play
                            ),
                            containerColor = TealPrimary,
                            iconTint = OnTeal,
                            buttonSize = 72.dp,
                            iconSize = 38.dp,
                            onClick = {
                                bumpAutoHide()
                                onPlayPause()
                            },
                            testTag = "car_player_play_pause_button"
                        )

                        HudCircleButton(
                            icon = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.player_forward_10),
                            containerColor = ObsidianBase.copy(alpha = 0.72f),
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            buttonSize = 58.dp,
                            iconSize = 30.dp,
                            onClick = {
                                bumpAutoHide()
                                onSkipBy(10.0)
                            },
                            testTag = "car_player_forward_button"
                        )
                    }

                    // Bottom bar: Scrub slider + tabular timestamps + Mute + Speed + Exit
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Slider(
                            value = if (durationSec > 0.0) {
                                effectiveCurrentSec.toFloat().coerceIn(0f, durationSec.toFloat())
                            } else {
                                0f
                            },
                            onValueChange = { value ->
                                isDraggingSlider = true
                                dragSeconds = value
                                interactionTick++
                            },
                            onValueChangeFinished = {
                                val target = dragSeconds.toDouble()
                                isDraggingSlider = false
                                onSeekTo(target)
                                bumpAutoHide()
                            },
                            valueRange = 0f..(if (durationSec > 0.0) durationSec.toFloat() else 1f),
                            enabled = durationSec > 0.0,
                            colors = SliderDefaults.colors(
                                thumbColor = TealPrimary,
                                activeTrackColor = TealPrimary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                disabledThumbColor = Color.White.copy(alpha = 0.35f),
                                disabledActiveTrackColor = Color.White.copy(alpha = 0.24f),
                                disabledInactiveTrackColor = Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("car_player_seek_slider")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = formatPlayerTime(effectiveCurrentSec),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "/",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (durationSec > 0.0) formatPlayerTime(durationSec) else "--:--",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HudCircleButton(
                                    icon = if (playerState.isMuted) {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    },
                                    contentDescription = stringResource(
                                        if (playerState.isMuted) R.string.player_unmute else R.string.player_mute
                                    ),
                                    containerColor = ObsidianBase.copy(alpha = 0.72f),
                                    iconTint = if (playerState.isMuted) AmberParked else MaterialTheme.colorScheme.onSurface,
                                    buttonSize = 48.dp,
                                    iconSize = 22.dp,
                                    onClick = {
                                        bumpAutoHide()
                                        onToggleMute()
                                    },
                                    testTag = "car_player_mute_button"
                                )

                                HudPillButton(
                                    label = formatPlaybackRate(playerState.playbackRate),
                                    icon = null,
                                    containerColor = if (playerState.playbackRate != 1.0f) {
                                        TealContainer.copy(alpha = 0.90f)
                                    } else {
                                        ObsidianBase.copy(alpha = 0.72f)
                                    },
                                    contentColor = if (playerState.playbackRate != 1.0f) {
                                        TealPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    onClick = {
                                        bumpAutoHide()
                                        onCycleSpeed()
                                    },
                                    testTag = "car_player_speed_button"
                                )

                                HudPillButton(
                                    label = stringResource(R.string.browser_exit_fullscreen),
                                    icon = Icons.Rounded.FullscreenExit,
                                    containerColor = ObsidianBase.copy(alpha = 0.76f),
                                    contentColor = AmberParked,
                                    onClick = {
                                        bumpAutoHide()
                                        onExit()
                                    },
                                    testTag = "car_player_exit_button"
                                )
                            }
                        }
                    }
                }

                // One-tap Fit / Fill / Zoom / Max popup anchored under top-right pill
                AnimatedVisibility(
                    visible = showAspectPicker,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                        scaleIn(initialScale = 0.94f),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                        scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 68.dp, end = 16.dp)
                ) {
                    VideoAspectPickerMenu(
                        selectedMode = aspectMode,
                        onSelectMode = { mode ->
                            showAspectPicker = false
                            onSelectAspectMode(mode)
                            bumpAutoHide()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HudCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        tonalElevation = 4.dp,
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun HudPillButton(
    label: String,
    icon: ImageVector?,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        tonalElevation = 4.dp,
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

private fun formatPlayerTime(seconds: Double): String {
    val totalSec = seconds.toLong().coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatPlaybackRate(rate: Float): String {
    return when {
        rate == 1.0f -> "1×"
        rate == 2.0f -> "2×"
        rate == 1.5f -> "1.5×"
        rate == 1.25f -> "1.25×"
        else -> String.format(java.util.Locale.US, "%.2g×", rate)
    }
}
