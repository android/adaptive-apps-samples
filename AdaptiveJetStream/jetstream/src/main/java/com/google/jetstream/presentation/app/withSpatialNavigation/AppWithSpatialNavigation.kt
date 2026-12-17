/*
 * Copyright 2025 Google LLC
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

package com.google.jetstream.presentation.app.withSpatialNavigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.spatial.Orbiter
import androidx.xr.compose.spatial.OrbiterDefaults
import androidx.xr.compose.spatial.OrbiterPosition
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.resizable
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.unit.DpVolumeOffset
import androidx.xr.compose.unit.DpVolumeSize
import androidx.xr.runtime.Session
import androidx.xr.scenecore.scene
import com.google.jetstream.R
import com.google.jetstream.presentation.app.AppState
import com.google.jetstream.presentation.app.withNavigationSuiteScaffold.EnableProminentMovieListOverride
import com.google.jetstream.presentation.app.withNavigationSuiteScaffold.TopAppBar
import com.google.jetstream.presentation.components.KeyboardShortcut
import com.google.jetstream.presentation.components.handleKeyboardShortcuts
import com.google.jetstream.presentation.screens.Screens

@Composable
fun AppWithSpatialNavigation(
    appState: AppState,
    navController: NavHostController,
    keyboardShortcuts: List<KeyboardShortcut>,
    modifier: Modifier,
    content: @Composable ((padding: PaddingValues) -> Unit)
) {
    EnableProminentMovieListOverride {
        SpatialNavigationLayout(
            selectedScreen = appState.selectedScreen,
            isNavigationVisible = appState.isNavigationVisible,
            isTopBarVisible = appState.isTopBarVisible,
            onShowScreen = { screen ->
                navController.navigate(screen())
            },
            onTopBarFocusChanged = { appState.updateTopBarFocusState(it) },
            containerColor = appState.selectedScreen.xrContainerColor(),
            modifier = modifier.fillMaxSize().handleKeyboardShortcuts(keyboardShortcuts)
        ) { paddingValues ->
            content(paddingValues)
        }
    }
}


@Composable
fun SpatialNavigationLayout(
    selectedScreen: Screens,
    isNavigationVisible: Boolean,
    isTopBarVisible: Boolean,
    onShowScreen: (Screens) -> Unit,
    onTopBarFocusChanged: (Boolean) -> Unit,
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit
) {
    Subspace {
        SpatialPanel(
            modifier = SubspaceModifier
                .width(1280.dp)
                .height(900.dp)
                .movable()
                .resizable(minimumSize = DpVolumeSize(800.dp, 800.dp, 0.dp))
        ) {
            Scaffold(
                topBar = {
                    AnimatedVisibility(
                        visible = isTopBarVisible,
                        enter = slideInVertically(),
                        exit = slideOutVertically()
                    ) {
                        TopAppBar(
                            selectedScreen = selectedScreen,
                            showScreen = { onShowScreen(it) },
                            modifier = Modifier
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 32.dp
                                )
                                .onFocusChanged { onTopBarFocusChanged(it.hasFocus) },
                        )
                    }
                },
                containerColor = containerColor,
                modifier = modifier,
            ) { padding ->
                content(padding)
            }
            AnimatedVisibility(isNavigationVisible) {
                NavigationInObiter(
                    screens = Screens.mainNavigationScreens, currentScreen = selectedScreen
                ) {
                    onShowScreen(it)
                }
            }
        }
    }
}

@Composable
private fun NavigationInObiter(
    screens: List<Screens>,
    currentScreen: Screens,
    session: Session? = LocalSession.current,
    onScreenSelected: (Screens) -> Unit = {}
) {
    NavigationRailInObiter(
        screens = screens,
        currentScreen = currentScreen,
        session = session,
        onScreenSelected = onScreenSelected
    )
}

@Composable
private fun NavigationRailInObiter(
    screens: List<Screens>,
    currentScreen: Screens,
    session: Session? = LocalSession.current,
    onScreenSelected: (Screens) -> Unit = {}
) {
    Orbiter(
        position = OrbiterPosition.CenterStart(
            horizontalEdgeAlignment = OrbiterPosition.EdgeAlignment.Outside,
            offset = DpVolumeOffset(x = (-24).dp, z = OrbiterDefaults.Elevation)
        )
    ) {
        NavigationRail {
            screens.forEach { screen ->
                val isSelected = screen == currentScreen
                NavigationRailItem(
                    selected = isSelected,
                    onClick = {
                        if (!isSelected) {
                            onScreenSelected(screen)
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(screen.navIcon),
                            contentDescription = screen.name,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    label = {
                        Text(screen.name, color = MaterialTheme.colorScheme.primary)
                    }
                )
            }
            NavigationRailItem(
                selected = false,
                onClick = { session?.scene?.requestHomeSpace() },
                icon = {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_collapse_content),
                        modifier = Modifier.size(48.dp),
                        contentDescription = stringResource(R.string.home_space_mode),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                label = {
                    Text(
                        stringResource(R.string.home_space_mode),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            )
        }
    }
}
