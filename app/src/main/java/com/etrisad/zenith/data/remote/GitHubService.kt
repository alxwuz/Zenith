package com.etrisad.zenith.data.remote

import com.etrisad.zenith.data.remote.model.GitHubRelease
import retrofit2.Response
import retrofit2.http.GET

interface GitHubService {
    @GET("repos/alxwuz/Zenith/releases/latest")
    suspend fun getLatestRelease(): Response<GitHubRelease>

    @GET("repos/alxwuz/Zenith/releases")
    suspend fun getAllReleases(): Response<List<GitHubRelease>>
}
