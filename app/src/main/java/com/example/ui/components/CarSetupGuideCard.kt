package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.auto.CarAutoDiagnostics
import com.example.auto.CarAutoDiagnosticsHelper
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.expressiveGroupShape
import com.example.ui.theme.expressiveSpring

@Composable
fun CarSetupGuideCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var diagnostics by remember { mutableStateOf(CarAutoDiagnosticsHelper.collect(context)) }

    // Refresh checks when returning from Android Auto App Info
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                diagnostics = CarAutoDiagnosticsHelper.collect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val refreshDiagnostics = {
        diagnostics = CarAutoDiagnosticsHelper.collect(context)
    }

    val statusTint = if (diagnostics.allParkedChecksPassed) TealPrimary else AmberParked
    val statusContainer = if (diagnostics.allParkedChecksPassed) TealContainer else AmberContainer

    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!expanded) refreshDiagnostics()
                        onToggle()
                    }
                    .padding(18.dp)
                    .testTag("settings_guide_toggle")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(statusContainer)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = statusTint,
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
                        color = TealPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp)
                ) {
                    DiagnosticsSection(diagnostics = diagnostics)

                    QuickActionRow(
                        onOpenAppInfo = {
                            val opened = CarAutoDiagnosticsHelper.openAndroidAutoAppInfo(context)
                            if (!opened) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.guide_aa_unavailable),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onOpenBattery = {
                            CarAutoDiagnosticsHelper.openOwnAppSettings(context)
                        },
                        onRefresh = refreshDiagnostics
                    )

                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.guide_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberParked,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.guide_checklist_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = TealPrimary,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        GuideStep(
                            title = stringResource(R.string.guide_step_4_title),
                            body = stringResource(R.string.guide_step_4_body)
                        )
                        GuideStep(
                            title = stringResource(R.string.guide_step_5_title),
                            body = stringResource(R.string.guide_step_5_body)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsSection(diagnostics: CarAutoDiagnostics) {
    val aaSubtitle = if (diagnostics.androidAutoInstalled && !diagnostics.androidAutoVersion.isNullOrBlank()) {
        stringResource(R.string.guide_check_aa_version, diagnostics.androidAutoVersion)
    } else if (diagnostics.androidAutoInstalled) {
        stringResource(R.string.guide_check_registered)
    } else {
        stringResource(R.string.guide_check_aa_missing)
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 4.dp)
        ) {
            Text(
                text = stringResource(R.string.guide_checks_title),
                style = MaterialTheme.typography.labelLarge,
                color = TealPrimary
            )
            Text(
                text = diagnostics.androidVersionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DiagnosticRow(
            shape = expressiveGroupShape(0, 6),
            label = stringResource(R.string.guide_check_aa_installed),
            detail = aaSubtitle,
            status = if (diagnostics.androidAutoInstalled) CheckStatus.PASS else CheckStatus.WARN,
            testTag = "diag_android_auto"
        )
        DiagnosticRow(
            shape = expressiveGroupShape(1, 6),
            label = stringResource(R.string.guide_check_os_parked),
            detail = stringResource(
                if (diagnostics.supportsParkedAppsOs) R.string.guide_check_os_supported else R.string.guide_check_os_unsupported
            ),
            status = if (diagnostics.supportsParkedAppsOs) CheckStatus.PASS else CheckStatus.WARN,
            testTag = "diag_os_version"
        )
        DiagnosticRow(
            shape = expressiveGroupShape(2, 6),
            label = stringResource(R.string.guide_check_car_launcher),
            detail = stringResource(
                if (diagnostics.carLauncherResolvable) R.string.guide_check_registered else R.string.guide_check_missing
            ),
            status = if (diagnostics.carLauncherResolvable) CheckStatus.PASS else CheckStatus.WARN,
            testTag = "diag_car_launcher"
        )
        DiagnosticRow(
            shape = expressiveGroupShape(3, 6),
            label = stringResource(R.string.guide_check_game_category),
            detail = stringResource(
                if (diagnostics.hasGameCategory) R.string.guide_check_game_enabled else R.string.guide_check_missing
            ),
            monoBadge = if (diagnostics.hasGameCategory) "appCategory=\"game\"" else null,
            status = if (diagnostics.hasGameCategory) CheckStatus.PASS else CheckStatus.WARN,
            testTag = "diag_game_category"
        )
        DiagnosticRow(
            shape = expressiveGroupShape(4, 6),
            label = stringResource(R.string.guide_check_battery),
            detail = stringResource(
                if (diagnostics.isIgnoringBatteryOptimizations) {
                    R.string.guide_check_battery_unrestricted
                } else {
                    R.string.guide_check_battery_restricted
                }
            ),
            status = if (diagnostics.isIgnoringBatteryOptimizations) CheckStatus.PASS else CheckStatus.WARN,
            testTag = "diag_battery_unrestricted"
        )
        DiagnosticRow(
            shape = expressiveGroupShape(5, 6),
            label = stringResource(R.string.guide_check_installer),
            detail = diagnostics.installerLabel,
            monoBadge = diagnostics.installerPackage ?: "direct-install",
            status = CheckStatus.INFO,
            testTag = "diag_installer"
        )
    }
}

private enum class CheckStatus { PASS, WARN, INFO }

@Composable
private fun DiagnosticRow(
    shape: RoundedCornerShape,
    label: String,
    detail: String,
    status: CheckStatus,
    testTag: String,
    monoBadge: String? = null
) {
    val accent = when (status) {
        CheckStatus.PASS -> TealPrimary
        CheckStatus.WARN -> AmberParked
        CheckStatus.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val chipBg = when (status) {
        CheckStatus.PASS -> TealContainer
        CheckStatus.WARN -> AmberContainer
        CheckStatus.INFO -> ConsoleSurface
    }
    val statusIcon = when (status) {
        CheckStatus.PASS -> Icons.Rounded.CheckCircle
        CheckStatus.WARN -> Icons.Rounded.WarningAmber
        CheckStatus.INFO -> Icons.Outlined.Info
    }

    Surface(
        color = ConsoleSurfaceHigh,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(chipBg)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (monoBadge != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = monoBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    onOpenAppInfo: () -> Unit,
    onOpenBattery: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        GuideActionPill(
            icon = Icons.Outlined.Settings,
            label = stringResource(R.string.guide_action_aa_info),
            containerColor = TealPrimary,
            contentColor = ObsidianBase,
            onClick = onOpenAppInfo,
            testTag = "guide_open_aa_info"
        )
        GuideActionPill(
            icon = Icons.Outlined.Settings,
            label = stringResource(R.string.guide_action_battery),
            containerColor = ConsoleSurfaceHigh,
            contentColor = AmberParked,
            onClick = onOpenBattery,
            testTag = "guide_open_battery"
        )
        GuideActionPill(
            icon = Icons.Outlined.Refresh,
            label = stringResource(R.string.guide_action_refresh),
            containerColor = ConsoleSurfaceHigh,
            contentColor = TealPrimary,
            onClick = onRefresh,
            testTag = "guide_refresh_checks"
        )
    }
}

@Composable
private fun GuideActionPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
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
