package com.example

import android.app.Application
import com.example.command.AndroidActionExecutor
import com.example.command.CommandEngine
import com.example.command.CommandParser
import com.example.command.InstalledAppsProvider
import com.example.data.local.AlawniDatabase
import com.example.data.local.SettingsRepository
import com.example.performance.PerformanceTracker
import com.example.service.VoiceSessionCoordinator
import com.example.speech.AudioCaptureManager
import com.example.speech.ModelDownloadManager
import com.example.speech.ModelStorageManager
import com.example.speech.MoonshineEngine

class AlawniApplication : Application() {

    lateinit var database: AlawniDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var performanceTracker: PerformanceTracker
        private set
    lateinit var modelStorageManager: ModelStorageManager
        private set
    lateinit var modelDownloadManager: ModelDownloadManager
        private set
    lateinit var audioCaptureManager: AudioCaptureManager
        private set
    lateinit var moonshineEngine: MoonshineEngine
        private set
    lateinit var installedAppsProvider: InstalledAppsProvider
        private set
    lateinit var commandParser: CommandParser
        private set
    lateinit var actionExecutor: AndroidActionExecutor
        private set
    lateinit var commandEngine: CommandEngine
        private set
    lateinit var voiceCoordinator: VoiceSessionCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        database = AlawniDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        performanceTracker = PerformanceTracker(this)
        modelStorageManager = ModelStorageManager(this)
        modelDownloadManager = ModelDownloadManager(modelStorageManager)
        audioCaptureManager = AudioCaptureManager()
        moonshineEngine = MoonshineEngine(modelStorageManager, performanceTracker)
        installedAppsProvider = InstalledAppsProvider(this)
        commandParser = CommandParser(installedAppsProvider)
        actionExecutor = AndroidActionExecutor(this, installedAppsProvider)
        commandEngine = CommandEngine(
            aliasDao = database.commandAliasDao(),
            historyDao = database.commandHistoryDao(),
            settingsRepository = settingsRepository,
            parser = commandParser,
            executor = actionExecutor
        )
        voiceCoordinator = VoiceSessionCoordinator(
            context = this,
            audioCaptureManager = audioCaptureManager,
            moonshineEngine = moonshineEngine,
            commandEngine = commandEngine,
            settingsRepository = settingsRepository
        )
    }
}
