package com.tim.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.tim.launcher.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A few of your own apps to show looks with (theme previews), read once. */
@Composable
internal fun rememberSampleApps(count: Int = 5): List<AppEntry> {
    val context = LocalContext.current
    val apps by produceState(emptyList<AppEntry>(), count) { value = withContext(Dispatchers.IO) { sampleApps(context, count) } }
    return apps
}
