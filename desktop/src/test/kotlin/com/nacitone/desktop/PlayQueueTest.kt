package com.nacitone.desktop

import com.nacitone.innertube.models.Artist
import com.nacitone.innertube.models.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayQueueTest {
    private fun song(id: String) =
        SongItem(id = id, title = id, artists = listOf(Artist(name = "a", id = null)), thumbnail = "")

    private fun queue(n: Int, index: Int = 0) = PlayQueue((1..n).map { song("s$it") }, index)

    @Test
    fun emptyQueueHasNoCurrent() {
        val q = PlayQueue()
        assertNull(q.current)
        assertFalse(q.hasNext)
        assertFalse(q.hasPrevious)
        assertNull(q.next())
        assertNull(q.jump(0))
    }

    @Test
    fun nextWalksToTheEndThenStops() {
        var q: PlayQueue? = queue(3)
        assertEquals("s2", q!!.next()!!.current!!.id)
        q = q.next()!!.next()
        assertEquals("s3", q!!.current!!.id)
        assertFalse(q.hasNext)
        assertNull(q.next())
    }

    @Test
    fun previousStaysAtFirstSong() {
        val q = queue(3, index = 0)
        assertEquals(0, q.previous().index)
        assertEquals(1, queue(3, index = 2).previous().index)
    }

    @Test
    fun jumpRejectsOutOfRange() {
        val q = queue(3)
        assertNull(q.jump(3))
        assertNull(q.jump(-1))
        assertEquals("s3", q.jump(2)!!.current!!.id)
    }

    @Test
    fun errorBudgetAllowsThreeSkipsThenStops() {
        val budget = ErrorBudget(max = 3)
        assertTrue(budget.failAndCanSkip())
        assertTrue(budget.failAndCanSkip())
        assertTrue(budget.failAndCanSkip())
        assertFalse(budget.failAndCanSkip())
        budget.reset()
        assertTrue(budget.failAndCanSkip())
    }

    @Test
    fun formatTimeHandlesEdges() {
        assertEquals("0:00", formatTime(0))
        assertEquals("0:00", formatTime(-5000))
        assertEquals("0:59", formatTime(59_999))
        assertEquals("1:05", formatTime(65_000))
        assertEquals("1:01:40", formatTime(3_700_000))
    }
}
