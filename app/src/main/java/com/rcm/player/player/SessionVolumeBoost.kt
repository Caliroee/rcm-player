package com.rcm.player.player

import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer

internal class SessionVolumeBoost {
    private var effect: LoudnessEnhancer? = null
    private var sessionId = 0
    var percent = NormalVolumePercent
        private set

    fun setAudioSession(id: Int) {
        if (id == sessionId) return
        val previous = percent
        release()
        if (id > 0 && previous > NormalVolumePercent) apply(id, previous)
    }

    fun apply(id: Int, volumePercent: Int): Boolean {
        if (volumePercent == NormalVolumePercent) {
            release()
            return true
        }
        if (id <= 0 || volumePercent !in NormalVolumePercent..MaxVolumePercent) return false
        if (sessionId != id) release()
        return try {
            val enhancer = effect ?: LoudnessEnhancer(id).also { effect = it }
            enhancer.setTargetGain(targetGainMb(volumePercent))
            if (enhancer.setEnabled(true) != AudioEffect.SUCCESS) {
                release()
                false
            } else {
                sessionId = id
                percent = volumePercent
                true
            }
        } catch (_: RuntimeException) {
            release()
            false
        }
    }

    fun release() {
        // A liberação também desativa o efeito na saída de áudio.
        try { effect?.release() } catch (_: RuntimeException) { }
        effect = null
        sessionId = 0
        percent = NormalVolumePercent
    }
}
