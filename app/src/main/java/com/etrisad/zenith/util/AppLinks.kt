package com.etrisad.zenith.util

import android.content.ClipboardManager
import android.content.ClipData
import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey

/** The app's name, or the site's name; [fallback] when the app is not installed. */
fun Context.appLabel(packageName: String, fallback: String = packageName): String =
    if (WebsiteRepository.isWebsitePackageName(packageName)) {
        WebsiteRepository.getDisplayName(WebsiteRepository.extractDomainFromPackageName(packageName))
    } else try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (_: Exception) {
        fallback
    }

/** Opens [url] in the browser; a phone without one gets a message instead of a crash. */
fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(this, AppStringsHolder.current.t(StringKey.Text.noBrowserFound), Toast.LENGTH_LONG).show()
    }
}

fun Context.copyText(text: String) =
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Zenith", text))
