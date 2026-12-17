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

package com.google.jetstream.presentation.components.feature

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.xr.projected.ProjectedContext
import androidx.xr.projected.experimental.ExperimentalProjectedApi
import com.google.jetstream.GlassesActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers

@OptIn(ExperimentalProjectedApi::class)
@Composable
fun rememberIsProjectedGlassesConnected(): Boolean {
    if (LocalInspectionMode.current || Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
        return false
    }
    val context = LocalContext.current
    val isConnected by produceState(initialValue = false, context) {
        try {
            ProjectedContext.isProjectedDeviceConnected(context, Dispatchers.IO).collect { connected ->
                value = connected
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            value = false
        }
    }
    return isConnected
}

@OptIn(ExperimentalProjectedApi::class)
fun launchGlassesActivity(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return false
    }
    return try {
        val options = ProjectedContext.createProjectedActivityOptions(context)
        val intent = Intent(context, GlassesActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (context.findActivity() == null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent, options.toBundle())
        true
    } catch (_: IllegalStateException) {
        false
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
