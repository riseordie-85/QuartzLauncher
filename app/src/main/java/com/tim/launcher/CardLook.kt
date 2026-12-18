package com.tim.launcher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * Version 2: the card look. The home screen is one rounded card over the wallpaper, which shows around it blurred
 * and tinted. The card's colors, the dock's and the secondary color come from the wallpaper unless you pick your own.
 */

/** How rounded the home card is. */
val CARD_RADIUS = 28.dp

/** The card look for this screen, worked out from the settings and the wallpaper. Null: the old look. */
@Immutable
data class CardStyle(
    /** Linear and radial use the first two; corners all four (top left, top right, bottom left, bottom right). */
    val colors: List<Color>,
    val gradient: CardGradient,
    val shadow: Boolean,
    val dock: Color,
    val dockBorder: Color?,
    val secondary: Color,
    val topBar: TopBar,
    /** Labels on the card, and the icons and text on the dock. */
    val onCard: Color,
    val onDock: Color,
) {
    companion object {
        fun of(store: SettingsStore, palette: List<Int>): CardStyle {
            val p = WallPalette.padded(palette)
            val gradient = store[S.cardGradient]
            val colors = if (store[S.cardColorsAuto]) {
                listOf(p[0], p[2], p[3], WallPalette.shade(p[0]))
            } else {
                listOf(store[S.cardColor1], store[S.cardColor2], store[S.cardColor3], store[S.cardColor4])
            }.map { Color(it) }
            // The secondary color is the wallpaper's most vivid one (kept apart from the dock's)
            val secondary = Color(if (store[S.cardSecondaryAuto]) WallPalette.accent(palette) else store[S.cardSecondary])
            val dock = if (store[S.cardDockAuto]) Color(p[1]) else Color(store[S.cardDockColor])
            // Text is judged on the colors that are actually showing
            val shown = if (gradient == CardGradient.CORNERS) colors else colors.take(2)
            return CardStyle(
                colors = colors,
                gradient = gradient,
                shadow = store[S.cardShadow],
                dock = dock,
                dockBorder = if (store[S.cardDockBorder]) Color(store[S.cardDockBorderColor]) else null,
                secondary = secondary,
                topBar = store[S.topBar],
                onCard = Ink.on(shown.map { perceived(it) }.average().toFloat()),
                onDock = Ink.on(perceived(dock)),
            )
        }

        private fun perceived(c: Color) = sqrt(c.luminance())
    }
}

val LocalCardStyle = staticCompositionLocalOf<CardStyle?> { null }

/** The tint over the blurred wallpaper around the card. */
fun cardTint(tint: CardTint, amount: Float): Color =
    (if (tint == CardTint.DARK) Color.Black else Color.White).copy(alpha = 0.6f * amount)

// ---- Colors from the wallpaper ----

/**
 * The wallpaper's main colors, most of the picture first, each clearly different from the ones before: the first
 * leads the card and the second is the dock. A fifth, its most vivid color, is the secondary color. Worked out on the
 * phone from a small copy.
 */
object WallPalette {
    private const val SAVED = "card.palette"
    private val fallback = listOf(0xFF3A2F5C.toInt(), 0xFF8C6CFF.toInt(), 0xFF22304F.toInt(), 0xFF5B3A6E.toInt())

    fun of(bitmap: Bitmap): List<Int> {
        val palette = Palette.from(bitmap).maximumColorCount(24).clearFilters().generate()
        val swatches = palette.swatches.sortedByDescending { it.population }.map { it.rgb or (0xFF shl 24) }
        val picked = ArrayList<Int>()
        for (c in swatches) if (picked.none { distance(it, c) < 0.16f }) picked += c
        val main = padded(picked)
        val vivid = listOfNotNull(palette.vibrantSwatch, palette.lightVibrantSwatch, palette.darkVibrantSwatch, palette.mutedSwatch)
            .map { it.rgb or (0xFF shl 24) } + swatches.sortedByDescending { saturation(it) }
        return main + (vivid.firstOrNull { distance(it, main[1]) >= 0.16f } ?: shade(main[1], 0.4f))
    }

    /** The secondary color: the fifth color when there is one, else the most vivid of the four, apart from the dock's. */
    fun accent(colors: List<Int>): Int {
        colors.getOrNull(4)?.let { return it }
        val p = padded(colors)
        return p.drop(2).maxByOrNull { saturation(it) }?.takeIf { distance(it, p[1]) >= 0.16f } ?: shade(p[1], 0.4f)
    }

    private fun saturation(c: Int): Float = FloatArray(3).also { ColorUtils.colorToHSL(c, it) }[1]

    /** Android's own reading of a wallpaper that isn't Quartz's. */
    fun ofSystem(context: Context): List<Int>? = runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.let { w ->
            listOfNotNull(w.primaryColor, w.secondaryColor, w.tertiaryColor).map { it.toArgb() or (0xFF shl 24) }
        }
    }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { padded(it) }

    /** Always four: a picture with fewer clear colors gets shades of the ones it has. */
    fun padded(colors: List<Int>): List<Int> {
        if (colors.isEmpty()) return fallback
        val out = colors.take(4).toMutableList()
        var i = 0
        while (out.size < 4) out += shade(colors[i++ % colors.size], if (out.size % 2 == 0) 0.3f else 0.18f)
        return out
    }

    /** A darker shade of a light color, a lighter one of a dark color. */
    fun shade(c: Int, amount: Float = 0.25f): Int =
        ColorUtils.blendARGB(c, if (ColorUtils.calculateLuminance(c) > 0.4) 0xFF000000.toInt() else 0xFFFFFFFF.toInt(), amount)

    private fun distance(a: Int, b: Int): Float {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return sqrt((dr * dr + dg * dg + db * db).toFloat()) / 441.7f
    }

    /** Kept, so the card has its colors from the first frame after Quartz starts. */
    fun saved(context: Context): List<Int>? = Prefs.get(context).getString(SAVED, null)
        ?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size >= 4 }

    fun save(context: Context, colors: List<Int>) {
        Prefs.get(context).edit().putString(SAVED, colors.joinToString(",")).apply()
    }
}

// ---- Drawing ----

/** The card's own colors: a linear or radial gradient, or four corners blending into each other. */
fun Modifier.cardFill(style: CardStyle): Modifier = drawWithCache {
    val c = style.colors
    val brush = when (style.gradient) {
        CardGradient.LINEAR -> Brush.linearGradient(listOf(c[0], c[1]), start = Offset.Zero, end = Offset(size.width, size.height))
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
 * The black bar across the top of the card: search, the weather, or both. Tapping the weather opens the weather
 * page; tapping search opens the drawer ready to type.
 */
@Composable
fun CardTopBar(bar: TopBar, onSearch: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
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
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .clickable { if (bar.weather) WeatherActivity.open(context) else onSearch() }
            .padding(start = 20.dp, end = if (bar.search) 8.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            bar.weather && bar.search -> {
                Text(place, color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(14.dp))
                Text(temps, color = Color.White, fontSize = big, fontFamily = font, maxLines = 1)
                Spacer(Modifier.weight(1f))
            }
            bar.weather -> {
                Text(place, color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(14.dp))
                Text(temps, color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font, maxLines = 1)
            }
            else -> Text("Search", color = Color.White, fontSize = big, fontWeight = FontWeight.Bold, fontFamily = font, modifier = Modifier.weight(1f))
        }
        if (bar.search) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = "Search",
                tint = Color.White,
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onSearch).padding(8.dp),
            )
        }
    }
}
