package com.etrisad.zenith.service

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The app behind a block screen goes silent and pauses for good, and the sound comes back after it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MediaPauserTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val owner = Any()

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    @After
    fun tearDown() {
        MediaPauser.stop(context, owner)
        pass(1_000)
    }

    @Test
    fun soundGoesOffAtOnceAndComesBack() {
        MediaPauser.start(context, owner, "com.video")
        pass(1)
        assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        // A short loan (transient) would let the video go on by itself afterwards.
        assertEquals(AudioManager.AUDIOFOCUS_GAIN, shadowOf(audio).lastAudioFocusRequest.audioFocusRequest.focusGain)

        MediaPauser.stop(context, owner)
        pass(1_000)
        assertFalse(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        assertTrue(shadowOf(audio).lastAbandonedAudioFocusRequest != null)
    }

    @Test
    fun aVideoThatStartsLaterIsToldToPauseToo() {
        MediaPauser.start(context, owner, "com.video")
        pass(1)
        shadowOf(audio).setIsMusicActive(true)
        pass(500)
        assertTrue(shadowOf(audio).dispatchedMediaKeyEvents.any { it.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PAUSE })
    }

    @Test
    fun aPlayingAppIsSentBehindTheCurtain() {
        shadowOf(audio).setIsMusicActive(true)
        MediaPauser.start(context, owner, "com.video")
        pass(1)
        val curtain = shadowOf(context as Application).nextStartedActivity
        assertEquals(MediaCurtain::class.java.name, curtain.component?.className)
        assertTrue("or YouTube goes on in a floating window", curtain.flags and android.content.Intent.FLAG_ACTIVITY_NO_USER_ACTION != 0)
        assertEquals("com.video", MediaCurtain.coveredPackage)
    }

    @Test
    fun aSilentAppNeedsNoCurtain() {
        MediaPauser.start(context, owner, "com.reader")
        pass(5_000)
        org.junit.Assert.assertNull(shadowOf(context as Application).nextStartedActivity)
    }

    @Test
    fun allowingMinutesGivesTheSoundBackAtOnce() {
        MediaPauser.start(context, owner, "com.video")
        pass(1)
        MediaPauser.letAppBack(context)
        pass(1)
        assertFalse(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        pass(5_000)
        assertFalse("stays on", audio.isStreamMute(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun theCurtainNeverStaysBehind() {
        MediaCurtain.show(context, "com.video")
        val page = org.robolectric.Robolectric.buildActivity(MediaCurtain::class.java).setup()
        assertTrue(MediaCurtain.isUp)
        page.pause().stop()
        assertTrue(page.get().isFinishing)

        MediaCurtain.close()
        assertTrue("closed before it opened", org.robolectric.Robolectric.buildActivity(MediaCurtain::class.java).create().get().isFinishing)
    }

    private fun player(name: String, category: Int): MediaController {
        shadowOf(context.packageManager).installPackage(PackageInfo().apply {
            packageName = name
            applicationInfo = ApplicationInfo().apply { packageName = name; this.category = category }
        })
        val player = MediaSession(context, name).controller
        shadowOf(player).setPackageName(name)
        shadowOf(player).setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0L, 1f).build())
        shadowOf(context.getSystemService(MediaSessionManager::class.java)).addController(player)
        return player
    }

    /** Another app that only says it plays once kept all the sound on. */
    @Test
    fun anotherPlayingAppDoesNotKeepTheSoundOn() {
        player("com.browser", ApplicationInfo.CATEGORY_UNDEFINED)
        player("com.music", ApplicationInfo.CATEGORY_AUDIO)
        shadowOf(audio).setIsMusicActive(true)
        MediaPauser.start(context, owner, "com.video")
        pass(3_000)
        assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        MediaPauser.stop(context, owner)
        pass(1_500)
        assertFalse(audio.isStreamMute(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun aVoiceChatDoesNotKeepTheVideoOn() {
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        shadowOf(audio).setIsMusicActive(true)
        MediaPauser.start(context, owner, "com.video")
        pass(500)
        assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        org.junit.Assert.assertNull("the call keeps its sound", shadowOf(audio).lastAudioFocusRequest)
        audio.mode = AudioManager.MODE_NORMAL
    }

    @Test
    fun soundTheUserTurnedOffStaysOff() {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        MediaPauser.start(context, owner, "com.video")
        pass(1)
        MediaPauser.stop(context, owner)
        pass(1_000)
        assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
    }

    @Test
    fun anotherBlockScreenCannotTurnTheSoundOnEarly() {
        MediaPauser.start(context, owner, "com.video")
        pass(1)
        MediaPauser.stop(context, Any())
        pass(1_000)
        assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
    }
}
