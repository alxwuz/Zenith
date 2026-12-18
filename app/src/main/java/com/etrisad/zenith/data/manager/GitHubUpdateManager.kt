package com.etrisad.zenith.data.manager

import android.content.Context
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.data.remote.GitHubService
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class GitHubUpdateManager(private val context: Context) {

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(OkHttpClient.Builder().dns(PermissionSafeDns()).build())
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val service = retrofit.create(GitHubService::class.java)

    private val listAdapter = moshi.adapter<List<GitHubRelease>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, GitHubRelease::class.java)
    )

    suspend fun fetchLatestRelease(): GitHubRelease? {
        return try {
            val response = service.getLatestRelease()
            if (response.isSuccessful) response.body() else null
        } catch (e: Exception) {
            null
        }
    }

    suspend fun fetchAllReleases(): List<GitHubRelease>? {
        val cacheFile = java.io.File(context.cacheDir, "changelog_cache.json")

        try {
            val response = service.getAllReleases()
            if (response.isSuccessful) {
                val body = response.body()
                if (!body.isNullOrEmpty()) {
                    try {
                        cacheFile.writeText(listAdapter.toJson(body))
                    } catch (e: Exception) {
                    }
                    return body
                }
            }
        } catch (e: Exception) {
        }

        return getCachedReleasesFallback(cacheFile)
    }

    private fun getCachedReleasesFallback(cacheFile: java.io.File): List<GitHubRelease>? {
        return if (cacheFile.exists()) {
            try {
                listAdapter.fromJson(cacheFile.readText())
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
    }

    suspend fun checkForUpdates(): UpdateResult {
        return try {
            val response = service.getLatestRelease()
            if (response.isSuccessful) {
                val release = response.body()
                if (release != null) {
                    val currentVersion = BuildConfig.VERSION_NAME
                    val latestVersion = release.tagName.removePrefix("v")
                    
                    if (isNewerVersion(latestVersion, currentVersion)) {
                        UpdateResult.NewUpdate(release)
                    } else {
                        UpdateResult.NoUpdate
                    }
                } else {
                    UpdateResult.Error("Empty response body")
                }
            } else {
                UpdateResult.Error("API Error: ${response.code()}")
            }
        } catch (e: Exception) {
            UpdateResult.Error(e.message ?: "Network error")
        }
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = latest.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
        
        val maxLength = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLength) {
            val latestPart = latestParts.getOrElse(i) { 0 }
            val currentPart = currentParts.getOrElse(i) { 0 }
            if (latestPart > currentPart) return true
            if (latestPart < currentPart) return false
        }
        return false
    }

    sealed class UpdateResult {
        data class NewUpdate(val release: GitHubRelease) : UpdateResult()
        data object NoUpdate : UpdateResult()
        data class Error(val message: String) : UpdateResult()
    }
}

/**
 * Without network permission (the store build, or a phone that blocks the app's network) the system
 * lookup throws SecurityException. OkHttp's async calls rethrow anything that isn't an IOException on
 * their own thread, crashing the app past every try/catch, so report it as a failed lookup instead.
 */
internal class PermissionSafeDns(private val delegate: okhttp3.Dns = okhttp3.Dns.SYSTEM) : okhttp3.Dns {
    override fun lookup(hostname: String): List<java.net.InetAddress> = try {
        delegate.lookup(hostname)
    } catch (e: SecurityException) {
        throw java.net.UnknownHostException("No network permission for $hostname").apply { initCause(e) }
    }
}
