package com.tim.launcher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tim.launcher.CardBackdrop
import com.tim.launcher.CardStyle
import com.tim.launcher.WallPalette
import com.tim.launcher.cardFill
import com.tim.launcher.cardTint
import com.tim.launcher.ui.Dropdown
import com.tim.launcher.ui.GlassPanel
import com.tim.launcher.ui.Q
import com.tim.launcher.ui.RowDivider
import com.tim.launcher.ui.ScreenTitle
import com.tim.launcher.ui.SectionLabel
import com.tim.launcher.ui.Segmented
import com.tim.launcher.ui.SettingRow
import com.tim.launcher.ui.Toggle
import com.tim.launcher.wallpaper.WallCache

/**
 * Settings › Home card: the card your home screen sits on, the wallpaper around it, the dock and the top bar. Colors
 * come from the wallpaper until you turn that off; then they start from what the wallpaper gave, to change from there.
 */
@Composable
fun CardSettings(ctx: SettingsContext) {
    val store = ctx.store
    val context = LocalContext.current
    // The wallpaper's colors, read here too (the home screen, underneath, isn't updating while Settings is open)
    val quartzWallpaper = remember { WallCache.isActive(context) }
    val dm = context.resources.displayMetrics
    val gen = WallCache.generation
    val sharp = remember(gen) {
        if (quartzWallpaper) WallCache.glass(context, dm.widthPixels, dm.heightPixels, 0f)?.takeIf { !it.blurred } else null
    }
    val palette by produceState(WallPalette.saved(context) ?: emptyList(), sharp?.bitmap) {
        val made = withContext(Dispatchers.Default) {
            runCatching { sharp?.bitmap?.let { WallPalette.of(it) } ?: if (!quartzWallpaper) WallPalette.ofSystem(context) else null }.getOrNull()
        }
        if (made != null) value = made
    }
    var open by remember { mutableStateOf<String?>(null) }
    fun toggle(id: String) {
        open = if (open == id) null else id
    }
    val autoCard = WallPalette.cardColors(palette)
    val secondary = WallPalette.secondary(palette)

    ScreenScaffold(ctx, pinned = {
        ScreenTitle("Home card", "The card your home screen sits on, the wallpaper around it, and the dock")
        CardPreview(store, palette, Modifier.padding(top = 14.dp, bottom = 6.dp))
    }) {
        SectionLabel("Around the card")
        GlassPanel {
            LabeledSegmented("Tint", store[S.cardTint], CardTint.entries, { it.label }) { store.set(S.cardTint, value = it) }
            RowDivider()
            LabeledSegmented("How much tint", store[S.cardTintLevel], Level.entries, { it.label }) { store.set(S.cardTintLevel, value = it) }
            RowDivider()
            LabeledSegmented("Blur", store[S.cardBlur], Level.entries, { it.label }) { store.set(S.cardBlur, value = it) }
            if (!quartzWallpaper) {
                Text(
                    "Blur works with Quartz's own wallpaper (Settings › Wallpaper). With another app's, the tint still shows.",
                    color = Q.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                )
            }
            RowDivider()
            SettingRow("Drop shadow", "Under the card") { Toggle(store[S.cardShadow]) { store.set(S.cardShadow, value = it) } }
            if (store[S.cardShadow]) {
                LabeledSegmented("Shadow", store[S.cardShadowStyle], CardShadowStyle.entries, {
                    if (it == CardShadowStyle.GLOW) "Glow (the card's color)" else "Shadow (dark)"
                }) { store.set(S.cardShadowStyle, value = it) }
            }
        }

        SectionLabel("Background overlay")
        GlassPanel {
            val on = store[S.cardOverlay]
            SettingRow("Background overlay", "The wallpaper shows through the card's colors, as in Lore") {
                Toggle(on) { store.set(S.cardOverlay, value = it) }
            }
            if (on) {
                RowDivider()
                LabeledSegmented("Blur", store[S.cardOverlayBlur], Level.entries, { it.label }) { store.set(S.cardOverlayBlur, value = it) }
                RowDivider()
                LabeledSegmented("Opacity", store[S.cardOverlayOpacity], Level.entries, { it.label }) { store.set(S.cardOverlayOpacity, value = it) }
                Text(
                    if (quartzWallpaper) "Off shows all of the wallpaper over the colors; Most only a little of it."
                    else "The overlay needs Quartz's own wallpaper (Settings › Wallpaper).",
                    color = Q.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                )
            }
        }

        SectionLabel("Card colors")
        GlassPanel {
            LabeledSegmented("Mode", store[S.cardMode], CardMode.entries, { it.label }) { store.set(S.cardMode, value = it) }
            Text(
                "Dark turns the wallpaper's colors (and the dock's) deep, with light text. Colors you pick yourself stay as you chose them.",
                color = Q.TextDim,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            )
            RowDivider()
            val auto = store[S.cardColorsAuto]
            SettingRow("From the wallpaper", "Turn off to pick your own, starting from these") {
                Toggle(auto) {
                    if (!it) {
                        // Start from what the wallpaper gave, so nothing jumps
                        store.set(S.cardColor1, value = autoCard[0])
                        store.set(S.cardColor2, value = autoCard[1])
                        store.set(S.cardColor3, value = autoCard[2])
                        store.set(S.cardColor4, value = autoCard[3])
                    }
                    store.set(S.cardColorsAuto, value = it)
                }
            }
            RowDivider()
            val gradient = store[S.cardGradient]
            LabeledSegmented("Blend", gradient, CardGradient.entries, { it.label }) { store.set(S.cardGradient, value = it) }
            if (!auto) {
                val names = when (gradient) {
                    CardGradient.LINEAR -> listOf("Start", "End")
                    CardGradient.RADIAL -> listOf("Center", "Edge")
                    CardGradient.CORNERS -> listOf("Top left", "Top right", "Bottom left", "Bottom right")
                }
                val settings = listOf(S.cardColor1, S.cardColor2, S.cardColor3, S.cardColor4)
                names.forEachIndexed { i, name ->
                    ColorEditor(name, store[settings[i]], open == "card$i", { toggle("card$i") }) { store.set(settings[i], value = it) }
                }
            }
        }

        SectionLabel("Dock")
        GlassPanel {
            val auto = store[S.cardDockAuto]
            SettingRow("Color from the wallpaper", "The secondary color") {
                Toggle(auto) {
                    if (!it) store.set(S.cardDockColor, value = secondary)
                    store.set(S.cardDockAuto, value = it)
                }
            }
            if (!auto) ColorEditor("Dock color", store[S.cardDockColor], open == "dock", { toggle("dock") }) { store.set(S.cardDockColor, value = it) }
            RowDivider()
            SettingRow("Border") { Toggle(store[S.cardDockBorder]) { store.set(S.cardDockBorder, value = it) } }
            if (store[S.cardDockBorder]) {
                ColorEditor("Border color", store[S.cardDockBorderColor], open == "border", { toggle("border") }) {
                    store.set(S.cardDockBorderColor, value = it)
                }
            }
        }

        SectionLabel("Secondary color")
        GlassPanel {
            val auto = store[S.cardSecondaryAuto]
            SettingRow("From the wallpaper", "The dock, minimal icons, and the drawer's chosen tab") {
                Toggle(auto) {
                    if (!it) store.set(S.cardSecondary, value = secondary)
                    store.set(S.cardSecondaryAuto, value = it)
                }
            }
            if (!auto) ColorEditor("Secondary color", store[S.cardSecondary], open == "secondary", { toggle("secondary") }) { store.set(S.cardSecondary, value = it) }
        }

        // Unfolded, or a tablet: the drawer card beside the home card
        if (ctx.type == DeviceType.FOLDABLE || ctx.type == DeviceType.TABLET) {
            val foldable = ctx.type == DeviceType.FOLDABLE
            val key = if (foldable) S.cardSplitUnfolded else S.cardSplitTablet
            SectionLabel("Side by side")
            GlassPanel {
                SettingRow(
                    "Drawer beside the home card",
                    if (foldable) "Unfolded, your apps stay open on one side and your home screen is on the other" else "Held sideways, your apps stay open on one side and your home screen is on the other",
                ) { Toggle(store[key]) { store.set(key, value = it) } }
                if (store[key]) {
                    RowDivider()
                    LabeledSegmented("Home card on the", store[S.coverSide], CoverSide.entries, { if (it == CoverSide.LEFT) "Left" else "Right" }) {
                        store.set(S.coverSide, value = it)
                    }
                }
            }
        }

        SectionLabel("Top bar")
        GlassPanel {
            val bar = store[S.topBar].let { if (it == TopBar.OFF) TopBar.SEARCH else it }
            SettingRow("Shows", "Across the top of the card, on every page") {
                Dropdown(bar, TopBar.entries - TopBar.OFF, { it.label }) {
                    store.set(S.topBar, value = it)
                }
            }
            if (bar.words) {
                RowDivider()
                // Kept here while typing; saved as you go
                var words by remember { mutableStateOf(store[S.topBarWords]) }
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text("Your words", color = Q.Text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
                    OutlinedTextField(
                        value = words,
                        onValueChange = {
                            words = it.take(90).replace('\n', ' ')
                            store.set(S.topBarWords, value = words)
                        },
                        placeholder = { Text("A quote, a reminder, anything") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Short words show big; longer ones get smaller and can take two lines. Left empty, the bar shows the date.",
                        color = Q.TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            if (bar.date || (bar.search && !bar.weather && !bar.words)) {
                Text(
                    if (bar.date) "The date needs nothing from the internet." else "Unfolded, with the drawer beside the home card, search-only shows the date (the drawer has the search).",
                    color = Q.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                )
            }
        }
    }
}

@Composable
internal fun <T> LabeledSegmented(title: String, selected: T, options: List<T>, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, color = Q.Text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        Segmented(selected, options, label, onSelect = onSelect)
    }
}

/** A small home screen in the card look, shaped like this screen: the tinted wallpaper, the card, top bar and dock. */
@Composable
internal fun CardPreview(store: SettingsStore, palette: List<Int>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val aspect = (config.screenWidthDp.toFloat() / config.screenHeightDp.coerceAtLeast(1)).coerceIn(0.4f, 1.6f)
    val blur = store[S.cardBlur].amount
    val gen = WallCache.generation
    val dm = context.resources.displayMetrics
    val glass = remember(gen, blur) {
        if (WallCache.isActive(context)) WallCache.glass(context, dm.widthPixels, dm.heightPixels, blur) else null
    }
    val card = CardStyle.of(store, palette)
    val tint = cardTint(store[S.cardTint], store[S.cardTintLevel].amount)
    // The background overlay, as on the home card (here simply laid across the little card)
    val overlayBlur = store[S.cardOverlayBlur].amount
    val overlay = remember(gen, overlayBlur, store[S.cardOverlay]) {
        if (store[S.cardOverlay] && WallCache.isActive(context)) WallCache.glass(context, dm.widthPixels, dm.heightPixels, overlayBlur)?.takeIf { it.blurred == (overlayBlur > 0f) } else null
    }
    val overlayImage = remember(overlay) { overlay?.bitmap?.asImageBitmap() }
    val overlayShown by androidx.compose.animation.core.animateFloatAsState(
        if (overlayImage != null) com.tim.launcher.overlayAlpha(store[S.cardOverlayOpacity]) else 0f, label = "overlay",
    )
    Box(modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxHeight().aspectRatio(aspect).clip(RoundedCornerShape(16.dp)).background(Color(0xFF15141C))) {
            CardBackdrop(glass, tint)
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .then(if (card.shadow) Modifier.shadow(10.dp, shape, clip = false, ambientColor = card.glow, spotColor = card.glow) else Modifier)
                    .clip(shape)
                    .cardFill(card)
                    .drawBehind {
                        if (overlayImage != null && overlayShown > 0f) {
                            drawImage(
                                overlayImage,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                alpha = overlayShown,
                                filterQuality = FilterQuality.Low,
                            )
                            // (Shaded on a dark card, as on the home card)
                            if (card.dark) drawRect(androidx.compose.ui.graphics.Color.Black, alpha = overlayShown * 0.55f)
                        }
                    },
            ) {
                Column(Modifier.fillMaxSize().padding(6.dp)) {
                    if (card.topBar != TopBar.OFF) {
                        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(5.dp)).background(Color.Black))
                    }
                    Box(Modifier.weight(1f))
                    Row(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(card.dock)
                            .then(card.dockBorder?.let { Modifier.border(1.dp, it, RoundedCornerShape(50)) } ?: Modifier)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        repeat(4) { Box(Modifier.size(12.dp).clip(CircleShape).background(card.onDock.copy(alpha = 0.85f))) }
                    }
                }
            }
        }
    }
}
