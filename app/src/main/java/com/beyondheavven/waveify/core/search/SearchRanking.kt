package com.beyondheavven.waveify.core.search

import com.beyondheavven.waveify.core.model.TrackSource
import com.beyondheavven.waveify.core.model.TrackUiModel

/** Which sources the search screen shows. */
enum class SearchSource { ALL, SPOTIFY, SOUNDCLOUD }

/** What the search screen shows: matches from the user's own library, then the catalogs. */
data class SearchSections(
    val library: List<TrackUiModel>,
    val catalog: List<TrackUiModel>
) {
    val isEmpty: Boolean get() = library.isEmpty() && catalog.isEmpty()
}

/**
 * Pure ranking and merging for search, with no Android dependencies, so it can move to a
 * shared Kotlin Multiplatform module unchanged.
 */
object SearchRanking {

    private val nonWord = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        text.lowercase().replace(nonWord, " ").trim()

    fun tokens(text: String): List<String> =
        normalize(text).split(' ').filter { it.isNotEmpty() }

    /**
     * How well [track] matches [query]; 0 means it does not match. Every word of the query must
     * appear in the title or artist, so "weeknd blinding" finds "Blinding Lights" by The Weeknd.
     */
    fun score(track: TrackUiModel, query: String): Int {
        val q = normalize(query)
        if (q.isEmpty()) return 0
        val title = normalize(track.title)
        val artist = normalize(track.artist)
        val words = q.split(' ')
        val haystack = "$title $artist"
        if (words.any { !haystack.contains(it) }) return 0

        return when {
            title == q -> 100
            title.startsWith(q) -> 85
            artist == q -> 80
            title.contains(q) -> 70
            artist.startsWith(q) -> 60
            "$artist $title".contains(q) || "$title $artist".contains(q) -> 55
            else -> 40
        }
    }

    /** Library tracks matching [query], best first. */
    fun matchLibrary(library: List<TrackUiModel>, query: String, limit: Int = 5): List<TrackUiModel> =
        library.asSequence()
            .map { it to score(it, query) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.id }
            .take(limit)
            .toList()

    /**
     * Builds the result sections. Catalog results keep each service's own relevance order and are
     * interleaved one by one; tracks already shown under the library are not repeated.
     */
    fun merge(
        library: List<TrackUiModel>,
        spotify: List<TrackUiModel>,
        soundCloud: List<TrackUiModel>,
        source: SearchSource,
        query: String
    ): SearchSections {
        val librarySource = library.filter { it.matches(source) }
        val libraryMatches = matchLibrary(librarySource, query)
        val shown = libraryMatches.mapTo(HashSet()) { it.id }

        val freshSpotify = spotify.filter { it.id !in shown }
        val freshSoundCloud = soundCloud.filter { it.id !in shown }
        val catalog = when (source) {
            SearchSource.ALL -> interleave(freshSpotify, freshSoundCloud)
            SearchSource.SPOTIFY -> freshSpotify
            SearchSource.SOUNDCLOUD -> freshSoundCloud
        }.distinctBy { it.id }

        return SearchSections(libraryMatches, catalog)
    }

    fun <T> interleave(a: List<T>, b: List<T>): List<T> {
        val result = ArrayList<T>(a.size + b.size)
        for (i in 0 until maxOf(a.size, b.size)) {
            if (i < a.size) result.add(a[i])
            if (i < b.size) result.add(b[i])
        }
        return result
    }

    private fun TrackUiModel.matches(source: SearchSource): Boolean = when (source) {
        SearchSource.ALL -> true
        SearchSource.SPOTIFY -> this.source == TrackSource.SPOTIFY
        SearchSource.SOUNDCLOUD -> this.source == TrackSource.SOUNDCLOUD
    }
}

/** Recent queries, newest first, without case-insensitive duplicates. */
object RecentSearches {
    const val MAX = 8

    fun add(recent: List<String>, query: String, max: Int = MAX): List<String> {
        val q = query.trim()
        if (q.length < 2) return recent
        return (listOf(q) + recent.filterNot { it.equals(q, ignoreCase = true) }).take(max)
    }
}
