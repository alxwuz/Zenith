package com.etrisad.zenith.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Silences everything behind a block screen: what plays is told to pause, a [MediaCurtain] sends the app to the background,
 * and the sound goes off. Nothing is spared because another app also seems to play: apps often say so long after they stopped.
 * Music from a real music app goes on afterwards.
 */
object MediaPauser {
    private const val PREFS = "media_pauser"
    private const val KEY_MUTED = "muted"
    private const val SOUND_BACK_AFTER_MS = 400L

    /** Long enough for the home screen to arrive, so the blocked app doesn't flash up. */
    private const val CURTAIN_AFTER_MS = 700L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val onFocusChange = AudioManager.OnAudioFocusChangeListener { }

    private var owner: Any? = null
    private var pausing: Job? = null
    private var ending: Job? = null
    private var request: AudioFocusRequest? = null
    private val interrupted = mutableMapOf<String, MediaController>()

    fun start(context: Context, owner: Any, packageName: String) {
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java) ?: return
        this.owner = owner
        pausing?.cancel()
        ending?.cancel()
        pausing = scope.launch {
            var round = 0
            while (true) {
                try {
                    silence(app, audio, packageName, round)
                } catch (e: Exception) {
                    // Some phones refuse one of these; the next round tries again.
                    OverlayLogBuffer.w("Media", "round $round: ${e.message}")
                }
                // Videos often start a moment after the app opened, so look often at first.
                delay(if (round++ < 8) 400L else 2_000L)
            }
        }
    }

    fun stop(context: Context, owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        pausing?.cancel()
        ending?.cancel()
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java) ?: return
        ending = scope.launch {
            if (MediaCurtain.isUp) {
                // While the curtain is there Zenith may still change the sound, and the app behind it has stopped.
                restoreSound(app)
                delay(CURTAIN_AFTER_MS)
                MediaCurtain.close()
            } else {
                delay(SOUND_BACK_AFTER_MS)
                MediaCurtain.close()
            }
            letGo(audio)
            restoreSound(app)
            resumeMusic()
        }
    }

    /** The user may use the app now: show it at once, with its sound. */
    fun letAppBack(context: Context) {
        scope.launch {
            pausing?.cancel()
            unmute(context.applicationContext)
            MediaCurtain.close()
        }
    }

    /** Also called when Zenith opens, in case the sound could not come back earlier. */
    fun restoreSound(context: Context) {
        if (owner == null) unmute(context)
    }

    private fun silence(context: Context, audio: AudioManager, packageName: String, round: Int) {
        val players = playingSessions(context).orEmpty()
        players.forEach { player ->
            if (player.packageName != packageName && isMusicApp(context, player.packageName)) interrupted[player.packageName] = player
            player.transportControls.pause()
        }
        val isSounding = audio.isMusicActive
        // A video that still loads makes no sound yet, but would go on in a floating window after "Close".
        val isPlaying = isSounding || players.any { it.packageName == packageName }
        // In split screen the curtain would close both apps.
        if (isPlaying && !MediaCurtain.isUp && !ZenithService.isSplitScreen()) MediaCurtain.show(context, packageName)
        if (!audio.isStreamMute(AudioManager.STREAM_MUSIC)) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            // Newer phones can ignore this without a word, so look if it worked.
            if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) setMuted(context, true)
        }
        if (round < 4) {
            OverlayLogBuffer.d("Media", "round $round: sounding=$isSounding muted=${audio.isStreamMute(AudioManager.STREAM_MUSIC)} curtain=${MediaCurtain.isUp} mode=${audio.mode}")
        }
        // Calls have their own sound; taking the focus or pressing pause could end or hold them.
        val isCall = audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
        if (isCall || (round > 0 && !isSounding)) return
        takeOver(audio)
        if (isSounding) {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
        }
    }

    private fun isMusicApp(context: Context, packageName: String) = try {
        context.packageManager.getApplicationInfo(packageName, 0).category == ApplicationInfo.CATEGORY_AUDIO
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Music that Zenith stopped although it was not the blocked app goes on. */
    private fun resumeMusic() {
        interrupted.values.forEach { try { it.transportControls.play() } catch (_: Exception) {} }
        interrupted.clear()
    }

    /** Gives the sound back if Zenith took it. Remembered until it really worked. */
    private fun unmute(context: Context) {
        if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_MUTED, false)) return
        try {
            val audio = context.getSystemService(AudioManager::class.java) ?: return
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            if (!audio.isStreamMute(AudioManager.STREAM_MUSIC)) setMuted(context, false)
        } catch (_: Exception) {
        }
    }

    private fun setMuted(context: Context, isMuted: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_MUTED, isMuted).apply()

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
