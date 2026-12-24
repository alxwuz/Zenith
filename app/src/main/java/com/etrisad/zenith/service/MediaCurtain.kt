package com.etrisad.zenith.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.ui.graphics.toArgb
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.ui.components.overlay.minuteOfDay
import com.etrisad.zenith.ui.components.overlay.tideLight
import java.lang.ref.WeakReference

/**
 * A page in the colour of the sky between a block screen and the app behind it. The block screen only floats over the app, which goes on playing;
 * this page really sends the app to the background, so videos and games stop. It also makes Zenith a visible app,
 * and since Android 17 only those may change the sound.
 */
class MediaCurtain : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        if (!isWanted) {
            finish()
            return
        }
        setContentView(View(this).apply { setBackgroundColor(tideLight(minuteOfDay()).top.toArgb()) })
        // Back would bring up the blocked app; the block screen goes away with it.
        onBackPressedDispatcher.addCallback(this) {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Something else is in front now: never come back by itself. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    companion object {
        private var current: WeakReference<MediaCurtain>? = null
        private var isWanted = false

        /** The app the curtain hides. It still counts as the app in front, so the blocking rules see no change. */
        @Volatile
        var coveredPackage: String? = null
            internal set

        val isUp: Boolean get() = current?.get()?.let { !it.isFinishing && !it.isDestroyed } == true

        fun show(context: Context, packageName: String) {
            coveredPackage = packageName
            isWanted = true
            if (isUp) return
            try {
                // The accessibility service may always open a page; other ways can be refused in the background.
                // "No user action": or YouTube thinks the user leaves and goes on in a small floating window.
                (ZenithService.running ?: context).startActivity(
                    Intent(context, MediaCurtain::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                )
                OverlayLogBuffer.d("Media", "curtain over $packageName")
            } catch (e: Exception) {
                OverlayLogBuffer.w("Media", "curtain refused: ${e.message}")
            }
        }

        fun close() {
            isWanted = false
            current?.get()?.finish()
            current = null
        }
    }
}
