package com.example.service

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PlaybackConnection(private val context: Context) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPosition = MutableStateFlow(0L)
    val playbackPosition: StateFlow<Long> = _playbackPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _shuffleModeEnabled = MutableStateFlow(false)
    val shuffleModeEnabled: StateFlow<Boolean> = _shuffleModeEnabled.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    private var songIdMap = mutableMapOf<String, Song>()

    init {
        connectService()
        startPositionTracker()
    }

    private fun connectService() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicPlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                controller = controllerFuture?.get()
                controller?.addListener(playerListener)
                updateStateFromPlayer()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, MoreExecutors.directExecutor())
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaItem?.let { item ->
                val song = songIdMap[item.mediaId]
                _currentSong.value = song
                controller?.let {
                    _duration.value = if (it.duration > 0) it.duration else (song?.duration ?: 0L)
                }
            } ?: run {
                _currentSong.value = null
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            controller?.let {
                _isPlaying.value = it.isPlaying
                _duration.value = if (it.duration > 0) it.duration else (_currentSong.value?.duration ?: 0L)
                if (playbackState == Player.STATE_ENDED) {
                    _playbackPosition.value = _duration.value
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                else -> RepeatMode.OFF
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleModeEnabled.value = shuffleModeEnabled
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _playerError.value = "Playback error: ${error.message ?: "Unable to play file"}"
            // Gracefully move to next track if possible
            if (controller?.hasNextMediaItem() == true) {
                controller?.seekToNextMediaItem()
            }
        }
    }

    private fun startPositionTracker() {
        scope.launch {
            while (isActive) {
                controller?.let { player ->
                    if (player.isPlaying) {
                        _playbackPosition.value = player.currentPosition
                        _duration.value = if (player.duration > 0) player.duration else (_currentSong.value?.duration ?: 0L)
                    }
                }
                delay(500)
            }
        }
    }

    private fun updateStateFromPlayer() {
        controller?.let { player ->
            _isPlaying.value = player.isPlaying
            _playbackPosition.value = player.currentPosition
            val item = player.currentMediaItem
            if (item != null) {
                _currentSong.value = songIdMap[item.mediaId]
            }
            _repeatMode.value = when (player.repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                else -> RepeatMode.OFF
            }
            _shuffleModeEnabled.value = player.shuffleModeEnabled
        }
    }

    fun playSongList(
        songs: List<Song>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        if (songs.isEmpty()) return
        _playerError.value = null
        _queue.value = songs
        songIdMap = songs.associateBy { it.id.toString() }.toMutableMap()

        val selectedSong = songs.getOrNull(startIndex)
        _currentSong.value = selectedSong
        _playbackPosition.value = startPositionMs
        _duration.value = selectedSong?.duration ?: 0L

        val mediaItems = songs.map { it.toMediaItem() }
        controller?.let { player ->
            player.setMediaItems(mediaItems, startIndex, startPositionMs)
            player.prepare()
            if (autoPlay) {
                player.play()
            } else {
                player.pause()
            }
        }
    }

    fun togglePlayPause() {
        controller?.let { player ->
            if (player.isPlaying) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0)
                }
                player.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        _playbackPosition.value = positionMs
    }

    fun skipToNext() {
        controller?.let { player ->
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
            } else if (player.repeatMode == Player.REPEAT_MODE_ALL && player.mediaItemCount > 0) {
                player.seekTo(0, 0L)
            }
        }
    }

    fun skipToPrevious() {
        controller?.let { player ->
            if (player.currentPosition > 3000) {
                player.seekTo(0)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
            } else {
                player.seekTo(0)
            }
        }
    }

    fun toggleShuffle() {
        controller?.let { player ->
            val newState = !player.shuffleModeEnabled
            player.shuffleModeEnabled = newState
            _shuffleModeEnabled.value = newState
        }
    }

    fun toggleRepeat() {
        controller?.let { player ->
            val nextMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
                else -> Player.REPEAT_MODE_OFF
            }
            player.repeatMode = nextMode
            _repeatMode.value = when (nextMode) {
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                else -> RepeatMode.OFF
            }
        }
    }

    fun addToQueue(song: Song) {
        val currentList = _queue.value.toMutableList()
        currentList.add(song)
        _queue.value = currentList
        songIdMap[song.id.toString()] = song
        controller?.addMediaItem(song.toMediaItem())
    }

    fun removeFromQueue(index: Int) {
        if (index in 0 until _queue.value.size) {
            val currentList = _queue.value.toMutableList()
            currentList.removeAt(index)
            _queue.value = currentList
            controller?.removeMediaItem(index)
        }
    }

    fun removeSongFromPlayer(songId: Long) {
        val currentList = _queue.value.toMutableList()
        val indices = currentList.indices.filter { currentList[it].id == songId }
        for (i in indices.reversed()) {
            currentList.removeAt(i)
            controller?.removeMediaItem(i)
        }
        _queue.value = currentList
        if (_currentSong.value?.id == songId) {
            if (currentList.isNotEmpty()) {
                skipToNext()
            } else {
                controller?.stop()
                _currentSong.value = null
                _isPlaying.value = false
            }
        }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        controller?.clearMediaItems()
        _currentSong.value = null
        _isPlaying.value = false
    }

    fun clearError() {
        _playerError.value = null
    }

    fun release() {
        controllerListenerRelease()
    }

    private fun controllerListenerRelease() {
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri)
            .setIsPlayable(true)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
