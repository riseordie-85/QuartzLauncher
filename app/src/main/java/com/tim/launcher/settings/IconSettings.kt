package com.tim.launcher.settings

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tim.launcher.AppEntry
import com.tim.launcher.Badges
import com.tim.launcher.Prefs
import com.tim.launcher.ui.BodyText
import com.tim.launcher.ui.GlassPanel
import com.tim.launcher.ui.Q
import com.tim.launcher.ui.RowDivider
import com.tim.launcher.ui.SectionLabel
import com.tim.launcher.ui.Segmented
import com.tim.launcher.ui.SettingRow
import com.tim.launcher.ui.Stepper
import com.tim.launcher.ui.Toggle

// Pieces shared by Settings › Icons and folders and setup: your apps to preview looks on, and notification badges.

/** A few of your own apps (your dock's first), to preview icon styles on. */
internal fun sampleApps(context: Context, count: Int = 5): List<AppEntry> {
    val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
    val density = context.resources.displayMetrics.densityDpi
    val all = launcherApps.getActivityList(null, Process.myUserHandle())
        .filter { it.applicationInfo.packageName != context.packageName }
    val dock = Prefs.get(context).getString(Prefs.L_DOCK_COVER, null)?.split("|")?.filter { it.isNotEmpty() } ?: emptyList()
    val picked = (dock.mapNotNull { k -> all.firstOrNull { it.componentName.flattenToString() == k } } + all).distinct().take(count)
    return picked.mapNotNull { info ->
        runCatching {
            AppEntry(
                key = info.componentName.flattenToString(),
                label = info.label.toString(),
                icon = info.getIcon(density).toBitmap(144, 144).asImageBitmap(),
                component = info.componentName,
                category = info.applicationInfo.category,
            )
        }.getOrNull()
    }
}

/** Settings › Icons and folders › Notification badges: on/off (with notification access), dot or count, color steps. */
@Composable
fun BadgesSection(ctx: SettingsContext) {
    val store = ctx.store
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Badges.isAllowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = Badges.isAllowed(context)
        onPauseOrDispose { }
    }
    SectionLabel("Notification badges")
    GlassPanel {
        SettingRow("Badges", "A dot or a count on apps with notifications") {
            Toggle(store[S.badgesOn]) { on ->
                store.set(S.badgesOn, value = on)
                if (on && !allowed) Badges.openAccessSettings(context)
            }
        }
        if (store[S.badgesOn]) {
            RowDivider()
            SettingRow(
                "Notification access",
                if (allowed) "Quartz counts notifications per app. It never reads, keeps or sends what they say."
                else "Needed to count notifications. Turn on Quartz badges on the next screen.",
                onClick = { Badges.openAccessSettings(context) },
            ) { Text(if (allowed) "On" else "Off", color = if (allowed) Q.TextDim else Q.Danger, fontSize = 14.sp) }
            RowDivider()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Segmented(store[S.badgeStyle], BadgeStyle.entries, { it.label }) { store.set(S.badgeStyle, value = it) }
            }
            if (store[S.badgeStyle] == BadgeStyle.COUNTER) {
                RowDivider()
                SettingRow("First color change at") {
                    Stepper(store[S.badgeThreshold1], 2..98, format = { "$it+" }) {
                        store.set(S.badgeThreshold1, value = it)
                        if (store[S.badgeThreshold2] <= it) store.set(S.badgeThreshold2, value = it + 1)
                    }
                }
                RowDivider()
                SettingRow("Second color change at") {
                    Stepper(store[S.badgeThreshold2], (store[S.badgeThreshold1] + 1)..99, format = { "$it+" }) { store.set(S.badgeThreshold2, value = it) }
                }
                RowDivider()
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val t1 = store[S.badgeThreshold1]
                    val t2 = store[S.badgeThreshold2]
                    listOf(3, t1, t2).forEach { n -> BadgeSample(n, Badges.color(n, t1, t2)) }
                }
            }
        } else {
            RowDivider()
            BodyText(
                "Off: Quartz never asks for notification access. Counters cap at 99+ and change color at two steps you choose.",
                Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun BadgeSample(n: Int, color: Color) {
    Box(
        Modifier.clip(CircleShape).background(color).padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (n > 99) "99+" else "$n", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
