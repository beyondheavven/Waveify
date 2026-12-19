package com.beyondheavven.waveify.data.repository

import com.beyondheavven.waveify.core.model.TrackUiModel
import com.beyondheavven.waveify.core.model.toTrackUiModel
import com.beyondheavven.waveify.data.soundcloud.client.SoundCloudClient
import com.beyondheavven.waveify.data.spotify.client.SpotifyClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One page of catalog results; [nextOffset] is null when the service has nothing more. */
data class SearchPage(val tracks: List<TrackUiModel>, val nextOffset: Int?)

/** Searches the full Spotify and SoundCloud catalogs, not only the user's library. */
class SearchRepository(
    private val spotifyClient: SpotifyClient = SpotifyClient,
    private val soundCloudClient: SoundCloudClient = SoundCloudClient,
) {

    /** Spotify search needs the user's token. */
    val canSearchSpotify: Boolean
        get() = spotifyClient.isAuthorized

    /** SoundCloud search only needs a client id, so it works without connecting an account. */
    val canSearchSoundCloud: Boolean
        get() = soundCloudClient.clientId.isNotBlank()

    suspend fun searchSpotify(query: String, offset: Int = 0): Result<SearchPage> = withContext(Dispatchers.IO) {
        runCatching {
            val page = spotifyClient.api.searchTracks(query = query, limit = SPOTIFY_PAGE, offset = offset).tracks
            val tracks = page?.items.orEmpty().filterNotNull().map { it.toTrackUiModel() }
            val next = if (page?.next != null && tracks.isNotEmpty()) offset + SPOTIFY_PAGE else null
            SearchPage(tracks, next)
        }
    }

    suspend fun searchSoundCloud(query: String, offset: Int = 0): Result<SearchPage> = withContext(Dispatchers.IO) {
        runCatching {
            val response = soundCloudClient.api.searchTracks(query = query, limit = SOUNDCLOUD_PAGE, offset = offset)
            val tracks = response.collection
                // Go+ tracks only stream a 30-second preview; tracks without media cannot play at all.
                .filter { it.policy != "SNIP" && !it.media?.transcodings.isNullOrEmpty() }
                .map { it.toTrackUiModel() }
            val next = if (response.nextHref != null && response.collection.isNotEmpty()) offset + SOUNDCLOUD_PAGE else null
            SearchPage(tracks, next)
        }
    }

    private companion object {
        /** Spotify's maximum page size for search since February 2026. */
        const val SPOTIFY_PAGE = 10
        const val SOUNDCLOUD_PAGE = 20
    }
}
