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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.xr.glimmer.GlimmerTheme
import com.google.jetstream.data.entities.Movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GlassesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun nowPlayingState_displaysTitleAndHandlesControls() {
        var toggled = false
        var browsed = false
        composeTestRule.setContent {
            GlimmerTheme {
                GlassesScreen(
                    uiState = GlassesUiState.NowPlaying(
                        title = "Ocean Quest",
                        subtitle = "A deep-sea adventure",
                        isPlaying = true,
                        hasCatalog = true,
                    ),
                    onSelectMovie = {},
                    onTogglePlayPause = { toggled = true },
                    onSeekBack = {},
                    onSeekForward = {},
                    onShowBrowse = { browsed = true },
                    onShowNowPlaying = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Now Playing").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ocean Quest").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Toggle play/pause").performClick()
        composeTestRule.onNodeWithContentDescription("Browse titles").performClick()
        assertTrue(toggled)
        assertTrue(browsed)
    }

    @Test
    fun browseState_displaysTitlesAndSelectsMovie() {
        val movie = Movie(
            id = "1",
            sources = emptyMap(),
            subtitleUri = null,
            posterUri = "",
            name = "Starlight",
            description = "",
        )
        var selected: Movie? = null
        composeTestRule.setContent {
            GlimmerTheme {
                GlassesScreen(
                    uiState = GlassesUiState.Browse(
                        movies = listOf(movie),
                        hasActivePlayback = false,
                    ),
                    onSelectMovie = { selected = it },
                    onTogglePlayPause = {},
                    onSeekBack = {},
                    onSeekForward = {},
                    onShowBrowse = {},
                    onShowNowPlaying = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Starlight").assertIsDisplayed().performClick()
        assertEquals(movie, selected)
    }
}
