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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.xr.glimmer.ButtonGroup
import androidx.xr.glimmer.Card
import androidx.xr.glimmer.Icon
import androidx.xr.glimmer.IconButton
import androidx.xr.glimmer.ListItem
import androidx.xr.glimmer.Text
import androidx.xr.glimmer.TitleChip
import androidx.xr.glimmer.TitleChipDefaults
import androidx.xr.glimmer.list.GlimmerLazyColumn
import androidx.xr.glimmer.list.items
import androidx.xr.glimmer.rememberButtonGroupState
import com.google.jetstream.R
import com.google.jetstream.data.entities.Movie

@Composable
fun GlassesScreen(
    uiState: GlassesUiState,
    onSelectMovie: (Movie) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onShowBrowse: () -> Unit,
    onShowNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = uiState is GlassesUiState.Browse && uiState.hasActivePlayback) {
        onShowNowPlaying()
    }

    // Pure black renders as transparent on additive optical see-through displays.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        when (uiState) {
            GlassesUiState.Loading -> GlassesStatusCard(
                message = stringResource(R.string.message_loading),
            )

            GlassesUiState.Empty -> GlassesStatusCard(
                message = stringResource(R.string.glasses_no_titles),
            )

            is GlassesUiState.NowPlaying -> GlassesNowPlayingContent(
                uiState = uiState,
                onTogglePlayPause = onTogglePlayPause,
                onSeekBack = onSeekBack,
                onSeekForward = onSeekForward,
                onShowBrowse = onShowBrowse,
            )

            is GlassesUiState.Browse -> GlassesBrowseList(
                movies = uiState.movies,
                onSelectMovie = onSelectMovie,
            )
        }
    }
}

@Composable
private fun GlassesStatusCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TitleChip {
            Text(
                text = stringResource(R.string.app_name),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(TitleChipDefaults.associatedContentSpacing))
        Card(
            modifier = Modifier.fillMaxWidth(),
            focusable = false,
        ) {
            Text(
                text = message,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GlassesNowPlayingContent(
    uiState: GlassesUiState.NowPlaying,
    onTogglePlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onShowBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TitleChip {
            Text(
                text = stringResource(
                    if (uiState.isPlaying) R.string.glasses_now_playing else R.string.glasses_paused,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(TitleChipDefaults.associatedContentSpacing))
        Card(
            modifier = Modifier.fillMaxWidth(),
            focusable = false,
            title = {
                Text(
                    text = uiState.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        ) {
            if (uiState.subtitle.isNotBlank()) {
                Text(
                    text = uiState.subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        ButtonGroup(
            state = rememberButtonGroupState(initialItemIndex = 1),
        ) {
            IconButton(onClick = onSeekBack) {
                Icon(
                    imageVector = Icons.Rounded.Replay10,
                    contentDescription = stringResource(R.string.rewind_10_sec),
                )
            }
            IconButton(onClick = onTogglePlayPause) {
                Icon(
                    imageVector = if (uiState.isPlaying) {
                        Icons.Rounded.Pause
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = stringResource(R.string.toggle_play_pause),
                )
            }
            IconButton(onClick = onSeekForward) {
                Icon(
                    imageVector = Icons.Rounded.Forward10,
                    contentDescription = stringResource(R.string.skip_10_sec),
                )
            }
            if (uiState.hasCatalog) {
                IconButton(onClick = onShowBrowse) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = stringResource(R.string.glasses_browse_titles),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassesBrowseList(
    movies: List<Movie>,
    onSelectMovie: (Movie) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlimmerLazyColumn(
        title = {
            TitleChip {
                Text(
                    text = stringResource(R.string.app_name),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(items = movies, key = Movie::id) { movie ->
            ListItem(
                onClick = { onSelectMovie(movie) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                    )
                },
            ) {
                Text(
                    text = movie.name,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
