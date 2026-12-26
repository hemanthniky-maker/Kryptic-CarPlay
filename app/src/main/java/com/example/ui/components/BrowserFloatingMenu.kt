package com.example.ui.components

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary

@Composable
fun FloatingMenuDot(
    blockedAdsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianBase.copy(alpha = 0.78f),
        shape = CircleShape,
        tonalElevation = 6.dp,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("browser_floating_menu_dot")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = stringResource(R.string.browser_menu),
                tint = TealPrimary,
                modifier = Modifier.size(22.dp)
            )
            if (blockedAdsCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(TealPrimary)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserFloatingMenuOverlay(
    visible: Boolean,
    urlText: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    isDesktopMode: Boolean,
    isBookmarked: Boolean,
    isLandscapeLocked: Boolean,
    isAdShieldEnabled: Boolean,
    blockedAdsCount: Int,
    isCarKeyboardOpen: Boolean,
    onUrlChange: (String) -> Unit,
    onSubmitUrl: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onOpenCarPlayer: () -> Unit,
    onToggleAdShield: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleLandscape: () -> Unit,
    onToggleBookmark: () -> Unit,
    onHome: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
        exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.44f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(initialScale = 0.94f) + fadeIn(),
                exit = scaleOut(targetScale = 0.94f) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(12.dp)
            ) {
                Surface(
                    color = ConsoleSurface.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("browser_floating_menu_panel")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        // Single slim URL / navigation row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = {
                                    onBack()
                                    onDismiss()
                                },
                                enabled = canGoBack,
                                modifier = Modifier.testTag("browser_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.browser_back),
                                    tint = if (canGoBack) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    }
                                )
                            }

                            IconButton(
                                onClick = {
                                    onForward()
                                    onDismiss()
                                },
                                enabled = canGoForward,
                                modifier = Modifier.testTag("browser_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = stringResource(R.string.browser_forward),
                                    tint = if (canGoForward) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    }
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(ConsoleSurfaceHigh)
                                    .padding(horizontal = 16.dp)
                            ) {
                                BasicTextField(
                                    value = urlText,
                                    onValueChange = onUrlChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(TealPrimary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            onSubmitUrl()
                                            onDismiss()
                                        }
                                    ),
                                    decorationBox = { inner ->
                                        if (urlText.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.browser_url_hint),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        inner()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("browser_url_input")
                                )
                            }

                            IconButton(
                                onClick = {
                                    onReloadOrStop()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("browser_reload_button")
                            ) {
                                Icon(
                                    imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = stringResource(
                                        if (isLoading) R.string.browser_stop else R.string.browser_reload
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("browser_menu_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.browser_hide_controls),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Clean wrapped action tools grid (only shown when menu dot is tapped)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MenuToolPill(
                                label = stringResource(R.string.browser_keyboard),
                                icon = Icons.Rounded.Keyboard,
                                isActive = isCarKeyboardOpen,
                                onClick = {
                                    onDismiss()
                                    onOpenKeyboard()
                                },
                                testTag = "menu_keyboard_button"
                            )
                            MenuToolPill(
                                label = stringResource(R.string.browser_fullscreen_video),
                                icon = Icons.Rounded.Fullscreen,
                                isActive = false,
                                onClick = {
                                    onDismiss()
                                    onOpenCarPlayer()
                                },
                                testTag = "menu_car_player_button"
                            )
                            MenuToolPill(
                                label = when {
                                    !isAdShieldEnabled -> stringResource(R.string.browser_shield_off)
                                    blockedAdsCount > 0 -> "${stringResource(R.string.browser_shield_on)} · $blockedAdsCount"
                                    else -> stringResource(R.string.browser_shield_on)
                                },
                                icon = Icons.Rounded.Shield,
                                isActive = isAdShieldEnabled,
                                onClick = {
                                    onToggleAdShield()
                                    onDismiss()
                                },
                                testTag = "menu_shield_button"
                            )
                            MenuToolPill(
                                label = stringResource(
                                    if (isDesktopMode) R.string.browser_desktop_on else R.string.browser_mobile_on
                                ),
                                icon = if (isDesktopMode) Icons.Rounded.Computer else Icons.Rounded.Smartphone,
                                isActive = isDesktopMode,
                                onClick = {
                                    onToggleDesktop()
                                    onDismiss()
                                },
                                testTag = "menu_desktop_button"
                            )
                            MenuToolPill(
                                label = stringResource(
                                    if (isLandscapeLocked) R.string.browser_rotate_landscape else R.string.browser_rotate_portrait
                                ),
                                icon = Icons.Rounded.ScreenRotation,
                                isActive = isLandscapeLocked,
                                onClick = {
                                    onToggleLandscape()
                                    onDismiss()
                                },
                                testTag = "menu_rotate_button"
                            )
                            MenuToolPill(
                                label = stringResource(
                                    if (isBookmarked) R.string.browser_bookmarked else R.string.browser_bookmark
                                ),
                                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                isActive = isBookmarked,
                                onClick = {
                                    onToggleBookmark()
                                    onDismiss()
                                },
                                testTag = "menu_bookmark_button"
                            )
                            MenuToolPill(
                                label = stringResource(R.string.browser_home),
                                icon = Icons.Rounded.Home,
                                isActive = false,
                                onClick = {
                                    onDismiss()
                                    onHome()
                                },
                                testTag = "menu_home_button"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuToolPill(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (isActive) TealContainer else ConsoleSurfaceHigh,
        shape = CircleShape,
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isActive) TealPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
