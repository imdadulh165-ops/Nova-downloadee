package com.example

import android.app.Application
import com.example.data.download.DownloadEngine
import com.example.data.local.LocalAudioScanner
import com.example.data.local.NovaDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.remote.MusicApiClient
import com.example.data.remote.OmniSaveClient
import com.example.player.NovaAudioPlayer
import kotlinx.coroutines.flow.first

class AppContainer(application: Application) {
    val database: NovaDatabase = NovaDatabase.getInstance(application)
    val dao = database.novaDao()
    val settingsStore = SettingsDataStore(application)
    val musicApi = MusicApiClient()
    val omniSave = OmniSaveClient(settingsStore)
    val localScanner = LocalAudioScanner(application)
    val downloadEngine = DownloadEngine(application, dao)
    val audioPlayer = NovaAudioPlayer(application) { song ->
        val quality = settingsStore.settingsFlow.first().audioQuality
        musicApi.resolveStreamUrl(song, quality)
    }
}

class NovaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
