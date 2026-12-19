package com.inkly.keyboard.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf

class MainActivity : ComponentActivity() {
    /** Bumped whenever the keyboard setup may have changed, so the setup card re-checks it. */
    private val setupCheck = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InklyTheme {
                MainScreen(
                    setupStatus = { setupCheck.intValue; setupStatus() },
                    onOpenImeSettings = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                    onShowImePicker = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setupCheck.intValue++
    }

    // The keyboard picker is a dialog, so closing it does not resume the activity.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setupCheck.intValue++
    }

    private fun setupStatus(): SetupStatus {
        val imm = getSystemService(InputMethodManager::class.java)
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val selected = current.startsWith("$packageName/")
        return when {
            enabled && selected -> SetupStatus.READY
            enabled -> SetupStatus.ENABLED
            else -> SetupStatus.NOT_ENABLED
        }
    }
}

enum class SetupStatus { NOT_ENABLED, ENABLED, READY }
