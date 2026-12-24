package com.etrisad.zenith.data.remote.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubRelease(
    @Json(name = "tag_name") val tagName: String,
    val name: String,
    val body: String,
    @Json(name = "html_url") val htmlUrl: String,
    @Json(name = "published_at") val publishedAt: String? = null,
    val assets: List<GitHubAsset>
) {
    /** Zenith began again at 1.0.0. Releases from before (up to 1.9.9) are neither updates nor update notes. */
    val isSinceRestart: Boolean get() = publishedAt.orEmpty() >= "2026-12-23"
}

@JsonClass(generateAdapter = true)
data class GitHubAsset(
    val name: String,
    @Json(name = "browser_download_url") val downloadUrl: String,
    val size: Long
)
