package com.tim.launcher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.BoxWithConstraints
import com.tim.launcher.settings.CardMode
import com.tim.launcher.settings.Level
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import com.tim.launcher.settings.CardShadowStyle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.time.LocalDate
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.tim.launcher.settings.CardGradient
import com.tim.launcher.settings.CardTint
import com.tim.launcher.settings.S
import com.tim.launcher.settings.SettingsStore
import com.tim.launcher.settings.TopBar
import com.tim.launcher.wallpaper.WallCache
import com.tim.launcher.weather.Weather
import com.tim.launcher.weather.WeatherActivity
import com.tim.launcher.weather.WeatherText
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * Version 2: the card look. The home screen is one rounded card over the wallpaper, which shows around it blurred
 * and tinted. The card's colors, the dock's and the secondary color come from the wallpaper unless you pick your own.
 */

/** How rounded the home card is. */
val CARD_RADIUS = 28.dp

/** How long opening and closing the drawer card take, from first move to the last letter settling. */
const val DRAWER_OPEN_MS = 640
const val DRAWER_CLOSE_MS = 340

/**
 * How far the drawer card has opened, 0 (shut) to 1 (open), read while drawing so nothing recomposes as it moves.
 * Each part of the opening takes its own stretch of it: the dock lifts and becomes the search bar, the card turns
 * black, the tabs slide in from the left one after another, the apps rise in, and the letters ripple in from the
 * right. Closing plays it backwards.
 */
val LocalDrawerProgress = staticCompositionLocalOf<() -> Float> { { 0f } }

/** True while the drawer card is closing: it then shrinks into the home card's top bar instead of playing backwards. */
val LocalDrawerClosing = staticCompositionLocalOf<() -> Boolean> { { false } }

/** Where the home card's top bar is on screen (the drawer card shrinks into it as it closes). */
val LocalCardTopBarRect = staticCompositionLocalOf { Rect.Zero }

/**
 * Room kept free on each side of a card, so it takes only its part of the screen: the home card on one side and the
 * drawer card on the other (unfolded, or a tablet set to show both). None when a card has the screen to itself.
 */
val LocalCardRegion = staticCompositionLocalOf { PaddingValues(0.dp) }

/** Where the home card's dock is on screen (the search bar grows out of it). */
val LocalCardDockRect = staticCompositionLocalOf { Rect.Zero }

/** One part's own 0–1 within the opening: starting at [start], over [length] of it, eased. */
fun phase(p: Float, start: Float, length: Float): Float =
    FastOutSlowInEasing.transform(((p - start) / length).coerceIn(0f, 1f))

/** The card look for this screen, worked out from the settings and the wallpaper. Null: the old look. */
@Immutable
data class CardStyle(
    /** Linear and radial use the first two; corners all four (top left, top right, bottom left, bottom right). */
    val colors: List<Color>,
    val gradient: CardGradient,
    val shadow: Boolean,
    /** The shadow's color: the card's first color, so it glows rather than darkens, as in Lore. */
    val glow: Color,
    val dock: Color,
    val dockBorder: Color?,
    val secondary: Color,
    val topBar: TopBar,
    /** Labels on the card, and the icons and text on the dock. */
    val onCard: Color,
    val onDock: Color,
    /** The drawer card is open beside the home card, with its own search bar: the top bar leaves search out. */
    val searchBeside: Boolean = false,
    /** A dark card (deep colors, light text); its overlay is shaded too. */
    val dark: Boolean = false,
    /** The background overlay: the wallpaper's blurred copy, laid over the card's colors at [overlayAlpha]. */
    val overlay: WallCache.Glass? = null,
    val overlayAlpha: Float = 0f,
) {
    companion object {
        fun of(store: SettingsStore, palette: List<Int>): CardStyle = of(IconRender.saved(store), palette)

        /** The card look from [v]: your saved settings, or a theme's (its preview). */
        fun of(v: IconRender.Values, palette: List<Int>): CardStyle {
            val gradient = v.get(S.cardGradient)
            val dark = when (v.get(S.cardMode)) {
                CardMode.LIGHT -> false
                CardMode.DARK -> true
                CardMode.SYSTEM -> phoneDark
            }
            // Dark: the wallpaper's colors in deep versions (your own picks stay as you chose them)
            val colors = if (v.get(S.cardColorsAuto)) {
                WallPalette.cardColors(palette).map { if (dark) deep(it, 0.12f, 0.30f) else it }
            } else {
                listOf(v.get(S.cardColor1), v.get(S.cardColor2), v.get(S.cardColor3), v.get(S.cardColor4))
            }.map { Color(it) }
            val secondary = Color(if (v.get(S.cardSecondaryAuto)) WallPalette.secondary(palette) else v.get(S.cardSecondary))
            // The dock is the secondary color unless you pick its own (deeper, on a dark card)
            val dock = if (v.get(S.cardDockAuto)) {
                Color(WallPalette.secondary(palette).let { if (dark) deep(it, 0.26f, 0.40f) else it })
            } else {
                Color(v.get(S.cardDockColor))
            }
            // Text is judged on the colors that are actually showing
            val shown = if (gradient == CardGradient.CORNERS) colors else colors.take(2)
            return CardStyle(
                colors = colors,
                gradient = gradient,
                shadow = v.get(S.cardShadow),
                // A glow in the card's own color, or a plain dark shadow
                glow = if (v.get(S.cardShadowStyle) == CardShadowStyle.SHADOW) Color.Black else colors[0],
                dock = dock,
                dockBorder = if (v.get(S.cardDockBorder)) Color(v.get(S.cardDockBorderColor)) else null,
                secondary = secondary,
                // The bar is always there now; an old "Off" shows search
                topBar = v.get(S.topBar).let { if (it == TopBar.OFF) TopBar.SEARCH else it },
                onCard = Ink.on(shown.map { perceived(it) }.average().toFloat()),
                onDock = Ink.on(perceived(dock)),
                dark = dark,
            )
        }

        private fun perceived(c: Color) = sqrt(c.luminance())

        /**
         * Whether the phone is in dark mode, for the card's "As the phone" mode. Kept up to date by the screens
         * that show a card (they read it from their configuration).
         */
        var phoneDark by mutableStateOf(false)

        /** [color] made deep: its lightness squeezed into [low]..[high] (keeping which colors are lighter), a bit less vivid. */
        private fun deep(color: Int, low: Float, high: Float): Int {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            hsl[2] = low + (high - low) * ((hsl[2] - 0.3f) / 0.6f).coerceIn(0f, 1f)
            hsl[1] = hsl[1].coerceAtMost(0.7f)
            return ColorUtils.HSLToColor(hsl)
        }
    }
}

val LocalCardStyle = staticCompositionLocalOf<CardStyle?> { null }

/**
 * The dock's page bubbles: the page you're on in the card's first color and the others in its second, as long as
 * they stand out from each other and from the dock (otherwise the dock's own ink, and a shade of it).
 */
fun CardStyle.pageBubbleColors(): Pair<Color, Color> {
    fun contrast(a: Color, b: Color) = ColorUtils.calculateContrast(a.copy(alpha = 1f).toArgb(), b.copy(alpha = 1f).toArgb())
    val faint = androidx.compose.ui.graphics.lerp(dock, onDock, 0.35f)
    val other = colors[1].takeIf { contrast(it, dock) >= 1.25 } ?: faint
    val selected = colors[0].takeIf { contrast(it, dock) >= 1.35 && contrast(it, other) >= 1.35 } ?: onDock
    return selected to other
}

/** The tint over the blurred wallpaper around the card. */
fun cardTint(tint: CardTint, amount: Float): Color =
    (if (tint == CardTint.DARK) Color.Black else Color.White).copy(alpha = 0.6f * amount)

// ---- Colors from the wallpaper ----

/**
 * The wallpaper's two colors, picked the way Quartz Lore picks a cover's: the primary is its biggest colorful color
 * (vivid ones count for more), the secondary the next one that's a clearly different hue (or, with one color only, its
 * neighbor on the color wheel). Both are kept light enough to read on. Worked out on the phone from a small copy.
 */
object WallPalette {
    private const val SAVED = "card.palette"
    private val fallback = listOf(0xFFB9A6F2.toInt(), 0xFF7A5BD6.toInt())

    /**
     * The wallpaper's colors as last worked out, for what's drawn away from the home screen (minimal icons' plates
     * are the secondary color). Null until they're first read or worked out.
     */
    var current by mutableStateOf<List<Int>?>(null)
        private set

    fun of(bitmap: Bitmap): List<Int> {
        val swatches = Palette.from(bitmap).maximumColorCount(24).clearFilters().generate().swatches
        val colorful = swatches.filter { it.hsl[1] > 0.22f && it.hsl[2] in 0.18f..0.92f }
        if (colorful.isEmpty()) {
            // A black, white or gray wallpaper: its biggest shade, and a darker one
            val main = swatches.maxByOrNull { it.population }?.rgb ?: return fallback
            val primary = readable(main, 0.55f, 0.78f)
            return listOf(primary, readable(main, 0.3f, 0.42f))
        }
        val total = colorful.sumOf { it.population }.toFloat()
        val primary = colorful.maxBy { it.population * (0.4f + it.hsl[1]) }
        val second = colorful.filter { it !== primary }.maxByOrNull { swatch ->
            val distance = hueDistance(swatch.hsl[0], primary.hsl[0]) / 180f
            sqrt(swatch.population / total) * (0.15f + distance) * (0.4f + swatch.hsl[1])
        }
        val secondHue = second?.takeIf { hueDistance(it.hsl[0], primary.hsl[0]) > 25f }?.rgb
        return pair(primary.rgb, secondHue)
    }

    /** Android's own reading of a wallpaper that isn't Quartz's, made into the same two colors. */
    fun ofSystem(context: Context): List<Int>? = runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.let { w ->
            val primary = w.primaryColor.toArgb()
            val other = listOfNotNull(w.secondaryColor, w.tertiaryColor).map { it.toArgb() }
                .firstOrNull { hueDistance(hue(it), hue(primary)) > 25f }
            pair(primary, other)
        }
    }.getOrNull()

    private fun pair(primary: Int, second: Int?): List<Int> {
        val p = readable(primary, 0.55f, 0.78f)
        val s = if (second != null) {
            readable(second, 0.45f, 0.7f)
        } else {
            // One color only: its neighbor on the color wheel
            val hsl = FloatArray(3).also { ColorUtils.colorToHSL(p, it) }
            hsl[0] = (hsl[0] + 320f) % 360f
            hsl[1] = hsl[1].coerceAtLeast(0.7f)
            hsl[2] = 0.55f
            ColorUtils.HSLToColor(hsl)
        }
        return listOf(p or (0xFF shl 24), s or (0xFF shl 24))
    }

    /** The primary and secondary color, from what [of] gave (or a soft purple before there's anything). */
    fun primary(colors: List<Int>): Int = colors.getOrNull(0) ?: fallback[0]
    fun secondary(colors: List<Int>): Int = colors.getOrNull(1) ?: fallback[1]

    /**
     * The card's four colors from the two, as Lore blends its card: from the primary toward the secondary (linear and
     * radial use the first two; corners all four, top left to bottom right).
     */
    fun cardColors(colors: List<Int>): List<Int> {
        val p = primary(colors)
        val s = secondary(colors)
        return listOf(p, ColorUtils.blendARGB(p, s, 0.55f), ColorUtils.blendARGB(p, s, 0.3f), ColorUtils.blendARGB(p, s, 0.8f))
    }

    fun readable(color: Int, minLight: Float, maxLight: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[2] = hsl[2].coerceIn(minLight, maxLight)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun hue(c: Int): Float = FloatArray(3).also { ColorUtils.colorToHSL(c, it) }[0]

    private fun hueDistance(a: Float, b: Float): Float {
        val d = abs(a - b) % 360f
        return if (d > 180f) 360f - d else d
    }

    /** Kept, so the card has its colors from the first frame after Quartz starts. */
    fun saved(context: Context): List<Int>? = Prefs.get(context).getString(SAVED, null)
        ?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }
        ?.also { if (current == null) current = it }

    fun save(context: Context, colors: List<Int>) {
        if (colors.size == 2 && colors != current) current = colors
        Prefs.get(context).edit().putString(SAVED, colors.joinToString(",")).apply()
    }
}

// ---- Drawing ----

/** The card's own colors: a linear or radial gradient, or four corners blending into each other. */
fun Modifier.cardFill(style: CardStyle): Modifier = drawWithCache {
    val c = style.colors
    val brush = when (style.gradient) {
        // Top to bottom, as Lore's card
        CardGradient.LINEAR -> Brush.verticalGradient(listOf(c[0], c[1]))
        CardGradient.RADIAL -> Brush.radialGradient(listOf(c[0], c[1]), center = Offset(size.width / 2f, size.height / 2f), radius = size.maxDimension * 0.75f)
        CardGradient.CORNERS -> null
    }
    val corners = if (brush == null) Corners.image(c.map { it.toArgb() }) else null
    val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
    onDrawBehind {
        if (brush != null) drawRect(brush)
        if (corners != null) drawImage(corners, dstSize = dst, filterQuality = FilterQuality.Low)
    }
}

/** How much of the wallpaper the background overlay shows, as in Lore: Off is all of it, Most a little. */
fun overlayAlpha(opacity: Level): Float = when (opacity) {
    Level.OFF -> 1f
    Level.SOME -> 0.7f
    Level.MORE -> 0.48f
    Level.MOST -> 0.3f
}

/**
 * Lore's background overlay on the card: the wallpaper's blurred copy over the card's colors, lined up with the
 * wallpaper behind (so it reads as the wallpaper showing through), at [CardStyle.overlayAlpha]. Goes after
 * [cardFill]. Changes of strength fade.
 */
@Composable
fun Modifier.cardOverlay(style: CardStyle): Modifier {
    val glass = style.overlay
    // (Read while drawing, so the fade doesn't recompose the card every frame)
    val shown = animateFloatAsState(if (glass != null) style.overlayAlpha else 0f, tween(500), label = "overlay")
    // The copy being shown, kept after the overlay is turned off so it can fade out
    val current = remember(glass) { glass?.let { it.bitmap.asImageBitmap() to it } }
    val kept = remember { arrayOfNulls<Pair<ImageBitmap, WallCache.Glass>>(1) }
    if (current != null) kept[0] = current
    val drawn = kept[0] ?: return this
    // Where the card is in the window, so the copy lines up with the wallpaper behind (redrawn when it moves)
    var at by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { at = it.positionInWindow() }
        .drawBehind {
            val a = shown.value
            if (a > 0f) {
                drawImage(
                    drawn.first,
                    dstOffset = IntOffset((-at.x).roundToInt(), (-at.y).roundToInt()),
                    dstSize = IntSize(drawn.second.screenW, drawn.second.screenH),
                    alpha = a,
                    filterQuality = FilterQuality.Low,
                )
                // On a dark card the wallpaper showing through is shaded as much as it shows, so it stays dark
                if (style.dark) drawRect(Color.Black, alpha = a * 0.55f)
            }
        }
}

/** Four corner colors blended across a small grid, scaled up smoothly (it's soft enough not to need more). */
private object Corners {
    private var key: List<Int>? = null
    private var image: ImageBitmap? = null

    @Synchronized
    fun image(colors: List<Int>): ImageBitmap {
        image?.let { if (key == colors) return it }
        val n = 48
        val px = IntArray(n * n)
        for (y in 0 until n) {
            val v = y / (n - 1f)
            for (x in 0 until n) {
                val u = x / (n - 1f)
                val top = ColorUtils.blendARGB(colors[0], colors[1], u)
                val bottom = ColorUtils.blendARGB(colors[2], colors[3], u)
                px[y * n + x] = ColorUtils.blendARGB(top, bottom, v)
            }
        }
        val made = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
        key = colors
        image = made
        return made
    }
}

/** Behind the card: the wallpaper, blurred (when [glass] is one), under the tint. */
@Composable
fun CardBackdrop(glass: WallCache.Glass?, tint: Color) {
    val image = remember(glass) { glass?.bitmap?.asImageBitmap() }
    Box(
        Modifier.fillMaxSize().drawBehind {
            if (image != null) {
                drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
            }
            drawRect(tint)
        },
    )
}

/**
 * Settings and the weather page come and go by their own animation over the home screen, not Android's: Android's
 * moves the home screen out of the way while the new screen comes in (and back), showing the bare wallpaper
 * meanwhile. Call in onCreate, and again after finishing.
 */
@Suppress("DEPRECATION")
fun android.app.Activity.quietTransitions() {
    if (android.os.Build.VERSION.SDK_INT >= 34) {
        overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
        overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
        overridePendingTransition(0, 0)
    }
}

/**
 * What's around the card on Settings and the weather page, the same as on the home screen: the wallpaper blurred as
 * much as you chose, under your light or dark tint. (With another app's wallpaper, which Quartz can't draw, the
 * frosted home screen behind shows under the tint instead.)
 */
@Composable
fun CardSurround() {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val active = remember { WallCache.isActive(context) }
    val blur = store[S.cardBlur].amount
    val tint = cardTint(store[S.cardTint], store[S.cardTintLevel].amount)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val gen = WallCache.generation
        // (Unblurred, it's the full-size copy, so it's as sharp as the home screen's)
        val glass = remember(gen, blur, active, w, h) {
            if (active) WallCache.glass(context, w, h, blur, full = blur == 0f)?.takeIf { it.blurred == (blur > 0f) } else null
        }
        CardBackdrop(glass, tint)
    }
}

/**
 * The black bar across the top of the card: search, the weather, or both. Tapping the weather opens the weather
 * page; tapping search opens the drawer ready to type.
 */
@Composable
fun CardTopBar(bar: TopBar, onSearch: () -> Unit, onBounds: (Rect) -> Unit = {}, searchBeside: Boolean = false) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    // Beside the drawer card its search bar is right there, so this bar doesn't show a second one.
    // (Set to search only, it shows the date instead: nothing to look up, nothing leaves the phone.)
    val search = bar.search && !searchBeside
    val weather = bar.weather
    val words = store[S.topBarWords].trim().takeIf { bar.words && it.isNotEmpty() }
    val today by produceState(LocalDate.now()) {
        while (true) {
            val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((next - System.currentTimeMillis()).coerceAtLeast(1_000L) + 1_000L)
            value = LocalDate.now()
        }
    }
    val font = labelFont()
    val now = Weather.now
    val unit = store[S.weatherUnits]
    val temps = now?.let { "${WeatherText.temp(it.lowC, unit)}/${WeatherText.temp(it.highC, unit)}" } ?: "--°/--°"
    val place = now?.place ?: "Weather"
    val big = 20.sp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp)
            .height(56.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .then(
                when {
                    weather -> Modifier.clickable { WeatherActivity.open(context) }
                    search -> Modifier.clickable(onClick = onSearch)
                    else -> Modifier
                },
            )
            .padding(start = 20.dp, end = if (search) 8.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            weather -> {
                // Place and temperatures together on the left (the search icon, if any, right at the end)
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(place, color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(14.dp))
                    Text(temps, color = Color.White, fontSize = big, fontWeight = if (search) FontWeight.Normal else FontWeight.Bold, fontFamily = font, maxLines = 1)
                }
            }
            words != null -> {
                // A short line stays big; a longer one (a quote) gets smaller and can take two lines
                val long = words.length > 26
                Text(
                    words,
                    color = Color.White,
                    fontSize = if (long) 15.sp else big,
                    lineHeight = if (long) 18.sp else big * 1.2f,
                    fontWeight = if (long) FontWeight.Medium else FontWeight.Bold,
                    fontFamily = font,
                    maxLines = if (long) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            // Search only, unless the drawer's search is right beside it
            search && !bar.date && !bar.words -> Text("Search", color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font, modifier = Modifier.weight(1f))
            // The date (also your own words before you've written any, and search only beside the drawer)
            else -> Text(
                today.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
        }
        if (search) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = "Search",
                tint = Color.White,
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onSearch).padding(8.dp),
            )
        }
    }
}
