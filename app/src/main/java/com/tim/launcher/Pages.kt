package com.tim.launcher

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import androidx.activity.BackEventCompat
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.tim.launcher.settings.Route
import com.tim.launcher.settings.Scope
import com.tim.launcher.settings.SettingsPage
import com.tim.launcher.ui.QuartzTheme
import kotlin.math.hypot
import kotlin.math.max

/**
 * A page Quartz shows inside the launcher, on a card of its own: no separate window, so every move is ours. Each
 * opening is a page of its own (they're compared by identity).
 */
sealed class Page {
    /** Which page this is, for keeping its screens' saved state (scroll positions) while another is on top. */
    val id = next++

    /** Where it came from (the tap, the widget, the top bar, the drawer), so it comes out of there and goes back. */
    var from: PageFrom? = null

    private companion object {
        var next = 0
    }

    /** The weather page, at [place] ([com.tim.launcher.weather.Weather.ME] or a saved place's key). */
    class Weather(val place: String) : Page()

    /** Settings (or setup), starting at [start]; [widget]: the widget it was opened for, as changed here. */
    class Settings(val start: Route, widget: HomeWidget? = null) : Page() {
        /** Not shown yet (a fresh Settings starts with an empty search; coming back to it keeps yours). */
        var fresh = true
        /** Its bar has grown in (it only grows the first time). */
        var grown = false
        /** The screens you've gone through, the one showing last (kept here so coming back finds it where it was). */
        var stack by mutableStateOf(listOf(start))
        var widget by mutableStateOf(widget)
        /** Which screen's layout is being edited (null: the one you're on). */
        var editing by mutableStateOf<Scope?>(null)
        val setup get() = start == Route.WIZARD
    }
}

/** Where a page came from, in screen pixels. */
sealed class PageFrom {
    /** A tap: the page's card spreads out from it in a circle. */
    data class Point(val at: Offset) : PageFrom()

    /** A weather widget: the widget's panel ([panel], in [color]) grows into the page; its icon flies to the page's. */
    data class Widget(val panel: Rect, val color: Color, val icon: Rect?) : PageFrom()

    /** The top bar's weather: the page unrolls down from the bar, which it shares. */
    data class TopBar(val bar: Rect) : PageFrom()

    /** The open drawer: the page slides in over it like the next screen, and the drawer slides away. */
    data object Drawer : PageFrom()
}

/**
 * The pages showing over the home screen (or beside it, unfolded), the top one last. Opening a different kind of
 * page from one (the weather from Settings, say) goes on top of it, and back returns to it; opening the same kind
 * again takes its place.
 */
object Pages {
    var stack by mutableStateOf<List<Page>>(emptyList())
        private set

    /** Whether the last change went deeper (a page on top) or back: which way the pages slide. */
    var forward by mutableStateOf(true)
        private set

    /** Whether the last change went between kinds (Settings and the weather): those flip the card over. */
    var flip by mutableStateOf(false)
        private set

    val shown: Page? get() = stack.lastOrNull()

    /** Something open on the home card beside a page (a menu, a folder): back closes that first. Set by the home screen. */
    var homeBusy by mutableStateOf(false)

    /** Whether the home screen is in front (then opening a page needn't bring it forward). */
    @Volatile
    var homeResumed = false

    /** Whether the drawer is open over the home card (set by the home screen): pages opened from it slide in. */
    var drawerUp = false

    /** How far a back gesture has gone (0 to 1), and from which edge: the page shrinks away from it as you swipe. */
    var back by mutableFloatStateOf(0f)
    var backEdge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)

    /** Where the next page comes from, when whoever opens it knows better than the last tap (a widget, the top bar). */
    var next: PageFrom? = null
        set(value) {
            field = value
            nextAt = SystemClock.uptimeMillis()
        }
    private var nextAt = 0L

    private var touch: Offset? = null
    private var touchAt = 0L

    /** The last place the home screen was touched: a page opened from there comes out of it. */
    fun touched(at: Offset) {
        touch = at
        touchAt = SystemClock.uptimeMillis()
    }

    /** Shows [page]. From outside the home screen (another Quartz window), the home screen comes forward with it. */
    fun open(context: Context, page: Page) {
        val tap = touch
        // (Only if it was just now: a widget tap that opened an app instead leaves nothing behind for later)
        val fresh = next?.takeIf { SystemClock.uptimeMillis() - nextAt < 1_500 }
        page.from = fresh ?: when {
            drawerUp -> PageFrom.Drawer
            tap != null && SystemClock.uptimeMillis() - touchAt < 1_500 -> PageFrom.Point(tap)
            else -> null
        }
        next = null
        back = 0f
        val top = stack.lastOrNull()
        forward = true
        flip = top != null && top::class != page::class
        stack = if (top != null && top::class == page::class) stack.dropLast(1) + page else stack + page
        if (context.activity() !is HomeActivity && !homeResumed) {
            // (No window animation: the page's own entrance is the transition)
            val quiet = android.app.ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle()
            context.startActivity(Intent(context, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), quiet)
        }
    }

    /** Back: the page underneath, or the home screen. */
    fun close() {
        if (stack.isEmpty()) return
        forward = false
        val under = stack.getOrNull(stack.size - 2)
        flip = under != null && under::class != stack.last()::class
        leaving(stack.takeLast(1))
        stack = stack.dropLast(1)
    }

    /** Home: every page goes. */
    fun closeAll() {
        forward = false
        flip = false
        leaving(stack)
        stack = emptyList()
    }

    /** Leaving setup unfinished: give it a minute before it comes back. */
    private fun leaving(pages: List<Page>) {
        if (pages.any { it is Page.Settings && it.stack.contains(Route.WIZARD) }) com.tim.launcher.settings.SetupNag.backedOut()
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** How long a page takes to come up, and to go away again. */
const val PAGE_IN_MS = 460
const val PAGE_OUT_MS = 340

/** From the top bar: slower, so you see the bar grow into the card (and roll back up into it). */
const val PAGE_UNROLL_MS = 780
const val PAGE_ROLL_UP_MS = 520

/** How long the card takes to flip over between Settings and the weather. */
const val FLIP_MS = 440

/** How a page is coming in, for the parts of it that join in (the weather page's own bits fly from the widget). */
class PageIn(val from: PageFrom?, val beside: Boolean, val progress: () -> Float)

val LocalPageIn = staticCompositionLocalOf<PageIn?> { null }

/** A rounded rectangle anywhere in the layer: the shape a page's card is cut to while it grows out of something. */
private class CutShape(val rect: Rect, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mix(a: Rect, b: Rect, t: Float) = Rect(mix(a.left, b.left, t), mix(a.top, b.top, t), mix(a.right, b.right, t), mix(a.bottom, b.bottom, t))

/**
 * The card a page sits on, in [region] (the drawer's half beside the home card, or the whole screen). How it comes
 * in follows [entry], where the first page came from:
 * - a tap: the card spreads out from your finger in a circle;
 * - a weather widget: the widget's panel grows into the card, its color melting into the card's;
 * - the top bar's weather: the page unrolls down from the bar;
 * - the drawer: it slides in from the right like the next screen;
 * - beside the home card ([beside]): the drawer card flips over and the page is on its back.
 * Going away, the same backwards. Between Settings and the weather the card flips over; other moves slide. A back
 * gesture shrinks it away from the edge you swipe from.
 */
@Composable
internal fun PageCard(page: Page, entry: PageFrom?, rise: Animatable<Float, AnimationVector1D>, region: PaddingValues, card: CardStyle, beside: Boolean, onClose: () -> Unit) {
    val cardShape = RoundedCornerShape(CARD_RADIUS)
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    // Each page's saved state (scroll positions) is kept while another is on top of it
    val saved = rememberSaveableStateHolder()
    val density = LocalDensity.current.density
    // Where the card is on screen, to place what it comes out of
    var frame by remember { mutableStateOf(Rect.Zero) }
    val progress: () -> Float = remember(rise) { { rise.value } }
    Box(
        Modifier
            .fillMaxSize()
            .padding(region)
            // Nothing around the card reaches what's underneath
            .pointerInput(Unit) { detectTapGestures(onLongPress = { }, onDoubleTap = { }) }
            .windowInsetsPadding(WindowInsets.systemBars)
            // A tap beside the card (not on the bars, nor just under it) goes back, as the back gesture would:
            // a step back in Settings, or the page closes
            .pointerInput(Unit) { detectTapGestures(onTap = { back?.onBackPressed() }) }
            .padding(horizontal = 10.dp)
            .padding(top = 6.dp, bottom = 8.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { frame = it.boundsInRoot() }
                .graphicsLayer {
                    val p = rise.value
                    val w = size.width
                    val h = size.height
                    val from = entry
                    when {
                        beside -> {
                            // The back of the drawer card: shows once it has turned edge-on
                            alpha = if (p >= 0.5f) 1f else 0f
                            rotationY = -(1f - p) * 180f
                            cameraDistance = 16f * density
                        }
                        from is PageFrom.Point -> {
                            // A circle from your finger, out past the card's farthest corner
                            val c = from.at - frame.topLeft
                            val far = max(max(hypot(c.x, c.y), hypot(w - c.x, c.y)), max(hypot(c.x, h - c.y), hypot(w - c.x, h - c.y)))
                            val r = far * p
                            if (p < 1f) {
                                this.shape = CutShape(Rect(c.x - r, c.y - r, c.x + r, c.y + r), r)
                                clip = true
                            }
                        }
                        from is PageFrom.Widget || from is PageFrom.TopBar -> {
                            val start = (if (from is PageFrom.Widget) from.panel else (from as PageFrom.TopBar).bar).translate(-frame.topLeft)
                            val startRadius = if (from is PageFrom.Widget) WIDGET_RADIUS.toPx() else 18.dp.toPx()
                            if (p < 1f) {
                                this.shape = CutShape(mix(start, Rect(0f, 0f, w, h), p), mix(startRadius, CARD_RADIUS.toPx(), p))
                                clip = true
                            }
                        }
                        from == PageFrom.Drawer -> {
                            translationX = (1f - p) * w
                        }
                        else -> {
                            alpha = p
                            translationY = (1f - p) * 40.dp.toPx()
                            scaleX = 0.96f + 0.04f * p
                            scaleY = 0.96f + 0.04f * p
                        }
                    }
                    // A back gesture: smaller, and away from the edge you're swiping from
                    val b = Pages.back
                    if (b > 0f) {
                        val s = 1f - 0.1f * b
                        scaleX *= s
                        scaleY *= s
                        val away = if (Pages.backEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                        translationX += away * 28.dp.toPx() * b
                    }
                }
                // What it grew out of (the widget's panel, the black bar) melts into the card
                .drawWithContent {
                    drawContent()
                    val tint = when (val from = entry) {
                        is PageFrom.Widget -> from.color
                        is PageFrom.TopBar -> Color.Black
                        else -> null
                    }
                    if (tint != null && !beside) {
                        // (the black bar stays black as it grows into a card, then the card's colors come through)
                        val a = 1f - if (entry is PageFrom.TopBar) phase(rise.value, 0.45f, 0.4f) else phase(rise.value, 0.08f, 0.42f)
                        if (a > 0f) {
                            val color = tint.copy(alpha = tint.alpha * a)
                            if (entry is PageFrom.TopBar) {
                                // Everything but the page's own black bar, so its words change over in place (and the
                                // corners around the bar are black too, with no lighter notches)
                                val m = 12.dp.toPx()
                                val bar = Path().apply {
                                    addRoundRect(RoundRect(Rect(m, m, size.width - m, m + 56.dp.toPx()), CornerRadius(18.dp.toPx())))
                                }
                                clipPath(bar, ClipOp.Difference) { drawRect(color) }
                            } else {
                                drawRect(color)
                            }
                        }
                    }
                }
                // (Taps on the card itself are the page's)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            // Inside, nothing of the home screen's carries over (Settings' previews bring their own looks)
            QuartzTheme {
              CompositionLocalProvider(
                  LocalCardStyle provides null,
                  LocalHomeLook provides HomeLook(),
                  LocalLabelColor provides Color.White,
                  LocalWidgetsPaused provides false,
                  LocalHomeSink provides null,
                  LocalPageIn provides remember(entry, beside, progress) { PageIn(entry, beside, progress) },
              ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val forward = Pages.forward
                        if (Pages.flip) {
                            // Turned over: the old side stays until it's edge-on (then it goes at once)
                            EnterTransition.None togetherWith fadeOut(tween(1, delayMillis = FLIP_MS)) using SizeTransform(clip = false)
                        } else {
                            val spec = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                            ((slideInHorizontally(spec) { if (forward) it else -it / 3 } + fadeIn(tween(240))) togetherWith
                                (slideOutHorizontally(spec) { if (forward) -it / 3 else it } + fadeOut(tween(240))) using SizeTransform(clip = false))
                                // (not cut to the card while they move: the cards' shadows show)
                                .apply { targetContentZIndex = if (forward) 1f else -1f }
                        }
                    },
                    label = "page",
                ) { shown ->
                    // Flipping: 0 to 1 as this side turns face up (or 1 to 0 as it turns away)
                    val turn by transition.animateFloat(
                        transitionSpec = { tween(FLIP_MS, easing = FastOutSlowInEasing) },
                        label = "turn",
                    ) { if (it == EnterExitState.Visible) 1f else 0f }
                    val coming = transition.targetState == EnterExitState.Visible
                    val flipping = Pages.flip
                    val way = if (Pages.forward) 1f else -1f
                  saved.SaveableStateProvider(shown.id) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (flipping) {
                                    val t = turn
                                    alpha = if (t >= 0.5f) 1f else 0f
                                    rotationY = (1f - t) * 180f * way * (if (coming) -1f else 1f)
                                    cameraDistance = 16f * density
                                }
                            }
                            .then(if (card.shadow) Modifier.shadow(24.dp, cardShape, clip = false, ambientColor = card.glow, spotColor = card.glow) else Modifier)
                            .clip(cardShape)
                            .then(
                                when (shown) {
                                    is Page.Weather -> Modifier.cardFill(card).cardOverlay(card)
                                    is Page.Settings -> Modifier.background(CardDrawerColor)
                                },
                            ),
                    ) {
                        when (shown) {
                            is Page.Weather -> com.tim.launcher.weather.WeatherPage(shown.place, card.onCard, onClose)
                            is Page.Settings -> SettingsPage(shown, onClose)
                        }
                    }
                  }
                }
              }
            }
        }
    }
}

/** Parts of a page that come in after it has grown out of a widget or the top bar (so they don't crowd the move). */
@Composable
fun Modifier.pageLate(alsoTopBar: Boolean = true): Modifier {
    val pin = LocalPageIn.current ?: return this
    if (pin.beside || (pin.from !is PageFrom.Widget && !(alsoTopBar && pin.from is PageFrom.TopBar))) return this
    val start = if (pin.from is PageFrom.TopBar) 0.6f else 0.4f
    return graphicsLayer { alpha = phase(pin.progress(), start, 0.38f) }
}

/** The black bar at the top of a page: its words come in as it unrolls from the top bar (which it shares). */
@Composable
fun Modifier.pageBarWords(): Modifier {
    val pin = LocalPageIn.current ?: return this
    if (pin.beside || pin.from !is PageFrom.TopBar) return this
    return graphicsLayer { alpha = phase(pin.progress(), 0.1f, 0.35f) }
}

/**
 * The weather page's own reading of the weather, coming out of the widget it was opened from: the icon flies from
 * the widget's icon ([icon]); the rest grows out of the middle of the widget.
 */
@Composable
fun Modifier.fromWidget(icon: Boolean): Modifier {
    val pin = LocalPageIn.current ?: return this
    val w = pin.from as? PageFrom.Widget ?: return this
    if (pin.beside) return this
    var me by remember { mutableStateOf(Rect.Zero) }
    return onGloballyPositioned { me = it.boundsInRoot() }
        .graphicsLayer {
            val p = pin.progress()
            if (me.width <= 0f) {
                if (p < 1f) alpha = 0f
                return@graphicsLayer
            }
            val src = if (icon) w.icon ?: w.panel else w.panel
            val start = if (icon && w.icon != null) (w.icon.width / me.width).coerceIn(0.1f, 2f) else 0.45f
            val s = mix(start, 1f, p)
            scaleX = s
            scaleY = s
            translationX = (src.center.x - me.center.x) * (1f - p)
            translationY = (src.center.y - me.center.y) * (1f - p)
            if (!icon) alpha = phase(p, 0.12f, 0.45f)
        }
}

/**
 * Home icons and widgets sinking into the card in a ripple from where a page came out ([at]) as it comes up, and
 * popping back up as it goes. Far ones go a moment after near ones; [reach] is the farthest anything can be.
 */
class HomeSink(val progress: () -> Float) {
    var at = Offset.Zero
    var reach = 1f
    /** Off: nothing sinks (side by side, or the page came from the drawer). */
    var on = false
}

val LocalHomeSink = staticCompositionLocalOf<HomeSink?> { null }

/** For something on the home card whose middle (on screen) is [center]: sinks with the ripple. */
fun Modifier.sink(sink: HomeSink?, center: () -> Offset?): Modifier {
    if (sink == null) return this
    return graphicsLayer {
        if (!sink.on) return@graphicsLayer
        val c = center() ?: return@graphicsLayer
        val d = ((c - sink.at).getDistance() / sink.reach.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val k = phase(sink.progress(), d * 0.4f, 0.45f)
        if (k > 0f) {
            val s = 1f - 0.3f * k
            scaleX = s
            scaleY = s
            alpha = 1f - k
        }
    }
}

/**
 * Where a widget's weather icon is on screen (the biggest one, if it shows several), so the weather page's icon can
 * fly out of it.
 */
class IconSpot {
    var rect: Rect? = null
        private set

    fun report(r: Rect) {
        val c = rect
        if (c == null || r.width * r.height >= c.width * c.height * 0.98f) rect = r
    }
}

val LocalIconSpot = staticCompositionLocalOf<IconSpot?> { null }

// ---- Live preview: what you just changed in Settings gives a little pulse on the home card beside it ----

enum class PulsePart { CARD, DOCK, TOP_BAR, ICONS, WIDGETS }

object HomePulse {
    var part by mutableStateOf<PulsePart?>(null)
    var amount by mutableFloatStateOf(0f)

    /** Which part of the home card a setting (by its id) changes, if it shows there. */
    fun partFor(id: String): PulsePart? = when {
        id.startsWith("setup.") || id.startsWith("drawer.") || id.startsWith("search.") -> null
        id.startsWith("dock.") || id.startsWith("card.dock") || id == "card.secondary" || id == "card.secondaryAuto" -> PulsePart.DOCK
        id.startsWith("card.topBar") -> PulsePart.TOP_BAR
        id.startsWith("card.icon") || id.startsWith("card.minimal") || id.startsWith("card.folder") || id.startsWith("folder.") ||
            id == "home.labels" || id == "home.iconSize" || id.startsWith("look.badge") || id == "look.iconPackHome" || id == "font.home" -> PulsePart.ICONS
        id.startsWith("widget.") || id.startsWith("weather.") || id == "look.widgets" || id == "look.clock24h" || id == "font.widgets" -> PulsePart.WIDGETS
        id.startsWith("card.") -> PulsePart.CARD
        else -> null
    }
}

/** Grows a touch (by [by]) when [part] pulses. */
fun Modifier.pulse(part: PulsePart, by: Float): Modifier = graphicsLayer {
    val a = if (HomePulse.part == part) HomePulse.amount else 0f
    if (a > 0f) {
        scaleX = 1f + by * a
        scaleY = 1f + by * a
    }
}
