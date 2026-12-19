package com.tim.launcher.settings

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tim.launcher.ui.Q
import androidx.compose.animation.core.animate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import com.tim.launcher.quietTransitions
import com.tim.launcher.wizard.SetupWizard

enum class Route { MAIN, HOME, DOCK, DRAWER, DRAWER_TAB, THEMES, CARD, ICONS, FONTS, WIDGETS, WALLPAPER, GESTURES, PRIVACY, ABOUT, WIZARD }

/**
 * Opens Quartz Settings from outside the launcher's own screen (the Quartz Settings app on your home screen or in the
 * drawer, say): Settings itself is a page inside the launcher (see [SettingsPage]), so this hands over and goes away.
 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quietTransitions()
        open(
            this,
            wizard = intent.getBooleanExtra(EXTRA_WIZARD, false),
            route = Route.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_ROUTE) },
        )
        finish()
        quietTransitions()
    }

    companion object {
        const val EXTRA_WIZARD = "wizard"
        const val EXTRA_ROUTE = "route"

        /** Shows Settings (at [route], or setup) on its card in the launcher; [widget]: the widget it's for. */
        fun open(context: Context, wizard: Boolean = false, route: Route? = null, widget: com.tim.launcher.HomeWidget? = null) {
            val start = if (wizard) Route.WIZARD else route ?: Route.MAIN
            com.tim.launcher.Pages.open(context, com.tim.launcher.Page.Settings(start, widget))
        }
    }
}

/**
 * Quartz Settings and setup: a dark card, like the drawer, with the secondary color as its accent. A new screen
 * slides in from the right over the one it came from; going back, the reverse. Where it goes is kept on [page], so
 * coming back to it from the weather page finds it where you left it.
 */
@Composable
internal fun SettingsPage(page: com.tim.launcher.Page.Settings, onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val type = remember { detectDeviceType(context).also { store.ensureGridDefaults(it) } }
    // A fresh Settings starts with an empty search
    remember(page) {
        if (page.fresh) SettingsSearch.last = ""
        page.fresh = false
        true
    }
    val stack = page.stack
    val editing = page.editing ?: type.primary
    // Each screen's title, for the bar (as the screen gives it; until then, its usual name)
    val titles = remember { androidx.compose.runtime.mutableStateMapOf<Route, String>() }
    fun go(route: Route) {
        // (a screen opened again, another tab say, gives its own title afresh)
        titles.remove(route)
        page.stack = page.stack + route
    }
    fun back() {
        if (page.stack.size > 1) {
            page.stack = page.stack.dropLast(1)
        } else {
            // Backing out of unfinished setup: give it a minute before it comes back
            if (page.start == Route.WIZARD && !store[S.wizardDone]) SetupNag.backedOut()
            onClose()
        }
    }
    // Back follows your finger: the screen shrinks and slides toward the edge, the one before it showing behind,
    // and lets go if you change your mind. (On the first screen, the whole card does that instead: see Pages.)
    // Only while it's the page on top, and nothing on the home card beside it is open.
    var peek by remember { mutableFloatStateOf(0f) }
    var peekEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var peeking by remember { mutableStateOf(false) }
    // The screens as they were when the swipe started (that one follows your finger), and whether the last move
    // back was a swipe (then the screen behind carries on from where it was waiting, rather than sliding in afresh)
    var peeked by remember { mutableStateOf<List<Route>?>(null) }
    var swiped by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val top = com.tim.launcher.Pages.shown === page && !com.tim.launcher.Pages.homeBusy
    PredictiveBackHandler(enabled = top && page.stack.size > 1) { events ->
        settling?.cancel()
        swiped = false
        try {
            peeked = page.stack
            peeking = true
            events.collect { e ->
                peekEdge = e.swipeEdge
                peek = e.progress
            }
            // Gone back: the screen behind slides on in from where it was waiting
            swiped = true
            peeking = false
            back()
            settling = scope.launch {
                animate(peek, 0f, animationSpec = tween(360, easing = FastOutSlowInEasing)) { v, _ -> peek = v }
                peeked = null
                swiped = false
            }
        } catch (e: CancellationException) {
            settling = scope.launch {
                animate(peek, 0f, animationSpec = tween(220)) { v, _ -> peek = v }
                peeking = false
                peeked = null
            }
            throw e
        }
    }
    val ctx = SettingsContext(
        store, type, editing, onEditing = { page.editing = it }, go = { go(it) }, back = { back() },
        widget = page.widget, onWidget = { page.widget = it },
    )
    // The screen waiting behind doesn't take back presses (a search box on it, say): those are the real screen's
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val quietBack = remember(lifecycleOwner) {
        object : OnBackPressedDispatcherOwner {
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
            override val lifecycle: androidx.lifecycle.Lifecycle get() = lifecycleOwner.lifecycle
        }
    }
    // How far left the screen behind waits while you swipe (as it would slide in)
    fun waiting(width: Float) = -width / 3f * (1f - 0.2f * peek)

    // The bar keeps the title it has until the new screen gives its own (so it changes over once), falling back to
    // the screen's usual name if it doesn't
    var barTitle by remember { mutableStateOf(stack.last().title) }
    val reported = titles[stack.last()]
    SideEffect { if (reported != null && barTitle != reported) barTitle = reported }
    val showing = stack.last()
    LaunchedEffect(showing) {
        delay(300)
        if (titles[showing] == null) barTitle = showing.title
    }
    Column(Modifier.fillMaxSize()) {
    SettingsBar(page, barTitle, show = showing != Route.WIZARD)
    Box(Modifier.weight(1f).fillMaxWidth()) {
        val under = stack.getOrNull(stack.size - 2)
        if (peeking && under != null && under != Route.WIZARD) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = waiting(size.width) }
                    .background(com.tim.launcher.CardDrawerColor),
            ) {
                CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides quietBack) {
                    SettingsScreen(under, ctx, page, titles, onClose)
                }
            }
        }
        AnimatedContent(
            targetState = stack,
            transitionSpec = {
                // A new screen slides in from the right over the one it came from (which drifts left and fades); going
                // back, the reverse
                val forward = targetState.size >= initialState.size
                val spec = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                val gesture = !forward && swiped
                val enter = if (gesture) {
                    // (from where it was waiting behind, already showing)
                    val from = peek
                    slideInHorizontally(spec) { (-it / 3f * (1f - 0.2f * from)).toInt() }
                } else {
                    slideInHorizontally(spec) { if (forward) it else -it / 3 } + fadeIn(tween(240))
                }
                (enter togetherWith (slideOutHorizontally(spec) { if (forward) -it / 3 else it } + fadeOut(tween(240))))
                    // The screen sliding over the other is drawn on top (going back, that's the one leaving)
                    .apply { targetContentZIndex = if (forward) 1f else -1f }
            },
            label = "settings",
        ) { s ->
            // Each screen has the card's own color, so the one under it doesn't show through as they slide
            Box(
                Modifier
                    .fillMaxSize()
                    // (the one being swiped back from follows your finger, shrinking toward the edge)
                    .graphicsLayer {
                        val b = peek
                        if (b > 0f && s === peeked) {
                            val k = 1f - 0.08f * b
                            scaleX = k
                            scaleY = k
                            val away = if (peekEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                            translationX = away * size.width * 0.18f * b
                            shape = RoundedCornerShape(24.dp * b)
                            clip = true
                        }
                    }
                    .background(com.tim.launcher.CardDrawerColor),
            ) {
                SettingsScreen(s.last(), ctx, page, titles, onClose)
            }
        }
    }
    }
}

/** Each screen's usual name (what its bar says until the screen gives its own). */
private val Route.title: String
    get() = when (this) {
        Route.MAIN -> "Settings"
        Route.HOME -> "Home screen"
        Route.DOCK -> "Dock"
        Route.DRAWER -> "App drawer"
        Route.DRAWER_TAB -> "Tab"
        Route.THEMES -> "Themes"
        Route.CARD -> "Home card"
        Route.ICONS -> "Icons and folders"
        Route.WIDGETS -> "Widgets"
        Route.FONTS -> "Fonts"
        Route.WALLPAPER -> "Wallpaper"
        Route.GESTURES -> "Gestures"
        Route.PRIVACY -> "Privacy & backup"
        Route.ABOUT -> "About"
        Route.WIZARD -> "Setup"
    }

/**
 * The bar across the top of the Settings card, in your secondary color: it grows out from the middle as Settings
 * opens (the first time), and its title changes over as you move between screens. Setup has its own look, so the bar
 * draws back into the middle there.
 */
@Composable
private fun SettingsBar(page: com.tim.launcher.Page.Settings, title: String, show: Boolean) {
    val grow = remember { Animatable(if (page.grown && show) 1f else 0f) }
    // The room it takes (it gives it up for setup, and takes it back after, smoothly)
    val room = remember { Animatable(if (show) 1f else 0f) }
    LaunchedEffect(show) { room.animateTo(if (show) 1f else 0f, tween(300, easing = FastOutSlowInEasing)) }
    LaunchedEffect(show) {
        if (show) {
            // (a moment after the card has started to come in)
            if (!page.grown) delay(140)
            grow.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            page.grown = true
        } else {
            grow.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        }
    }
    if (!show && grow.value == 0f && room.value == 0f) return
    val color = Q.Accent
    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                layout(p.width, (p.height * room.value).toInt()) { p.place(0, 0) }
            }
            .padding(start = 12.dp, end = 12.dp, top = 12.dp)
            .height(56.dp)
            .drawBehind {
                // Out from the middle: as wide as it has grown, with its ends rounded all the way
                val g = grow.value
                val w = size.width * g
                val r = com.tim.launcher.BAR_RADIUS.toPx().coerceAtMost(size.height / 2f)
                if (w > 0f) {
                    drawRoundRect(
                        color,
                        topLeft = androidx.compose.ui.geometry.Offset((size.width - w) / 2f, 0f),
                        size = androidx.compose.ui.geometry.Size(w, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(maxOf(r, size.height / 2f * (1f - g))),
                    )
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedContent(
            targetState = title,
            modifier = Modifier.graphicsLayer { alpha = com.tim.launcher.phase(grow.value, 0.5f, 0.5f) },
            transitionSpec = {
                (fadeIn(tween(260, delayMillis = 80)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 2 }) togetherWith
                    (fadeOut(tween(160)) + slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { -it / 2 })
            },
            label = "title",
        ) { t ->
            Text(
                t,
                color = Q.OnAccent,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = com.tim.launcher.labelFont(),
                maxLines = 1,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp),
            )
        }
    }
}

/** One Settings screen (its title goes up to the bar). */
@Composable
private fun SettingsScreen(route: Route, ctx: SettingsContext, page: com.tim.launcher.Page.Settings, titles: MutableMap<Route, String>, onClose: () -> Unit) {
    val toBar = remember(route) { { t: String -> if (titles[route] != t) titles[route] = t } }
    CompositionLocalProvider(com.tim.launcher.ui.LocalScreenTitle provides toBar) { ScreenFor(route, ctx, page, onClose) }
}

@Composable
private fun ScreenFor(route: Route, ctx: SettingsContext, page: com.tim.launcher.Page.Settings, onClose: () -> Unit) {
    when (route) {
        Route.MAIN -> MainSettings(ctx)
        Route.HOME -> HomeSettings(ctx)
        Route.DOCK -> DockSettings(ctx)
        Route.DRAWER -> DrawerSettings(ctx)
        Route.DRAWER_TAB -> TabEditor(ctx)
        Route.THEMES -> ThemesSettings(ctx)
        Route.CARD -> CardSettings(ctx)
        Route.ICONS -> CardIconSettings(ctx)
        Route.WIDGETS -> WidgetSettings(ctx)
        Route.FONTS -> FontSettings(ctx)
        Route.WALLPAPER -> WallpaperSettings(ctx)
        Route.GESTURES -> GestureSettings(ctx)
        Route.PRIVACY -> PrivacySettings(ctx)
        Route.ABOUT -> AboutSettings(ctx)
        Route.WIZARD -> SetupWizard(ctx.store, ctx.type, onFinish = {
            if (page.stack.size > 1) page.stack = page.stack.dropLast(1) else onClose()
        })
    }
}

/** What every settings screen needs: the store, the device, which screen is being edited, and navigation. */
class SettingsContext(
    val store: SettingsStore,
    val type: DeviceType,
    val editing: Scope,
    val onEditing: (Scope) -> Unit,
    val go: (Route) -> Unit,
    val back: () -> Unit,
    /** The widget whose settings were asked for from its menu, to show in the preview. */
    val widget: com.tim.launcher.HomeWidget? = null,
    /** That widget changed on its settings page. */
    val onWidget: (com.tim.launcher.HomeWidget) -> Unit = {},
)
