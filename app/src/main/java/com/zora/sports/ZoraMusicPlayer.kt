package com.zora.sports

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

object ZoraMusicPlayer {
    data class Song(val title: String, val file: String)

    val songs = listOf(
        Song("China Timur", "ssstik.io_1798121724044.mp3"),
        Song("Amnesia", "ssstik.io_1798121768200.mp3"),
        Song("Perlahan", "ssstik.io_1798121895305.mp3"),
        Song("Menungso Ora Toto", "ssstik.io_1798121857990.mp3")
    )

    @Volatile private var instance: ExoPlayer? = null

    fun get(context: Context): ExoPlayer = instance ?: synchronized(this) {
        instance ?: ExoPlayer.Builder(context.applicationContext).build().also { instance = it }
    }

    fun mediaItems(context: Context): List<MediaItem> = songs.map { song ->
        MediaItem.Builder()
            .setUri("asset:///music/${song.file}")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist("ZORASPORTS • Ruang Music")
                    .build()
            )
            .build()
    }
}

class ZoraMusicPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        mediaSession = MediaSession.Builder(this, ZoraMusicPlayer.get(this)).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
