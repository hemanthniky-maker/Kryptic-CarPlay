package com.example

import android.app.Application
import com.example.data.ParkPlayDatabase
import com.example.data.ParkPlayRepository
import com.example.data.SettingsRepository
import com.example.util.AdBlocker
import com.example.util.PlaybackHandoffCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database: ParkPlayDatabase by lazy {
        ParkPlayDatabase.getInstance(application)
    }

    val repository: ParkPlayRepository by lazy {
        ParkPlayRepository(
            database.bookmarkDao(),
            database.historyDao(),
            database.localVideoProgressDao()
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(application)
    }

    val handoffCoordinator: PlaybackHandoffCoordinator by lazy {
        PlaybackHandoffCoordinator()
    }
}

class ParkPlayApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            AdBlocker.initializeAndRefreshInBackground(this@ParkPlayApp)
        }
    }
}
