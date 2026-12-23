package com.example.sensor

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.model.RadioPlaybackState
import com.example.data.model.RadioStation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "LiveRadioPlayer"

class LiveRadioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private val _state = MutableStateFlow<RadioPlaybackState>(RadioPlaybackState.Idle)
    val state: StateFlow<RadioPlaybackState> = _state.asStateFlow()

    fun togglePlay(station: RadioStation) {
        val current = _state.value
        if (current is RadioPlaybackState.Playing && current.station.stationUuid == station.stationUuid) {
            stop()
            return
        }
        if (current is RadioPlaybackState.Buffering && current.station.stationUuid == station.stationUuid) {
            stop()
            return
        }
        play(station)
    }

    fun play(station: RadioStation) {
        releasePlayer()
        _state.value = RadioPlaybackState.Buffering(station)
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(station.streamUrl)
                setOnPreparedListener {
                    it.start()
                    _state.value = RadioPlaybackState.Playing(station)
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "Erreur flux radio ($what / $extra) : ${station.name}")
                    _state.value = RadioPlaybackState.Error(
                        stationName = station.name,
                        message = "Impossible de lire ce flux audio."
                    )
                    releasePlayer()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            Log.e(TAG, "Échec d'ouverture du flux radio", e)
            _state.value = RadioPlaybackState.Error(
                stationName = station.name,
                message = "Flux radio inaccessible (${e.localizedMessage ?: "erreur réseau"})."
            )
            releasePlayer()
        }
    }

    fun stop() {
        releasePlayer()
        _state.value = RadioPlaybackState.Idle
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            mediaPlayer = null
        }
    }
}
