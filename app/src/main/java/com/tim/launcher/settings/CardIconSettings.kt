package com.tim.launcher.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tim.launcher.AppEntry
import com.tim.launcher.CardStyle
import com.tim.launcher.FolderGrid
import com.tim.launcher.FolderTile
import com.tim.launcher.IconPacks
import com.tim.launcher.IconRender
import com.tim.launcher.IconSlot
import com.tim.launcher.LocalIconSlot
import com.tim.launcher.LocalLabelColor
import com.tim.launcher.StyledIcon
import com.tim.launcher.WallPalette
import com.tim.launcher.cardFill
import com.tim.launcher.ui.Dropdown
import com.tim.launcher.ui.GlassPanel
import com.tim.launcher.ui.Q
import com.tim.launcher.ui.RowDivider
import com.tim.launcher.ui.ScreenTitle
import com.tim.launcher.ui.SectionLabel
import com.tim.launcher.ui.SettingRow
import com.tim.launcher.ui.Segmented
import com.tim.launcher.ui.Stepper
import com.tim.launcher.ui.SliderRow
import com.tim.launcher.ui.Toggle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Settings › Icons and folders: one look for every app icon on the card (home screen, dock and drawer), its border,
 * what folders look like, and notification badges. Changes show on your icons straight away.
 */
@Composable
fun CardIconSettings(ctx: SettingsContext) {
    val store = ctx.store
    val context = LocalContext.current
    // The wallpaper's colors (minimal icons' plates are its secondary color)
    val palette = remember { WallPalette.saved(context) ?: emptyList() }
    val packs by produceState(emptyList<IconPacks.Pack>()) { value = withContext(Dispatchers.IO) { IconPacks.installed(context) } }
    var open by remember { mutableStateOf<String?>(null) }
    fun toggle(id: String) {
        open = if (open == id) null else id
    }
    val look = store[S.cardIconLook]

    ScreenScaffold(ctx, pinned = {
        ScreenTitle("Icons and folders", "How your apps and folders look on the card, the dock and in the drawer")
        IconsOnCardPreview(store, palette, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp))
    }) {
        SectionLabel("Icons")
        GlassPanel {
            LabeledSegmented("Look", look, IconLook.entries, { it.label }) { store.set(S.cardIconLook, value = it) }
            Text(
                when (look) {
                    IconLook.SHAPE -> "Every app's icon cut to one shape."
                    IconLook.STANDARD -> "Each icon as its app drew it."
                    IconLook.MINIMAL -> "Each icon in one color, on a solid plate in your shape."
                    IconLook.PACK -> "Icons from an icon pack. Apps the pack doesn't cover keep their own icon, in the pack's frame if it has one."
                },
                color = Q.TextDim,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            )
            if (look == IconLook.SHAPE || look == IconLook.MINIMAL) {
                RowDivider()
                SettingRow("Shape") {
                    Dropdown(store[S.cardIconShape].let { if (it == IconShape.SYSTEM) IconShape.SQUIRCLE else it }, IconShape.entries - IconShape.SYSTEM, { it.label }) {
                        store.set(S.cardIconShape, value = it)
                    }
                }
            }
            if (look == IconLook.MINIMAL) {
                RowDivider()
                val auto = store[S.cardMinimalAuto]
                SettingRow("Plate in the secondary color", "Turn off to pick your own") {
                    Toggle(auto) {
                        if (!it) store.set(S.cardMinimalColor, value = IconRender.minimalColor(IconRender.saved(store)))
                        store.set(S.cardMinimalAuto, value = it)
                    }
                }
                if (!auto) ColorEditor("Plate color", store[S.cardMinimalColor], open == "plate", { toggle("plate") }) { store.set(S.cardMinimalColor, value = it) }
            }
            if (look == IconLook.PACK) {
                RowDivider()
                val options = listOf("") + packs.map { it.pkg }
                fun label(pkg: String) = if (pkg.isEmpty()) "None chosen" else packs.firstOrNull { it.pkg == pkg }?.label ?: pkg
                SettingRow("Icon pack") {
                    Dropdown(store[S.iconPackHome], options, { label(it) }) {
                        if (it != store[S.iconPackHome]) {
                            store.set(S.iconPackHome, value = it)
                            // Let go of the old pack and what was drawn from it
                            IconRender.clear()
                        }
                    }
                }
                if (packs.isEmpty()) {
                    RowDivider()
                    SettingRow("Get icon packs", "Any pack made for Nova, Lawnchair or similar launchers works. Opens the Play Store.", onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=icon%20pack&c=apps")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    })
                }
            }
        }

        SectionLabel("Border")
        GlassPanel {
            val border = store[S.cardIconBorder]
            SettingRow("Border", "Around every icon, and folders too") { Toggle(border) { store.set(S.cardIconBorder, value = it) } }
            if (border) {
                RowDivider()
                LabeledSegmented("Thickness", store[S.cardIconBorderWidth], BorderWidth.entries, { it.label }) { store.set(S.cardIconBorderWidth, value = it) }
                ColorEditor("Border color", store[S.cardIconBorderColor], open == "border", { toggle("border") }, alpha = true) {
                    store.set(S.cardIconBorderColor, value = it)
                }
            }
        }

        SectionLabel("Folders")
        GlassPanel {
            val mode = store[S.cardFolderMode]
            LabeledSegmented("Folder color", mode, FolderColorMode.entries, { it.label }) { store.set(S.cardFolderMode, value = it) }
            if (mode == FolderColorMode.COLOR) {
                ColorEditor("Color for every folder", store[S.cardFolderColor], open == "folder", { toggle("folder") }) { store.set(S.cardFolderColor, value = it) }
            }
            Text(
                "A folder can have its own color too: open it, then tap ⋯ › Color.",
                color = Q.TextDim,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
            )
        }

        Spacer(Modifier.height(10.dp))
        GlassPanel {
            SettingRow("Make a folder", "Drag an app onto another and hold for a moment", enabled = false)
            RowDivider()
            SettingRow("Folder icon") {
                Dropdown(store[S.folderIcon], FolderIcon.entries, { it.label }) { store.set(S.folderIcon, value = it) }
            }
            RowDivider()
            SettingRow("Opens as") {
                Dropdown(store[S.folderOpen], FolderOpen.entries, { it.label }) { store.set(S.folderOpen, value = it) }
            }
            when (store[S.folderOpen]) {
                FolderOpen.ROW -> {
                    RowDivider()
                    SettingRow("Row direction") {
                        Dropdown(store[S.folderRow], RowDirection.entries, { it.label }) { store.set(S.folderRow, value = it) }
                    }
                }
                else -> {
                    RowDivider()
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        Text("Show apps as", color = Q.Text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
                        Segmented(store[S.folderView], FolderView.entries, { it.label }) { store.set(S.folderView, value = it) }
                    }
                    if (store[S.folderView] == FolderView.GRID) {
                        RowDivider()
                        SettingRow("Grid size", "Columns in an open folder; sets how wide it is") {
                            Stepper(store[S.folderCols], 2..6) { store.set(S.folderCols, value = it) }
                        }
                    }
                }
            }
            if (ctx.type == DeviceType.FOLDABLE) {
                RowDivider()
                SettingRow("Unfolded", "Folders open within the half of the screen they're on", enabled = false)
            }
        }

        SectionLabel("Icon sizes")
        GlassPanel {
            val home = store[S.iconSize, ctx.editing]
            SliderRow(
                if (ctx.type.screens.size > 1) "Home screen (${ctx.editing.label.lowercase()})" else "Home screen",
                home, 0.7f..1.5f, "${(home * 100).roundToInt()}%",
            ) { store.set(S.iconSize, ctx.editing, (it * 20).roundToInt() / 20f) }
            val dock = store[S.dockIconSize]
            SliderRow("Dock", dock, 0.7f..1.5f, "${(dock * 100).roundToInt()}%") { store.set(S.dockIconSize, value = (it * 20).roundToInt() / 20f) }
            val drawer = store[S.drawerIconSize]
            SliderRow("App drawer", drawer, 0.7f..1.5f, "${(drawer * 100).roundToInt()}%") { store.set(S.drawerIconSize, value = (it * 20).roundToInt() / 20f) }
        }

        BadgesSection(ctx)
    }
}

/** A piece of the card with a few of your apps and a folder on it, and the dock below, in the look as it's set. */
@Composable
internal fun IconsOnCardPreview(store: SettingsStore, palette: List<Int>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val apps by produceState(emptyList<AppEntry>()) { value = withContext(Dispatchers.IO) { sampleApps(context, 6) } }
    val card = CardStyle.of(store, palette)
    val spec = IconRender.specFor(store, IconSlot.HOME)
    val folderSpec = IconRender.folderSpec(spec, store, null)
    val icon = 46.dp
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .cardFill(card)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CompositionLocalProvider(LocalLabelColor provides card.onCard, LocalIconSlot provides IconSlot.HOME) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                apps.take(3).forEach { StyledIcon(it, icon, contentDescription = it.label, spec = spec) }
                if (apps.size >= 4) {
                    FolderTile(folderSpec, icon) { _, inset -> FolderGrid(2, apps.reversed().take(4), icon * (1f - 2 * inset), spec) }
                }
            }
            // The dock: a pill in its own color, as on the home card
            if (apps.size >= 3) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(card.dock)
                        .then(card.dockBorder?.let { Modifier.border(2.dp, it, RoundedCornerShape(50)) } ?: Modifier)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    apps.drop(3).take(3).forEach { StyledIcon(it, 38.dp, contentDescription = it.label, spec = spec) }
                }
            } else {
                Box(Modifier.height(52.dp))
            }
        }
    }
}
