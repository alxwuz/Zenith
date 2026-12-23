package com.etrisad.zenith.service

import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Silences and pauses the app behind a block screen. The sound goes off at once; the app is told to pause until it does.
 * It does not start again by itself. Music from another app keeps playing, when Zenith can see whose it is
 * (that needs notification access).
 */
object MediaPauser {
    private const val PREFS = "media_pauser"
    private const val KEY_MUTED = "muted"
    private const val SOUND_BACK_AFTER_MS = 400L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val onFocusChange = AudioManager.OnAudioFocusChangeListener { }

    private var owner: Any? = null
    private var pausing: Job? = null
    private var soundBack: Job? = null
    private var request: AudioFocusRequest? = null

    fun start(context: Context, owner: Any, packageName: String) {
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java) ?: return
        this.owner = owner
        pausing?.cancel()
        soundBack?.cancel()
        pausing = scope.launch {
            var round = 0
            while (true) {
                // Never touch a phone call.
                if (audio.mode == AudioManager.MODE_NORMAL || audio.mode == AudioManager.MODE_RINGTONE) {
                    try {
                        silence(app, audio, packageName, isFirst = round == 0)
                    } catch (_: Exception) {
                        // Some phones refuse one of these; the next round tries again.
                    }
                }
                // Videos often start a moment after the app opened, so look often at first.
                delay(if (round++ < 8) 400L else 2_000L)
            }
        }
    }

    fun stop(context: Context, owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        val app = context.applicationContext
        pausing?.cancel()
        val audio = app.getSystemService(AudioManager::class.java) ?: return
        soundBack?.cancel()
        soundBack = scope.launch {
            delay(SOUND_BACK_AFTER_MS)
            letGo(audio)
            restoreSound(app)
        }
    }

    /** Also called when Zenith starts, in case it was killed while the sound was off. */
    fun restoreSound(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_MUTED, false) || owner != null) return
        try {
            context.getSystemService(AudioManager::class.java)?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            prefs.edit().putBoolean(KEY_MUTED, false).apply()
        } catch (_: Exception) {
        }
    }

    private fun silence(context: Context, audio: AudioManager, packageName: String, isFirst: Boolean) {
        val playing = playingSessions(context)
        playing?.filter { it.packageName == packageName }?.forEach { it.transportControls.pause() }
        if (playing?.any { it.packageName != packageName } == true) {
            restoreSoundNow(context, audio)
            return
        }
        if (!isFirst && !audio.isMusicActive) return
        if (!audio.isStreamMute(AudioManager.STREAM_MUSIC)) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_MUTED, true).apply()
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        }
        takeOver(audio)
        if (audio.isMusicActive) {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
        }
    }

    private fun restoreSoundNow(context: Context, audio: AudioManager) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_MUTED, false)) return
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        prefs.edit().putBoolean(KEY_MUTED, false).apply()
    }

    /** What plays now, or null when Zenith may not look. */
    private fun playingSessions(context: Context) = try {
        context.getSystemService(MediaSessionManager::class.java)
            ?.getActiveSessions(ComponentName(context, ZenithNotificationListener::class.java))
            ?.filter { it.playbackState?.state == PlaybackState.STATE_PLAYING || it.playbackState?.state == PlaybackState.STATE_BUFFERING }
    } catch (_: SecurityException) {
        null
    }

    /** Taking the sound for good makes apps pause, where a short loan would only make them quieter or start again after it. */
    private fun takeOver(audio: AudioManager) {
        letGo(audio)
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes).setOnAudioFocusChangeListener(onFocusChange).build()
            .also { audio.requestAudioFocus(it) }
    }

    private fun letGo(audio: AudioManager) {
        request?.let { audio.abandonAudioFocusRequest(it) }
        request = null
    }
}
