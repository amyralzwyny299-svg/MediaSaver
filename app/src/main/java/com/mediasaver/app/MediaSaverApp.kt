package com.mediasaver.app

import android.app.Application
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class EngineInitState {
    data object Initializing : EngineInitState()
    data class Ready(val version: String) : EngineInitState()
    data class Failed(val message: String) : EngineInitState()
}

class MediaSaverApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _engineState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing)
    val engineState: StateFlow<EngineInitState> = _engineState.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        initEngine()
    }

    fun initEngine() {
        _engineState.value = EngineInitState.Initializing
        appScope.launch {
            try {
                YoutubeDL.getInstance().init(this@MediaSaverApp)
                FFmpeg.getInstance().init(this@MediaSaverApp)
                val ver = YoutubeDL.getInstance().versionName(this@MediaSaverApp) ?: "yt-dlp"
                _engineState.value = EngineInitState.Ready(ver)
            } catch (e: Throwable) {
                _engineState.value = EngineInitState.Failed(
                    e.localizedMessage ?: "تعذّر تهيئة محرك التحميل"
                )
            }
        }
    }

    fun refreshVersion() {
        appScope.launch {
            val ver = try {
                YoutubeDL.getInstance().versionName(this@MediaSaverApp) ?: "yt-dlp"
            } catch (_: Throwable) {
                "yt-dlp"
            }
            _engineState.value = EngineInitState.Ready(ver)
        }
    }
}
