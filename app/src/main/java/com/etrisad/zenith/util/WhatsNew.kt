package com.etrisad.zenith.util

import android.content.Context
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.data.remote.model.GitHubRelease

/** This version's release notes, bundled from release-notes/<version>.md as an app asset. */
object WhatsNew {
    fun load(context: Context): GitHubRelease? {
        val version = BuildConfig.VERSION_NAME
        val markdown = try {
            context.assets.open("$version.md").bufferedReader().use { it.readText() }
        } catch (_: java.io.IOException) {
            return null
        }
        return GitHubRelease(
            tagName = "v$version",
            name = "Zenith $version",
            body = stripInstallNotes(markdown),
            htmlUrl = "${ForkLinks.REPO}/releases/tag/v$version",
            assets = emptyList()
        )
    }

    /** Drops GitHub admonition blocks ("> [!IMPORTANT]" install instructions); they don't matter after updating. */
    internal fun stripInstallNotes(markdown: String): String =
        markdown.lineSequence().filterNot { it.startsWith(">") }.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
}
