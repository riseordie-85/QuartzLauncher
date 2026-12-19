package com.tim.launcher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.foundation.border
import com.tim.launcher.settings.DockPosition
import com.tim.launcher.settings.S
import com.tim.launcher.settings.SettingsStore
import com.tim.launcher.settings.TempUnit
import com.tim.launcher.weather.Weather
import com.tim.launcher.weather.WeatherNow
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Outfit, a geometric sans (SIL Open Font License), for the widgets' numbers and words. */
val Outfit = FontFamily(
    Font(R.font.outfit_light, FontWeight.Light),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_bold, FontWeight.Bold),
    Font(R.font.outfit_extrabold, FontWeight.ExtraBold),
)

/** Shown in the widget picker before any real weather has arrived. */
private val SampleWeather = WeatherNow("Denver", 9.0, 9.0, -7.8, 51, true, 0L, "")

/** The time, updated as each minute turns over (and whenever the home screen comes back). */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val t = System.currentTimeMillis()
            delay(60_000L - t % 60_000L + 30L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/**
 * One of Quartz's widgets, drawn to fill [modifier]'s size. It sits on a glass card styled like your dock (same
 * glass, gradient, pattern and edge light). [sample] shows made-up weather until real weather arrives (the picker).
 */
@Composable
fun WidgetView(
    kind: WidgetKind,
    modifier: Modifier = Modifier,
    sample: Boolean = false,
    /** Card and accent colors to show instead of the saved ones (a theme's preview). */
    cardColor: Color? = null,
    accentColor: Color? = null,
    /** A font to show instead of the saved one (a theme's preview), as a Fonts id, or the font itself. */
    fontId: String? = null,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
    /** A weather widget's place, other place and big icon (see [HomeWidget]). */
    place: String = "",
    place2: String = "",
    bigIcon: Boolean = false,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    remember { Weather.loadCache(context); true }
    // The widget font, or your font when the widgets follow it
    val font = (fontId ?: store[S.fontWidgets]).let { if (it == Fonts.HOME) store[S.fontHome] else it }
    val chosen = remember(font, Fonts.version) { Fonts.family(context, font) }
    val family = fontFamily ?: chosen
    val now = rememberNow()
    val ink = LocalHomeLook.current.onPanel
    // Following the card: the flip cards in its first color, the accent in that too unless it wouldn't show on the
    // panel (then the panel's own ink)
    val card = LocalCardStyle.current
    val cards = cardColor ?: if (store[S.widgetColorAuto] && card != null) card.colors[0] else Color(store[S.widgetColor])
    val accent = accentColor ?: if (store[S.widgetAccentAuto] && card != null) card.pageBubbleColors().first else Color(store[S.widgetAccent])
    val motion = store[S.widgetMotion]
    val h24 = store[S.clock24h]
    val unit = store[S.weatherUnits]
    // Your weather, or the place this widget is set to
    val weather = if (place.isEmpty()) Weather.now ?: if (sample) SampleWeather else null else Weather.reports[place]?.toNow()
    if (kind == WidgetKind.FLIP_WEATHER && place.isNotEmpty() && !sample) {
        LaunchedEffect(place) { Weather.refreshPlace(context, place) }
    }

    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val hours = if (h24) "%02d".format(hour) else ((hour + 11) % 12 + 1).toString()
    val minutes = "%02d".format(cal.get(Calendar.MINUTE))

    // Laid out left to right in every language: `at` places by absolute x, and in a right-to-left layout the Box
    // would put each zero-size `at` child at its right edge, pushing everything out of the widget
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, LocalWidgetFont provides family) {
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val h = maxHeight
        when (kind) {
            WidgetKind.CLOCK -> {
                WidgetCard(Modifier.fillMaxSize())
                var t = minOf(w * 0.3f, h * 0.5f)
                val dateSize = t * 0.27f
                val showDate = dateSize >= 9.dp
                if (!showDate) t = minOf(w * 0.3f, h * 0.7f)
                Column(Modifier.fillMaxSize(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    WText("$hours:$minutes", t, ink, FontWeight.ExtraBold)
                    if (showDate) WText(dateText(now, weekday = false), dateSize, accent, FontWeight.ExtraBold)
                }
            }

            WidgetKind.FLIP -> {
                // Laid out on an 832 × 402 plan (the cards rise above the panel), scaled to fit
                val u = Plan(w, h, 832f, 402f)
                WidgetCard(Modifier.at(0.dp, u.top + u(42f), w, u(360f)))
                FlipPair(hours, minutes, u, w, cards, motion)
                Slot(0.dp, u.top + u(284f), w, u(118f), Alignment.Center) {
                    WText(dateText(now, weekday = true), u(34f), ink, FontWeight.Light, Modifier.fillMaxWidth(), TextAlign.Center)
                }
            }

            WidgetKind.FLIP_WEATHER -> {
                val u = Plan(w, h, 832f, 440f)
                WidgetCard(Modifier.at(0.dp, u.top + u(42f), w, u(360f)))
                FlipPair(hours, minutes, u, w, cards, motion)
                WeatherRow(weather, unit, ink, motion, u, w, rowTop = u.top + u(262f), rowHeight = u(120f), iconSize = u(380f), iconTop = u.top + u(132f))
            }

            WidgetKind.ANDROID -> Unit // drawn by its app (see AppWidgetBox)

            WidgetKind.TIPS -> TipsCard(w, h, ink, accent, live = !sample)

            else -> if (kind.weather) {
                // Each place's full weather; made-up weather for pictures of a widget
                val key = place.ifEmpty { Weather.ME }
                val key2 = place2
                val r = if (sample) SampleReport else Weather.reports[key]
                // Your own weather with nowhere to come from: say so, and a tap goes to where it's set
                val unset = !sample && key == Weather.ME && r == null && Weather.needsSetup(context)
                val r2 = if (sample) SampleReport else if (key2.isEmpty()) null else Weather.reports[key2]
                LaunchedEffect(key, key2, sample) {
                    if (!sample) {
                        Weather.refreshPlace(context, key)
                        if (key2.isNotEmpty()) Weather.refreshPlace(context, key2)
                    }
                }
                if (unset) {
                    WidgetCard(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                            WText(if (kind.w <= 1) "Set up" else "Tap to set your location", minOf(w, h) * 0.22f, ink, FontWeight.Medium, align = TextAlign.Center)
                        }
                    }
                } else WeatherWidget(
                    kind, r, r2,
                    if (sample) "Denver" else weatherName(key, r),
                    if (sample) "Austin" else if (key2.isEmpty()) "Pick a place" else weatherName(key2, r2),
                    now, w, h, ink, cards, accent, motion, unit, bigIcon, hours, minutes, h24,
                )
            } else {
                DateWidget(kind, now, w, h, ink, cards, accent)
            }
        }
    }
    }
}

/** A plan [pw] × [ph] scaled to fit [w] × [h] and centered top to bottom: u(x) turns plan units into dp. */
internal class Plan(w: Dp, h: Dp, pw: Float, ph: Float) {
    private val s = minOf(w.value / pw, h.value / ph)
    val top: Dp = (h - (ph * s).dp) / 2
    operator fun invoke(v: Float): Dp = (v * s).dp
}

/** How round a widget's panel is. */
internal val WIDGET_RADIUS = BAR_RADIUS

/**
 * The panel behind a widget: a rounded panel like the dock, in its color and with its border (on the home card).
 * Anything inside is cut to the panel's shape.
 */
@Composable
internal fun WidgetCard(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}) {
    val look = LocalHomeLook.current
    val border = LocalCardStyle.current?.dockBorder
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(WIDGET_RADIUS)
    Box(
        modifier
            .clip(shape)
            .background(look.panel)
            .then(if (border != null) Modifier.border(2.dp, border, shape) else Modifier),
        content = content,
    )
}

/** The hours and minutes cards, side by side above the middle of the panel. */
@Composable
private fun FlipPair(hours: String, minutes: String, u: Plan, w: Dp, color: Color, motion: Boolean) {
    val cardW = u(228f)
    val cardH = u(284f)
    val gap = u(40f)
    val x = w / 2
    FlipCard(hours, color, motion, Modifier.at(x - gap / 2 - cardW, u.top, cardW, cardH))
    FlipCard(minutes, color, motion, Modifier.at(x + gap / 2, u.top, cardW, cardH))
}

/**
 * Where you are, what it's like, an icon and the temperature, with today's high over its low. The icon is bigger
 * than the row and spills over the panel's edge.
 */
@Composable
private fun WeatherRow(
    weather: WeatherNow?,
    unit: TempUnit,
    ink: Color,
    motion: Boolean,
    u: Plan,
    w: Dp,
    rowTop: Dp,
    rowHeight: Dp,
    iconSize: Dp,
    iconTop: Dp,
) {
    val mid = w / 2
    // The icon's cloud takes about the middle 60% of its square; text keeps clear of it
    val clear = iconSize * 0.33f
    val textSize = u(34f)
    Slot(u(40f), rowTop, (mid - clear - u(40f)).coerceAtLeast(0.dp), rowHeight, Alignment.CenterStart) {
        Column {
            WText(weather?.place ?: "Weather", textSize, ink, FontWeight.Light)
            WText(
                weather?.condition ?: (Weather.problem?.let { "Tap to set up" } ?: "Updating…"),
                textSize, ink, FontWeight.Light,
            )
        }
    }
    WeatherIcon(weather?.icon ?: "not-available", motion, Modifier.at(mid - iconSize / 2, iconTop, iconSize, iconSize))
    Slot(mid + clear, rowTop, (w - mid - clear - u(40f)).coerceAtLeast(0.dp), rowHeight, Alignment.CenterEnd) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WText(weather?.let { Weather.format(it.tempC, unit) } ?: "--°", u(84f), ink, FontWeight.Light)
            if (weather != null) {
                Spacer(Modifier.width(u(16f)))
                // High on top, low under it
                Column {
                    WText("↑ " + Weather.format(weather.highC, unit), u(30f), ink, FontWeight.Light)
                    WText("↓ " + Weather.format(weather.lowC, unit), u(30f), ink.copy(alpha = ink.alpha * 0.8f), FontWeight.Light)
                }
            }
        }
    }
}

/**
 * True while something covers the home screen (the app drawer, the page overview): widgets underneath hold still,
 * so they don't take time from scrolling the drawer on slower devices.
 */
val LocalWidgetsPaused = compositionLocalOf { false }

/**
 * A Meteocons weather icon in the style picked in Settings › Widgets, playing while the home screen is showing
 * (still when [motion] is off). The one-color style takes the widget's text color, so it reads on any panel.
 */
@Composable
fun WeatherIcon(name: String, motion: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val style = store[S.weatherIcons]
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("weather/${style.folder}/$name.json"))
    val ink = LocalHomeLook.current.onPanel
    val tint = if (style == com.tim.launcher.settings.WeatherIconStyle.MONOCHROME) {
        com.airbnb.lottie.compose.rememberLottieDynamicProperties(
            com.airbnb.lottie.compose.rememberLottieDynamicProperty(
                com.airbnb.lottie.LottieProperty.COLOR_FILTER,
                android.graphics.PorterDuffColorFilter(ink.toArgb(), android.graphics.PorterDuff.Mode.SRC_ATOP),
                "**",
            ),
        )
    } else {
        null
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val playing = motion && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && !LocalWidgetsPaused.current
    val progress by animateLottieCompositionAsState(composition, iterations = LottieConstants.IterateForever, isPlaying = playing)
    // (On a widget: where it is, for the weather page's icon to fly out of)
    val spot = LocalIconSpot.current
    val placed = if (spot != null) modifier.onGloballyPositioned { spot.report(it.boundsInRoot()) } else modifier
    LottieAnimation(composition, { if (motion) progress else 0.25f }, placed, dynamicProperties = tint)
}

/**
 * A split-flap card. When [text] changes, the top half of the old card folds down over the new one, shading as
 * it turns, and lands as the new bottom half. With [motion] off it just changes.
 */
@Composable
internal fun FlipCard(text: String, color: Color, motion: Boolean, modifier: Modifier) {
    // What's fully showing, and what it's turning to
    var shown by remember { mutableStateOf(text) }
    var next by remember { mutableStateOf(text) }
    val turn = remember { Animatable(1f) }
    LaunchedEffect(text, motion) {
        if (text == next && turn.value >= 1f) {
            shown = text
            return@LaunchedEffect
        }
        if (!motion) {
            shown = text
            next = text
            turn.snapTo(1f)
            return@LaunchedEffect
        }
        // Start the turn before swapping numbers, so no frame shows the new number without its flap over it
        turn.snapTo(0f)
        shown = next // an earlier turn cut short finishes where it was going
        next = text
        turn.animateTo(1f, tween(640, easing = FastOutSlowInEasing))
        shown = text
    }
    BoxWithConstraints(modifier) {
        val h = maxHeight
        val corner = RoundedCornerShape(maxWidth * 0.12f)
        val p = turn.value
        val camera = LocalDensity.current.density * 14f
        Box(Modifier.fillMaxSize().clip(corner)) {
            Column {
                // The new value's top shows behind the falling flap; the old bottom stays until the flap covers it
                Half(top = true, full = h) { Face(next, color, shade = if (p < 0.5f) 0.35f * (1f - p * 2f) else 0f) }
                // Once the flap has landed the bottom is the new number too. (The turn ends a frame before the code
                // after it runs, and showing the old bottom for that frame flashed the old number.)
                Half(top = false, full = h) { Face(if (p >= 1f) next else shown, color, shade = if (p < 0.5f) 0.22f * p * 2f else 0f) }
            }
            if (p < 0.5f) {
                Half(
                    top = true, full = h,
                    modifier = Modifier.graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        rotationX = -180f * p
                        cameraDistance = camera
                    },
                ) { Face(shown, color, shade = 0.45f * p * 2f) }
            } else if (p < 1f) {
                Half(
                    top = false, full = h,
                    modifier = Modifier
                        .offset(y = h / 2)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            rotationX = 180f * (1f - p)
                            cameraDistance = camera
                        },
                ) { Face(next, color, shade = 0.4f * (1f - p) * 2f) }
            }
            // The split across the middle
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(h)
                    .drawWithContent {
                        val y = size.height / 2
                        val line = 1.5.dp.toPx()
                        drawRect(Color.Black.copy(alpha = 0.32f), topLeft = androidx.compose.ui.geometry.Offset(0f, y - line / 2), size = androidx.compose.ui.geometry.Size(size.width, line))
                        drawRect(Color.White.copy(alpha = 0.10f), topLeft = androidx.compose.ui.geometry.Offset(0f, y + line / 2), size = androidx.compose.ui.geometry.Size(size.width, line / 2))
                    },
            )
        }
    }
}

/** The top or bottom half of a card face (the whole face is drawn, only that half shows). */
@Composable
private fun Half(top: Boolean, full: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().height(full / 2).clipToBounds()) {
        Box(Modifier.fillMaxWidth().wrapContentHeight(if (top) Alignment.Top else Alignment.Bottom, unbounded = true).height(full)) {
            content()
        }
    }
}

/** A card face: the color, lighter at the top, with the number in the middle. [shade] darkens it as it turns. */
@Composable
private fun Face(text: String, color: Color, shade: Float) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to lerp(color, Color.White, 0.12f),
                    0.5f to color,
                    0.5f to lerp(color, Color.Black, 0.06f),
                    1f to lerp(color, Color.Black, 0.2f),
                ),
            )
            .drawWithContent {
                drawContent()
                if (shade > 0f) drawRect(Color.Black.copy(alpha = shade.coerceIn(0f, 1f)))
            },
        contentAlignment = Alignment.Center,
    ) {
        // Outfit's digits are a little over half as wide as they're tall
        val size = minOf(maxHeight * 0.66f, maxWidth * 0.8f / (0.58f * maxOf(2, text.length)))
        WText(text, size, inkOn(color), FontWeight.ExtraBold)
    }
}

/** Dark text on a light color, white on anything else. */
internal fun inkOn(color: Color): Color = if (color.luminance() > 0.4f) Color(0xFF1E1D24) else Color.White

/**
 * Quartz tips: the card every new home screen starts with, pointing at the long-press menu and its three most
 * useful places. Remove it from its own hold menu once you know your way around.
 */
@Composable
private fun TipsCard(w: Dp, h: Dp, ink: Color, accent: Color, live: Boolean) {
    val context = LocalContext.current
    WidgetCard(Modifier.fillMaxSize())
    val base = minOf(h, w * 0.5f)
    val pad = base * 0.1f
    Column(
        Modifier.fillMaxSize().padding(horizontal = pad * 1.4f, vertical = pad),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
    ) {
        WText("Welcome to Quartz", base * 0.15f, ink, FontWeight.Medium)
        Text(
            "Long-press an empty spot on your home screen any time for widgets, wallpaper, setup and settings.",
            color = ink.copy(alpha = ink.alpha * 0.8f),
            fontSize = with(LocalDensity.current) { (base * 0.085f).toSp() },
            lineHeight = with(LocalDensity.current) { (base * 0.11f).toSp() },
            fontFamily = LocalWidgetFont.current,
            fontWeight = FontWeight.Light,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(pad * 0.6f)) {
            listOf(
                "Wallpaper" to { com.tim.launcher.settings.SettingsActivity.open(context, route = com.tim.launcher.settings.Route.WALLPAPER) },
                "Setup" to { com.tim.launcher.settings.SettingsActivity.open(context, wizard = true) },
                "Customize" to { com.tim.launcher.settings.SettingsActivity.open(context) },
            ).forEach { (label, open) ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(base * 0.2f)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(accent.copy(alpha = 0.85f))
                        .then(if (live) Modifier.quickTap(open) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { WText(label, base * 0.085f, inkOn(accent), FontWeight.Medium) }
            }
        }
    }
}

/**
 * A tap that leaves holding to the widget around it: a press held past the long-press time (the widget's menu, or
 * moving it) or dragged away doesn't count, and nothing is consumed, so the widget still sees the whole gesture.
 */
private fun Modifier.quickTap(onTap: () -> Unit): Modifier = pointerInput(onTap) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
        if (up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) onTap()
    }
}

/** Text sized in dp (not scaled up by the font size setting, so it always fits its widget). */
@Composable
internal fun WText(
    text: String,
    size: Dp,
    color: Color,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    /** Line height as a share of the size: under 1 sets lines close, as big dates are. */
    line: Float = 1.15f,
) = WText(androidx.compose.ui.text.AnnotatedString(text), size, color, weight, modifier, align, line)

/** [WText] with parts in other colors or weights. */
@Composable
internal fun WText(
    text: androidx.compose.ui.text.AnnotatedString,
    size: Dp,
    color: Color,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    line: Float = 1.15f,
) {
    val font = LocalWidgetFont.current
    // A wider font than Outfit (which the sizes were set for) shrinks until it fits. Kept while only the characters
    // change (the clock's minutes), so the text doesn't jump back to full size and shrink again every minute.
    var shrink by remember(text.length, font, size) { mutableFloatStateOf(1f) }
    val sp = with(LocalDensity.current) { (size * shrink).toSp() }
    Text(
        text,
        modifier,
        onTextLayout = { r ->
            val cut = r.hasVisualOverflow || (r.lineCount > 0 && r.isLineEllipsized(0))
            if (cut && shrink > 0.5f) shrink *= 0.92f
        },
        color = color,
        fontSize = sp,
        fontFamily = font,
        fontWeight = weight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        lineHeight = sp * line,
        style = TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            // Close-set lines take their height from the line height, cut evenly above and below the letters, so
            // stacked words sit close. (Not trimmed: on a single line, trimming both ends would undo the line height.)
            lineHeightStyle = if (line < 1f) {
                androidx.compose.ui.text.style.LineHeightStyle(
                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
                )
            } else {
                null
            },
        ),
    )
}

/** A box at ([x], [y]) inside the widget, [w] × [h], holding [content] at [alignment]. */
@Composable
internal fun Slot(x: Dp, y: Dp, w: Dp, h: Dp, alignment: Alignment, content: @Composable () -> Unit) {
    Box(Modifier.at(x, y, w, h), contentAlignment = alignment) { content() }
}

/**
 * Places this at ([x], [y]) inside its parent, exactly [w] × [h], whatever room the parent has: the widget's icon and
 * flip cards spill past the panel on purpose.
 */
internal fun Modifier.at(x: Dp, y: Dp, w: Dp, h: Dp) = layout { m, _ ->
    val placeable = m.measure(Constraints.fixed(w.roundToPx().coerceAtLeast(0), h.roundToPx().coerceAtLeast(0)))
    layout(0, 0) { placeable.place(x.roundToPx(), y.roundToPx()) }
}

/** "December 25th 2026", or with the weekday: "Friday, December 25th 2026". */
fun dateText(now: Long, weekday: Boolean): String {
    val locale = Locale.getDefault()
    val date = Date(now)
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val dayText = if (locale.language == "en") day.toString() + ordinal(day) else day.toString()
    val base = SimpleDateFormat("MMMM", locale).format(date) + " " + dayText + " " + cal.get(Calendar.YEAR)
    return if (weekday) SimpleDateFormat("EEEE", locale).format(date) + ", " + base else base
}

private fun ordinal(day: Int): String = when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}
