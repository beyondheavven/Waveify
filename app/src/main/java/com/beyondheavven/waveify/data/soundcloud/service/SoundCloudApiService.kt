package com.beyondheavven.waveify.data.soundcloud.service

import com.beyondheavven.waveify.data.soundcloud.models.SoundCloudChartsResponse
import com.beyondheavven.waveify.data.soundcloud.models.SoundCloudLikesResponse
import com.beyondheavven.waveify.data.soundcloud.models.SoundCloudSearchTracksResponse
import com.beyondheavven.waveify.data.soundcloud.models.SoundCloudStreamResponse
import com.beyondheavven.waveify.data.soundcloud.models.SoundCloudUserModel
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface SoundCloudApiService {

    @GET("/resolve")
    suspend fun resolveUser(
        @Query("url")
        profileUrl: String
    ): SoundCloudUserModel

    @GET("users/{userId}/likes")
    suspend fun getUserLikes(
        @Path("userId")
        userId: Long,

        @Query("limit")
        limit: Int = 50
    ): SoundCloudLikesResponse


    @GET
    suspend fun getNextLikesPage(
        @Url
        nextUrl: String
    ): SoundCloudLikesResponse

    @GET
    suspend fun getStreamUrl(
        @Url
        url: String
    ): SoundCloudStreamResponse

    @GET("charts")
    suspend fun getTrendingCharts(

        @Query("kind")
        kind: String = "trending",

        @Query("genre")
        genre: String = "soundcloud:genres:all-music",

        @Query("limit")
        limit: Int = 20
    ): SoundCloudChartsResponse

    @GET("search/tracks")
    suspend fun searchTracks(

        @Query("q")
        query: String,

        @Query("limit")
        limit: Int = 20,

        @Query("offset")
        offset: Int = 0
    ): SoundCloudSearchTracksResponse

    @GET("search/tracks")
    suspend fun searchPlaylists(

        @Query(value = "q")
        query: String,

        @Query("showTracks")
        showTracks: Boolean,

        @Query("limit")
        limit: Int = 20
    )

    @GET("search/users")
    suspend fun searchUsers(

        @Query("q")
        query: String,

        @Query("limit")
        limit: Int = 20
    )

    @GET("/me")
    suspend fun me()

    @GET("/me/feed")
    suspend fun getFeed(

        @Query("access")
        access: String = "preview",

        @Query("limit")
        limit: Int
    )

    @POST("/sign-out")
    suspend fun signOut()


}