package com.example.cometmusic.ui.songlist

import android.net.Uri
import com.example.cometmusic.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class SongSearchTest {
    private val songs = listOf(
        song(0, "Blue Star"),
        song(1, "Lost Stars - Live"),
        song(2, "Moonlight Sonata"),
        song(3, null)
    )

    @Test
    fun blankQueryReturnsAllSongs() {
        assertEquals(songs, filterSongsByQuery(songs, "   "))
    }

    @Test
    fun queryIgnoresCaseAndOuterWhitespace() {
        assertEquals(
            listOf(songs[0]),
            filterSongsByQuery(songs, "  BLUE  ")
        )
    }

    @Test
    fun queryMatchesAllTermsInAnyPosition() {
        assertEquals(
            listOf(songs[1]),
            filterSongsByQuery(songs, "stars lost")
        )
    }

    @Test
    fun queryNormalizesFullWidthCharacters() {
        assertEquals(
            listOf(songs[2]),
            filterSongsByQuery(songs, "ｍｏｏｎ")
        )
    }

    @Test
    fun indexedQueryUsesSameSearchRules() {
        val searchIndex = createSongSearchIndex(songs)

        assertEquals(
            listOf(songs[1]),
            filterSongSearchIndexByQuery(searchIndex, "stars lost")
        )
    }

    @Test
    fun nullSongListReturnsEmptyList() {
        assertEquals(emptyList<Song>(), filterSongsByQuery(null, "blue"))
    }

    private fun song(position: Int, title: String?): Song =
        Song(
            playlistPosition = position,
            id = position.toLong(),
            title = title,
            uri = Uri.parse("content://songs/$position")
        )
}
