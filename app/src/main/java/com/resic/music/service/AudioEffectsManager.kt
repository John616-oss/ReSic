package com.resic.music.service

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.resic.music.domain.model.EqualizerConfig
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioEffectsManager @Inject constructor() {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    fun attachToAudioSession(audioSessionId: Int, config: EqualizerConfig) {
        release()
        if (audioSessionId == 0) return

        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = config.enabled
                val bands = numberOfBands.toInt()
                val range = bandLevelRange
                config.bandLevelsMb.take(bands).forEachIndexed { idx, level ->
                    val clamped = level.coerceIn(range[0], range[1])
                    setBandLevel(idx.toShort(), clamped)
                }
            }
        }

        runCatching {
            bassBoost = BassBoost(0, audioSessionId).apply {
                if (strengthSupported) {
                    enabled = config.enabled
                    setStrength(config.bassBoostStrength.coerceIn(0, 1000))
                }
            }
        }

        runCatching {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                if (strengthSupported) {
                    enabled = config.enabled
                    setStrength(config.virtualizerStrength.coerceIn(0, 1000))
                }
            }
        }
    }

    fun applyConfig(config: EqualizerConfig) {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = config.enabled
                val range = eq.bandLevelRange
                config.bandLevelsMb.take(eq.numberOfBands.toInt()).forEachIndexed { idx, level ->
                    eq.setBandLevel(idx.toShort(), level.coerceIn(range[0], range[1]))
                }
            }
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.enabled = config.enabled
                    bb.setStrength(config.bassBoostStrength.coerceIn(0, 1000))
                }
            }
            virtualizer?.let { virt ->
                if (virt.strengthSupported) {
                    virt.enabled = config.enabled
                    virt.setStrength(config.virtualizerStrength.coerceIn(0, 1000))
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }
}
