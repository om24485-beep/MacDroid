package com.macdroid.core

import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.concurrent.Executors

data class Track(val id: String, val title: String, val artist: String, val album: String, val durationMs: Long, val uri: Uri)

/** A small app-wide music player shared by the Music app and Control Center. */
class MusicPlayer(private val context: Context) {
    var library by mutableStateOf<List<Track>>(emptyList())
        private set
    var queue by mutableStateOf<List<Track>>(emptyList())
    var index by mutableIntStateOf(-1)
        private set
    var playing by mutableStateOf(false)
        private set
    var positionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(false)
    var libraryLoaded by mutableStateOf(false)
        private set

    val current: Track? get() = queue.getOrNull(index)

    private var player: MediaPlayer? = null
    private val io = Executors.newSingleThreadExecutor()
    private val ticker = object : Runnable {
        override fun run() {
            player?.let { p -> runCatching { if (p.isPlaying) positionMs = p.currentPosition } }
            if (playing) Mac.main.postDelayed(this, 500)
        }
    }

    fun loadLibrary() {
        io.execute {
            val out = mutableListOf<Track>()
            try {
                val proj = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION)
                context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj,
                    "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} ASC")?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        out += Track("m$id", c.getString(1) ?: "Unknown", c.getString(2)?.takeIf { it != "<unknown>" } ?: "Unknown Artist",
                            c.getString(3) ?: "", c.getLong(4), ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
                    }
                }
            } catch (_: Exception) { }
            Mac.main.post { library = out; libraryLoaded = true }
        }
    }

    fun playFile(f: File) {
        val t = Track("f${f.absolutePath}", f.nameWithoutExtension, "Local File", f.parentFile?.name ?: "", 0, Uri.fromFile(f))
        playQueue(listOf(t), 0)
    }

    fun playQueue(tracks: List<Track>, start: Int) {
        queue = tracks
        playIndex(start)
    }

    private fun playIndex(i: Int) {
        if (i !in queue.indices) { stop(); return }
        index = i
        val t = queue[i]
        release()
        val p = MediaPlayer()
        player = p
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            p.setDataSource(context, t.uri)
            p.setOnPreparedListener {
                durationMs = it.duration
                it.start()
                playing = true
                Mac.main.removeCallbacks(ticker); Mac.main.post(ticker)
            }
            p.setOnCompletionListener { next(auto = true) }
            p.setOnErrorListener { _, _, _ -> playing = false; true }
            p.prepareAsync()
            positionMs = 0
        } catch (e: Exception) {
            playing = false
            Mac.desktop.alert("Can’t play “${t.title}”", e.message ?: "The file format isn’t supported.")
        }
    }

    fun toggle() {
        val p = player
        if (p == null) { if (queue.isNotEmpty()) playIndex(index.coerceAtLeast(0)) else if (library.isNotEmpty()) playQueue(library, 0); return }
        try {
            if (p.isPlaying) { p.pause(); playing = false } else { p.start(); playing = true; Mac.main.removeCallbacks(ticker); Mac.main.post(ticker) }
        } catch (_: IllegalStateException) { }
    }

    fun next(auto: Boolean = false) {
        if (queue.isEmpty()) return
        val n = when {
            shuffle && queue.size > 1 -> (queue.indices - index).random()
            index + 1 < queue.size -> index + 1
            repeat || !auto -> 0
            else -> { stop(); return }
        }
        playIndex(n)
    }

    fun previous() {
        if (positionMs > 3000) { seek(0); return }
        if (queue.isEmpty()) return
        playIndex(if (index - 1 >= 0) index - 1 else queue.lastIndex)
    }

    fun seek(ms: Int) {
        try { player?.seekTo(ms); positionMs = ms } catch (_: IllegalStateException) { }
    }

    fun stop() {
        release()
        playing = false
        positionMs = 0
    }

    private fun release() {
        try { player?.release() } catch (_: Exception) { }
        player = null
    }
}
