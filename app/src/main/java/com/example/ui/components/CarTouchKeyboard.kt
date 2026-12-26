package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ConsoleSurfaceHighest
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.OnTeal
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.CarKeyboardFieldKind
import com.example.util.CarKeyboardState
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

    val isPassword = state.fieldKind == CarKeyboardFieldKind.PASSWORD
    val previewDisplay = when {
        state.currentText.isEmpty() -> fieldLabel
        isPassword && !state.isPasswordVisible -> "•".repeat(state.currentText.length.coerceAtMost(32))
        else -> state.currentText
    }

    Surface(
        color = ObsidianBase.copy(alpha = 0.97f),
        tonalElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("car_touch_keyboard")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            // Top bar: field badge + masked/live preview + eye toggle + System IME + Hide
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = TealContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = fieldLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TealPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(ConsoleSurface)
                        .padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = previewDisplay,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp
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
                                .size(48.dp)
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
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                KeyboardTopPill(
                    label = stringResource(R.string.keyboard_system),
                    icon = Icons.Rounded.Keyboard,
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = onUseSystemKeyboard,
                    testTag = "keyboard_system_button"
                )

                Surface(
                    color = ConsoleSurfaceHigh,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("keyboard_hide_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.keyboard_hide),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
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
                            CharKey(label = label, onClick = { appendText(label) })
                        }
                    }
                    KeyRow(horizontalPadding = 16.dp) {
                        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").forEach { k ->
                            val label = if (isUpper) k.uppercase() else k
                            CharKey(label = label, onClick = { appendText(label) })
                        }
                    }
                    KeyRow {
                        ActionKey(
                            weight = 1.45f,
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
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        listOf("z", "x", "c", "v", "b", "n", "m").forEach { k ->
                            val label = if (isUpper) k.uppercase() else k
                            CharKey(label = label, onClick = { appendText(label) })
                        }
                        BackspaceKey(
                            weight = 1.45f,
                            onDeleteOne = deleteOne,
                            scope = scope
                        )
                    }
                }

                KeyboardLayer.NUMBERS -> {
                    KeyRow {
                        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { k ->
                            CharKey(label = k, onClick = { appendText(k) })
                        }
                    }
                    KeyRow {
                        listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").forEach { k ->
                            CharKey(label = k, onClick = { appendText(k) })
                        }
                    }
                    KeyRow {
                        ActionKey(
                            weight = 1.45f,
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
                            CharKey(label = k, onClick = { appendText(k) })
                        }
                        BackspaceKey(
                            weight = 1.45f,
                            onDeleteOne = deleteOne,
                            scope = scope
                        )
                    }
                }

                KeyboardLayer.SYMBOLS -> {
                    KeyRow {
                        listOf("~", "`", "|", "%", "^", "=", "{", "}", "[", "]").forEach { k ->
                            CharKey(label = k, onClick = { appendText(k) })
                        }
                    }
                    KeyRow {
                        listOf("\\", "<", ">", "€", "₹", "£", "¥", "§", "•", "°").forEach { k ->
                            CharKey(label = k, onClick = { appendText(k) })
                        }
                    }
                    KeyRow {
                        ActionKey(
                            weight = 1.45f,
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
                            CharKey(label = k, onClick = { appendText(k) })
                        }
                        BackspaceKey(
                            weight = 1.45f,
                            onDeleteOne = deleteOne,
                            scope = scope
                        )
                    }
                }
            }

            // Bottom utility row: 123/ABC, @, Space, ., .com, Next/Enter
            KeyRow {
                ActionKey(
                    weight = 1.25f,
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

                CharKey(label = "@", weight = 0.85f, onClick = { appendText("@") })

                ActionKey(
                    weight = 3.2f,
                    containerColor = ConsoleSurfaceHigh,
                    onClick = { appendText(" ") },
                    testTag = "keyboard_space_button"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SpaceBar,
                        contentDescription = stringResource(R.string.keyboard_space),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                CharKey(label = ".", weight = 0.85f, onClick = { appendText(".") })
                CharKey(label = ".com", weight = 1.15f, fontSizeSp = 14, onClick = { appendText(".com") })

                ActionKey(
                    weight = 1.75f,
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
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = OnTeal
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                            contentDescription = null,
                            tint = OnTeal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(
    horizontalPadding: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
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
    weight: Float = 1f,
    fontSizeSp: Int = 18,
    onClick: () -> Unit
) {
    Surface(
        color = ConsoleSurfaceHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .weight(weight)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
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
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .weight(weight)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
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
    onDeleteOne: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val currentDelete by rememberUpdatedState(onDeleteOne)
    Surface(
        color = ConsoleSurfaceHighest,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .weight(weight)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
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
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun KeyboardTopPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = ConsoleSurfaceHigh,
        shape = CircleShape,
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                maxLines = 1
            )
        }
    }
}
