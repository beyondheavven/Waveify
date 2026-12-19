package com.beyondheavven.waveify.data.spotify.models

import com.google.gson.annotations.SerializedName

data class SpotifySearchTracksResponse(
    @SerializedName("tracks")
    val tracks: SpotifyTracksPage? = null
)

data class SpotifyTracksPage(
    @SerializedName("items")
    val items: List<SpotifyTrackDto?> = emptyList(),

    @SerializedName("next")
    val next: String? = null,

    @SerializedName("total")
    val total: Int = 0
)
