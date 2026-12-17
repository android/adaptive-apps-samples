/*
 * Copyright 2026 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.jetstream.presentation.glasses

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.concurrent.futures.await
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.jetstream.PlaybackService
import com.google.jetstream.data.entities.Movie
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@Immutable
data class PlaybackSnapshot(
    val mediaId: String? = null,
    val title: String? = null,
    val subtitle: String = "",
    val isPlaying: Boolean = false,
)

interface GlassesPlaybackClient {
    val snapshot: StateFlow<PlaybackSnapshot>

    suspend fun connect(hostContext: Context)
    fun disconnect()
    fun play(movie: Movie, queue: List<Movie>)
    fun togglePlayPause()
    fun seekBack()
    fun seekForward()
}

class MediaControllerGlassesPlaybackClient @Inject constructor() : GlassesPlaybackClient {
    private val _snapshot = MutableStateFlow(PlaybackSnapshot())
    override val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updateSnapshot(controller)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateSnapshot(controller)
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            updateSnapshot(controller)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateSnapshot(controller)
        }
    }

    override suspend fun connect(hostContext: Context) {
        disconnect()
        val sessionToken = SessionToken(
            hostContext,
            ComponentName(hostContext, PlaybackService::class.java),
        )
        val future = MediaController.Builder(hostContext, sessionToken).buildAsync()
        controllerFuture = future
        try {
            val connected = future.await()
            if (controllerFuture !== future) {
                connected.release()
                return
            }
            controller = connected
            connected.addListener(listener)
            updateSnapshot(connected)
        } catch (cancellation: CancellationException) {
            MediaController.releaseFuture(future)
            if (controllerFuture === future) {
                controllerFuture = null
            }
            throw cancellation
        } catch (_: Exception) {
            MediaController.releaseFuture(future)
            if (controllerFuture === future) {
                controllerFuture = null
            }
        }
    }

    override fun disconnect() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
    }

    override fun play(movie: Movie, queue: List<Movie>) {
        val player = controller ?: return
        val playableQueue = queue.filter { it.sources.isNotEmpty() }
            .ifEmpty { listOf(movie).filter { it.sources.isNotEmpty() } }
        val startIndex = playableQueue.indexOfFirst { it.id == movie.id }
        if (startIndex < 0) return

        val mediaItems = playableQueue.map(Movie::toGlassesMediaItem)
        player.setMediaItems(mediaItems, startIndex, 0L)
        player.prepare()
        player.play()
        updateSnapshot(player)
    }

    override fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    override fun seekBack() {
        controller?.seekBack()
    }

    override fun seekForward() {
        controller?.seekForward()
    }

    private fun updateSnapshot(player: Player?) {
        val currentItem = player?.currentMediaItem
        val metadata = currentItem?.mediaMetadata
        val title = metadata?.title?.toString()?.takeIf { it.isNotBlank() }
        _snapshot.value = PlaybackSnapshot(
            mediaId = currentItem?.mediaId?.takeIf { it.isNotBlank() },
            title = title,
            subtitle = metadata?.description?.toString().orEmpty(),
            isPlaying = player?.isPlaying == true,
        )
    }
}

private fun Movie.toGlassesMediaItem(): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(name)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MOVIE)
        .setArtworkUri(posterUri.toUri())
        .setDescription(description)
        .build()

    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(videoUri)
        .setMediaMetadata(metadata)
        .build()
}

@Module
@InstallIn(ViewModelComponent::class)
abstract class GlassesPlaybackModule {
    @Binds
    abstract fun bindGlassesPlaybackClient(
        impl: MediaControllerGlassesPlaybackClient,
    ): GlassesPlaybackClient
}
