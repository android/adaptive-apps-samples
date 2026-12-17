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

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.jetstream.data.entities.Movie
import com.google.jetstream.data.repositories.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val MAX_GLANCEABLE_TITLES = 10

@Immutable
sealed interface GlassesUiState {
    data object Loading : GlassesUiState
    data object Empty : GlassesUiState

    data class NowPlaying(
        val title: String,
        val subtitle: String,
        val isPlaying: Boolean,
        val hasCatalog: Boolean,
    ) : GlassesUiState

    data class Browse(
        val movies: List<Movie>,
        val hasActivePlayback: Boolean,
    ) : GlassesUiState
}

@HiltViewModel
class GlassesViewModel @Inject constructor(
    repository: MovieRepository,
    private val playbackClient: GlassesPlaybackClient,
) : ViewModel() {

    private val isBrowseRequested = MutableStateFlow(false)
    private var connectJob: Job? = null

    private val catalogMovies = combine(
        repository.getNowPlayingMovies(),
        repository.getFeaturedMovies(),
    ) { nowPlaying, featured ->
        (nowPlaying + featured)
            .distinctBy(Movie::id)
            .take(MAX_GLANCEABLE_TITLES)
    }

    val uiState: StateFlow<GlassesUiState> = combine(
        catalogMovies,
        playbackClient.snapshot,
        isBrowseRequested,
    ) { movies, playback, browseRequested ->
        val activeTitle = playback.title
        when {
            !browseRequested && activeTitle != null -> GlassesUiState.NowPlaying(
                title = activeTitle,
                subtitle = playback.subtitle,
                isPlaying = playback.isPlaying,
                hasCatalog = movies.isNotEmpty(),
            )

            movies.isNotEmpty() -> GlassesUiState.Browse(
                movies = movies,
                hasActivePlayback = activeTitle != null,
            )

            else -> GlassesUiState.Empty
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GlassesUiState.Loading,
    )

    fun connect(hostContext: Context) {
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            playbackClient.connect(hostContext)
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        playbackClient.disconnect()
    }

    fun playMovie(movie: Movie) {
        val queue = (uiState.value as? GlassesUiState.Browse)?.movies
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(movie)
        playbackClient.play(movie = movie, queue = queue)
        isBrowseRequested.value = false
    }

    fun togglePlayPause() {
        playbackClient.togglePlayPause()
    }

    fun seekBack() {
        playbackClient.seekBack()
    }

    fun seekForward() {
        playbackClient.seekForward()
    }

    fun showBrowse() {
        isBrowseRequested.value = true
    }

    fun showNowPlaying() {
        if (playbackClient.snapshot.value.title != null) {
            isBrowseRequested.value = false
        }
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }
}
