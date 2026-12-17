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
import com.google.jetstream.data.entities.Movie
import com.google.jetstream.data.repositories.FakeMovieRepository
import com.google.jetstream.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GlassesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeMovieRepository()
    private val playbackClient = FakeGlassesPlaybackClient()

    private fun testMovie(id: String, name: String = "Movie $id") = Movie(
        id = id,
        sources = emptyMap(),
        subtitleUri = null,
        posterUri = "",
        name = name,
        description = "Description $id",
    )

    @Test
    fun uiState_initiallyLoading() {
        val viewModel = GlassesViewModel(repository, playbackClient)
        assertEquals(GlassesUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun uiState_whenCatalogEmptyAndNoPlayback_isEmpty() = runTest {
        val viewModel = GlassesViewModel(repository, playbackClient)
        val state = viewModel.uiState.first { it !is GlassesUiState.Loading }
        assertEquals(GlassesUiState.Empty, state)
    }

    @Test
    fun uiState_whenCatalogLoaded_deduplicatesAndCapsBrowseList() = runTest {
        val movies = (1..12).map { testMovie(id = it.toString()) }
        repository.setMovies(movies)
        val viewModel = GlassesViewModel(repository, playbackClient)

        val state = viewModel.uiState.first { it is GlassesUiState.Browse } as GlassesUiState.Browse
        assertEquals(10, state.movies.size)
        assertFalse(state.hasActivePlayback)
    }

    @Test
    fun playMovie_switchesToNowPlayingAndDelegatesQueue() = runTest {
        val movies = listOf(testMovie("1", "Alpha"), testMovie("2", "Beta"))
        repository.setMovies(movies)
        val viewModel = GlassesViewModel(repository, playbackClient)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.playMovie(movies[1])

        assertEquals(movies[1], playbackClient.lastPlayedMovie)
        assertEquals(movies, playbackClient.lastPlayedQueue)
        val state = viewModel.uiState.value as GlassesUiState.NowPlaying
        assertEquals("Beta", state.title)
        assertTrue(state.isPlaying)
        assertTrue(state.hasCatalog)

        viewModel.showBrowse()
        val browse = viewModel.uiState.value as GlassesUiState.Browse
        assertTrue(browse.hasActivePlayback)

        viewModel.showNowPlaying()
        assertTrue(viewModel.uiState.value is GlassesUiState.NowPlaying)

        collectJob.cancel()
    }

    @Test
    fun playbackControls_delegateToClient() {
        val viewModel = GlassesViewModel(repository, playbackClient)
        viewModel.togglePlayPause()
        viewModel.seekBack()
        viewModel.seekForward()
        viewModel.disconnect()

        assertEquals(1, playbackClient.toggleCount)
        assertEquals(1, playbackClient.seekBackCount)
        assertEquals(1, playbackClient.seekForwardCount)
        assertEquals(1, playbackClient.disconnectCount)
    }

    private class FakeGlassesPlaybackClient : GlassesPlaybackClient {
        private val _snapshot = MutableStateFlow(PlaybackSnapshot())
        override val snapshot: StateFlow<PlaybackSnapshot> = _snapshot

        var lastPlayedMovie: Movie? = null
        var lastPlayedQueue: List<Movie>? = null
        var toggleCount = 0
        var seekBackCount = 0
        var seekForwardCount = 0
        var disconnectCount = 0

        override suspend fun connect(hostContext: Context) = Unit

        override fun disconnect() {
            disconnectCount++
        }

        override fun play(movie: Movie, queue: List<Movie>) {
            lastPlayedMovie = movie
            lastPlayedQueue = queue
            _snapshot.value = PlaybackSnapshot(
                mediaId = movie.id,
                title = movie.name,
                subtitle = movie.description,
                isPlaying = true,
            )
        }

        override fun togglePlayPause() {
            toggleCount++
            _snapshot.value = _snapshot.value.copy(isPlaying = !_snapshot.value.isPlaying)
        }

        override fun seekBack() {
            seekBackCount++
        }

        override fun seekForward() {
            seekForwardCount++
        }
    }
}
