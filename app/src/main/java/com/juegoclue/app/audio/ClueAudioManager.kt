package com.juegoclue.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.juegoclue.app.R

/**
 * Gestor ligero de efectos de sonido de Juego Clue.
 *
 * Actualmente reproduce el efecto de puerta abriéndose y cerrándose al entrar a una habitación,
 * y queda preparado para incorporar la música ambiental y los demás sonidos de movimiento
 * listados en PENDIENTES.md.
 */
class ClueAudioManager(context: Context) {

    private val soundPool: SoundPool
    private var doorSoundId: Int = 0
    private var isDoorLoaded: Boolean = false

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == doorSoundId) {
                isDoorLoaded = true
            }
        }

        doorSoundId = soundPool.load(context, R.raw.door_open_close, 1)
    }

    /**
     * Reproduce el sonido de puerta de madera abriéndose y cerrándose al entrar a una sala.
     */
    fun playDoorOpenClose(enabled: Boolean) {
        if (!enabled || !isDoorLoaded || doorSoundId == 0) return
        soundPool.play(doorSoundId, 0.9f, 0.9f, 1, 0, 1.0f)
    }

    fun release() {
        soundPool.release()
    }
}

