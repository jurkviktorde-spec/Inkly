package com.inkly.keyboard.ime

import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.inkly.keyboard.InklyApp
import com.inkly.keyboard.stats.TypingTracker

class InklyIME : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    // --- Lifecycle plumbing so a ComposeView can live inside an InputMethodService ---
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private val app get() = application as InklyApp
    private lateinit var state: KeyboardState
    private val tracker = TypingTracker()
    private var trackingEnabled = false
    private var lastShiftTapAt = 0L

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        state = KeyboardState(Language.fromCode(app.prefs.language))
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        return ComposeView(this).apply {
            setContent {
                KeyboardView(state = state, onAction = ::onKey, onLongPress = ::onKeyLongPress)
            }
        }
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        if (!restarting) saveSession()
        trackingEnabled = app.prefs.statsEnabled && !isPrivateField(attribute)
        if (!trackingEnabled) tracker.reset()
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        state.enterAction = enterActionOf(info)
        state.page = if (isNumericField(info)) Page.SYMBOLS else Page.LETTERS
        state.shift = ShiftState.OFF
        updateAutoCaps()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // Our own edits move the cursor by at most a few characters; a bigger jump means the
        // user tapped somewhere else in the text, so the word in progress is no longer valid.
        if (newSelStart != newSelEnd || kotlin.math.abs(newSelStart - oldSelStart) > 2) tracker.breakWord()
    }

    override fun onFinishInput() {
        saveSession()
        super.onFinishInput()
    }

    override fun onDestroy() {
        saveSession()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    // --- Key handling ---

    private fun onKey(action: KeyAction) {
        when (action) {
            is KeyAction.Text -> commit(if (state.isUpperCase) action.text.uppercase() else action.text)
            KeyAction.Space -> commit(" ")
            KeyAction.Backspace -> backspace()
            KeyAction.Enter -> enter()
            KeyAction.Shift -> toggleShift()
            KeyAction.SwitchLanguage -> {
                state.language = state.language.next()
                app.prefs.language = state.language.code
                state.page = Page.LETTERS
                updateAutoCaps()
            }
            KeyAction.ShowSymbols -> state.page = Page.SYMBOLS
            KeyAction.ShowMoreSymbols -> state.page = Page.MORE_SYMBOLS
            KeyAction.ShowLetters -> {
                state.page = Page.LETTERS
                updateAutoCaps()
            }
            KeyAction.Gap -> Unit
        }
    }

    private fun onKeyLongPress(key: Key) {
        when {
            key.action == KeyAction.SwitchLanguage ->
                getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
            key.longPress != null -> commit(if (state.isUpperCase) key.longPress.uppercase() else key.longPress)
        }
    }

    private fun commit(text: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        if (trackingEnabled) tracker.onText(text)
        if (state.shift == ShiftState.ONCE) state.shift = ShiftState.OFF
        updateAutoCaps()
    }

    private fun backspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            // A key event deletes a whole emoji / surrogate pair, unlike deleteSurroundingText(1, 0).
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
        if (trackingEnabled) tracker.onBackspace()
        updateAutoCaps()
    }

    private fun enter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = enterActionOf(info)
        val noEnterAction = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val multiLine = info != null && (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED &&
            !noEnterAction && !multiLine
        ) {
            ic.performEditorAction(action)
            if (trackingEnabled) tracker.breakWord()
        } else {
            commit("\n")
        }
    }

    private fun toggleShift() {
        val now = SystemClock.uptimeMillis()
        val doubleTap = now - lastShiftTapAt < DOUBLE_TAP_MS
        lastShiftTapAt = now
        state.shift = when {
            state.shift == ShiftState.LOCKED -> ShiftState.OFF
            doubleTap -> ShiftState.LOCKED
            state.shift == ShiftState.ONCE -> ShiftState.OFF
            else -> ShiftState.ONCE
        }
    }

    /** Capitalize the first letter of a sentence when the text field asks for it. */
    private fun updateAutoCaps() {
        if (state.page != Page.LETTERS || state.shift == ShiftState.LOCKED) return
        val info = currentInputEditorInfo ?: return
        val ic = currentInputConnection ?: return
        val caps = info.inputType != InputType.TYPE_NULL && ic.getCursorCapsMode(info.inputType) != 0
        state.shift = if (caps) ShiftState.ONCE else ShiftState.OFF
    }

    private fun saveSession() {
        val snapshot = tracker.finish(state.language.code) ?: return
        app.repository.save(snapshot)
    }

    private companion object {
        const val DOUBLE_TAP_MS = 350L

        fun enterActionOf(info: EditorInfo?): Int =
            (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION

        fun isNumericField(info: EditorInfo): Boolean {
            val cls = info.inputType and InputType.TYPE_MASK_CLASS
            return cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE ||
                cls == InputType.TYPE_CLASS_DATETIME
        }

        /**
         * Never record statistics in password fields or when the app asks for
         * incognito input (IME_FLAG_NO_PERSONALIZED_LEARNING), e.g. private browser tabs.
         */
        fun isPrivateField(info: EditorInfo): Boolean {
            val cls = info.inputType and InputType.TYPE_MASK_CLASS
            val variation = info.inputType and InputType.TYPE_MASK_VARIATION
            val password = when (cls) {
                InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else -> false
            }
            val incognito = (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
            return password || incognito
        }
    }
}
