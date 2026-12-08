package ru.skvozveka

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.MainThread
import org.json.JSONObject

/**
 * Activity-owned game audio. Call its API on the main thread, including release().
 * Native samples are decoded once, asynchronously; play() only selects and plays
 * an existing sample. Music is original, pre-rendered PCM with circular tails.
 */
@MainThread
class GameAudio(context: Context) {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val manager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(8)
        .setAudioAttributes(attributes).build()
    private val samples = IntArray(10)
    private val loaded = BooleanArray(10)
    private val streams = IntArray(8)
    private val lastPlayed = LongArray(10) { -10_000L }
    private var streamSlot = 0
    private var variation = 0
    private var era = 0
    private var soundVolume = 0
    private var musicVolume = 0
    private var soundGain = 0f
    private var musicGain = 0f
    private var active = false
    private var released = false
    private var focused = false
    private var focusRequested = false
    private var focusSuspended = false
    private var ducked = false
    private var music: MediaPlayer? = null
    private var prepared = false
    private var musicResource = 0

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (!released) {
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focused = true
                    focusSuspended = false
                    ducked = false
                    for (stream in streams) if (stream != 0) pool.setVolume(stream, effectGain(), effectGain())
                    if (active && hasAudio()) updatePlayback() else abandonFocus()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    ducked = true
                    updateMusicVolume()
                    // Ongoing effects are extremely short. New effects use ducked gain.
                    for (stream in streams) if (stream != 0) pool.setVolume(stream, effectGain(), effectGain())
                }
                AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    focused = false
                    focusSuspended = true
                    ducked = false
                    if (change == AudioManager.AUDIOFOCUS_LOSS) focusRequested = false
                    pausePlayback()
                }
            }
        }
    }
    private val focusRequest = if (Build.VERSION.SDK_INT >= 26) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(focusListener, handler)
            .build()
    } else null

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (!released) {
                val index = samples.indexOf(sampleId)
                if (index >= 0) loaded[index] = status == 0
            }
        }
        val resources = intArrayOf(R.raw.sfx_wood, R.raw.sfx_stone, R.raw.sfx_metal,
            R.raw.sfx_shot, R.raw.sfx_energy, R.raw.sfx_kill, R.raw.sfx_purchase,
            R.raw.sfx_boss, R.raw.sfx_unlock, R.raw.sfx_tick)
        for (index in resources.indices) {
            samples[index] = pool.load(app, resources[index], 1)
        }
    }

    /** Independent effect/music sliders, each 0..100 with a perceptual curve. */
    fun setSettings(soundVolume: Int, musicVolume: Int) {
        if (released) return
        val nextSound = soundVolume.coerceIn(0, 100)
        val nextMusic = musicVolume.coerceIn(0, 100)
        if (this.soundVolume == nextSound && this.musicVolume == nextMusic) return
        this.soundVolume = nextSound
        this.musicVolume = nextMusic
        val soundLevel = nextSound / 100f
        val musicLevel = nextMusic / 100f
        soundGain = soundLevel * soundLevel
        musicGain = musicLevel * musicLevel
        if (soundGain == 0f) pauseEffects()
        else for (stream in streams) if (stream != 0) pool.setVolume(stream, effectGain(), effectGain())
        // Mute immediately, even while preparation or a delayed focus request is pending.
        updateMusicVolume()
        if (musicGain == 0f && prepared) music?.pause()
        if (!hasAudio()) {
            pausePlayback()
            abandonFocus()
        } else {
            updatePlayback()
        }
    }

    /** Era is zero-based (stone=0, copper=1, ... space=9). */
    fun setEra(era: Int) {
        if (released) return
        val nextEra = era.coerceIn(0, 9)
        if (this.era == nextEra) return
        this.era = nextEra
        if (musicResource != 0 && musicResource != selectedMusic()) disposeMusic()
        updatePlayback()
    }

    fun resume() {
        if (released) return
        active = true
        focusSuspended = false
        updatePlayback()
    }

    fun pause() {
        if (released) return
        active = false
        pausePlayback()
        abandonFocus()
    }

    /**
     * Events: hit, kill, purchase, boss, unlock, tick. Unknown events are silent.
     * Materials: wood, stone, metal, shot, energy; crush defaults to the era.
     * No MediaPlayer construction, file reads, random objects or collections here.
     */
    fun play(event: String, weaponClass: String = "crush") {
        if (released || !active || !focused || focusSuspended || soundGain == 0f) return
        val index = when (event) {
            "hit" -> when (weaponClass) {
                "wood", "bow" -> 0
                "stone" -> 1
                "metal" -> 2
                "shot", "firearm" -> 3
                "energy", "laser" -> 4
                else -> when (era) { 0 -> 1; in 1..5 -> 2; in 6..8 -> 3; else -> 4 }
            }
            "kill" -> 5
            "purchase" -> 6
            "boss" -> 7
            "unlock" -> 8
            "tick" -> 9
            else -> return
        }
        if (!loaded[index]) return
        val now = SystemClock.uptimeMillis()
        val cooldown = when (index) { in 0..4 -> 45L; 5 -> 90L; 6 -> 120L; else -> 650L }
        if (now - lastPlayed[index] < cooldown) return
        lastPlayed[index] = now
        val pitch = if (index <= 4) when (variation++ % 3) { 0 -> 0.97f; 1 -> 1f; else -> 1.03f } else 1f
        val volume = effectGain()
        streams[streamSlot] = pool.play(samples[index], volume, volume,
            if (index <= 4) 1 else 2, 0, pitch)
        streamSlot = (streamSlot + 1) % streams.size
    }

    fun release() {
        if (released) return
        active = false
        pausePlayback()
        abandonFocus()
        released = true
        disposeMusic()
        pool.setOnLoadCompleteListener(null)
        pool.release()
    }

    /** On-demand diagnostics only; no polling or allocations in the hit path. */
    internal fun debugStatus(): String = JSONObject().apply {
        put("active", active)
        put("released", released)
        put("era", era)
        put("prepared", prepared)
        put("isPlaying", if (!released && prepared) runCatching { music?.isPlaying == true }.getOrDefault(false) else false)
        put("soundVolume", soundVolume)
        put("musicVolume", musicVolume)
        put("soundGain", soundGain.toDouble())
        put("musicGain", musicGain.toDouble())
        put("effectiveSoundGain", if (active && focused && !focusSuspended && !released) effectGain().toDouble() else 0.0)
        put("effectiveMusicGain", if (active && focused && !focusSuspended && !released) backgroundGain().toDouble() else 0.0)
        put("focused", focused)
        put("focusRequested", focusRequested)
        put("focusSuspended", focusSuspended)
        put("ducked", ducked)
        put("loadedSounds", loaded.count { it })
        put("musicResource", musicResource)
    }.toString()

    private fun selectedMusic() = if (era >= 7) R.raw.music_electronic else R.raw.music_early
    private fun hasAudio() = soundGain > 0f || musicGain > 0f
    private fun effectGain() = soundGain * 0.72f * if (ducked) 0.2f else 1f
    private fun backgroundGain() = musicGain * 0.32f * if (ducked) 0.2f else 1f

    private fun updatePlayback() {
        if (!active || released || !hasAudio() || focusSuspended) return
        if (!focused) {
            if (focusRequested) return
            focusRequested = true
            @Suppress("DEPRECATION")
            val result = if (Build.VERSION.SDK_INT >= 26) {
                manager.requestAudioFocus(focusRequest!!)
            } else {
                manager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
            focused = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (!focused) {
                // Delayed requests may receive GAIN later. Denied ones can retry on resume.
                focusRequested = result == AudioManager.AUDIOFOCUS_REQUEST_DELAYED
                return
            }
        }
        if (musicGain == 0f) {
            if (prepared) music?.pause()
            return
        }
        if (music == null) prepareMusic()
        updateMusicVolume()
        if (prepared && music?.isPlaying == false) music?.start()
    }

    private fun prepareMusic() {
        val player = MediaPlayer()
        music = player
        musicResource = selectedMusic()
        prepared = false
        try {
            player.setAudioAttributes(attributes)
            app.resources.openRawResourceFd(musicResource).use { descriptor ->
                player.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            }
            player.isLooping = true
            player.setOnPreparedListener { ready ->
                if (!released && music === ready) {
                    prepared = true
                    updateMusicVolume()
                    if (active && focused && !focusSuspended && musicGain > 0f) ready.start()
                }
            }
            player.setOnErrorListener { failed, _, _ ->
                if (music === failed) disposeMusic()
                true // Missing audio must not interrupt the game or display a system dialog.
            }
            player.prepareAsync()
        } catch (_: Exception) {
            disposeMusic()
        }
    }

    private fun updateMusicVolume() {
        val volume = backgroundGain()
        music?.setVolume(volume, volume)
    }

    private fun pausePlayback() {
        if (prepared) music?.pause()
        pauseEffects()
    }

    private fun pauseEffects() {
        // Silence even a stream evicted from our small bookkeeping ring.
        // Old effects are deliberately never auto-resumed after a lifecycle pause.
        pool.autoPause()
        for (index in streams.indices) {
            if (streams[index] != 0) pool.stop(streams[index])
            streams[index] = 0
        }
    }

    private fun disposeMusic() {
        val previous = music
        music = null
        prepared = false
        musicResource = 0
        previous?.setOnPreparedListener(null)
        previous?.setOnErrorListener(null)
        previous?.release()
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        // Also unregister the listener after permanent focus loss: Android keeps
        // its listener mapping even when our request no longer owns focus.
        if (Build.VERSION.SDK_INT >= 26) manager.abandonAudioFocusRequest(focusRequest!!)
        else manager.abandonAudioFocus(focusListener)
        focusRequested = false
        focused = false
        focusSuspended = false
        ducked = false
    }
}
