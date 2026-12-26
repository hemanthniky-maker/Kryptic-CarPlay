package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ConsoleSurfaceHighest
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.OnTeal
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.CarKeyboardFieldKind
import com.example.util.CarKeyboardState
import com.example.util.CarKeyboardTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class KeyboardLayer { ALPHA, NUMBERS, SYMBOLS }
private enum class ShiftState { OFF, ONCE, LOCKED }

@Composable
fun CarTouchKeyboard(
    state: CarKeyboardState,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRescanField: () -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onUseSystemKeyboard: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var layer by remember(state.fieldKind) {
        mutableStateOf(
            if (state.fieldKind == CarKeyboardFieldKind.NUMBER) KeyboardLayer.NUMBERS else KeyboardLayer.ALPHA
        )
    }
    var shift by remember { mutableStateOf(ShiftState.OFF) }
    var lastShiftTapTime by remember { mutableIntStateOf(0) }
    val latestText by rememberUpdatedState(state.currentText)
    val latestOnTextChange by rememberUpdatedState(onTextChange)
    val scope = rememberCoroutineScope()

    val appendText: (String) -> Unit = { snippet ->
        val next = latestText + snippet
        latestOnTextChange(next)
        if (shift == ShiftState.ONCE) {
            shift = ShiftState.OFF
        }
    }

    val deleteOne: () -> Unit = {
        if (latestText.isNotEmpty()) {
            latestOnTextChange(latestText.dropLast(1))
        }
    }

    val fieldLabel = when (state.fieldKind) {
        CarKeyboardFieldKind.EMAIL -> stringResource(R.string.keyboard_field_email)
        CarKeyboardFieldKind.PASSWORD -> stringResource(R.string.keyboard_field_password)
        CarKeyboardFieldKind.NUMBER -> stringResource(R.string.keyboard_field_number)
        CarKeyboardFieldKind.URL -> stringResource(R.string.keyboard_field_url)
        CarKeyboardFieldKind.SEARCH -> stringResource(R.string.keyboard_field_search)
        CarKeyboardFieldKind.TEXT -> stringResource(R.string.keyboard_field_text)
    }

    val isAttached = state.isFieldAttached || state.target == CarKeyboardTarget.URL_BAR
    val statusBadgeText = if (isAttached) {
        "$fieldLabel · ${stringResource(R.string.keyboard_ready)}"
    } else {
        stringResource(R.string.keyboard_tap_box)
    }

    val isPassword = state.fieldKind == CarKeyboardFieldKind.PASSWORD
    val previewDisplay = when {
        state.currentText.isEmpty() -> fieldLabel
        isPassword && !state.isPasswordVisible -> "•".repeat(state.currentText.length.coerceAtMost(32))
        else -> state.currentText
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Use sleek compact height on short landscape car projection (~380-480dp tall)
        // so the Google Sign-In password box and Next button stay visible above the keys.
        val isCompactCarHeight = maxHeight < 520.dp
        val keyHeight = if (isCompactCarHeight) 37.dp else 48.dp
        val headerHeight = if (isCompactCarHeight) 36.dp else 44.dp
        val rowGap = if (isCompactCarHeight) 4.dp else 6.dp
        val padV = if (isCompactCarHeight) 6.dp else 10.dp
        val keyFontSp = if (isCompactCarHeight) 16 else 18

        Surface(
            color = ObsidianBase.copy(alpha = 0.97f),
            tonalElevation = 10.dp,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("car_touch_keyboard")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(rowGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 8.dp, vertical = padV)
            ) {
                // Top strip: Ready/Tap-a-box badge + preview + Eye / Scan / System / Hide
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = if (isAttached) TealContainer else AmberContainer,
                        shape = CircleShape
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isAttached) EmeraldReady else AmberParked)
                            )
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isAttached) TealPrimary else AmberParked,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(headerHeight)
                            .clip(CircleShape)
                            .background(ConsoleSurface)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = previewDisplay,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = if (isCompactCarHeight) 14.sp else 16.sp
                            ),
                            color = if (state.currentText.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isPassword) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(headerHeight)
                                    .clip(CircleShape)
                                    .clickable(onClick = onTogglePasswordVisibility)
                                    .testTag("keyboard_password_eye_button")
                            ) {
                                Icon(
                                    imageVector = if (state.isPasswordVisible) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = stringResource(
                                        if (state.isPasswordVisible) {
                                            R.string.keyboard_hide_password
                                        } else {
                                            R.string.keyboard_show_password
                                        }
                                    ),
                                    tint = TealPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (!isAttached) {
                        KeyboardCompactPill(
                            label = stringResource(R.string.keyboard_scan),
                            icon = Icons.Rounded.Refresh,
                            tint = AmberParked,
                            height = headerHeight,
                            onClick = onRescanField,
                            testTag = "keyboard_scan_button"
                        )
                    }

                    KeyboardCompactPill(
                        label = stringResource(R.string.keyboard_system),
                        icon = Icons.Rounded.Keyboard,
                        tint = MaterialTheme.colorScheme.onSurface,
                        height = headerHeight,
                        onClick = onUseSystemKeyboard,
                        testTag = "keyboard_system_button"
                    )

                    Surface(
                        color = ConsoleSurfaceHigh,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(headerHeight)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .testTag("keyboard_hide_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.keyboard_hide),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Key rows
                when (layer) {
                    KeyboardLayer.ALPHA -> {
                        val isUpper = shift != ShiftState.OFF
                        KeyRow {
                            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").forEach { k ->
                                val label = if (isUpper) k.uppercase() else k
                                CharKey(label = label, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(label) })
                            }
                        }
                        KeyRow(horizontalPadding = 14.dp) {
                            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").forEach { k ->
                                val label = if (isUpper) k.uppercase() else k
                                CharKey(label = label, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(label) })
                            }
                        }
                        KeyRow {
                            ActionKey(
                                weight = 1.45f,
                                height = keyHeight,
                                containerColor = if (shift != ShiftState.OFF) TealContainer else ConsoleSurfaceHighest,
                                onClick = {
                                    val now = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
                                    shift = when {
                                        shift == ShiftState.LOCKED -> ShiftState.OFF
                                        shift == ShiftState.ONCE && (now - lastShiftTapTime) in 1..450 -> ShiftState.LOCKED
                                        shift == ShiftState.ONCE -> ShiftState.OFF
                                        else -> ShiftState.ONCE
                                    }
                                    lastShiftTapTime = now
                                },
                                testTag = "keyboard_shift_button"
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardCapslock,
                                    contentDescription = stringResource(R.string.keyboard_shift),
                                    tint = if (shift != ShiftState.OFF) TealPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            listOf("z", "x", "c", "v", "b", "n", "m").forEach { k ->
                                val label = if (isUpper) k.uppercase() else k
                                CharKey(label = label, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(label) })
                            }
                            BackspaceKey(weight = 1.45f, height = keyHeight, onDeleteOne = deleteOne, scope = scope)
                        }
                    }

                    KeyboardLayer.NUMBERS -> {
                        KeyRow {
                            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { k ->
                                CharKey(label = k, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(k) })
                            }
                        }
                        KeyRow {
                            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").forEach { k ->
                                CharKey(label = k, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(k) })
                            }
                        }
                        KeyRow {
                            ActionKey(
                                weight = 1.45f,
                                height = keyHeight,
                                containerColor = ConsoleSurfaceHighest,
                                onClick = { layer = KeyboardLayer.SYMBOLS },
                                testTag = "keyboard_symbols_button"
                            ) {
                                Text(
                                    text = "=\\<",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            listOf("*", "\"", "'", ":", ";", "!", "?").forEach { k ->
                                CharKey(label = k, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(k) })
                            }
                            BackspaceKey(weight = 1.45f, height = keyHeight, onDeleteOne = deleteOne, scope = scope)
                        }
                    }

                    KeyboardLayer.SYMBOLS -> {
                        KeyRow {
                            listOf("~", "`", "|", "%", "^", "=", "{", "}", "[", "]").forEach { k ->
                                CharKey(label = k, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(k) })
                            }
                        }
                        KeyRow {
                            listOf("\\", "<", ">", "€", "₹", "£", "¥", "§", "•", "°").forEach { k ->
                                CharKey(label = k, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(k) })
                            }
                        }
                        KeyRow {
                            ActionKey(
                                weight = 1.45f,
                                height = keyHeight,
                                containerColor = ConsoleSurfaceHighest,
                                onClick = { layer = KeyboardLayer.NUMBERS },
                                testTag = "keyboard_numbers_button"
                            ) {
                                Text(
                                    text = "123",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            listOf(",", ".", "_", "-", "!", "?", "@").forEach { k ->
                                CharKey(label = k, height = keyHeight, fontSizeSp = keyFontSp, onClick = { appendText(k) })
                            }
                            BackspaceKey(weight = 1.45f, height = keyHeight, onDeleteOne = deleteOne, scope = scope)
                        }
                    }
                }

                // Bottom utility row
                KeyRow {
                    ActionKey(
                        weight = 1.25f,
                        height = keyHeight,
                        containerColor = ConsoleSurfaceHighest,
                        onClick = {
                            layer = if (layer == KeyboardLayer.ALPHA) KeyboardLayer.NUMBERS else KeyboardLayer.ALPHA
                        },
                        testTag = "keyboard_layer_toggle"
                    ) {
                        Text(
                            text = if (layer == KeyboardLayer.ALPHA) "123" else "ABC",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    CharKey(label = "@", height = keyHeight, fontSizeSp = keyFontSp, weight = 0.85f, onClick = { appendText("@") })

                    ActionKey(
                        weight = 3.2f,
                        height = keyHeight,
                        containerColor = ConsoleSurfaceHigh,
                        onClick = { appendText(" ") },
                        testTag = "keyboard_space_button"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SpaceBar,
                            contentDescription = stringResource(R.string.keyboard_space),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    CharKey(label = ".", height = keyHeight, fontSizeSp = keyFontSp, weight = 0.85f, onClick = { appendText(".") })
                    CharKey(label = ".com", height = keyHeight, weight = 1.15f, fontSizeSp = 13, onClick = { appendText(".com") })

                    ActionKey(
                        weight = 1.75f,
                        height = keyHeight,
                        containerColor = TealPrimary,
                        onClick = onSubmit,
                        testTag = "keyboard_next_button"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.keyboard_next),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = OnTeal
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                                contentDescription = null,
                                tint = OnTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(
    horizontalPadding: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        content = content
    )
}

@Composable
private fun RowScope.CharKey(
    label: String,
    height: Dp,
    weight: Float = 1f,
    fontSizeSp: Int = 18,
    onClick: () -> Unit
) {
    Surface(
        color = ConsoleSurfaceHigh,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .weight(weight)
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = fontSizeSp.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RowScope.ActionKey(
    weight: Float,
    height: Dp,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .weight(weight)
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun RowScope.BackspaceKey(
    weight: Float,
    height: Dp,
    onDeleteOne: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val currentDelete by rememberUpdatedState(onDeleteOne)
    Surface(
        color = ConsoleSurfaceHighest,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .weight(weight)
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        currentDelete()
                        val job = scope.launch {
                            delay(380L)
                            while (isActive) {
                                currentDelete()
                                delay(65L)
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                    }
                )
            }
            .testTag("keyboard_backspace_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = stringResource(R.string.keyboard_backspace),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun KeyboardCompactPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    height: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = ConsoleSurfaceHigh,
        shape = CircleShape,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(height)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                maxLines = 1
            )
        }
    }
}
