package com.example.cometmusic.ui.songlist

import com.example.cometmusic.model.Song
import java.text.Normalizer
import java.util.Locale

private val searchWhitespace = Regex("\\s+")

internal data class SongSearchIndex(
    val song: Song,
    val normalizedTitle: String
)

internal fun createSongSearchIndex(songs: List<Song>?): List<SongSearchIndex> =
    songs?.map { song ->
        SongSearchIndex(
            song = song,
            normalizedTitle = song.title.toSearchText()
        )
    } ?: emptyList()

internal fun filterSongsByQuery(songs: List<Song>?, query: String): List<Song> {
    val songList = songs ?: return emptyList()
    return filterSongSearchIndexByQuery(createSongSearchIndex(songList), query)
}

internal fun filterSongSearchIndexByQuery(
    songSearchIndex: List<SongSearchIndex>,
    query: String
): List<Song> {
    val searchTerms = query.toSearchTerms()
    if (searchTerms.isEmpty()) return songSearchIndex.map { it.song }

    return songSearchIndex
        .filter { indexedSong ->
            searchTerms.all { term -> indexedSong.normalizedTitle.contains(term) }
        }
        .map { it.song }
}

private fun String.toSearchTerms(): List<String> =
    toSearchText()
        .split(searchWhitespace)
        .filter { it.isNotEmpty() }

private fun String?.toSearchText(): String {
    if (isNullOrBlank()) return ""
    return Normalizer.normalize(trim(), Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
}
