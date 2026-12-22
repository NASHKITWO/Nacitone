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

class LyricsAndHistoryTest {
    @Test
    fun lrcParsesTimesAndSortsAndSkipsBlank() {
        val raw = "[ar:x]\n[00:12.50]dua\n[00:01.00]satu\n[00:30.5]\n[01:02]tiga"
        val lines = LrcParser.parse(raw)
        assertEquals(listOf("satu", "dua", "tiga"), lines.map { it.text })
        assertEquals(listOf(1000L, 12500L, 62000L), lines.map { it.timeMs })
    }

    @Test
    fun lrcSupportsMultipleTagsPerLine() {
        val lines = LrcParser.parse("[00:05.00][00:20.00]ulang")
        assertEquals(listOf(5000L, 20000L), lines.map { it.timeMs })
    }

    @Test
    fun activeIndexFindsCurrentLine() {
        val lines = LrcParser.parse("[00:01.00]a\n[00:05.00]b\n[00:09.00]c")
        assertEquals(-1, LrcParser.activeIndex(lines, 500))
        assertEquals(0, LrcParser.activeIndex(lines, 1000))
        assertEquals(1, LrcParser.activeIndex(lines, 8999))
        assertEquals(2, LrcParser.activeIndex(lines, 999_999))
        assertEquals(-1, LrcParser.activeIndex(emptyList(), 100))
    }

    @Test
    fun historyEncodeDecodeRoundTrip() {
        val song = SongItem(id = "x1", title = "Judul\tAneh", artists = listOf(Artist("A", null), Artist("B", null)), duration = 200, thumbnail = "http://t/c.jpg")
        val back = HistoryStore.decode(HistoryStore.encode(song))!!
        assertEquals("x1", back.id)
        assertEquals("Judul Aneh", back.title)
        assertEquals(listOf("A", "B"), back.artists.map { it.name })
        assertEquals(200, back.duration)
        assertNull(HistoryStore.decode("rusak"))
    }

    @Test
    fun historyStoreKeepsNewestFirstWithoutDuplicates() {
        val file = java.io.File.createTempFile("hist", ".tsv").also { it.deleteOnExit() }
        val store = HistoryStore(file, max = 2)
        fun s(id: String) = SongItem(id = id, title = id, artists = listOf(Artist("a", null)), thumbnail = "")
        store.add(s("1"))
        store.add(s("2"))
        val list = store.add(s("1"))
        assertEquals(listOf("1", "2"), list.map { it.id })
        assertEquals(listOf("1", "2"), store.load().map { it.id })
        assertEquals(listOf("3", "1"), store.add(s("3")).map { it.id })
    }
}

class RepeatQueueTest {
    private fun song(id: String) = SongItem(id = id, title = id, artists = listOf(Artist("a", null)), thumbnail = "")

    @Test
    fun repeatAllWrapsToFirstSong() {
        val q = PlayQueue(listOf(song("a"), song("b")), index = 1, repeat = Repeat.All)
        assertTrue(q.canAdvance)
        assertEquals(0, q.next()!!.index)
    }

    @Test
    fun repeatOffStopsAtEnd() {
        val q = PlayQueue(listOf(song("a"), song("b")), index = 1)
        assertFalse(q.canAdvance)
        assertNull(q.next())
    }

    @Test
    fun emptyQueueCannotAdvanceEvenWithRepeatAll() {
        val q = PlayQueue(repeat = Repeat.All)
        assertFalse(q.canAdvance)
        assertNull(q.next())
    }
}

class QueueEditAndLibraryTest {
    private fun song(id: String) = SongItem(id = id, title = id, artists = emptyList(), thumbnail = "")
    private fun q(index: Int, vararg ids: String) = PlayQueue(ids.map(::song), index)

    @Test
    fun insertNextGoesAfterCurrent() {
        val r = q(1, "a", "b", "c").insertNext(song("x"))
        assertEquals(listOf("a", "b", "x", "c"), r.items.map { it.id })
        assertEquals(1, r.index)
    }

    @Test
    fun removeBeforeCurrentShiftsIndexAndCurrentIsProtected() {
        val r = q(2, "a", "b", "c", "d").removeAt(0)
        assertEquals(1, r.index)
        assertEquals("c", r.current?.id)
        val same = r.removeAt(1)
        assertEquals(r, same)
    }

    @Test
    fun moveKeepsCurrentSong() {
        assertEquals("b", q(1, "a", "b", "c").move(0, 2).current?.id)
        assertEquals("b", q(1, "a", "b", "c").move(2, 0).current?.id)
        assertEquals("b", q(1, "a", "b", "c").move(1, 2).current?.id)
    }

    @Test
    fun libraryPersistsLikesAndPlaylists() {
        val f = java.io.File.createTempFile("lib", ".tsv")
        f.delete()
        val a = LibraryStore(f)
        assertTrue(a.toggleLike(song("s1")))
        assertTrue(a.createPlaylist("  Santai\tmalam "))
        assertFalse(a.createPlaylist("santai malam"))
        assertTrue(a.addToPlaylist("Santai malam", song("s2")))
        assertFalse(a.addToPlaylist("Santai malam", song("s2")))
        val b = LibraryStore(f)
        assertEquals(listOf("s1"), b.liked.map { it.id })
        assertEquals(listOf("s2"), b.playlists.single().songs.map { it.id })
        assertFalse(b.toggleLike(song("s1")))
        f.delete()
    }
}

class TasteTest {
    private fun song(id: String, artist: String) =
        SongItem(id = id, title = id, artists = listOf(Artist(name = artist, id = artist)), thumbnail = "")

    @Test
    fun favouriteArtistsRiseToFront() {
        val history = listOf(song("h1", "fav"), song("h2", "fav"), song("h3", "other"))
        val out = Taste.rank(listOf(song("c1", "stranger"), song("c2", "fav"), song("c3", "other")), history, emptyList())
        assertEquals(listOf("c2", "c3", "c1"), out.map { it.id })
    }

    @Test
    fun recentlyPlayedGoesDown() {
        val history = listOf(song("c1", "fav"), song("h2", "fav"))
        val out = Taste.rank(listOf(song("c1", "fav"), song("c2", "fav")), history, emptyList())
        assertEquals(listOf("c2", "c1"), out.map { it.id })
    }

    @Test
    fun likedArtistsCount() {
        val out = Taste.rank(listOf(song("c1", "x"), song("c2", "y")), emptyList(), listOf(song("l", "y")))
        assertEquals("c2", out.first().id)
    }

    @Test
    fun tiesKeepOriginalOrder() {
        val c = listOf(song("a", "p"), song("b", "q"), song("c", "r"))
        assertEquals(listOf("a", "b", "c"), Taste.rank(c, emptyList(), emptyList()).map { it.id })
    }
}
