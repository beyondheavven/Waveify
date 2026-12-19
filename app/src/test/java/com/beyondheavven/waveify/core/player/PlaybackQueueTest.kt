package com.beyondheavven.waveify.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlaybackQueueTest {

    private val tracks = listOf("a", "b", "c", "d", "e")

    @Test
    fun playsInOrderAndStopsAtTheEnd() {
        var q = PlaybackQueue<String>().start(tracks, 3)
        assertEquals("d", q.current)
        q = q.next()!!
        assertEquals("e", q.current)
        assertNull(q.next())
        assertEquals(listOf("e"), q.previous()!!.upNext)
    }

    @Test
    fun repeatAllWrapsAround() {
        val q = PlaybackQueue<String>(repeat = RepeatMode.ALL).start(tracks, 4)
        assertEquals("a", q.next()!!.current)
        assertEquals("e", PlaybackQueue<String>(repeat = RepeatMode.ALL).start(tracks, 0).previous()!!.current)
    }

    @Test
    fun repeatOneReplaysOnlyWhenTheTrackEndsByItself() {
        val q = PlaybackQueue<String>(repeat = RepeatMode.ONE).start(tracks, 1)
        assertEquals("b", q.next(auto = true)!!.current)
        assertEquals("c", q.next(auto = false)!!.current)
    }

    @Test
    fun shuffleKeepsCurrentTrackAndPlaysEveryTrackOnce() {
        val q = PlaybackQueue<String>().start(tracks, 2).withShuffle(true, Random(7))
        assertEquals("c", q.current)
        assertEquals(tracks.toSet(), (listOf(q.current!!) + q.upNext).toSet())
        assertEquals(4, q.upNext.size)
        val off = q.withShuffle(false)
        assertEquals("c", off.current)
        assertEquals(listOf("d", "e"), off.upNext)
    }

    @Test
    fun startWithShuffleBeginsAtTheChosenTrack() {
        val q = PlaybackQueue<String>(shuffle = true).start(tracks, 4, Random(1))
        assertEquals("e", q.current)
        assertEquals(4, q.upNext.size)
    }

    @Test
    fun skipRemoveAndPlayNext() {
        var q = PlaybackQueue<String>().start(tracks, 0)
        q = q.removeUpNext(1) // removes "c"
        assertEquals(listOf("b", "d", "e"), q.upNext)
        q = q.playNext("x")
        assertEquals(listOf("x", "b", "d", "e"), q.upNext)
        q = q.skipTo(2)!!
        assertEquals("d", q.current)
        assertTrue(q.hasPrevious)
    }

    @Test
    fun cycleRepeatGoesOffAllOne() {
        val q = PlaybackQueue<String>()
        assertEquals(RepeatMode.ALL, q.cycleRepeat().repeat)
        assertEquals(RepeatMode.ONE, q.cycleRepeat().cycleRepeat().repeat)
        assertEquals(RepeatMode.OFF, q.cycleRepeat().cycleRepeat().cycleRepeat().repeat)
    }
}
