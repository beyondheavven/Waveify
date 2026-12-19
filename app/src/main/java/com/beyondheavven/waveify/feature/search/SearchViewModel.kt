package com.beyondheavven.waveify.feature.search

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.beyondheavven.waveify.core.model.TrackUiModel
import com.beyondheavven.waveify.core.network.oauth.AuthErrorParser
import com.beyondheavven.waveify.core.search.RecentSearches
import com.beyondheavven.waveify.core.search.SearchRanking
import com.beyondheavven.waveify.core.search.SearchSections
import com.beyondheavven.waveify.core.search.SearchSource
import com.beyondheavven.waveify.data.repository.SearchRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Catalog search as you type: waits 350 ms after the last keystroke, cancels the previous
 * request, and queries Spotify and SoundCloud in parallel.
 */
@OptIn(FlowPreview::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SearchRepository()
    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var query by mutableStateOf("")
        private set
    var source by mutableStateOf(SearchSource.ALL)
        private set

    var spotifyResults by mutableStateOf<List<TrackUiModel>>(emptyList())
        private set
    var soundCloudResults by mutableStateOf<List<TrackUiModel>>(emptyList())
        private set
    var spotifyError by mutableStateOf<String?>(null)
        private set
    var soundCloudError by mutableStateOf<String?>(null)
        private set

    var isSearching by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set

    /** The query the current results belong to; differs from [query] while typing. */
    var resultsQuery by mutableStateOf("")
        private set

    var recentSearches by mutableStateOf(loadRecent())
        private set

    val canSearchSpotify: Boolean get() = repository.canSearchSpotify

    private var spotifyNext: Int? = null
    private var soundCloudNext: Int? = null
    private val queryFlow = MutableStateFlow("")
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            queryFlow
                .debounce(DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect { runSearch(it) }
        }
    }

    fun onQueryChange(newQuery: String) {
        query = newQuery
        queryFlow.value = newQuery.trim()
        if (newQuery.isBlank()) clearResults()
    }

    /** Keyboard "search" or a tap on a recent query: search right away and remember it. */
    fun submit(text: String = query) {
        if (text != query) query = text
        queryFlow.value = text.trim()
        runSearch(text.trim())
        rememberQuery(text)
    }

    fun onSourceSelected(newSource: SearchSource) {
        source = newSource
    }

    /** Called when the user plays a result, so useful queries end up in the history. */
    fun onResultPlayed() = rememberQuery(resultsQuery)

    fun removeRecent(item: String) {
        recentSearches = recentSearches - item
        saveRecent()
    }

    fun clearRecent() {
        recentSearches = emptyList()
        saveRecent()
    }

    fun sections(library: List<TrackUiModel>): SearchSections =
        SearchRanking.merge(library, spotifyResults, soundCloudResults, source, resultsQuery)

    val canLoadMore: Boolean
        get() = when (source) {
            SearchSource.ALL -> spotifyNext != null || soundCloudNext != null
            SearchSource.SPOTIFY -> spotifyNext != null
            SearchSource.SOUNDCLOUD -> soundCloudNext != null
        }

    fun loadMore() {
        if (isLoadingMore || isSearching || !canLoadMore || resultsQuery.isBlank()) return
        val q = resultsQuery
        val wantSpotify = source != SearchSource.SOUNDCLOUD
        val wantSoundCloud = source != SearchSource.SPOTIFY
        viewModelScope.launch {
            isLoadingMore = true
            coroutineScope {
                val sp = spotifyNext?.takeIf { wantSpotify }?.let { async { repository.searchSpotify(q, it) } }
                val sc = soundCloudNext?.takeIf { wantSoundCloud }?.let { async { repository.searchSoundCloud(q, it) } }
                sp?.await()?.onSuccess { page ->
                    if (q == resultsQuery) {
                        spotifyResults = (spotifyResults + page.tracks).distinctBy { it.id }
                        spotifyNext = page.nextOffset
                    }
                }
                sc?.await()?.onSuccess { page ->
                    if (q == resultsQuery) {
                        soundCloudResults = (soundCloudResults + page.tracks).distinctBy { it.id }
                        soundCloudNext = page.nextOffset
                    }
                }
            }
            isLoadingMore = false
        }
    }

    private fun runSearch(q: String) {
        searchJob?.cancel()
        if (q.isBlank()) {
            clearResults()
            return
        }
        searchJob = viewModelScope.launch {
            isSearching = true
            coroutineScope {
                val sp = if (repository.canSearchSpotify) async { repository.searchSpotify(q) } else null
                val sc = if (repository.canSearchSoundCloud) async { repository.searchSoundCloud(q) } else null
                val spResult = sp?.await()
                val scResult = sc?.await()
                // A newer keystroke cancelled this search: keep its results off the screen.
                ensureActive()

                resultsQuery = q
                spotifyResults = spResult?.getOrNull()?.tracks.orEmpty()
                spotifyNext = spResult?.getOrNull()?.nextOffset
                spotifyError = spResult?.exceptionOrNull()?.let { AuthErrorParser.message(it) }
                soundCloudResults = scResult?.getOrNull()?.tracks.orEmpty()
                soundCloudNext = scResult?.getOrNull()?.nextOffset
                soundCloudError = scResult?.exceptionOrNull()?.let { AuthErrorParser.message(it) }
            }
            isSearching = false
        }
    }

    private fun clearResults() {
        searchJob?.cancel()
        isSearching = false
        resultsQuery = ""
        spotifyResults = emptyList()
        soundCloudResults = emptyList()
        spotifyNext = null
        soundCloudNext = null
        spotifyError = null
        soundCloudError = null
    }

    private fun rememberQuery(text: String) {
        val updated = RecentSearches.add(recentSearches, text)
        if (updated != recentSearches) {
            recentSearches = updated
            saveRecent()
        }
    }

    private fun loadRecent(): List<String> =
        prefs.getString(KEY_RECENT, null).orEmpty().split('\n').filter { it.isNotBlank() }

    private fun saveRecent() {
        prefs.edit().putString(KEY_RECENT, recentSearches.joinToString("\n")).apply()
    }

    private companion object {
        const val PREFS = "search"
        const val KEY_RECENT = "recent"
        const val DEBOUNCE_MS = 350L
    }
}
