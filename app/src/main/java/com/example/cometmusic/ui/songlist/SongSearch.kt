package com.example.cometmusic.ui.songlist

import com.example.cometmusic.model.Song
import java.text.Normalizer
import java.util.Locale

private val searchWhitespace = Regex("\\s+")

internal fun filterSongsByQuery(songs: List<Song>?, query: String): List<Song> {
    val songList = songs ?: return emptyList()
    val searchTerms = query.toSearchTerms()
    if (searchTerms.isEmpty()) return songList

    return songList.filter { song ->
        val normalizedTitle = song.title.toSearchText()
        searchTerms.all { term -> normalizedTitle.contains(term) }
    }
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
