package com.etrisad.zenith.service

import android.app.Application
import android.content.Context
import android.media.AudioManager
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
        assertEquals(MediaCurtain::class.java.name, shadowOf(context as Application).nextStartedActivity.component?.className)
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
