package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.AppSettings
import com.example.data.SearchEngine
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.CrimsonVideo
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.expressiveGroupShape
import com.example.ui.theme.expressiveSpring

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isWideLayout: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onAutoLandscapeChange: (Boolean) -> Unit,
    onDesktopModeDefaultChange: (Boolean) -> Unit,
    onBlockRedirectsChange: (Boolean) -> Unit,
    onAutoHideToolbarChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onClearCache: () -> Unit,
    onClearCookies: () -> Unit,
    onClearHistory: () -> Unit,
    onShowSafetyNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var expandGuide by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = if (isWideLayout) 28.dp else 18.dp,
            end = if (isWideLayout) 28.dp else 18.dp,
            top = 14.dp,
            bottom = if (isWideLayout) 32.dp else 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Collapsible minimal Android Auto Setup Guide
        item {
            CollapsibleCarGuide(
                expanded = expandGuide,
                onToggle = { expandGuide = !expandGuide }
            )
        }

        // Playback — M3 Expressive Grouped Tonal List
        item {
            SectionLabel(stringResource(R.string.settings_section_playback))
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingGroupSwitch(
                    shape = expressiveGroupShape(0, 7),
                    icon = Icons.Rounded.Shield,
                    title = stringResource(R.string.setting_ad_shield),
                    checked = settings.adBlockerEnabled,
                    onCheckedChange = onAdBlockerChange,
                    testTag = "setting_ad_shield"
                )
                SettingGroupSwitch(
                    shape = expressiveGroupShape(1, 7),
                    icon = Icons.Rounded.BrightnessHigh,
                    title = stringResource(R.string.setting_keep_screen_on),
                    checked = settings.keepScreenOn,
                    onCheckedChange = onKeepScreenOnChange,
                    testTag = "setting_keep_screen_on"
                )
                SettingGroupSwitch(
                    shape = expressiveGroupShape(2, 7),
                    icon = Icons.Rounded.ScreenRotation,
                    title = stringResource(R.string.setting_auto_landscape),
                    checked = settings.autoLandscapeFullscreen,
                    onCheckedChange = onAutoLandscapeChange,
                    testTag = "setting_auto_landscape"
                )
                SettingGroupSwitch(
                    shape = expressiveGroupShape(3, 7),
                    icon = Icons.Rounded.Computer,
                    title = stringResource(R.string.setting_desktop_mode),
                    checked = settings.desktopModeDefault,
                    onCheckedChange = onDesktopModeDefaultChange,
                    testTag = "setting_desktop_mode"
                )
                SettingGroupSwitch(
                    shape = expressiveGroupShape(4, 7),
                    icon = Icons.Rounded.LinkOff,
                    title = stringResource(R.string.setting_block_redirects),
                    checked = settings.blockExternalRedirects,
                    onCheckedChange = onBlockRedirectsChange,
                    testTag = "setting_block_redirects"
                )
                SettingGroupSwitch(
                    shape = expressiveGroupShape(5, 7),
                    icon = Icons.Rounded.AutoAwesomeMotion,
                    title = stringResource(R.string.setting_auto_hide_bar),
                    checked = settings.autoHideToolbar,
                    onCheckedChange = onAutoHideToolbarChange,
                    testTag = "setting_auto_hide_bar"
                )
                Surface(
                    color = ConsoleSurface,
                    shape = expressiveGroupShape(6, 7),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            text = stringResource(R.string.setting_search_engine),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SearchEngine.entries.forEach { engine ->
                                FilterChip(
                                    selected = settings.searchEngine == engine,
                                    onClick = { onSearchEngineChange(engine) },
                                    label = { Text(engine.label) },
                                    shape = CircleShape,
                                    border = null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TealContainer,
                                        selectedLabelColor = TealPrimary,
                                        containerColor = ConsoleSurfaceHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("search_engine_${engine.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Privacy & Data — M3 Expressive Grouped Tonal List
        item {
            SectionLabel(stringResource(R.string.settings_section_storage))
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SettingGroupAction(
                    shape = expressiveGroupShape(0, 4),
                    icon = Icons.Outlined.Cached,
                    iconTint = TealPrimary,
                    title = stringResource(R.string.setting_clear_cache),
                    onClick = onClearCache,
                    testTag = "setting_clear_cache"
                )
                SettingGroupAction(
                    shape = expressiveGroupShape(1, 4),
                    icon = Icons.Outlined.Cookie,
                    iconTint = AmberParked,
                    title = stringResource(R.string.setting_clear_cookies),
                    onClick = onClearCookies,
                    testTag = "setting_clear_cookies"
                )
                SettingGroupAction(
                    shape = expressiveGroupShape(2, 4),
                    icon = Icons.Outlined.DeleteSweep,
                    iconTint = CrimsonVideo,
                    title = stringResource(R.string.clear_history),
                    onClick = { showClearHistoryDialog = true },
                    testTag = "setting_clear_history"
                )
                SettingGroupAction(
                    shape = expressiveGroupShape(3, 4),
                    icon = Icons.Outlined.DirectionsCar,
                    iconTint = AmberParked,
                    title = stringResource(R.string.setting_show_safety),
                    onClick = onShowSafetyNotice,
                    testTag = "setting_show_safety"
                )
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = ConsoleSurfaceHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.clear_history_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.clear),
                        color = CrimsonVideo,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
private fun CollapsibleCarGuide(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onToggle)
            .testTag("settings_guide_toggle")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(TealContainer)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = TealPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.guide_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.guide_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TealPrimary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(expressiveSpring()) + fadeIn(),
                exit = shrinkVertically(expressiveSpring()) + fadeOut()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.guide_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberParked,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    GuideStep(
                        title = stringResource(R.string.guide_step_1_title),
                        body = stringResource(R.string.guide_step_1_body)
                    )
                    GuideStep(
                        title = stringResource(R.string.guide_step_2_title),
                        body = stringResource(R.string.guide_step_2_body)
                    )
                    GuideStep(
                        title = stringResource(R.string.guide_step_3_title),
                        body = stringResource(R.string.guide_step_3_body)
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideStep(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = TealPrimary,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
private fun SettingGroupSwitch(
    shape: RoundedCornerShape,
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        color = ConsoleSurface,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBase,
                    checkedTrackColor = TealPrimary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = ConsoleSurfaceHigh,
                    uncheckedBorderColor = Color.Transparent
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun SettingGroupAction(
    shape: RoundedCornerShape,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = ConsoleSurface,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
