package com.inkly.keyboard

import android.app.Application
import com.inkly.keyboard.data.InklyDatabase
import com.inkly.keyboard.data.Prefs
import com.inkly.keyboard.data.StatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class InklyApp : Application() {
    /** Outlives the keyboard view so pending writes finish even if the IME is torn down. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { InklyDatabase.create(this) }
    val repository by lazy { StatsRepository(database.statsDao(), appScope) }
    val prefs by lazy { Prefs(this) }
}
