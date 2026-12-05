package com.juegoclue.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.juegoclue.app.R

/**
 * Gestor completo de audio de Juego Clue.
 *
 * Maneja:
 * - Efectos cortos con [SoundPool]: puerta, dados, pasos, cartas y revelaciones de misterio.
 * - Música ambiental en bucle con [MediaPlayer], respetando el ciclo de vida de la app
 *   (se pausa automáticamente al ir a segundo plano y se reanuda al volver).
 */
class ClueAudioManager(private val context: Context) {

    private val soundPool: SoundPool
    private val loadedIds = mutableSetOf<Int>()

    private val doorSoundId: Int
    private val diceSoundId: Int
    private val footstepsSoundId: Int
    private val cardFlipSoundId: Int
    private val revealSoundId: Int

    private var ambientPlayer: MediaPlayer? = null
    private var shouldPlayMusic: Boolean = false
    private var isAppInForeground: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build()

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            }
        }

        doorSoundId = soundPool.load(context, R.raw.door_open_close, 1)
        diceSoundId = soundPool.load(context, R.raw.sfx_dice_roll, 1)
        footstepsSoundId = soundPool.load(context, R.raw.sfx_footsteps, 1)
        cardFlipSoundId = soundPool.load(context, R.raw.sfx_card_flip, 1)
        revealSoundId = soundPool.load(context, R.raw.sfx_reveal_mystery, 1)
    }

    private fun playSfx(soundId: Int, enabled: Boolean, volume: Float = 0.85f) {
        if (!enabled || soundId == 0 || !loadedIds.contains(soundId)) return
        soundPool.play(soundId, volume, volume, 1, 0, 1.0f)
    }

    /** Sonido de puerta de madera al entrar a una habitación o usar pasadizo secreto. */
    fun playDoorOpenClose(enabled: Boolean) = playSfx(doorSoundId, enabled, 0.90f)

    /** Sonido de dados de madera rodando sobre el tablero. */
    fun playDiceRoll(enabled: Boolean) = playSfx(diceSoundId, enabled, 0.85f)

    /** Sonido de pasos sobre los pasillos de piedra de la mansión. */
    fun playFootsteps(enabled: Boolean) = playSfx(footstepsSoundId, enabled, 0.78f)

    /** Sonido de carta deslizándose / volteándose al consultar o refutar. */
    fun playCardFlip(enabled: Boolean) = playSfx(cardFlipSoundId, enabled, 0.80f)

    /** Acorde dramático de misterio al revelar pistas, acusar o abrir el sobre secreto. */
    fun playRevealMystery(enabled: Boolean) = playSfx(revealSoundId, enabled, 0.90f)

    /**
     * Activa o detiene la música ambiental de misterio durante la partida.
     */
    fun setAmbientMusicPlaying(active: Boolean) {
        shouldPlayMusic = active
        syncMusicState()
    }

    /** Pausa la música si la app pasa a segundo plano. */
    fun onAppBackground() {
        isAppInForeground = false
        syncMusicState()
    }

    /** Reanuda la música si estaba activa al volver a la app. */
    fun onAppForeground() {
        isAppInForeground = true
        syncMusicState()
    }

    private fun syncMusicState() {
        val playNow = shouldPlayMusic && isAppInForeground
        if (playNow) {
            val player = ambientPlayer ?: runCatching {
                MediaPlayer.create(context, R.raw.music_mansion_loop)?.apply {
                    isLooping = true
                    setVolume(0.36f, 0.36f)
                }
            }.getOrNull().also { ambientPlayer = it }

            if (player != null && !player.isPlaying) {
                runCatching { player.start() }
            }
        } else {
            ambientPlayer?.let { player ->
                if (player.isPlaying) {
                    runCatching { player.pause() }
                }
            }
        }
    }

    fun release() {
        shouldPlayMusic = false
        runCatching {
            ambientPlayer?.stop()
            ambientPlayer?.release()
        }
        ambientPlayer = null
        soundPool.release()
    }
}
