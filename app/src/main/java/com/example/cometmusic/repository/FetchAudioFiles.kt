package com.example.cometmusic.repository

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.core.net.toUri
import com.example.cometmusic.data.SharedData
import com.example.cometmusic.model.Song
import java.text.Collator
import java.util.Locale

object FetchAudioFiles {
    val TAG: String = FetchAudioFiles::class.java.simpleName

    private lateinit var appContext: Context
    private val sharedData by lazy { SharedData(appContext!!) }

    fun init(application: Application) {
        if (!::appContext.isInitialized) {
            appContext = application.applicationContext
        }
    }

    private val _songs = mutableListOf<Song>()
    // Return an immutable snapshot each time so callers don't hold a reference to the
    // internal mutable list (which would cause Compose LazyColumn to crash if the list
    // is mutated while the key-index map is being built).
    val songs: List<Song> get() = _songs.toList()
    private var _savedMediaItemIndex = -1
    // Use a computed property so the value reflects the latest fetchSongs() result,
    // not just the -1 it was initialised to.
    val savedMediaItemIndex get() = _savedMediaItemIndex

    // Runs on a background thread (PlayerViewModel.loadSongs). Synchronized because the
    // legacy getSongs() path can still call it on the main thread while a load is running.
    @Synchronized
    fun fetchSongs() {
        _savedMediaItemIndex = -1

        _songs.clear()

        val selectedFolderUri: Uri? = sharedData.chooseDir?.toUri()
        val targetMediaId = sharedData.songMediaId

        sharedData.deniedTimes = 0
        val mediaStoreUri =
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

        // define projection
        val projection: Array<String> = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.DATA
        )

        var selection: String? = null
        var selectionArgs: Array<String>? = null
        var isScopeInSDCard = false

        selectedFolderUri?.let {
            // only music, music file is non-zero
            selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

            // convert URL encoded to String
            val decodedPath = Uri.decode(it.lastPathSegment)

            // only keep the path user selected
            val colonIndex = decodedPath.lastIndexOf(":")
            var removeColonPath = decodedPath
            if (colonIndex != -1) {
                isScopeInSDCard = decodedPath.take(colonIndex) != "primary"
                removeColonPath = decodedPath.substring(colonIndex + 1)
            }

            // add RELATIVE_PATH condition，find match path
            // can not distinguish sdcard or storage
            selection = "$selection AND ${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
            // Avoid crash when "'" in the folder
            selectionArgs = arrayOf("$removeColonPath/%")
        }
        // order
        // _ID breaks ties (files copied in the same second) so every scan returns the same order;
        // PlayerViewModel.syncPlayerQueue relies on that to patch the queue in place.
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC, ${MediaStore.Audio.Media._ID} DESC"

        // get the songs
        try {
            appContext.contentResolver.query(
                mediaStoreUri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                // cache cursor indices
                cursor.let {
                    val idColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val nameColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val durationColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val albumColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val dataColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

                    var playlistPosition = 0
                    // clear the previous loaded before adding loading again
                    while (it.moveToNext()) {
                        // get the values of a column for a given audio file

                        val id = it.getLong(idColumn)
                        var name = it.getString(nameColumn)
                        val duration = it.getInt(durationColumn).toLong()
                        val size = it.getInt(sizeColumn)
                        val albumId = it.getLong(albumColumn)
                        val data = it.getString(dataColumn)

                        // check if user choose is sdcard or storage,
                        // and match the correct path
                        if (selectedFolderUri != null &&
                            isDataPathInSDCard(data) != isScopeInSDCard) continue

                        // song uri
                        val uri =
                            ContentUris.withAppendedId(
                                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                id
                            )

                        // album artwork uri
                        val albumArtworkUri = ContentUris.withAppendedId(
                            "content://media/external/audio/albumart".toUri(),
                            albumId
                        )

                        // remove file extension like .mp3 from the song
                        name = name.substringBeforeLast(".", name)
                        // song item
                        val song =
                            Song(playlistPosition,
                                id,
                                name,
                                uri,
                                albumArtworkUri,
                                size,
                                duration
                            )

                        // add song item to song list
                        _songs.add(song)
                        ++playlistPosition
                    }
                }
            }
            // Sort first, then number: playlistPosition is the queue index and the saved-song
            // index must point into the final order, or tapping a song plays the wrong one.
            // toList(): sortSongs may return its input (or a view of it) and _songs is cleared next.
            val sorted = sortSongs(_songs.toList(), sharedData.sortByName, sharedData.sortReversed)
            _songs.clear()
            sorted.mapIndexedTo(_songs) { i, song -> song.copy(playlistPosition = i) }
            _savedMediaItemIndex = _songs.indexOfFirst { it.uri.toString() == targetMediaId }
        } catch (e: Exception) {
            // show Exception
            Log.e(TAG, "Error fetching songs: " + e.message, e)
            // Toast must be shown on the main thread; this runs on a background thread.
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    appContext,
                    "Failed to fetch songs: " + e.message,
                    Toast.LENGTH_SHORT
                ).show()
            }
            e.printStackTrace()
        }
    }

    /**
     * [songs] arrive in SQL order (date added, newest first). Name sort uses a locale Collator
     * (stroke order for Traditional Chinese) instead of SQL ORDER BY, which compares code points.
     * Both sorts are stable, so equal names keep the date order and every scan matches.
     */
    internal fun sortSongs(
        songs: List<Song>,
        byName: Boolean,
        reversed: Boolean,
        locale: Locale = Locale.getDefault()
    ): List<Song> {
        val ordered = if (byName) {
            val collator = Collator.getInstance(locale)
            songs.sortedWith(compareBy(collator) { it.title.orEmpty() })
        } else songs
        return if (reversed) ordered.asReversed() else ordered
    }

    private fun isDataPathInSDCard(dataPath: String): Boolean {
        return !dataPath.contains("emulated")
    }
}