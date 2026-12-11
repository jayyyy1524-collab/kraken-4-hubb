package com.example.krakenhub

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class EqPreset(val label: String, val bandLevels: List<Short>) {
    FLAT("Balanced", listOf(0, 0, 0, 0, 0)),
    GAMING("Gaming (Footsteps)", listOf(-200, 0, 200, 500, 600)),
    BASS_BOOST("Heavy Bass", listOf(600, 400, 0, 100, 200)),
    VOCAL("Clear Vocals", listOf(-200, 100, 400, 300, 0))
}

class KrakenAudioManager(private val context: Context) {

    // sessionId = 0 attaches the EQ to the global system audio mix
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _currentPreset = MutableStateFlow(EqPreset.FLAT)
    val currentPreset: StateFlow<EqPreset> = _currentPreset

    private val _bassStrength = MutableStateFlow(0) // 0 to 1000
    val bassStrength: StateFlow<Int> = _bassStrength

    fun initAudioEffects() {
        try {
            equalizer = Equalizer(0, 0).apply { enabled = true }
            bassBoost = BassBoost(0, 0).apply { enabled = true }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun applyPreset(preset: EqPreset) {
        _currentPreset.value = preset
        val eq = equalizer ?: return
        val bands = eq.numberOfBands.toInt()
        for (i in 0 until minOf(bands, preset.bandLevels.size)) {
            eq.setBandLevel(i.toShort(), preset.bandLevels[i])
        }
    }

    fun setBassStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _bassStrength.value = clamped
        bassBoost?.setStrength(clamped.toShort())
    }

    fun ringEarbuds() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)

        // Plays a sharp, high-pitched chirp for 2 seconds to help locate the buds
        val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
        toneGen.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 2000)
    }

    fun release() {
        equalizer?.release()
        bassBoost?.release()
    }
}
