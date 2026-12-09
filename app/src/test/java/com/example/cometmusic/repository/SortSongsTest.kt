package com.example.cometmusic.repository

import com.example.cometmusic.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class SortSongsTest {

    // Input order = SQL order (date added, newest first); ids record that order.
    private val songs = listOf(
        Song(0, id = 1, title = "banana"),
        Song(1, id = 2, title = "Cherry"),
        Song(2, id = 3, title = "same"),
        Song(3, id = 4, title = "apple"),
        Song(4, id = 5, title = "same"),
    )

    private fun ids(list: List<Song>) = list.map { it.id }

    @Test
    fun dateAdded_keepsScanOrder() {
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), ids(FetchAudioFiles.sortSongs(songs, byName = false, reversed = false)))
    }

    @Test
    fun dateAddedReversed_isOldestFirst() {
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), ids(FetchAudioFiles.sortSongs(songs, byName = false, reversed = true)))
    }

    @Test
    fun byName_ignoresCaseLikeCollatorAndKeepsScanOrderForEqualNames() {
        // Code-point order would put "Cherry" before "apple"; Collator order does not.
        // The two "same" songs keep their scan order (3 before 5): the sort is stable.
        val sorted = FetchAudioFiles.sortSongs(songs, byName = true, reversed = false, locale = Locale.US)
        assertEquals(listOf(4L, 1L, 2L, 3L, 5L), ids(sorted))
    }

    @Test
    fun byNameReversed_isZtoA() {
        val sorted = FetchAudioFiles.sortSongs(songs, byName = true, reversed = true, locale = Locale.US)
        assertEquals(listOf("same", "same", "Cherry", "banana", "apple"), sorted.map { it.title })
    }
}
