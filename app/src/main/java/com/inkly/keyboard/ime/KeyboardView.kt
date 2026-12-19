package com.inkly.keyboard.ime

import android.view.HapticFeedbackConstants
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class KeyboardColors(
    val background: Color,
    val key: Color,
    val keyPressed: Color,
    val special: Color,
    val text: Color,
    val hint: Color,
    val accent: Color,
    val onAccent: Color,
)

@Composable
private fun keyboardColors(): KeyboardColors = if (isSystemInDarkTheme()) {
    KeyboardColors(
        background = Color(0xFF1B1B1F),
        key = Color(0xFF3A3A41),
        keyPressed = Color(0xFF55555E),
        special = Color(0xFF2A2A30),
        text = Color(0xFFEDEDF0),
        hint = Color(0xFF9A9AA3),
        accent = Color(0xFF8B73FF),
        onAccent = Color.White,
    )
} else {
    KeyboardColors(
        background = Color(0xFFE6E7EC),
        key = Color.White,
        keyPressed = Color(0xFFD0D1D8),
        special = Color(0xFFC6C8D0),
        text = Color(0xFF1F1F24),
        hint = Color(0xFF7A7A85),
        accent = Color(0xFF6C4DF6),
        onAccent = Color.White,
    )
}

@Composable
fun KeyboardView(
    state: KeyboardState,
    onAction: (KeyAction) -> Unit,
    onLongPress: (Key) -> Unit,
) {
    val colors = keyboardColors()
    val rows = KeyboardLayouts.rows(state.page, state.language)
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 3.dp, vertical = 6.dp),
    ) {
        rows.forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                row.forEach { key ->
                    if (key.action == KeyAction.Gap) {
                        Spacer(Modifier.weight(key.weight))
                    } else {
                        KeyButton(
                            key = key,
                            state = state,
                            colors = colors,
                            onAction = onAction,
                            onLongPress = onLongPress,
                            modifier = Modifier
                                .weight(key.weight)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    key: Key,
    state: KeyboardState,
    colors: KeyboardColors,
    onAction: (KeyAction) -> Unit,
    onLongPress: (Key) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val longPressTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
    var pressed by remember { mutableStateOf(false) }
    val currentKey by rememberUpdatedState(key)
    val currentOnAction by rememberUpdatedState(onAction)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    val action = key.action
    val isEnter = action == KeyAction.Enter
    val isSpecial = action !is KeyAction.Text && action != KeyAction.Space
    val shiftActive = action == KeyAction.Shift && state.shift != ShiftState.OFF
    val background = when {
        pressed -> colors.keyPressed
        isEnter || shiftActive -> colors.accent
        isSpecial -> colors.special
        else -> colors.key
    }
    val foreground = if ((isEnter || shiftActive) && !pressed) colors.onAccent else colors.text

    Box(
        modifier = modifier
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .pointerInput(key) {
                val repeats = key.action == KeyAction.Backspace
                val hasLongPress = key.longPress != null || key.action == KeyAction.SwitchLanguage
                detectTapGestures(
                    onPress = {
                        pressed = true
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (repeats) {
                            currentOnAction(currentKey.action)
                            val repeat = scope.launch {
                                delay(REPEAT_START_DELAY_MS)
                                while (true) {
                                    currentOnAction(currentKey.action)
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    delay(REPEAT_INTERVAL_MS)
                                }
                            }
                            tryAwaitRelease()
                            repeat.cancel()
                        } else {
                            var longFired = false
                            val longJob = if (hasLongPress) {
                                scope.launch {
                                    delay(longPressTimeout)
                                    longFired = true
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    currentOnLongPress(currentKey)
                                }
                            } else {
                                null
                            }
                            val released = tryAwaitRelease()
                            longJob?.cancel()
                            if (released && !longFired) currentOnAction(currentKey.action)
                        }
                        pressed = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label(key, state),
            color = foreground,
            fontSize = if (action is KeyAction.Text && action.text.length == 1) 22.sp else 15.sp,
            fontWeight = if (isSpecial) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
        )
        val hint = key.longPress
        if (hint != null) {
            Box(Modifier.fillMaxSize().padding(top = 2.dp, end = 5.dp), contentAlignment = Alignment.TopEnd) {
                Text(
                    text = if (state.isUpperCase) hint.uppercase() else hint,
                    color = colors.hint,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

private fun label(key: Key, state: KeyboardState): String = when (val action = key.action) {
    is KeyAction.Text -> if (state.isUpperCase) action.text.uppercase() else action.text
    KeyAction.Shift -> if (state.shift == ShiftState.LOCKED) "⇪" else "⇧"
    KeyAction.Backspace -> "⌫"
    KeyAction.Space -> state.language.spaceLabel
    KeyAction.SwitchLanguage -> "🌐"
    KeyAction.ShowSymbols -> "?123"
    KeyAction.ShowMoreSymbols -> "=\\<"
    KeyAction.ShowLetters -> state.language.lettersLabel
    KeyAction.Enter -> when (state.enterAction) {
        EditorInfo.IME_ACTION_SEARCH -> "🔍"
        EditorInfo.IME_ACTION_SEND -> "➤"
        EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> "→"
        EditorInfo.IME_ACTION_DONE -> "✓"
        else -> "↵"
    }
    KeyAction.Gap -> ""
}

private const val REPEAT_START_DELAY_MS = 400L
private const val REPEAT_INTERVAL_MS = 50L
