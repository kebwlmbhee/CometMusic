package com.example.cometmusic

import android.app.Application
import android.content.ContentUris
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.provider.MediaStore
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.pxOrElse
import com.example.cometmusic.repository.FetchAudioFiles
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class CometMusicApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()

        FetchAudioFiles.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(AudioArtworkFetcher.Factory()) }
        .build()
}

/**
 * Song ids whose file has no embedded cover. MediaProvider does not remember these misses, and
 * each one re-reads the file (10-100 ms on an SD card), so skip them until the next rescan.
 * Memory only; FetchAudioFiles.fetchSongs clears it so a newly added cover shows up.
 */
internal val songsWithoutArtwork: MutableSet<Long> = ConcurrentHashMap.newKeySet()

/**
 * Loads the cover embedded in a song file via ContentResolver.loadThumbnail, for song URIs
 * like content://media/external/audio/media/<id>. Replaces the deprecated
 * content://media/external/audio/albumart/<albumId> URI, which also gave every song in an
 * album the same cover. Songs without an embedded cover throw, so Coil shows the error icon.
 */
private class AudioArtworkFetcher(private val uri: Uri, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val w = options.size.width.pxOrElse { DEFAULT_SIZE }
        val h = options.size.height.pxOrElse { DEFAULT_SIZE }
        val id = ContentUris.parseId(uri)
        if (id in songsWithoutArtwork) throw FileNotFoundException("No artwork: $uri")
        val bitmap = try {
            options.context.contentResolver.loadThumbnail(uri, android.util.Size(w, h), null)
        } catch (e: IOException) {
            songsWithoutArtwork += id
            throw e
        }
        return DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (data.authority == MediaStore.AUTHORITY && data.path.orEmpty().contains("/audio/media/"))
                AudioArtworkFetcher(data, options)
            else null
    }

    private companion object {
        const val DEFAULT_SIZE = 512
    }
}
