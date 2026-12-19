package com.beyondheavven.waveify.core.search

import com.beyondheavven.waveify.core.model.TrackSource
import com.beyondheavven.waveify.core.model.TrackUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankingTest {

    private fun track(id: String, title: String, artist: String, source: TrackSource = TrackSource.SPOTIFY) =
        TrackUiModel(id = id, title = title, artist = artist, coverUrl = null, durationFormatted = "", source = source)

    @Test
    fun `words can match across artist and title in any order`() {
        val t = track("1", "Blinding Lights", "The Weeknd")
        assertTrue(SearchRanking.score(t, "weeknd blinding") > 0)
        assertTrue(SearchRanking.score(t, "BLINDING-lights") > 0)
        assertEquals(0, SearchRanking.score(t, "weeknd starboy"))
    }

    @Test
    fun `exact title ranks above partial artist match`() {
        val exact = track("1", "Numb", "Linkin Park")
        val partial = track("2", "Numbers", "Numb Artist")
        val ranked = SearchRanking.matchLibrary(listOf(partial, exact), "numb")
        assertEquals(listOf("1", "2"), ranked.map { it.id })
    }

    @Test
    fun `merge interleaves catalogs and skips tracks shown in library`() {
        val lib = track("s1", "Song", "A")
        val sections = SearchRanking.merge(
            library = listOf(lib),
            spotify = listOf(track("s1", "Song", "A"), track("s2", "Song 2", "A")),
            soundCloud = listOf(track("sc_1", "Song live", "A", TrackSource.SOUNDCLOUD)),
            source = SearchSource.ALL,
            query = "song"
        )
        assertEquals(listOf("s1"), sections.library.map { it.id })
        assertEquals(listOf("s2", "sc_1"), sections.catalog.map { it.id })
    }

    @Test
    fun `source filter applies to library and catalog`() {
        val sections = SearchRanking.merge(
            library = listOf(track("s1", "Song", "A"), track("sc_9", "Song", "B", TrackSource.SOUNDCLOUD)),
            spotify = listOf(track("s2", "Song 2", "A")),
            soundCloud = listOf(track("sc_1", "Song live", "A", TrackSource.SOUNDCLOUD)),
            source = SearchSource.SOUNDCLOUD,
            query = "song"
        )
        assertEquals(listOf("sc_9"), sections.library.map { it.id })
        assertEquals(listOf("sc_1"), sections.catalog.map { it.id })
    }

    @Test
    fun `recent searches dedupe case-insensitively and cap size`() {
        var recent = emptyList<String>()
        recent = RecentSearches.add(recent, "Daft Punk")
        recent = RecentSearches.add(recent, "x")
        recent = RecentSearches.add(recent, "  daft punk ")
        assertEquals(listOf("daft punk"), recent)
        repeat(12) { recent = RecentSearches.add(recent, "q$it") }
        assertEquals(RecentSearches.MAX, recent.size)
        assertEquals("q11", recent.first())
    }
}
