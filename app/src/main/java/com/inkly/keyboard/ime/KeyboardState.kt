package com.inkly.keyboard.ime

import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ShiftState { OFF, ONCE, LOCKED }

/** Observable UI state of the keyboard, owned by [InklyIME] and rendered by [KeyboardView]. */
class KeyboardState(language: Language) {
    var page by mutableStateOf(Page.LETTERS)
    var language by mutableStateOf(language)
    var shift by mutableStateOf(ShiftState.OFF)
    var enterAction by mutableIntStateOf(EditorInfo.IME_ACTION_UNSPECIFIED)

    val isUpperCase: Boolean get() = page == Page.LETTERS && shift != ShiftState.OFF
}
