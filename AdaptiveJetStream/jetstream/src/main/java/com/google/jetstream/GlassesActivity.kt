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

package com.google.jetstream

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.xr.glimmer.GlimmerTheme
import androidx.xr.glimmer.googlefonts.createGoogleSansFlexTypography
import androidx.xr.projected.ProjectedActivityCompat
import androidx.xr.projected.ProjectedContext
import androidx.xr.projected.ProjectedDeviceController
import androidx.xr.projected.ProjectedDeviceController.Capability.Companion.CAPABILITY_VISUAL_UI
import androidx.xr.projected.experimental.ExperimentalProjectedApi
import com.google.jetstream.presentation.glasses.GlassesScreen
import com.google.jetstream.presentation.glasses.GlassesViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalProjectedApi::class)
@AndroidEntryPoint
class GlassesActivity : ComponentActivity() {

    private val viewModel: GlassesViewModel by viewModels()

    private var projectedDeviceController: ProjectedDeviceController? = null
    private var projectedActivity: ProjectedActivityCompat? = null
    private var isVisualUiSupported by mutableStateOf(false)

    private val inputReceiverIntent: PendingIntent by lazy {
        val intent = Intent(this, GlassesActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        @OptIn(ExperimentalComposeUiApi::class)
        ComposeUiFlags.isInitialFocusOnFocusableAvailable = true
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            lifecycleScope.launch {
                try {
                    val controller = ProjectedDeviceController.create(this@GlassesActivity)
                    if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
                        controller.close()
                        return@launch
                    }
                    projectedDeviceController = controller
                    isVisualUiSupported = controller.capabilities.contains(CAPABILITY_VISUAL_UI)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    isVisualUiSupported = false
                }
            }
            lifecycleScope.launch {
                try {
                    val compat = ProjectedActivityCompat.create(this@GlassesActivity)
                    if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
                        compat.close()
                        return@launch
                    }
                    compat.setActivityAsInputReceiver(inputReceiverIntent)
                    projectedActivity = compat
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Input receiver registration requires a connected projected host service.
                }
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val typography = remember { createGoogleSansFlexTypography() }

            GlimmerTheme(typography = typography) {
                if (isVisualUiSupported) {
                    GlassesScreen(
                        uiState = uiState,
                        onSelectMovie = viewModel::playMovie,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSeekBack = viewModel::seekBack,
                        onSeekForward = viewModel::seekForward,
                        onShowBrowse = viewModel::showBrowse,
                        onShowNowPlaying = viewModel::showNowPlaying,
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val hostContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ProjectedContext.createHostDeviceContext(this)
        } else {
            this
        }
        viewModel.connect(hostContext)
    }

    override fun onStop() {
        viewModel.disconnect()
        super.onStop()
    }

    override fun onDestroy() {
        projectedDeviceController?.close()
        projectedDeviceController = null
        projectedActivity?.clearActivityAsInputReceiver()
        projectedActivity?.close()
        projectedActivity = null
        super.onDestroy()
    }
}
